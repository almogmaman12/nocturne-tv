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
    click() {},
    append(...nodes) { this.children.push(...nodes); },
    replaceChildren(...nodes) { this.children = nodes; },
  };
}

function load(locale, saved, storageAvailable = true, replies = {}) {
  const root = {};
  const requests = [];
  const downloads = [];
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
    Blob,
    URL: { createObjectURL(blob) { downloads.push(blob); return 'blob:fixture'; }, revokeObjectURL() {} },
    confirm: () => true,
    prompt: (_, value) => value,
    sessionStorage: { removeItem() {} },
    localStorage: {
      getItem() { if (!storageAvailable) throw Error(); return saved; },
      setItem(key, value) { if (!storageAvailable) throw Error(); saved = value; },
    },
    navigator: { language: locale }, history: { replaceState() {} },
    location: { hash: '' },
    setTimeout(fn, delay) { const timer = setTimeout(fn, delay); if (delay > 1000) timer.unref(); return timer; },
    clearTimeout, performance,
    fetch: async (_, request) => {
      const body = JSON.parse(request.body);
      requests.push(body);
      return { ok: true, json: async () => replies[body.op] ?? { title: 'Track name' } };
    },
  });
  // The host fixture exercises the page without sending a pairing request.
  assert.match(script, /\npair\(\)\s*$/);
  vm.runInContext(script.replace(/\npair\(\)\s*$/, ''), context);
  return { root, get, requests, downloads, saved: () => saved, run: code => vm.runInContext(code, context) };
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

const stacked = {
  revision: 'revision-31',
  name: 'Home layout',
  rtl: true,
  widgets: { date: 'Date', weather: 'Weather', clock: 'Clock', text: 'Private text', network: 'Network', playing: 'Playing' },
  apps: {}, profile: 'Home', profiles: ['Home'], space: 'Cinema', spaces: ['Home', 'Cinema'],
  originalSpace: 'Home', archivedSpaces: ['Music'],
  layout: { cells: { date: '0,0,4,2' }, modules: ['date'], apps: [], stacks: { date: ['weather'] }, titles: { date: 'Friday' } },
  settings: { wallpaper: 'solid', theme: 'ice' },
};

test('widget stack editing preserves the grid and keeps preview out of the draft', () => {
  const app = load('he-IL');
  app.run('reset('+JSON.stringify(stacked)+')');
  const content = app.get('content');
  assert.ok(find(content, node => node.textContent === 'ערימת רכיבים'));
  const preview = find(content, node => node.tag === 'select' && node.value === 'date');
  preview.value='weather';
  preview.onchange();
  assert.equal(find(app.get('screen'), node=>node.dataset.key==='date').textContent, 'Weather · 2/2');
  assert.equal(app.run('historyBack.length'),0);
  const add = find(content, node => node.tag === 'select' && node.value === '');
  assert.ok(!add.children.some(node => node.value === 'text' || node.value === 'date'));
  add.value='clock';
  add.onchange();
  assert.equal(app.run("draft.layout.stacks.date.join(',')"),'weather,clock');
  assert.equal(app.run('draft.layout.cells.date'),'0,0,4,2');
  app.get('undo').onclick();
  assert.equal(app.run("draft.layout.stacks.date.join(',')"),'weather');
  app.get('redo').onclick();
  assert.equal(app.run("draft.layout.stacks.date.join(',')"),'weather,clock');
  find(content, node=>node.textContent==='הסרת יישומון').onclick();
  assert.equal(app.run('draft.layout.stacks.date'),undefined);
  assert.equal(app.run('draft.layout.titles.date'),undefined);
});

test('Space requests carry revision, restore keeps draft and switching ends the session', async () => {
  const restored = { ...stacked, revision:'revision-32', spaces:['Home','Cinema','Music'], archivedSpaces:[] };
  const app = load('en-US',null,true,{'space-restore':restored});
  app.run('reset('+JSON.stringify(stacked)+");change(()=>draft.name='Unsaved draft')");
  app.get('nav').children.find(node => node.dataset.tab === 'TV').onclick();
  const content = app.get('content');
  find(content,node=>node.textContent==='Restore · Music').onclick();
  await new Promise(resolve=>setImmediate(resolve));
  assert.deepEqual(app.requests[0],{name:'Music',op:'space-restore',revision:'revision-31'});
  assert.equal(app.run('draft.name'),'Unsaved draft');
  find(content,node=>node.tag==='button'&&node.textContent==='Home').onclick();
  await new Promise(resolve=>setImmediate(resolve));
  assert.deepEqual(app.requests[1],{name:'Home',op:'space-switch',revision:'revision-32'});
  assert.equal(app.run('draft'),null);
});

