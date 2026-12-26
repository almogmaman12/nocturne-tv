const assert = require('node:assert/strict');
const fs = require('node:fs');
const test = require('node:test');
const vm = require('node:vm');

const html = fs.readFileSync(require('node:path').join(__dirname, '../app/src/main/res/raw/companion.html'), 'utf8');
const script = html.match(/<script>([\s\S]*?)<\/script>/)[1];
const savedApp = 'org.example.player';
const phoneState = {
  appArtwork: true,
  apps: { [savedApp]: 'Cinema Player', 'org.example.music': 'Music' },
  originals: { [savedApp]: 'Player', 'org.example.music': 'Music' },
  layout: { cells: {}, modules: [], apps: [] },
  layouts: {}, widgets: {}, settings: { wallpaper: 'solid', theme: 'ice', stars: [] },
  name: 'Home layout', profile: 'Home', space: 'Cinema', revision: 'home-1',
};
const source = new Blob([Uint8Array.from([137,80,78,71,13,10,26,10,0,0,0,0])], { type: 'image/png' });
const encoded = '/9j/2Q==';

function load({ locale = 'en', supported = true, reply, decode, canvasResult } = {}) {
  const nodes = new Map(), requests = [], confirmations = [], output = { closed: 0 };
  let confirmSave = true;
  function element(tag) {
    return {
      tag, value: '', attributes: {}, children: [], dataset: {}, style: { setProperty() {} },
      classList: { toggle() {} },
      setAttribute(key, value) { this.attributes[key] = value; },
      removeAttribute(key) { delete this.attributes[key]; },
      append(...children) { this.children.push(...children); },
      replaceChildren(...children) { this.children = children; },
      getContext(type, options) {
        assert.equal(type, '2d');
        assert.equal(options.alpha, false);
        return { drawImage: (_, x, y, width, height) => { output.draw = [x, y, width, height]; } };
      },
      toDataURL(type, quality) {
        assert.equal(type, 'image/jpeg');
        assert.equal(quality, .86);
        return canvasResult ?? 'data:image/jpeg;base64,' + encoded;
      },
    };
  }
  const get = key => {
    if (key === 'nativePreview') return null;
    if (!nodes.has(key)) nodes.set(key, element(key));
    return nodes.get(key);
  };
  const context = vm.createContext({
    document: { documentElement: {}, body: element('body'), getElementById: get, querySelector: get, createElement: element },
    navigator: { language: locale }, localStorage: { getItem: () => null }, history: { replaceState() {} },
    location: { hash: '' }, sessionStorage: { removeItem() {} },
    setTimeout() {}, clearTimeout() {},
    confirm(message) { confirmations.push(message); return confirmSave; },
    async createImageBitmap(file) {
      output.decoded = file;
      if (decode) return decode();
      return { width: 2048, height: 1024, close() { output.closed++; } };
    },
    async fetch(_, request) {
      const body = JSON.parse(request.body);
      requests.push(body);
      const fixture = await reply?.(body);
      if (fixture) return fixture;
      return { ok: true, json: async () => body.op === 'app-art-revision' ? { artRevision: 'art-3' } : {} };
    },
  });
  const run = code => vm.runInContext(code, context);
  assert.match(script, /\npair\(\)\s*$/);
  run(script.replace(/\npair\(\)\s*$/, ''));
  run('reset(' + JSON.stringify({ ...phoneState, appArtwork: supported }) + ')');
  get('nav').children.find(n => n.dataset.tab === 'Apps').onclick();
  function find(check, node = get('content')) {
    return check(node) ? node : node.children.map(child => find(check, child)).find(Boolean);
  }
  async function selectApp(id = savedApp) {
    const picker = find(node => node.tag === 'select');
    picker.value = id;
    await picker.onchange();
  }
  async function pick(file = source) {
    const picker = find(node => node.type === 'file');
    picker.files = [file];
    await picker.onchange();
  }
  return { run, get, requests, confirmations, output, find, selectApp, pick, confirmWith: value => { confirmSave = value; } };
}

