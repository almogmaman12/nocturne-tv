const assert = require('node:assert/strict');
const fs = require('node:fs');
const test = require('node:test');
const vm = require('node:vm');
const { pathToFileURL } = require('node:url');
const html = fs.readFileSync(new URL('../app/src/main/res/raw/companion.html', pathToFileURL(__filename)), 'utf8');
const script = html.match(/<script>([\s\S]*?)<\/script>/)[1];

function element(tag = '') {
  const attrs = {};
  return {
    tag, attrs, children: [], dataset: {}, isConnected: true,
    style: { setProperty() {} }, classList: { toggle() {} },
    setAttribute(key, value) { attrs[key] = value; },
    removeAttribute(key) { delete attrs[key]; },
    prepend(...nodes) { this.prepended = true; this.children.unshift(...nodes); },
    append(...nodes) { this.children.push(...nodes); },
    replaceChildren(...nodes) { this.children = nodes; },
  };
}

function load(locale, saved, storageAvailable = true) {
  const root = {};
  const requests = [];
  const elements = new Map();
  const get = id => {
    if (id === 'nativePreview') return null;
    if (!elements.has(id)) elements.set(id, element());
    return elements.get(id);
  };
  const context = vm.createContext({
    document: {
      documentElement: root, body: element('body'), getElementById: get,
      createElement: element, querySelector: get,
    },
    localStorage: {
      getItem() { if (!storageAvailable) throw Error(); return saved; },
      setItem(key, value) { if (!storageAvailable) throw Error(); saved = value; },
    },
    navigator: { language: locale }, history: { replaceState() {} },
    location: { hash: '' }, setTimeout, clearTimeout, performance,
    fetch: async (_, request) => {
      requests.push(JSON.parse(request.body));
      return { ok: true, json: async () => ({ title: 'Track name' }) };
    },
  });
  // The host fixture exercises the page without sending a pairing request.
  assert.match(script, /\npair\(\)\s*$/);
  vm.runInContext(script.replace(/\npair\(\)\s*$/, ''), context);
  return { root, get, requests, saved: () => saved, run: code => vm.runInContext(code, context) };
}

function find(node, check) {
  return check(node) ? node : node.children.map(child => find(child, check)).find(Boolean);
}

test('Hebrew preference mirrors chrome and keeps pairing state on language switch', () => {
  const app = load('he-IL');
  assert.equal(app.root.dir, 'rtl');
  assert.equal(app.get('pairTitle').textContent, 'התחברות ל־Lucent');
  app.run("setInstruction('Match this number on your TV and choose Allow.'); $('digits').textContent='027589';");
  app.get('language').onclick();
  assert.equal(app.root.dir, 'ltr');
  assert.equal(app.saved(), 'en');
  assert.equal(app.get('instruction').textContent, 'Match this number on your TV and choose Allow.');
  assert.equal(app.get('digits').textContent, '027589');
});

test('the explicit locale overrides the browser and blocked storage still allows switching', () => {
  assert.equal(load('he-IL', 'en').root.lang, 'en');
  assert.equal(load('en-US', 'he').root.lang, 'he');
  const privateTab = load('en-US', 'he', false);
  privateTab.get('language').onclick();
  assert.equal(privateTab.root.dir, 'rtl');
});

test('translated navigation and options preserve remote directions, TV direction and values', async () => {
  const app = load('en-US', 'he');
  app.run(`reset({
    name:'Existing layout', rtl:false, widgets:{}, apps:{}, profile:'Existing profile',
    layout:{cells:{},modules:[],apps:[]},
    settings:{wallpaper:'solid',theme:'ice',lucentAppearance:'auto'}, themes:[]
  });`);
  assert.equal(app.get('heading').textContent, 'בית');
  assert.equal(app.get('screen').dir, 'ltr');
  const remote = app.get('nav').children.find(node => node.dataset.tab === 'Remote');
  assert.equal(remote.textContent, 'שלט');
  remote.onclick();
  assert.equal(remote.attrs['aria-current'], 'page');
  const left = find(app.get('content'), node => node.attrs['aria-label'] === 'שמאלה');
  assert.equal(left.textContent, '←');
  left.onclick();
  await new Promise(resolve => setImmediate(resolve));
  assert.ok(app.requests.some(request => request.op === 'remote' && request.key === 'left'));
  assert.match(html, /\.pad,\.code,input\[type="range"\]\{direction:ltr\}/);
  app.get('nav').children.find(node => node.dataset.tab === 'Style').onclick();
  const auto = find(app.get('content'), node => node.tag === 'option' && node.value === 'auto');
  assert.equal(auto.textContent, 'אוטומטי');
  app.get('language').onclick();
  assert.equal(app.get('heading').textContent, 'Style');
  assert.equal(app.run('draft.name'), 'Existing layout');
  assert.equal(app.run('draft.settings.lucentAppearance'), 'auto');
});

test('mock clock follows logical start on both TV directions', () => {
  for (const rtl of [true,false]) for (const clockStart of [true,false]) {
    const app = load(rtl ? 'en' : 'he');
    app.run(`reset({rtl:${rtl}, widgets:{}, apps:{}, layout:{clockStart:${clockStart},cells:{},modules:[],apps:[]},
      settings:{clock:true,wallpaper:'solid',theme:'ice'}, themes:[]})`);
    const screen = app.get('screen');
    assert.equal(screen.dir, rtl ? 'rtl' : 'ltr');
    const rail = screen.children.find(child => child.className === 'rail');
    assert.equal(rail.children[0].tag,'b');
    assert.equal(!!rail.prepended, clockStart);
  }
});
