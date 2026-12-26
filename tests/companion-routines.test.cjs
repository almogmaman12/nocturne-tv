const assert = require('node:assert/strict');
const fs = require('node:fs');
const test = require('node:test');
const vm = require('node:vm');
const { pathToFileURL } = require('node:url');

const html = fs.readFileSync(new URL('../app/src/main/res/raw/companion.html', pathToFileURL(__filename)), 'utf8');
const fullScript = html.match(/<script>([\s\S]*?)<\/script>/)[1];
const script = fullScript.replace(/\npair\(\)\s*$/, '');
assert.notEqual(script, fullScript);

function element(tag = '') {
  const attrs = {};
  return {
    tag, attrs, children: [], dataset: {},
    style: { setProperty() {} }, classList: { toggle() {} },
    setAttribute(key, value) { attrs[key] = value; },
    removeAttribute(key) { delete attrs[key]; },
    append(...nodes) { this.children.push(...nodes); },
    replaceChildren(...nodes) { this.children = nodes; },
  };
}

const base = {
  revision: 'home-10', name: 'TV layout', profile: 'Local profile', rtl: false, widgets: {}, apps: {},
  layout: { cells: {}, modules: [], apps: [] }, settings: { wallpaper: 'solid', theme: 'ice' },
};
const routines = {
  profile: 'Local profile', revision: 'routines-10', available: true, writable: true, maxRules: 16, maxSteps: 4,
  rules: [],
  targets: {
    LAYOUT: { 'Cinema layout': 'Cinema layout' }, WALLPAPER: { dusk: 'Dusk' },
    CONTROL_SHORTCUT: { 'org.test.player': 'Player' }, AMBIENT: { black: 'Night clock' },
    SPACE: { 0: 'Original Home', 2: 'Cinema Space' }, THEME: {},
  },
  spaces: { 0: 'Original Home', 2: 'Cinema Space' },
};
const rule = {
  id: 'some-id', name: 'Night scene', editable: true, enabled: false, manual: true,
  days: 127, start: -1, end: -1, space: -1, priority: 0, playback: 0, network: 0,
  steps: [{ action: 'WALLPAPER', value: 'dusk' }],
};

function find(node, predicate) {
  return predicate(node) ? node : node.children.map(child => find(child, predicate)).find(Boolean);
}

function setup(reply, language = 'en') {
  const requests = [], prompts = [];
  const elements = new Map();
  const get = id => {
    if (id === 'nativePreview') return null;
    if (!elements.has(id)) elements.set(id, element());
    return elements.get(id);
  };
  let confirmed = true;
  const context = vm.createContext({
    document: {
      documentElement: {}, body: element('body'), getElementById: id=>id.startsWith('routine-')?find(get('content'),n=>n.id===id):get(id),
      createElement(tag){const n=element(tag);n.focus=()=>{context.document.activeElement=n};return n;}, querySelector: get,
    },
    sessionStorage: { removeItem() {} }, localStorage: { getItem: () => language, setItem() {} },
    navigator: { language }, history: { replaceState() {} }, location: { hash: '' },
    setTimeout() {}, clearTimeout() {},
    confirm(message) { prompts.push(message); return confirmed; },
    async fetch(_, request) {
      const body = JSON.parse(request.body);
      requests.push(body);
      const result = reply(body);
      return { ok: !result.status, status: result.status, json: async () => result };
    },
  });
  vm.runInContext(script, context);
  const run = source => vm.runInContext(source, context);
  run('reset('+JSON.stringify(base)+')');
  const inContent = check => find(get('content'), check);
  const button = label => inContent(n => n.tag === 'button' && n.textContent === label);
  const field = (label, tag) => inContent(n => n.tag === 'label' && n.textContent === label && n.children.some(c => c.tag === tag))
    ?.children.find(c => c.tag === tag);
  const set = (label, tag, value, event = 'onchange') => {
    const input = field(label, tag);
    assert.ok(input, label);
    input.value = value;
    input[event]();
  };
  return {
    get, requests, prompts, run, inContent, field, set, button,
    confirm: value => { confirmed = value; },
    open: () => get('nav').children.find(node => node.dataset.tab === 'Routines').onclick(),
  };
}

