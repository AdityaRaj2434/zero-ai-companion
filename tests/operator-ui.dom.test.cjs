const fs=require('fs');const {JSDOM}=require('jsdom');
const root=require('path').resolve(__dirname,'../app/src/main/assets')+'/';
let html=fs.readFileSync(root+'index.html','utf8').replace(/<script[^>]*avatar[^>]*><\/script>/,'');
const dom=new JSDOM(html,{url:'file:///android_asset/index.html',runScripts:'outside-only',pretendToBeVisual:true});
const w=dom.window;
let testState={settings:{userName:'Raj',language_setup_complete:true,preferred_response_language:'hi'},messages:[],memories:[],notes:[],corrections:[]};
const calls=[];
w.ZeroNative={call(id,method,raw){const arg=JSON.parse(raw);calls.push({method,arg});let data=true,error=null;
  if(method==='bootstrap')data={state:testState,keyConfigured:true,voices:[],reminders:[],research:[],lexicon:{slang:[{term:'bhai',meaning:'friend'}]}};
  if(method==='save'){testState={...arg.state,revision:(testState.revision||0)+1};data=testState;}
  if(method==='liveStatus')data={live:false,status:'Ready'};
  if(method==='agentStatus')data={task:{},history:[],research:[]};
  if(method==='operatorStatus')data={enabled:true,connected:true,currentPackage:'com.whatsapp',log:[{tool:'operator_open_app',status:'done',message:'Opened WhatsApp.'}]};
  if(method==='operatorWhatsAppDraft')data={status:'awaiting_confirm',message:'Draft typed. Stopped before Send.',contact:arg.contact,message:arg.message};
  if(method==='operatorConfirmSend')data={status:'done',message:'Sent your confirmed message to '+arg.contact+'.'};
  if(method==='operatorCommand')data={status:'done',message:'Opened WhatsApp.'};
  setTimeout(()=>w.ZeroBridge.resolve({id,ok:!error,data,error}),1);
}};
w.eval(fs.readFileSync(root+'core.js','utf8'));
w.eval(fs.readFileSync(root+'app.js','utf8'));
const tick=()=>new Promise(r=>setTimeout(r,60));
(async()=>{
  await tick();
  const assert=require('node:assert/strict');
  // Tasks tab shows operator card + status
  w.document.querySelector('[data-tab="tasks"]').click();await tick();
  assert.equal(w.document.getElementById('tasks-panel').hidden,false);
  assert.match(w.document.getElementById('operator-status').textContent,/Operator is ON/);
  assert.match(w.document.getElementById('operator-log').textContent,/Opened WhatsApp/);
  // WhatsApp draft -> confirm appears, nothing sent yet
  w.document.getElementById('wa-contact').value='Ajay';
  w.document.getElementById('wa-message').value='Kal meeting plan karein?';
  w.document.getElementById('wa-draft').click();await tick();
  assert.equal(w.document.getElementById('wa-confirm').hidden,false,'confirm shown');
  assert.match(w.document.getElementById('wa-confirm-text').textContent,/Nothing is sent until you tap Yes/);
  assert.equal(calls.filter(c=>c.method==='operatorConfirmSend').length,0,'no send before confirm');
  w.document.getElementById('wa-send').click();await tick();
  assert.equal(calls.filter(c=>c.method==='operatorConfirmSend').length,1,'send after confirm');
  // Correction teaching in Memory
  w.document.querySelector('[data-tab="memory"]').click();await tick();
  w.document.getElementById('correction-context').value='WhatsApp';
  w.document.getElementById('correction-text').value='Pehle naam confirm karo';
  w.document.getElementById('correction-save').click();await tick();
  assert.equal(testState.corrections.length,1);
  assert.match(w.document.getElementById('correction-list').textContent,/Pehle naam confirm karo/);
  // Simple command
  w.document.querySelector('[data-tab="tasks"]').click();await tick();
  w.document.getElementById('operator-command').value='open WhatsApp';
  w.document.getElementById('operator-run').click();await tick();
  assert.equal(calls.filter(c=>c.method==='operatorCommand').length,1);
  console.log('PASS: jsdom UI test (operator status/log, WhatsApp draft stop-before-send, confirm send, correction save/list, simple command)');
})().catch(e=>{console.error('FAIL',e);process.exit(1);});
