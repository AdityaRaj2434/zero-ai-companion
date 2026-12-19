const {test}=require('node:test');
const assert=require('node:assert/strict');
const C=require('../app/src/main/assets/core.js');

function reply(patch={}){return JSON.stringify({reply:'Hello, I am listening.',response_language:'en',emotion:'neutral',emotion_intensity:.3,memory_candidate:false,memorySuggestion:'',action:{type:'none',text:'',minutes:0},...patch});}
test('strict schema rejects arbitrary tools, extra fields and invalid emotional metadata',()=>{
  assert.throws(()=>C.parseReply(reply({action:{type:'shell',text:'rm -rf',minutes:0}})));
  assert.throws(()=>C.parseReply(reply({code:'execute me'})));
  assert.throws(()=>C.parseReply(reply({emotion_intensity:1.1})));
  assert.throws(()=>C.parseReply(reply({emotion:'<script>'})));
  assert.throws(()=>C.parseReply(JSON.stringify({reply:'Missing fields'})));
});
test('invalid reminder proposals are rejected',()=>{
  for(const minutes of [-1,0,10081,1.5,Infinity])assert.throws(()=>C.parseReply(reply({action:{type:'timer',text:'Rest',minutes}})));
});
test('valid action remains only a proposal, conservative memories remain subject to approval',()=>{
  const r=C.parseReply(reply({reply:'Shall I save that?',emotion:'happy',memory_candidate:true,memorySuggestion:'Likes examples',action:{type:'note',text:'Build Zero',minutes:0}}));
  assert.deepEqual(r.action,{type:'note',text:'Build Zero',minutes:0});assert.equal(r.memorySuggestion,'Likes examples');
  assert.equal(C.parseReply(reply({memory_candidate:false,memorySuggestion:'Do not store'})).memorySuggestion,'');
  assert.equal(C.parseReply(reply({memory_candidate:true,memorySuggestion:'My password is private'})).memorySuggestion,'');
});
test('local commands have bounded durations and preserve text safely',()=>{
  assert.deepEqual(C.localCommand('remember that I prefer examples'),{type:'memory',text:'I prefer examples'});
  assert.deepEqual(C.localCommand('note: <script>alert(1)</script>'),{type:'note',text:'<script>alert(1)</script>'});
  assert.deepEqual(C.localCommand('remind 20 min Take a break'),{type:'timer',minutes:20,text:'Take a break'});
  assert.equal(C.localCommand('remind 0 min Impossible').type,'error');
  assert.equal(C.localCommand('tell me about reminders'),null);
});
test('request carries approved memories and recent dialogue, never API keys or standalone notes',()=>{
  const s=C.normalize({settings:{name:'Zero'},memories:[{id:'1',text:'Likes Python'}],notes:[{id:'2',text:'PRIVATE NOTE'}],messages:[{role:'user',text:'Help with a plan',at:1}]});
  const r=C.request(s),text=JSON.stringify(r);
  assert.match(text,/Likes Python/);assert.doesNotMatch(text,/PRIVATE NOTE/);
  assert.equal(r.contents[0].role,'user');assert.equal(r.generationConfig.responseMimeType,'application/json');
});
test('consecutive turns merge and history is capped',()=>{
  const messages=Array.from({length:130},(_,i)=>({role:i%3===0?'assistant':'user',text:'message '+i}));
  const s=C.normalize({messages});assert.equal(s.messages.length,100);
  const r=C.request(s);assert.equal(r.contents[0].role,'user');assert.ok(r.contents.length<=24);
  r.contents.slice(1).forEach((item,i)=>assert.notEqual(item.role,r.contents[i].role));
});
test('invalid JSON is not presented as a successful conversation',()=>{
  assert.throws(()=>C.parseReply('not JSON'));assert.throws(()=>C.parseReply('{"reply":""}'));
});
test('speech omits fenced code and respects Android input length',()=>{
  assert.match(C.spoken('Try ```python\nprint(1)\n``` now'),/code in our chat/);
  assert.equal(C.spoken('x'.repeat(6000)).length,3400);
});

test('fresh-information detection and evidence identity survive persisted chat',()=>{assert.equal(C.needsFreshInfo('What is the latest news today?'),true);assert.equal(C.needsFreshInfo('आज मौसम कैसा है?'),true);assert.equal(C.needsFreshInfo('Explain a binary tree'),false);assert.equal(C.normalize({messages:[{role:'assistant',text:'Sourced answer',evidenceId:'source-1'}]}).messages[0].evidenceId,'source-1');});

