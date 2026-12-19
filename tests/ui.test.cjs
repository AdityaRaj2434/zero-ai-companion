// Exercise the packaged UI with a fake Android bridge. No API key or network is used.
const {chromium}=require('playwright');
const assert=require('node:assert/strict');
const http=require('node:http');
const fs=require('node:fs');
const path=require('node:path');
const root=path.resolve(__dirname,'../app/src/main/assets');
fs.mkdirSync(path.resolve(__dirname,'../build/test-previews'),{recursive:true});
const contentTypes={'.html':'text/html','.css':'text/css','.js':'text/javascript','.png':'image/png','.vrm':'model/gltf-binary'};
const server=http.createServer((req,res)=>{
  const name=req.url==='/'?'index.html':req.url.slice(1).split('?')[0];
  if(!/^[a-z0-9_./-]+$/i.test(name)||name.includes('..')){res.writeHead(404).end();return;}
  const file=path.join(root,name);
  if(!fs.existsSync(file)){res.writeHead(404).end();return;}
  res.writeHead(200,{'Content-Type':contentTypes[path.extname(file)]||'text/plain'});fs.createReadStream(file).pipe(res);
});
(async()=>{
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const browser=await chromium.launch({headless:true,executablePath:process.env.ZERO_TEST_BROWSER||undefined,args:['--no-sandbox','--use-angle=swiftshader','--enable-unsafe-swiftshader']});
  try {
    const page=await browser.newPage({viewport:{width:390,height:844},deviceScaleFactor:1});
    const errors=[];page.on('pageerror',e=>errors.push(e.message));page.on('console',m=>{if(m.type()==='error')errors.push(m.text());});
    await page.addInitScript(()=>{
      if(window!==window.top)return;
      window.testState=JSON.parse(sessionStorage.getItem('test-state')||'null')||{settings:{userName:'Raj',speak:false},messages:[],memories:[],notes:[]};
      window.testCalls=[];window.testReminders=[];window.testAgent={};window.testResearch=[];window.testLive={live:false,status:'Natural voice · English / Hindi'};
      window.ZeroNative={call(id,method,raw){
        const arg=JSON.parse(raw);window.testCalls.push({method,arg});let data=true,error=null;
        if(method==='bootstrap')data={state:window.testState,keyConfigured:true,voices:[],reminders:[]};
        if(method==='save'){window.testState={...arg.state,revision:(window.testState.revision||0)+1};data=window.testState;sessionStorage.setItem('test-state',JSON.stringify(window.testState));}
        if(method==='voices')data=[];
        if(method==='agentStatus')data={task:window.testAgent,history:window.testAgent.id?[window.testAgent]:[],research:window.testResearch};
        if(method==='agentStart')window.testAgent={id:'task-test',goal:arg.goal,status:'waiting',progress:'Prepared a note for review',history:[],pending:{approvalId:'approval-1',kind:'tool',tool:'create_note',args:{text:'A researched task note'}}};
        if(method==='agentApprove'){if(arg.accept){window.testState.notes.push({id:'agent-note',text:'A researched task note'});window.testAgent={...window.testAgent,status:'completed',answer:'Saved your note.',history:[{tool:'create_note',result:{status:'saved',message:'Note saved.'}}]};}else window.testAgent={...window.testAgent,status:'partial',answer:'You declined the action.'};delete window.testAgent.pending;}
        if(method==='agentCancel'){window.testAgent.status='cancelled';delete window.testAgent.pending;}
        if(method==='clearAgentHistory'){window.testAgent={};window.testResearch=[];}
        if(method==='webLookup'){data={id:'evidence-1',query:arg.query,verified:true,answer:'A source-backed test result.',retrievedAt:Date.now(),suggestionsHtml:'<div style="padding:12px;color:#222">Google Search suggestions</div>',sources:[{title:'Example source',url:'https://example.com/source'}]};window.testResearch=[data];}
        if(method==='liveStatus')data=window.testLive;
        if(method==='liveStart')window.testLive={live:true,muted:false,status:'Listening',level:0};
        if(method==='liveMute')window.testLive.muted=!window.testLive.muted;
        if(method==='liveStop')window.testLive={live:false,status:'Voice ended'};
        if(method==='liveAction'){window.testLive.pending=null;data=arg.accept?'Note saved.':'Action dismissed.';}
        if(method==='reminders')data=window.testReminders;
        if(method==='setKey')data=!!arg.key;
        if(method==='listen')data={text:'Let us plan a project',detectedLanguage:'en-IN',confidence:null};
        if(method==='chat')data={text:JSON.stringify({reply:window.testState.settings.preferred_response_language==='hi'?'मैं सुन रही हूँ। बताओ आज क्या हुआ?':'We can start with one small step. What would you like to build?',response_language:window.testState.settings.preferred_response_language||'en',emotion:'happy',emotion_intensity:.4,memory_candidate:true,memorySuggestion:'I prefer practical examples.',action:{type:'timer',text:'Take a short break',minutes:20}})};
        if(method==='remind'){data={id:22,title:arg.title,at:Date.now()+arg.minutes*60000};window.testReminders.push(data);}
        if(method==='cancelReminder')window.testReminders=[];
        if(method==='reset'){window.testState={};window.testReminders=[];}
        setTimeout(()=>window.ZeroBridge.resolve({id,ok:!error,data,error}),5);
      }};
    });
    await page.goto('http://127.0.0.1:'+server.address().port);
    await page.locator('#language-dialog').waitFor({state:'visible'});await page.locator('#first-language').selectOption('en');await page.locator('#language-setup button').click();await page.waitForFunction(()=>window.testState.settings.language_setup_complete===true);
    await page.reload();await page.getByText("Hello, Raj. I'm Zero.",{exact:true}).waitFor();assert.equal(await page.locator('#language-dialog').isVisible(),false,'Language setup does not repeat after persistence');
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
    await page.waitForFunction(()=>document.documentElement.dataset.avatarReady==='true',{},{timeout:45000});
    const rig=await page.evaluate(()=>window.ZeroAvatar.inspect());
    assert.equal(rig.head,true);assert.equal(rig.mouth,true);
    await page.waitForTimeout(1500);
    await page.screenshot({path:path.resolve(__dirname,'../../deliverables/Zero-Android-Preview.png')});
    await page.locator('[data-tab="memory"]').click();
    await page.locator('#memory-text').fill('<img src=x onerror="window.injected=true"> Learn with examples');
    await page.locator('#memory-form button').click();
    await page.waitForFunction(()=>window.testState.memories.length===1);
    assert.equal(await page.evaluate(()=>window.injected),undefined);
    assert.equal(await page.locator('#memory-list img').count(),0);
    await page.locator('#memory-list').getByRole('button',{name:'Edit',exact:true}).click();
    await page.locator('#memory-text').fill('I learn by building things.');
    await page.locator('#memory-form button').click();
    await page.waitForFunction(()=>window.testState.memories[0].text==='I learn by building things.');
    await page.locator('[data-tab="things"]').click();
    await page.locator('#note-text').fill('My first Zero idea');await page.locator('#note-form button').click();
    await page.waitForFunction(()=>window.testState.notes.length===1);
    await page.locator('[data-tab="talk"]').click();
    await page.locator('#message').fill('Help me plan');await page.locator('#send').click();
    await page.getByText('We can start with one small step. What would you like to build?',{exact:true}).waitFor();
    assert.equal(await page.evaluate(()=>window.testState.memories.length),1,'Memory must not be saved without approval');
    assert.equal(await page.evaluate(()=>window.testCalls.filter(x=>x.method==='remind').length),0,'No tool execution before approval');
    await page.locator('#suggestion').getByRole('button',{name:'Yes, remember',exact:true}).click();
    await page.waitForFunction(()=>window.testState.memories.length===2);
    await page.locator('#suggestion').getByRole('button',{name:'Yes, set it',exact:true}).click();
    await page.waitForFunction(()=>window.testReminders.length===1);
    await page.locator('#mic').click();
    await page.waitForFunction(()=>document.getElementById('message').value==='Let us plan a project');
    assert.equal(await page.evaluate(()=>window.testCalls.filter(x=>x.method==='chat').length),1,'Speech is reviewed before sending');
    await page.locator('[data-tab="settings"]').click();
    await page.locator('#companion-name').fill('Nova');await page.locator('#settings-form button.primary').click();
    await page.waitForFunction(()=>window.testState.settings.name==='Nova');
    await page.locator('#overlay-show').click();
    await page.locator('#overlay-size').fill('240');
    await page.locator('#overlay-apply').click();
    await page.waitForFunction(()=>window.testCalls.some(x=>x.method==='overlayResize'&&x.arg.size===240));
    await page.locator('#overlay-sit').click();
    await page.locator('#screen-placement').click();
    await page.locator('#screen-placement-stop').click();
    await page.locator('#check-ins').uncheck();await page.locator('#save-live').click();
    await page.waitForFunction(()=>window.testState.settings.checkIns===false);
    assert.equal(await page.evaluate(()=>window.testCalls.some(x=>x.method==='overlayPose'&&x.arg.sitting)),true);
    assert.equal(await page.evaluate(()=>window.testCalls.some(x=>x.method==='screenPlacementStop')),true);
    await page.locator('[data-tab="talk"]').click();
    await page.locator('#live-start').click();
    await page.locator('#live-mute').waitFor({state:'visible'});
    assert.equal(await page.locator('#mic').isDisabled(),true);
    await page.locator('#live-mute').click();
    await page.getByRole('button',{name:'Resume mic',exact:true}).waitFor();
    await page.locator('#live-mute').click();
    await page.locator('#message').fill('Can you hear me?');await page.locator('#send').click();
    await page.waitForFunction(()=>window.testCalls.some(x=>x.method==='liveText'&&x.arg.text==='Can you hear me?'));
    assert.equal(await page.evaluate(()=>window.testCalls.filter(x=>x.method==='chat').length),1,'Live text must use the live session');
    await page.evaluate(()=>{window.testLive.pending={type:'note',text:'A proposed note'};});
    await page.locator('#live-accept').waitFor({state:'visible'});
    assert.equal(await page.evaluate(()=>window.testCalls.filter(x=>x.method==='liveAction').length),0);
    await page.locator('#live-dismiss').click();
    await page.waitForFunction(()=>window.testCalls.some(x=>x.method==='liveAction'&&!x.arg.accept));
    await page.evaluate(()=>{window.testLive.pending={type:'note',text:'An approved note'};});
    await page.locator('#live-accept').waitFor({state:'visible'});await page.locator('#live-accept').click();
    await page.waitForFunction(()=>window.testCalls.some(x=>x.method==='liveAction'&&x.arg.accept));
    await page.locator('#live-stop').click();await page.locator('#live-start').waitFor({state:'visible'});
    await page.locator('[data-tab="settings"]').click();
    await page.locator('[data-tab="tasks"]').click();
    await page.locator('#task-goal').fill('Make a note about my project');await page.locator('#task-start').click();
    await page.locator('#task-approve').waitFor({state:'visible'});
    assert.equal(await page.evaluate(()=>window.testCalls.filter(x=>x.method==='agentApprove').length),0,'Task writes wait for approval');
    assert.equal(await page.evaluate(()=>window.testState.notes.length),1);
    await page.locator('#task-approve').click();await page.waitForFunction(()=>window.testState.notes.length===2);
    await page.locator('#task-answer').getByText('Saved your note.',{exact:true}).waitFor();
    await page.locator('#task-goal').fill('Another note');await page.locator('#task-start').click();await page.locator('#task-deny').waitFor({state:'visible'});await page.locator('#task-deny').click();
    await page.waitForFunction(()=>window.testAgent.status==='partial');assert.equal(await page.evaluate(()=>window.testState.notes.length),2);
    await page.locator('#task-goal').fill('Cancel this task');await page.locator('#task-start').click();await page.locator('#task-cancel').waitFor({state:'visible'});await page.locator('#task-cancel').click();
    await page.waitForFunction(()=>window.testAgent.status==='cancelled');
    await page.locator('#research-query').fill('Latest Android news');await page.locator('#research-start').click();
    await page.locator('#research-results').getByText('A source-backed test result.',{exact:true}).waitFor();
    assert.equal(await page.locator('#research-results iframe').getAttribute('sandbox'),'allow-popups allow-top-navigation-by-user-activation');
    await page.locator('#research-results').getByRole('button',{name:'Example source',exact:true}).click();
    await page.waitForFunction(()=>window.testCalls.some(x=>x.method==='openSource'&&x.arg.url==='https://example.com/source'));
    await page.screenshot({path:path.resolve(__dirname,'../build/test-previews/Zero-Agent-Test.png')});
    await page.locator('[data-tab="talk"]').click();await page.locator('#message').fill('What is the latest Android news today?');await page.locator('#send').click();
    await page.locator('#conversation').getByText('A source-backed test result.',{exact:true}).waitFor();
    await page.locator('#conversation').getByRole('button',{name:'Sources & retrieval time',exact:true}).click();
    await page.waitForFunction(()=>window.testCalls.some(x=>x.method==='viewEvidence'&&x.arg.id==='evidence-1'));
    assert.equal(await page.evaluate(()=>window.testCalls.filter(x=>x.method==='chat').length),1,'Current query must use research, not old text chat');
    await page.locator('[data-tab="settings"]').click();
    await page.locator('#language').selectOption('hi-IN');await page.getByText('Companion personality',{exact:true}).click();await page.locator('#personality-warmth').fill('0.6');await page.locator('#settings-form button.primary').click();await page.waitForFunction(()=>window.testState.settings.preferred_response_language==='hi');
    await page.locator('[data-tab="talk"]').click();await page.locator('#message').fill('I had a difficult day.');await page.locator('#send').click();await page.getByText('मैं सुन रही हूँ। बताओ आज क्या हुआ?',{exact:true}).waitFor();
    assert.equal(await page.evaluate(()=>window.testState.settings.language),'hi-IN');assert.equal(await page.evaluate(()=>window.testState.settings.input_language),'auto');
    await page.locator('[data-tab="settings"]').click();await page.locator('#clear-chat').click();await page.locator('#confirm-dialog button[value="confirm"]').click();
    await page.waitForFunction(()=>window.testState.messages.length===0);
    assert.equal(await page.evaluate(()=>window.testState.memories.length),2,'Fresh chat keeps approved memories');
    await page.setViewportSize({width:320,height:640});
    assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
    await page.locator('[data-tab="settings"]').click();
    await page.locator('#reset').click();await page.locator('#confirm-dialog button[value="confirm"]').click();
    await page.getByText("Hello. I'm Zero.",{exact:true}).waitFor();
    await page.goto('http://127.0.0.1:'+server.address().port+'/avatar.html');
    await page.waitForFunction(()=>document.documentElement.dataset.avatarReady==='true',{},{timeout:45000});
    assert.equal(await page.evaluate(()=>window.ZeroAvatar.inspect().mouth),true);
    assert.equal(await page.evaluate(()=>window.ZeroAvatar.inspect().transparent),true);
    await page.setViewportSize({width:180,height:250});
    await page.evaluate(()=>window.ZeroAvatar.gesture('dance'));await page.waitForTimeout(1700);
    const dancing=await page.evaluate(()=>window.ZeroAvatar.inspect());
    assert.notEqual(dancing.pose.leftUpperLeg[0],0);
    await page.screenshot({path:path.resolve(__dirname,'../build/test-previews/Zero-Overlay-Dance.png'),omitBackground:true});
    await page.evaluate(()=>window.ZeroAvatar.update(0,'idle',true,true));await page.waitForTimeout(2200);
    const seated=await page.evaluate(()=>window.ZeroAvatar.inspect());assert.equal(seated.sitting,true);assert.ok(seated.pose.leftUpperLeg[0]<-1);
    await page.screenshot({path:path.resolve(__dirname,'../build/test-previews/Zero-Overlay-Sit.png'),omitBackground:true});
    assert.deepEqual(errors,[]);
    console.log('PASS: language onboarding/persistence, selected-language chat, personality settings, UI load, textured 3D rig, mobile layout, safe text rendering, memory CRUD, notes, AI reply, action approval, voice input review, live controls, live text routing, action confirmation, overlay bridge and rig, preferences, fresh chat, reset.');
  }finally{await browser.close();server.close();}
})().catch(e=>{console.error(e);server.close();process.exitCode=1;});