test('Space import sends a bounded named file after user confirmation', async () => {
  const app = load('en-US');
  app.run('reset('+JSON.stringify(stacked)+')');
  app.get('nav').children.find(node => node.dataset.tab === 'TV').onclick();
  const input = find(app.get('content'),node=>node.type==='file');
  const data=JSON.stringify({format:'nocturne-space',schema:1,name:'Imported'});
  input.files=[{size:data.length,text:async()=>data}];
  await input.onchange();
  assert.deepEqual(app.requests[0],{name:'Imported',file:data,op:'space-import',revision:'revision-31'});
  assert.equal(app.run('draft'),null);
});

test('widget title updates draft label and respects the native character limit', async () => {
  const app = load('en-US');
  app.run('reset('+JSON.stringify(stacked)+')');
  const input = find(app.get('content'),node=>node.tag==='input'&&node.value==='Friday');
  assert.equal(input.maxLength,24);
  input.value='Next week';
  input.onchange();
  await new Promise(resolve=>setTimeout(resolve,5));
  assert.equal(app.run('draft.layout.titles.date'),'Next week');
  assert.equal(find(app.get('screen'),node=>node.dataset.key==='date').textContent,'Next week · 1/2');
});

test('Space export downloads the saved file and archive includes the active name', async () => {
  const file=JSON.stringify({format:'nocturne-space',schema:1,name:'Cinema'});
  const app=load('en-US',null,true,{'space-export':{file}});
  app.run('reset('+JSON.stringify(stacked)+')');
  app.get('nav').children.find(node=>node.dataset.tab==='TV').onclick();
  const content=app.get('content');
  find(content,node=>node.textContent==='Export saved Space').onclick();
  await new Promise(resolve=>setImmediate(resolve));
  assert.equal(await app.downloads[0].text(),file);
  assert.deepEqual(app.requests[0],{op:'space-export',revision:'revision-31'});
  find(content,node=>node.textContent==='Archive current Space').onclick();
  await new Promise(resolve=>setImmediate(resolve));
  assert.deepEqual(app.requests[1],{name:'Cinema',op:'space-archive',revision:'revision-31'});
  assert.equal(app.run('draft'),null);
});

test('Companion Studio localizes lighting and accessibility without changing the TV draft language', () => {
  const app = load('he-IL');
  app.run("reset({name:'New',rtl:false,widgets:{},apps:{},layout:{cells:{},modules:[],apps:[]},settings:{wallpaper:'solid',theme:'ice',lucentIsland:true,liveLight:'moonlight',lucentTextScale:'110'},themes:[]})");
  app.get('nav').children.find(node => node.dataset.tab === 'Style').onclick();
  const option = value => find(app.get('content'), node => node.tag === 'option' && node.value === value);
  assert.equal(option('bold').textContent,'מודגש');
  assert.equal(option('110').textContent,'110');
  app.get('nav').children.find(node => node.dataset.tab === 'Wallpaper').onclick();
  assert.equal(option('moonlight').textContent,'אור ירח');
  app.get('language').onclick();
  assert.equal(app.run('draft.settings.liveLight'),'moonlight');
  assert.equal(app.run('draft.settings.lucentTextScale'),'110');
  assert.equal(app.requests.length,0);
});

test('per-widget color and opacity are independent and undoable', () => {
  const app=load('en');
  app.run('reset('+JSON.stringify(stacked)+')');
  for (const value of ['mint','solid']) {
    const control=find(app.get('content'),n=>n.tag==='select' && n.children.some(c=>c.value===value));
    control.value=value;
    control.onchange();
  }
  assert.equal(app.run('draft.layout.colors.date'),'mint');
  assert.equal(app.run('draft.layout.opacity.date'),'solid');
  app.get('undo').onclick();
  assert.equal(app.run('draft.layout.opacity?.date'),undefined);
  assert.equal(app.run('draft.layout.colors.date'),'mint');
});