test('visible app and Space are reviewed in Hebrew before a separate banner save', async () => {
  const app = load({ locale: 'he-IL' });
  app.run("change(()=>draft.name='Unsaved layout')");
  await app.selectApp();
  assert.deepEqual(app.requests, [{ op: 'app-art-revision', id: savedApp, revision: 'home-1' }]);
  await app.pick();
  assert.equal(app.requests.length, 1);
  assert.deepEqual(app.output.draw, [0, 0, 640, 320]);
  assert.equal(app.output.closed, 1);
  assert.equal(app.find(node => node.tag === 'img').alt, 'תצוגה מקדימה של הכרזה');
  assert.equal(app.find(node => node.className === 'banner-target').textContent, 'Cinema Player · Cinema');
  const save = app.find(node => node.textContent === 'שמירת הכרזה בטלוויזיה');
  app.confirmWith(false);
  await save.onclick();
  assert.equal(app.requests.length, 1);
  assert.match(app.confirmations[0], /Cinema Player \(org\.example\.player\).*Cinema/);
  app.confirmWith(true);
  await save.onclick();
  assert.deepEqual(app.requests[1], {
    op: 'app-art-save', id: savedApp, revision: 'home-1', artRevision: 'art-3', jpeg: encoded,
  });
  assert.equal(app.run('draft.name'), 'Unsaved layout');
  assert.equal(app.run('historyBack.length'), 1);
  assert.equal(app.run('draft.jpeg'), undefined);
  assert.equal(app.get('message').textContent, 'הכרזה נשמרה בטלוויזיה');
});

test('the picker requires host support and excludes package IDs absent from the host app list', async () => {
  assert.equal(load({ supported: false }).find(n => n.tag === 'select'), undefined);
  const app = load();
  assert.deepEqual(app.find(n => n.tag === 'select').children.map(n => n.value), ['', savedApp, 'org.example.music']);
  await app.selectApp('org.example.hidden');
  assert.deepEqual(app.requests, []);
  assert.equal(app.find(n => n.type === 'file'), undefined);
});

test('invalid source and oversized JPEG output never reach the TV or keep a prior preview', async () => {
  const app = load();
  await app.selectApp();
  await app.pick();
  await app.pick(new Blob(['not an image'], { type: 'image/png' }));
  assert.equal(app.find(n => n.tag === 'img'), undefined);
  assert.equal(app.get('message').textContent, 'Choose a smaller JPEG, PNG or WebP.');
  await app.pick({ size: 16_000_001, slice() { assert.fail('Oversized source was read'); } });
  assert.equal(app.output.closed, 1);
  assert.equal(app.requests.length, 1);
  const large = load({ canvasResult: 'data:image/jpeg;base64,' + 'A'.repeat(600_001) });
  await large.selectApp();
  await large.pick();
  assert.equal(large.find(n => n.tag === 'img'), undefined);
  assert.equal(large.output.closed, 1);
  assert.equal(large.requests.length, 1);
});

test('discard during decode invalidates the pending preview and leaves the draft intact', async () => {
  let finishDecode, closed = false;
  const app = load({ decode: () => new Promise(resolve => { finishDecode = resolve; }) });
  await app.selectApp();
  const pending = app.pick();
  await new Promise(resolve => setImmediate(resolve));
  app.find(n => n.textContent === 'Discard banner').onclick();
  finishDecode({ width: 90, height: 60, close() { closed = true; } });
  await pending;
  assert.equal(closed, true);
  assert.equal(app.find(n => n.tag === 'img'), undefined);
  assert.equal(app.run('draft.name'), 'Home layout');
  assert.equal(app.requests.length, 1);
});

test('a stale banner save clears the failed review and preserves the independent layout draft', async () => {
  const app = load({ reply: body => body.op === 'app-art-save' ? { ok: false, status: 409 } : undefined });
  await app.selectApp();
  await app.pick();
  app.run("change(()=>draft.name='Keep my draft')");
  await app.find(n => n.textContent === 'Save banner on TV').onclick();
  assert.equal(app.run('draft.name'), 'Keep my draft');
  assert.equal(app.run('base.revision'), 'home-1');
  assert.equal(app.find(n => n.tag === 'img'), undefined);
  assert.match(app.get('message').textContent, /TV rejected the banner/);
  assert.deepEqual(app.requests.map(request => request.op), ['app-art-revision', 'app-art-save']);
});