test('Hebrew automatic scene reviews conditions and ordered actions before saving a disabled draft', async () => {
  const app = setup(({ op, draft }) => op === 'routines' ? routines : {
    ...routines, revision: 'routines-11', rules: [{ ...draft, id: rule.id, editable: true, enabled: false }],
  }, 'he');
  await app.open();
  assert.equal(app.get('heading').textContent, 'שגרות');
  assert.equal(app.get('footer').hidden, true);
  await app.button('שגרה חדשה').onclick();
  app.set('שם השגרה','input','Night scene','oninput');
  app.set('אופן הפעלה','select','schedule');
  app.set('מרחב','select','2');
  app.set('ניגון','select','2');
  app.set('רשת','select','1');
  for (const day of ['ג׳','ד׳','ה׳','שבת','א׳']) {
    const input = app.field(day, 'input');
    input.checked = false;
    input.onchange();
  }
  app.set('חלון זמן','select','custom');
  app.set('שעת התחלה','input','22:00');
  app.set('שעת סיום','input','02:00');
  app.set('עדיפות','select','2');
  app.set('פעולה','select','WALLPAPER');
  app.set('יעד','select','dusk');
  assert.equal(app.inContent(n => n.tag === 'option' && n.value === 'dusk').textContent, 'דמדומים');
  app.button('הוספת פעולה').onclick();
  const second = app.inContent(n => n.tag === 'select' && n.value === '' && n.children.some(c => c.value === 'AMBIENT'));
  assert.equal(second.children.some(n => ['OPEN_APP','SPACE','WALLPAPER','NETWORK','POWER'].includes(n.value)), false);
  second.value = 'AMBIENT';
  second.onchange();
  const secondTarget = app.inContent(n => n.tag === 'select' && n.children.some(c => c.value === 'black'));
  secondTarget.value = 'black';
  secondTarget.onchange();
  const moveUp = app.inContent(n => n.attrs['aria-label'] === 'העברת הפעולה למעלה' && !n.disabled);
  moveUp.onclick();

  app.button('בדיקת השגרה').onclick();
  assert.deepEqual(app.requests, [{ op: 'routines' }]);
  assert.ok(app.inContent(n => n.textContent === 'השגרה תישמר במצב מושבת.'));
  assert.ok(app.inContent(n => n.textContent?.includes('הסיום ביום הבא')));
  app.get('language').onclick();
  const actions = app.inContent(n => n.tag === 'ol');
  assert.deepEqual(actions.children.map(n => n.textContent), ['Ambient style · Night clock','Wallpaper · Dusk']);
  await app.button('Save disabled draft').onclick();
  assert.deepEqual(app.requests[1], {
    op: 'routine-save', profile: base.profile, revision: 'routines-10', reviewed: true,
    draft: {
      id: '', name: 'Night scene', manual: false, days: 17, start: 1320, end: 120,
      priority: 2, space: 2, playback: 2, network: 1,
      steps: [{ action: 'AMBIENT', value: 'black' }, { action: 'WALLPAPER', value: 'dusk' }],
    },
  });
  assert.ok(app.button('Edit draft'));
  assert.ok(app.inContent(n => n.textContent === 'Disabled'));
});