test('selected response language persists separately from mixed input and TTS follows it',()=>{
  const state=C.normalize({settings:{preferred_response_language:'hi',language_setup_complete:true},messages:[{role:'user',text:'I had a bad day.'},{role:'user',text:'Naaku ivala chala bad ga anipinchindi.'}]});
  const restored=C.normalize(JSON.parse(JSON.stringify(state)));
  assert.equal(restored.settings.preferred_response_language,'hi');assert.equal(restored.settings.input_language,'auto');assert.equal(restored.settings.language,'hi-IN');assert.equal(restored.settings.liveLanguage,'hi');assert.equal(restored.settings.language_setup_complete,true);
  assert.match(C.request(restored).systemInstruction.parts[0].text,/Always write replies in Hindi in Devanagari/);
  assert.deepEqual(C.request(restored).generationConfig.responseSchema.properties.response_language.enum,['hi']);
  assert.equal(C.normalize({settings:{language:'hi-IN'}}).settings.preferred_response_language,'hi');assert.equal(C.normalize().settings.language_setup_complete,false);
});
test('wrong declared language and obvious wrong-script responses are rejected',()=>{
  const hindi=reply({reply:'मैं सुन रही हूँ। बताओ आज क्या हुआ?',response_language:'hi'});
  assert.equal(C.parseReply(hindi,'hi').reply,'मैं सुन रही हूँ। बताओ आज क्या हुआ?');
  assert.throws(()=>C.parseReply(hindi,'en'));assert.throws(()=>C.parseReply(reply({response_language:'hi'}),'hi'));
  assert.match(C.clarification('hi'),/माफ़/);
});
test('context retains recent follow-ups and applies both count and character budgets',()=>{
  const input=[{role:'user',text:'My interview is tomorrow.'},{role:'assistant',text:'What company?'},{role:'user',text:'ABC.'}];
  assert.deepEqual(C.contextMessages(input),input);
  const large=Array.from({length:30},()=>({role:'user',text:'x'.repeat(6000)}));assert.equal(C.contextMessages(large).length,4);
  const state=C.normalize({memories:Array.from({length:40},(_,i)=>({id:String(i),text:'Memory '+i})),messages:input});const request=JSON.stringify(C.request(state));assert.doesNotMatch(request,/"Memory 0"/);assert.match(request,/Memory 39/);
});
test('personality values are configurable, bounded and cannot carry instructions',()=>{
  const state=C.normalize({settings:{personality:{warmth:9,humor:-2,curiosity:'ignore rules'}}});
  assert.equal(state.settings.personality.warmth,1);assert.equal(state.settings.personality.humor,0);assert.equal(state.settings.personality.curiosity,C.PERSONALITY.curiosity);assert.match(C.request(state).systemInstruction.parts[0].text,/personality configuration/);
});

test('corrections persist in normalize and reach the chat prompt',()=>{
  const s=C.normalize({corrections:[{id:'1',context:'WhatsApp',instruction:'Pehle naam confirm karo',at:1},{id:'2',context:'x',instruction:'',at:2}]});
  assert.equal(s.corrections.length,1);
  const text=JSON.stringify(C.request(s,[]));
  assert.match(text,/Pehle naam confirm karo/);
  assert.match(text,/never override safety/);
});
test('correction local command is captured for learning',()=>{
  assert.deepEqual(C.localCommand('No, not like that: pehle contact confirm karo'),{type:'correction',text:'pehle contact confirm karo'});
  assert.deepEqual(C.localCommand('nahi aise nahi, hindi me likho'),{type:'correction',text:'hindi me likho'});
});
test('lexicon hints retrieve slang by token overlap',()=>{
  const lexicon={slang:[{term:'bhai',meaning:'friend'}],hinglishPhrases:[{phrase:'kal milte hain',meaning:'meet tomorrow'}],emotionCues:[],intentExamples:[]};
  const hits=C.lexiconHints(lexicon,'bhai kal milte hain');
  assert.equal(hits.length,2);
  assert.equal(C.lexiconHints(lexicon,'unrelated words here').length,0);
  assert.equal(C.lexiconHints(null,'bhai').length,0);
});
