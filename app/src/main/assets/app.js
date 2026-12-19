'use strict';
(() => {
  const $ = id => document.getElementById(id);
  const C = ZeroCore;
  for(const key of Object.keys(C.PERSONALITY)){const label=document.createElement('label');label.htmlFor='personality-'+key;label.textContent=key[0].toUpperCase()+key.slice(1);const input=document.createElement('input');input.id='personality-'+key;input.type='range';input.min='0';input.max='1';input.step='.05';$('personality-fields').append(label,input);}
  const isNative = !!window.ZeroNative;
  let state=C.normalize(), keyConfigured=false, currentTab='talk', busy=false, listening=false;
  let voices=[], reminders=[], emotion='calm', toastTimer, editMemoryId=null, editNoteId=null, lexicon={}, waPending=null;
  let generation=0, sequence=0, pendingSuggestions=[], previewState={}, liveState={live:false}, agentState={}, agentSignature='';
  const calls=new Map(),evidenceCache=new Map();
  function native(method,args={}) {
    if(!isNative) {
      if(method==='bootstrap')return Promise.resolve({state:previewState,keyConfigured:false,voices:[],reminders:[],native:false});
      if(method==='save'){previewState=args.state;return Promise.resolve(true);}
      if(method==='voices'||method==='reminders')return Promise.resolve([]);
      if(method==='agentStatus')return Promise.resolve({task:{},history:[],research:[]});
      if(method==='operatorStatus')return Promise.resolve({enabled:false,connected:false,currentPackage:'',log:[]});
      if(method==='liveStatus')return Promise.resolve({live:false,status:'Install the Android app for live voice and overlay.'});
      if(method==='reset'){previewState={};return Promise.resolve(true);}
      if(method==='stopSpeech'||method==='stopListen')return Promise.resolve(true);
      return Promise.reject(new Error('This is the interface preview. Install the Android app to use AI, voice, and reminders.'));
    }
    return new Promise((resolve,reject)=>{
      const id=String(++sequence);
      const timer=setTimeout(()=>{calls.delete(id);reject(new Error('That action timed out. Please try again.'));},method==='chat'?75000:['listen','liveStart','screenPlacement','webLookup','operatorCommand','operatorAction','operatorWhatsAppDraft','operatorConfirmSend'].includes(method)?90000:10000);
      calls.set(id,{resolve,reject,timer});
      try{window.ZeroNative.call(id,method,JSON.stringify(args));}
      catch(e){clearTimeout(timer);calls.delete(id);reject(e);}
    });
  }
  window.ZeroBridge={
    resolve(result){const call=calls.get(result.id);if(!call)return;calls.delete(result.id);clearTimeout(call.timer);result.ok?call.resolve(result.data):call.reject(new Error(result.error||'Something went wrong.'));},
    event(type,value){
      if(type==='speech') {
        $('character').classList.toggle('speaking',value==='speaking');
        if(value==='speaking') {$('activity').textContent='Speaking · tap Voice to stop';}
        else {setMood(emotion);if(value==='error')toast('Your phone could not play that voice. Try another in Settings.');}
      }
      if(type==='voices')refreshVoices();
      if(type==='resume'){refreshReminders();refreshSavedState();}
      if(type==='listening') $('activity').textContent=value==='processing'?'Turning your words into text…':'Listening…';
    }
  };
  function toast(text){clearTimeout(toastTimer);$('toast').textContent=text;$('toast').hidden=false;toastTimer=setTimeout(()=>$('toast').hidden=true,6500);}
  function guard(fn){return async event=>{try{await fn(event);}catch(e){toast(e.message||'That did not work. Please try again.');}};}
  function node(tag,text,cls){const element=document.createElement(tag);if(text!==undefined)element.textContent=text;if(cls)element.className=cls;return element;}
  function button(label,handler,cls=''){const b=node('button',label,cls);b.type='button';b.addEventListener('click',guard(handler));return b;}
  function id(){return Date.now().toString(36)+'-'+Math.random().toString(36).slice(2,8);}
  async function save(next){const normalized=C.normalize(next);try{const stored=await native('save',{state:normalized});state=stored&&typeof stored==='object'?C.normalize(stored):normalized;}catch(e){if(e.message.includes('Saved data changed'))await refreshSavedState();throw e;}}
  async function refreshSavedState(){try{const initial=await native('bootstrap');state=C.normalize(initial.state);keyConfigured=initial.keyConfigured;renderBrand();renderConversation();renderMemories();renderNotes();}catch{}}
  async function append(role,text,evidenceId=''){await save({...state,messages:[...state.messages,{role,text,evidenceId,at:Date.now()}]});renderConversation();}
  function setMood(mood,activity){
    emotion=['calm','attentive','happy','thoughtful'].includes(mood)?mood:'calm';
    $('character').className='character '+emotion;
    $('character').setAttribute('aria-label',state.settings.name+', an anime companion with a '+emotion+' expression');
    $('mood').textContent={calm:'A quiet moment',attentive:'You have my attention',happy:'A little brighter',thoughtful:'One thought at a time'}[emotion];
    $('activity').textContent=activity||(busy?'Thinking…':listening?'Listening…':'Ready when you are');
  }
  function tab(name){
    currentTab=name;
    for(const p of ['talk','memory','things','tasks','settings'])$(p+'-panel').hidden=p!==name;
    document.querySelectorAll('[data-tab]').forEach(b=>{const active=b.dataset.tab===name;b.classList.toggle('active',active);active?b.setAttribute('aria-current','page'):b.removeAttribute('aria-current');});
    if(name==='memory'){renderMemories();renderCorrections();}
    if(name==='things'){renderNotes();refreshReminders();}
    if(name==='settings')renderSettings();if(name==='tasks'){pollAgent();pollOperator();}
  }
  window.ZeroApp={back(){if($('confirm-dialog').open){$('confirm-dialog').close('cancel');return true;}if(currentTab!=='talk'){tab('talk');return true;}return false;}};
  function renderBrand(){
    $('brand').textContent=state.settings.name.toUpperCase();
    $('brand').style.maxWidth='165px';$('brand').style.overflow='hidden';$('brand').style.textOverflow='ellipsis';
    $('connection').textContent=!isNative?'Interface preview':keyConfigured?'AI configured':'Set up AI';
    $('connection').classList.toggle('connected',keyConfigured);
    $('sound').textContent=state.settings.speak?'Phone voice on':'Phone voice off';
    $('sound').setAttribute('aria-label',state.settings.speak?'Stop voice and turn spoken replies off':'Turn spoken replies on');
    document.body.classList.toggle('no-motion',!state.settings.motion);
    if(window.ZeroAvatar)window.ZeroAvatar.motion(state.settings.motion);
  }
  function renderConversation(){
    const log=$('conversation');log.replaceChildren();
    if(!state.messages.length){
      const welcome=node('div',undefined,'welcome');
      const hindi=state.settings.preferred_response_language==='hi';welcome.append(node('h1',hindi?`नमस्ते${state.settings.userName?', '+state.settings.userName:''}। मैं ${state.settings.name} हूँ।`:`Hello${state.settings.userName?', '+state.settings.userName:''}. I'm ${state.settings.name}.`));
      welcome.append(node('p',hindi?(keyConfigured?'बताओ, मन में क्या चल रहा है? हम किसी विचार पर बात कर सकते हैं या एक छोटा सा प्लान बना सकते हैं।':'बात करने के लिए Settings में AI जोड़ें। यादें और नोट बिना कुंजी के भी काम करते हैं।'):keyConfigured?'Tell me what you’re thinking about. We can untangle an idea, make a plan, or take a quiet moment.':'A little space for your thoughts. Connect AI in Settings to talk freely. Memory and notes work without a key.'));
      const chips=node('div',undefined,'quick-prompts');
      chips.append(button('Help me make a plan',()=>{$('message').value='Help me turn a goal into a small plan. Ask me what I want to work on.';$('message').focus();},'chip'),button('Remember something',()=>tab('memory'),'chip'));
      welcome.append(chips);log.append(welcome);
    }
    for(const m of state.messages){
      const el=node('div',undefined,'message '+m.role);
      if(m.role==='assistant')el.append(node('span',state.settings.name,'message-label'));
      el.append(node('span',m.text));
      if(m.evidenceId){el.append(button('Sources & retrieval time',()=>native('viewEvidence',{id:m.evidenceId}),'read-reply'));const evidence=evidenceCache.get(m.evidenceId);if(evidence?.suggestionsHtml)el.append(searchSuggestions(evidence.suggestionsHtml));}
      if(m.role==='assistant')el.append(button('Read aloud',()=>speak(m.text,true),'read-reply'));
      log.append(el);
    }
    if(busy)log.append(node('div',state.settings.name+' is thinking…','message local'));
    requestAnimationFrame(()=>{log.scrollTop=log.scrollHeight;});
  }
  function controls(){ $('send').disabled=busy||listening;$('message').disabled=busy;$('mic').disabled=busy;$('mic').classList.toggle('listening',listening);$('mic').textContent=listening?'Stop':'Talk'; }
  async function speak(text,force=false,settings=state.settings){
    if(!settings.speak&&!force)return;
    await native('speak',{text:C.spoken(text),voice:settings.voice,rate:settings.rate,language:settings.language});
  }
  async function addMemory(text,existing=null){
    text=text.trim();if(!text)throw new Error('Write a detail first.');
    if(!existing&&state.memories.length>=40)throw new Error('Your memory is full. Edit or forget one of the 40 details first.');
    if(!existing&&state.memories.some(m=>m.text===text))return;
    await save({...state,memories:existing?state.memories.map(m=>m.id===existing?{...m,text}:m):[...state.memories,{id:id(),text}]});
    renderMemories();
  }
  async function addNote(text,existing=null){
    text=text.trim();if(!text)throw new Error('Write a note first.');
    if(!existing&&state.notes.length>=60)throw new Error('You have 60 notes. Remove one before adding another.');
    await save({...state,notes:existing?state.notes.map(n=>n.id===existing?{...n,text}:n):[...state.notes,{id:id(),text,at:Date.now()}]});
    renderNotes();
  }
  async function addCorrection(context,instruction){
    instruction=instruction.trim();if(!instruction)throw new Error('Write the correction first.');
    if(state.corrections.length>=40)throw new Error('You have 40 corrections. Delete one in Memory first.');
    await save({...state,corrections:[...state.corrections,{id:id(),context:(context||'general').trim()||'general',instruction,at:Date.now()}]});
    renderCorrections();
  }
  function renderCorrections(){
    const list=$('correction-list');if(!list)return;list.replaceChildren();
    if(!state.corrections.length)list.append(node('div','No corrections yet. When Zero makes a mistake, teach her here or type in chat: “No, not like that: …”','empty'));
    for(const c of state.corrections.slice().reverse()){
      const card=node('article',undefined,'item-card');
      card.append(node('small',c.context),node('p',c.instruction));
      const actions=node('div',undefined,'card-actions');
      actions.append(button('Delete correction',async()=>{
        if(await confirm('Delete this correction?','Zero will stop following it.')){await save({...state,corrections:state.corrections.filter(item=>item.id!==c.id)});renderCorrections();}
      }));card.append(actions);list.append(card);
    }
  }
  async function pollOperator(){
    try{
      const status=await native('operatorStatus');
      $('operator-status').textContent=status.enabled
        ?'Operator is ON'+(status.currentPackage?' · current app: '+status.currentPackage:'')+'. Zero can open apps and type drafts; she stops before sending.'
        :'Operator is OFF. Tap Enable operator, then turn on “Zero Operator (test)” in Android Accessibility settings.';
      const log=$('operator-log');log.replaceChildren();
      for(const entry of (status.log||[]).slice(0,12)){
        const li=node('li');li.append(node('strong',entry.tool+' · '+entry.status),node('p',entry.message));log.append(li);
      }
      if(!(status.log||[]).length)log.append(node('li','No operator actions yet.'));
    }catch{}
  }
  async function perform(action){
    switch(action.type){
      case 'memory':await addMemory(action.text);return 'Saved that memory. You can edit or forget it in Memory.';
      case 'note':await addNote(action.text);return 'Saved your note in Things.';
      case 'timer':{
        const reminder=await native('remind',{title:action.text,minutes:action.minutes});
        reminders.push(reminder);renderReminders();
        return `Reminder set for about ${action.minutes} minute${action.minutes===1?'':'s'} from now. Android may delay it to save battery.`;
      }
      case 'search':await native('search',{query:action.text});return 'Opened the search in your browser. I cannot read its results from here.';
      case 'correction':await addCorrection('general',action.text);return 'Seekh liya. I saved that correction and will follow it next time. You can see or delete it in Memory.';
      default:throw new Error('That action is not supported.');
    }
  }
  async function send(text){
    text=text.trim();if(!text||busy||listening)return;
    if(liveState.live){await native('liveText',{text});$('message').value='';return;}
    const command=C.localCommand(text);
    if(!command&&!keyConfigured){tab('settings');toast('Add your Gemini API key to start AI conversation.');return;}
    const epoch=generation;
    busy=true;controls();pendingSuggestions=[];renderSuggestion();
    try{
      await native('stopSpeech');
      await append('user',text);$('message').value='';$('message').style.height='auto';
      setMood('thoughtful','Thinking…');
      if(command){
        const result=command.type==='error'?command.text:await perform(command);
        await append('local',result);setMood('happy');
      } else if($('use-web').checked||C.needsFreshInfo(text)){
        setMood('thoughtful','Checking current sources…');const evidence=await native('webLookup',{query:text});if(epoch!==generation)return;evidenceCache.set(evidence.id,evidence);await append('assistant',evidence.answer,evidence.id);setMood(evidence.verified?'happy':'thoughtful');toast(evidence.verified?'Sourced result. Open Sources for evidence and search suggestions.':'No source-backed current answer was verified.');
      } else {
        const raw=await native('chat',{model:state.settings.model,request:C.request(state,C.lexiconHints(lexicon,text))});
        if(epoch!==generation)return;
        const result=C.parseReply(raw.text,state.settings.preferred_response_language);
        await append('assistant',result.reply);setMood(result.mood);
        if(result.memorySuggestion && !state.memories.some(m=>m.text===result.memorySuggestion))pendingSuggestions.push({type:'memory',text:result.memorySuggestion});
        if(result.action)pendingSuggestions.push(result.action);
        renderSuggestion();
        try{await speak(result.reply);}catch(e){toast(e.message);}
      }
    }catch(e){
      if(epoch===generation){await append('local',e.message);setMood('calm');}
    }finally{if(epoch===generation){busy=false;controls();renderConversation();if(!$('character').classList.contains('speaking'))setMood(emotion);}}
  }
  function renderSuggestion(){
    const box=$('suggestion');box.replaceChildren();box.hidden=!pendingSuggestions.length;if(!pendingSuggestions.length)return;
    const suggestion=pendingSuggestions[0];
    const label={memory:'Remember this detail?',note:'Save this as a note?',timer:`Set a reminder in ${suggestion.minutes} minutes?`,search:'Open this search in your browser?'}[suggestion.type];
    box.append(node('p',label+' '+suggestion.text));
    const accept=button('Yes, '+({memory:'remember',note:'save',timer:'set it',search:'open it'}[suggestion.type]),async()=>{
      accept.disabled=true;
      try{const result=await perform(suggestion);pendingSuggestions.shift();renderSuggestion();await append('local',result);toast(result);}
      finally{accept.disabled=false;}
    });
    box.append(accept,button('Not now',()=>{pendingSuggestions.shift();renderSuggestion();}));
  }
  function confirm(title,description){
    const dialog=$('confirm-dialog');$('confirm-title').textContent=title;$('confirm-description').textContent=description;
    return new Promise(resolve=>{dialog.addEventListener('close',()=>resolve(dialog.returnValue==='confirm'),{once:true});dialog.showModal();});
  }
  function renderMemories(){
    const list=$('memory-list');list.replaceChildren();
    if(!state.memories.length)list.append(node('div','Nothing saved yet. A preference, a goal, or how you like to learn is a good place to start.','empty'));
    for(const m of state.memories.slice().reverse()){
      const card=node('article',undefined,'item-card');card.append(node('p',m.text));
      const actions=node('div',undefined,'card-actions');
      actions.append(button('Edit',()=>{editMemoryId=m.id;$('memory-text').value=m.text;$('memory-form').querySelector('button').textContent='Save changes';$('memory-text').focus();}),button('Forget',async()=>{
        if(await confirm('Forget this detail?','This removes it from saved memory. If it also appears in chat, start a fresh conversation to remove that copy.')){await save({...state,memories:state.memories.filter(item=>item.id!==m.id)});renderMemories();}
      }));card.append(actions);list.append(card);
    }
  }
  function renderNotes(){
    const list=$('note-list');list.replaceChildren();
    if(!state.notes.length)list.append(node('div','Your ideas can land here. You can also type “note: your idea” in chat.','empty'));
    for(const n of state.notes.slice().reverse()){
      const card=node('article',undefined,'item-card');card.append(node('p',n.text),node('small',new Date(n.at).toLocaleDateString()));
      const actions=node('div',undefined,'card-actions');
      actions.append(button('Edit',()=>{editNoteId=n.id;$('note-text').value=n.text;$('note-form').querySelector('button').textContent='Save changes';$('note-text').focus();}),button('Delete',async()=>{
        if(await confirm('Delete this note?','This removes the note from this phone.')){await save({...state,notes:state.notes.filter(item=>item.id!==n.id)});renderNotes();}
      }));card.append(actions);list.append(card);
    }
  }
  function renderReminders(){
    const list=$('reminder-list');list.replaceChildren();
    if(!reminders.length)list.append(node('div','No upcoming reminders. A gentle nudge can make the next step easier.','empty'));
    for(const r of reminders.slice().sort((a,b)=>a.at-b.at)){
      const card=node('article',undefined,'item-card');card.append(node('p',r.title),node('small','Around '+new Date(r.at).toLocaleString()));
      const actions=node('div',undefined,'card-actions');actions.append(button('Cancel reminder',async()=>{
        await native('cancelReminder',{id:r.id});await refreshReminders();toast('Reminder cancelled.');
      }));card.append(actions);list.append(card);
    }
  }
  async function refreshReminders(){try{reminders=await native('reminders');renderReminders();}catch{}}
  async function refreshVoices(){try{voices=await native('voices');renderVoiceOptions($('voice').value||state.settings.voice);}catch{}}
  function renderVoiceOptions(selected){
    $('voice').replaceChildren(new Option('System default', ''));
    for(const voice of voices.filter(v=>!v.language||v.language.split('-')[0]===($('language').value||state.settings.language).split('-')[0]))$('voice').append(new Option(voice.label+(voice.network?' · online':''),voice.id));
    $('voice').value=selected||'';
  }
  function renderSettings(){
    const s=state.settings;
    $('companion-name').value=s.name;$('user-name').value=s.userName;$('language').value=s.language;$('rate').value=s.rate;
    $('rate-value').textContent=Number(s.rate).toFixed(2)+'×';$('auto-speak').checked=s.speak;$('motion').checked=s.motion;$('model').value=s.model;
    $('key-status').textContent=keyConfigured?'A key is saved securely on this phone.':'No key saved';$('api-key').value='';
    $('agent-model').value=s.agentModel||C.DEFAULTS.agentModel;$('research-model').value=s.researchModel||C.DEFAULTS.researchModel;
    $('check-ins').checked=s.checkIns!==false;
    for(const key of Object.keys(C.PERSONALITY))$('personality-'+key).value=s.personality[key];$('live-voice').value=s.liveVoice||'Aoede';$('live-model').value=s.liveModel||C.DEFAULTS.liveModel;
    renderVoiceOptions(s.voice);
  }
  function settingsFromForm(){
    return {...state.settings,name:$('companion-name').value.trim()||'Zero',userName:$('user-name').value.trim(),preferred_response_language:$('language').value==='hi-IN'?'hi':'en',language_setup_complete:true,input_language:'auto',language:$('language').value,personality:Object.fromEntries(Object.keys(C.PERSONALITY).map(key=>[key,Number($('personality-'+key).value)])),
      voice:$('voice').value,rate:Number($('rate').value),speak:$('auto-speak').checked,motion:$('motion').checked,model:$('model').value.trim()};
  }
  function segment(reminder){$('notes-area').hidden=reminder;$('reminders-area').hidden=!reminder;$('notes-tab').classList.toggle('active',!reminder);$('reminders-tab').classList.toggle('active',reminder);}
  document.querySelectorAll('[data-tab]').forEach(b=>b.addEventListener('click',()=>tab(b.dataset.tab)));
  $('connection').addEventListener('click',()=>tab('settings'));
  $('composer').addEventListener('submit',guard(async e=>{e.preventDefault();await send($('message').value);}));
  $('message').addEventListener('input',()=>{$('message').style.height='auto';$('message').style.height=Math.min($('message').scrollHeight,105)+'px';});
  $('message').addEventListener('keydown',guard(async e=>{if(e.key==='Enter'&&!e.shiftKey&&!e.isComposing){e.preventDefault();await send($('message').value);}}));
  $('mic').addEventListener('click',guard(async()=>{
    if(listening){await native('stopListen');return;}
    listening=true;controls();setMood('attentive','Opening the microphone…');
    try{const result=await native('listen',{inputLanguage:'auto',responseLanguage:state.settings.preferred_response_language});const text=typeof result==='string'?result:result?.text;if(text){$('message').value=text;$('message').focus();toast(state.settings.preferred_response_language==='hi'?'शब्द जाँच लो, फिर Send दबाओ।':'Check your words, then tap Send.');}}
    catch(e){toast(e.message);}finally{listening=false;controls();setMood('calm');}
  }));
  $('language').addEventListener('change',()=>renderVoiceOptions(''));
  $('sound').addEventListener('click',guard(async()=>{await native('stopSpeech');await save({...state,settings:{...state.settings,speak:!state.settings.speak}});renderBrand();}));
  $('memory-form').addEventListener('submit',guard(async e=>{e.preventDefault();await addMemory($('memory-text').value,editMemoryId);editMemoryId=null;$('memory-text').value='';$('memory-form').querySelector('button').textContent='Remember this';toast('Memory saved.');}));
  $('note-form').addEventListener('submit',guard(async e=>{e.preventDefault();await addNote($('note-text').value,editNoteId);editNoteId=null;$('note-text').value='';$('note-form').querySelector('button').textContent='Save note';toast('Note saved.');}));
  $('notes-tab').addEventListener('click',()=>segment(false));$('reminders-tab').addEventListener('click',()=>segment(true));
  $('reminder-form').addEventListener('submit',guard(async e=>{e.preventDefault();const minutes=Number($('reminder-minutes').value);if(!Number.isInteger(minutes)||minutes<1||minutes>10080)throw new Error('Choose 1 to 10,080 whole minutes.');const result=await perform({type:'timer',minutes,text:$('reminder-title').value.trim()});$('reminder-title').value='';toast(result);}));
  $('key-form').addEventListener('submit',guard(async e=>{e.preventDefault();const key=$('api-key').value.trim();if(!key)throw new Error('Paste your key first.');keyConfigured=await native('setKey',{key});$('api-key').value='';renderBrand();renderSettings();toast('Key saved. Send a message to check the connection.');}));
  $('remove-key').addEventListener('click',guard(async()=>{if(await confirm('Remove your API key?','AI conversation will stop until you add a key again. Your memories and notes stay on this phone.')){await native('setKey',{key:''});keyConfigured=false;renderBrand();renderSettings();}}));
  $('settings-form').addEventListener('submit',guard(async e=>{e.preventDefault();const settings=settingsFromForm();if(!/^gemini-[a-zA-Z0-9.-]{3,80}$/.test(settings.model))throw new Error('Use a valid Gemini model name.');if(liveState.live&&settings.preferred_response_language!==state.settings.preferred_response_language)await native('liveStop');await save({...state,settings});renderBrand();renderConversation();toast('Preferences saved. Start a new live session for updated language or personality.');}));
  $('rate').addEventListener('input',()=>{$('rate-value').textContent=Number($('rate').value).toFixed(2)+'×';});
  $('test-voice').addEventListener('click',guard(async()=>{const s=settingsFromForm();await speak(s.language==='hi-IN'?'नमस्ते। आराम से, हम एक कदम से शुरू कर सकते हैं।':s.language==='te-IN'?'నమస్కారం. నెమ్మదిగా ఒక అడుగుతో మొదలుపెడదాం.':'Hello. Take your time. We can start with one small step.',true,s);}));
  $('voice-settings').addEventListener('click',guard(async()=>{await native('voiceSettings');}));
  async function pollLive(){
    try{
      const current=await native('liveStatus');if(!current||typeof current!=='object')return;liveState=current;
      document.body.classList.toggle('live-session',!!current.live);$('live-start').hidden=!!current.live;$('live-mute').hidden=!current.live;$('live-stop').hidden=!current.live;
      $('mic').disabled=!!current.live;$('sound').disabled=!!current.live;
      $('placement-status').textContent=current.placementStatus||'Screen access is off.';
      $('live-mute').textContent=current.muted?'Resume mic':'Mute mic';$('live-status').textContent=current.status||'Natural voice · English / Hindi';
      $('live-evidence').hidden=!current.lastEvidenceId;
      $('live-transcript').hidden=!current.live;$('live-user').textContent=current.userText||'';$('live-assistant').textContent=current.assistantText||'Speak whenever you’re ready.';
      $('live-proposal').hidden=!current.pending;
      if(current.pending)$('live-proposal-text').textContent='Approve '+current.pending.type+': '+current.pending.text;
      if(window.ZeroAvatar)window.ZeroAvatar.update(current.level||0,current.live?(current.level>.03?'speaking':current.muted?'idle':'listening'):'idle');
      if(current.live){$('activity').textContent=current.status||'';$('mood').textContent=current.muted?'A quiet pause':'Here with you';}
    }catch{}
  }
  $('live-evidence').addEventListener('click',guard(async()=>{if(liveState.lastEvidenceId)await native('viewEvidence',{id:liveState.lastEvidenceId});}));
  $('live-start').addEventListener('click',guard(async()=>{if(busy||listening)throw new Error('Finish the current message first.');const ok=await native('liveStart');if(ok)toast('Connecting natural voice…');await pollLive();}));
  $('live-stop').addEventListener('click',guard(async()=>{await native('liveStop');await pollLive();setMood('calm');}));
  $('live-mute').addEventListener('click',guard(async()=>{await native('liveMute');await pollLive();}));
  $('float-shortcut').addEventListener('click',()=>{tab('settings');$('overlay-card').scrollIntoView({behavior:'smooth'});});
  $('overlay-permission').addEventListener('click',guard(async()=>{await native('overlayPermission');}));
  $('overlay-show').addEventListener('click',guard(async()=>{await native('overlayShow');toast('Drag her body to move. Tap her for controls.');}));
  $('overlay-apply').addEventListener('click',guard(async()=>{await native('overlayResize',{size:Number($('overlay-size').value),opacity:Number($('overlay-opacity').value)});toast('Overlay updated.');}));
  $('screen-placement').addEventListener('click',guard(async()=>{const ok=await native('screenPlacement');if(ok)toast('Local screen placement enabled.');}));
  $('screen-placement-stop').addEventListener('click',guard(async()=>{await native('screenPlacementStop');await pollLive();}));
  $('overlay-sit').addEventListener('click',guard(async()=>{await native('overlayPose',{sitting:true});toast('Sitting pose. Drag her body onto a ledge or logo.');}));
  $('overlay-stand').addEventListener('click',guard(async()=>{await native('overlayPose',{sitting:false});}));
  $('companion-stop').addEventListener('click',guard(async()=>{await native('companionStop');await pollLive();toast('Companion, microphone and active task stopped.');}));
  $('save-live').addEventListener('click',guard(async()=>{const model=$('live-model').value.trim();if(!/^gemini-[A-Za-z0-9.-]{3,100}$/.test(model))throw new Error('Enter a valid Live model name.');await save({...state,settings:{...state.settings,liveVoice:$('live-voice').value,liveModel:model,checkIns:$('check-ins').checked}});await native('liveCheckIns',{enabled:$('check-ins').checked});toast('Live preferences saved. Start a new session to use them.');}));
  for(const [id,accept] of [['live-accept',true],['live-dismiss',false]])$(id).addEventListener('click',guard(async()=>{const result=await native('liveAction',{accept});await refreshSavedState();await pollLive();toast(result);}));
  setInterval(()=>{if(!document.hidden)pollLive();},150);
  function searchSuggestions(html){const frame=document.createElement('iframe');frame.title='Google Search suggestions';frame.className='search-suggestions';frame.setAttribute('sandbox','allow-popups allow-top-navigation-by-user-activation');frame.srcdoc='<meta name="viewport" content="width=device-width,initial-scale=1"><meta http-equiv="Content-Security-Policy" content="default-src \'none\'; style-src \'unsafe-inline\'; img-src data:; script-src \'none\'; form-action \'none\'; base-uri \'none\'">'+String(html).slice(0,100000);return frame;}
  function evidenceCard(e){const card=node('div',undefined,'evidence-card');card.append(node('strong',e.verified?'Sourced lookup':'Unverified lookup'),node('p',e.query),node('small',new Date(e.retrievedAt).toLocaleString()),node('p',e.answer));for(const source of e.sources||[])card.append(button(source.title,()=>native('openSource',{url:source.url}),'text-button'));if(e.suggestionsHtml)card.append(searchSuggestions(e.suggestionsHtml));card.append(button('View evidence & Google Search suggestions',()=>native('viewEvidence',{id:e.id}),'secondary'));return card;}
  async function pollAgent(){
    try{const current=await native('agentStatus');if(!current||!current.task)return;agentState=current.task;for(const evidence of current.research||[])evidenceCache.set(evidence.id,evidence);const sig=JSON.stringify(current);if(sig===agentSignature)return;agentSignature=sig;
      const t=current.task,active=['running','waiting','applying'].includes(t.status);$('task-start').disabled=active;$('task-card').hidden=!t.id;$('task-status').textContent=(t.status||'').replaceAll('_',' ');$('task-title').textContent=t.goal||'';$('task-progress').textContent=t.progress||'';$('task-answer').textContent=t.answer||'';$('task-cancel').hidden=!active;
      $('task-log').replaceChildren();for(const step of t.history||[]){const li=node('li');li.append(node('strong',step.tool.replaceAll('_',' ')),node('p',step.result?.message||step.result?.error||step.result?.answer||JSON.stringify(step.result)));$('task-log').append(li);}
      $('task-pending').hidden=!t.pending;if(t.pending){$('task-action-name').textContent=t.pending.tool.replaceAll('_',' ');$('task-action-preview').textContent=JSON.stringify(t.pending.args,null,2);}
      $('research-results').replaceChildren();for(const e of (current.research||[]).slice(0,5))$('research-results').append(evidenceCard(e));
      $('task-history').replaceChildren();for(const old of current.history||[]){if(old.id===t.id)continue;const d=node('details');d.append(node('summary',old.goal+' · '+old.status),node('p',old.answer||old.progress||''));for(const step of old.history||[])d.append(node('p',step.tool+': '+JSON.stringify(step.result)));$('task-history').append(d);}
    }catch{}
  }
  $('correction-save').addEventListener('click',guard(async()=>{
    await addCorrection($('correction-context').value,$('correction-text').value);
    $('correction-text').value='';toast('Correction saved. Zero will follow it next time.');
  }));
  $('operator-enable').addEventListener('click',guard(async()=>{await native('operatorSettings');toast('Turn on “Zero Operator (test)” in Accessibility, then come back.');}));
  $('operator-stop').addEventListener('click',guard(async()=>{await native('operatorStop');waPending=null;$('wa-confirm').hidden=true;toast('Operator stopped.');await pollOperator();}));
  $('operator-home').addEventListener('click',guard(async()=>{const r=await native('operatorAction',{tool:'operator_home',args:{}});toast(r.message);await pollOperator();}));
  $('operator-back').addEventListener('click',guard(async()=>{const r=await native('operatorAction',{tool:'operator_back',args:{}});toast(r.message);await pollOperator();}));
  $('operator-whatsapp').addEventListener('click',guard(async()=>{const r=await native('operatorAction',{tool:'operator_open_app',args:{app:'WhatsApp'}});toast(r.message);await pollOperator();}));
  $('operator-run').addEventListener('click',guard(async()=>{
    const r=await native('operatorCommand',{text:$('operator-command').value});
    toast(r.message);await pollOperator();
  }));
  $('wa-draft').addEventListener('click',guard(async()=>{
    const contact=$('wa-contact').value.trim(),message=$('wa-message').value.trim();
    const r=await native('operatorWhatsAppDraft',{contact,message});
    toast(r.message);await pollOperator();
    if(r.status==='awaiting_confirm'){
      waPending={contact,message};
      $('wa-confirm-text').textContent='Send this to '+contact+'? “'+message+'” — the draft is typed in WhatsApp. Nothing is sent until you tap Yes.';
      $('wa-confirm').hidden=false;
    }
  }));
  $('wa-send').addEventListener('click',guard(async()=>{
    if(!waPending)return;
    const r=await native('operatorConfirmSend',waPending);
    waPending=null;$('wa-confirm').hidden=true;toast(r.message);await pollOperator();
  }));
  $('wa-cancel').addEventListener('click',()=>{waPending=null;$('wa-confirm').hidden=true;toast('Not sent. The draft stays typed in WhatsApp for you to edit or delete.');});
  setInterval(()=>{if(!document.hidden&&currentTab==='tasks')pollOperator();},3000);
  $('task-form').addEventListener('submit',guard(async e=>{e.preventDefault();const goal=$('task-goal').value.trim();if(!keyConfigured){tab('settings');throw new Error('Add your Gemini API key first.');}await native('agentStart',{goal});toast('Task submitted. Watch the progress below.');setTimeout(pollAgent,400);}));
  $('task-cancel').addEventListener('click',guard(async()=>{await native('agentCancel');await pollAgent();}));
  for(const [id,accept] of [['task-approve',true],['task-deny',false]])$(id).addEventListener('click',guard(async()=>{const t=agentState;if(!t.pending)throw new Error('No action is waiting.');$(id).disabled=true;try{await native('agentApprove',{taskId:t.id,approvalId:t.pending.approvalId,accept});await refreshSavedState();await pollAgent();}finally{$(id).disabled=false;}}));
  $('research-form').addEventListener('submit',guard(async e=>{e.preventDefault();$('research-start').disabled=true;try{await native('webLookup',{query:$('research-query').value.trim()});await pollAgent();}finally{$('research-start').disabled=false;}}));
  $('save-agent').addEventListener('click',guard(async()=>{const agentModel=$('agent-model').value.trim(),researchModel=$('research-model').value.trim();if(!/^gemini-[A-Za-z0-9.-]{3,100}$/.test(agentModel)||!/^gemini-[A-Za-z0-9.-]{3,100}$/.test(researchModel))throw new Error('Enter valid Gemini model names.');await save({...state,settings:{...state.settings,agentModel,researchModel}});toast('Agent settings saved. New tasks/sessions use these models.');}));
  $('clear-agent-history').addEventListener('click',guard(async()=>{if(await confirm('Clear task and research history?','This removes local task records and lookup evidence. Completed notes and reminders stay.')){await native('clearAgentHistory');agentSignature='';evidenceCache.clear();await pollAgent();}}));
  setInterval(()=>{if(!document.hidden&&currentTab==='tasks')pollAgent();},1000);
  $('clear-chat').addEventListener('click',guard(async()=>{
    if(busy)throw new Error('Wait for the current reply before clearing your conversation.');
    if(await confirm('Start a fresh conversation?','This clears recent messages. Your approved memories, notes, and reminders stay.')){generation++;await native('stopSpeech');await save({...state,messages:[]});pendingSuggestions=[];renderSuggestion();renderConversation();tab('talk');setMood('calm');}
  }));
  $('reset').addEventListener('click',guard(async()=>{
    if(busy)throw new Error('Wait for the current reply before resetting.');
    if(await confirm('Erase all local data?','This removes your key, messages, saved memories, notes, and scheduled reminders. It cannot be undone.')){
      generation++;evidenceCache.clear();await native('stopSpeech');await native('reset');state=C.normalize();keyConfigured=false;reminders=[];pendingSuggestions=[];editMemoryId=null;editNoteId=null;
      document.querySelectorAll('form').forEach(f=>f.reset());renderBrand();renderConversation();renderSuggestion();renderSettings();renderMemories();renderNotes();renderReminders();tab('talk');setMood('calm');toast('Your local data has been erased.');showLanguageSetup();
    }
  }));
  function showLanguageSetup(){if(!state.settings.language_setup_complete){$('first-language').value=state.settings.preferred_response_language;if(!$('language-dialog').open)$('language-dialog').showModal();}}
  $('language-dialog').addEventListener('cancel',e=>e.preventDefault());
  $('language-setup').addEventListener('submit',guard(async e=>{e.preventDefault();await save({...state,settings:{...state.settings,preferred_response_language:$('first-language').value,input_language:'auto',language_setup_complete:true}});$('language-dialog').close();renderSettings();renderConversation();}));
  (async()=>{
    try{
      const initial=await native('bootstrap');state=C.normalize(initial.state);keyConfigured=initial.keyConfigured;for(const evidence of initial.research||[])evidenceCache.set(evidence.id,evidence);voices=initial.voices||[];reminders=initial.reminders||[];lexicon=initial.lexicon||{};
      renderBrand();renderConversation();renderSettings();renderMemories();renderCorrections();renderNotes();renderReminders();setMood('calm');
      showLanguageSetup();pollLive();
    }catch(e){toast('Saved data could not be opened: '+e.message);$('activity').textContent='Storage is unavailable';$('send').disabled=true;$('mic').disabled=true;}
  })();
})();