test('existing enabled routines must be confirmed and disabled before editing or deletion', async () => {
  const app = setup(({ op }) => {
    switch (op) {
      case 'routines': return { ...routines, rules: [{ ...rule, enabled: true }] };
      case 'routine-disable': return { ...routines, revision: 'routines-11', rules: [rule] };
      case 'routine-delete': return { ...routines, revision: 'routines-12', rules: [] };
      default: assert.fail(op);
    }
  });
  await app.open();
  assert.equal(app.button('Edit draft'), undefined);
  assert.equal(app.button('Delete routine'), undefined);
  assert.equal(app.button('Enable routine'), undefined);
  app.confirm(false);
  app.button('Disable routine').onclick();
  assert.equal(app.requests.length, 1);
  assert.match(app.prompts[0], /Night scene[\s\S]*Disable this routine/);
  app.confirm(true);
  await app.button('Disable routine').onclick();
  assert.deepEqual(app.requests[1], {
    op: 'routine-disable', profile: base.profile, revision: 'routines-10', id: rule.id, confirmed: true,
  });
  app.button('Edit draft').onclick();
  assert.equal(app.field('Trigger','select').value, 'manual');
  assert.equal(app.field('Time window','select'), undefined);
  assert.equal(app.field('Routine name','input').value, rule.name);
  app.button('Close draft').onclick();
  await app.button('Delete routine').onclick();
  assert.deepEqual(app.requests[2], {
    op: 'routine-delete', profile: base.profile, revision: 'routines-11', id: rule.id, confirmed: true,
  });
  assert.ok(app.inContent(n => n.textContent === 'No saved routines'));
});

test('stale review refreshes routine state while preserving the separate layout draft', async () => {
  let reads = 0;
  const app = setup(({ op }) => op === 'routine-save' ? { status: 409 } : {
    ...routines, revision: 'routines-'+(++reads), rules: [rule],
  });
  app.run("change(()=>draft.name='Unsaved layout')");
  await app.open();
  app.button('Edit draft').onclick();
  app.set('Routine name', 'input', 'Edited scene', 'oninput');
  app.button('Review routine').onclick();
  await app.button('Save disabled draft').onclick();
  assert.deepEqual(app.requests.map(r => r.op), ['routines','routine-save','routines']);
  assert.ok(app.inContent(n => n.textContent === 'TV routines changed. Close this draft and reopen the latest version.'));
  assert.equal(app.button('Save disabled draft'), undefined);
  assert.equal(app.run('draft.name'), 'Unsaved layout');
  app.button('Close draft').onclick();
  app.button('Edit draft').onclick();
  assert.equal(app.field('Routine name','input').value, rule.name);
});

test('read-only and TV-only routines expose bounded controls', async () => {
  const protectedRule = { ...rule, editable: false, steps: [] };
  let readOnly = true;
  const app = setup(() => ({ ...routines, writable: !readOnly, rules: [protectedRule] }));
  await app.open();
  assert.equal(app.button('New routine').disabled, true);
  assert.equal(app.button('Delete routine').disabled, true);
  assert.equal(app.button('Edit draft'), undefined);
  assert.ok(app.inContent(n => n.textContent === 'Edit this routine on the TV.'));
  readOnly = false;
  await app.button('Refresh').onclick();
  assert.equal(app.button('New routine').disabled, false);
  assert.equal(app.button('Delete routine').disabled, false);
  assert.equal(app.button('Edit draft'), undefined);
});

test('routine keyboard focus follows edits and missing time fields', async () => {
  const app = setup(() => routines);
  await app.open();
  const focus = () => app.run('document.activeElement.id');
  app.button('New routine').onclick();
  assert.equal(focus(), 'routine-name');
  app.set('Routine name','input','Evening','oninput');
  app.set('Trigger','select','schedule');
  assert.equal(focus(), 'routine-trigger');
  app.set('Time window','select','custom');
  assert.equal(focus(), 'routine-window');
  app.set('Start time','input','');
  app.button('Review routine').onclick();
  assert.equal(focus(), 'routine-start');
  app.set('Start time','input','21:15');
  app.button('Review routine').onclick();
  assert.equal(focus(), 'routine-action0');
  app.set('Action','select','WALLPAPER');
  app.set('Target','select','dusk');
  app.button('Review routine').onclick();
  assert.equal(focus(), 'routine-back');
  app.button('Back to editing').onclick();
  assert.equal(focus(), 'routine-review');
});
