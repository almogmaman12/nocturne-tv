const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const page = fs.readFileSync(path.join(__dirname,'../app/src/main/res/raw/companion.html'),'utf8');
const body = page.slice(page.indexOf('async function requestAppLaunch'),page.indexOf('function remotePanel()'));
function harness() {
    const calls=[], messages=[], editor={inert:false};
    const env={base:{revision:'sample',requestLaunch:true,apps:{'app.player':'Player'}},
        $:()=>editor,toastTimer:null,clearTimeout(){},setTimeout:fn=>fn(),lock:m=>{messages.push(m);env.base=null;editor.inert=false},
        confirm:()=>true,call:async r=>{calls.push(r);return {pending:r.op!=='launch-status'}},
        bilingual:en=>en,notify:m=>messages.push(m)};
    vm.runInNewContext(body,env);
    return {env,calls,messages};
}
test('launch request requires a known app and confirmation',async()=>{
    let {env,calls}=harness();
    await env.requestAppLaunch('hidden.app');
    await env.requestAppLaunch('constructor');
    env.confirm=()=>false;
    await env.requestAppLaunch('app.player');
    assert.equal(calls.length,0);
});
test('launcher receives a scoped request and the phone reports TV confirmation',async()=>{
    let {env,calls,messages}=harness();
    await env.requestAppLaunch('app.player');
    assert.deepEqual(JSON.parse(JSON.stringify(calls)),[{op:'app-launch',revision:'sample',id:'app.player'},{op:'launch-status'}]);
    assert.match(messages[0],/Confirm on the TV/);
    assert.match(messages[1],/can continue editing/);
    assert.equal(env.$().inert,false);
});
test('no success after a rejected or replaced session',async()=>{
    let {env,messages}=harness();
    env.call=async()=>{throw Error()};
    await env.requestAppLaunch('app.player');
    assert.match(messages[0],/Return to Nocturne/);
    env.call=async()=>{env.base=null;return {pending:true}};
    await env.requestAppLaunch('app.player');
    assert.equal(messages.length,1);
});

test('closing the TV connection ends the phone session without claiming an app opened',async()=>{
    const {env,messages}=harness();
    env.call=async r=>{if (r.op==='launch-status')throw Error();return {pending:true}};
    await env.requestAppLaunch('app.player');
    assert.equal(env.base,null);
    assert.match(messages[1],/Session ended/);
});
test('launch poll ends after a bounded wait',async()=>{
    const {env,messages}=harness();
    let count=0;
    env.call=async()=>{count++;return {pending:true}};
    await env.requestAppLaunch('app.player');
    assert.equal(count,34);
    assert.match(messages[1],/Check the TV/);
    assert.equal(env.$().inert,false);
});
