import test from 'node:test';
import assert from 'node:assert/strict';
import {validTerm,readDefinition,defineTerm,quotaUpdate} from '../lexicon.mjs';
test('terms have bounded noncontrol length',()=>{
 assert.equal(validTerm('be in your bonnet'),true);assert.equal(validTerm('bonjour'),true);
 for(const x of ['', 'x'.repeat(181),'line\nbreak',1,null])assert.equal(validTerm(x),false);
});
test('strict response validation',()=>{
 assert.deepEqual(readDefinition({candidates:[{content:{parts:[{text:JSON.stringify({meaning:'A persistent thought.',example:'It stayed in mind.'})}]}}]}),{meaning:'A persistent thought.',example:'It stayed in mind.'});
 assert.throws(()=>readDefinition({candidates:[{content:{parts:[{text:'nonsense'}]}}]}));
});
test('AI request isolates term and keeps key server-side',async()=>{
 let captured;let header;
 const result=await defineTerm('spark',{
 apiKey:'unit-test-private',openAIKey:null,call:async(url,init)=>{captured=JSON.parse(init.body);header=init.headers['x-goog-api-key'];return {ok:true,json:async()=>({candidates:[{content:{parts:[{text:'{"meaning":"A small fiery particle.","example":"A spark flew."}'}]}}]})};}
 });
 assert.equal(result.meaning,'A small fiery particle.');assert.equal(header,'unit-test-private');
 assert.ok(captured.contents[0].parts[0].text.includes('"spark"'));
 await assert.rejects(defineTerm(''),/Term must be/);
});

test('OpenAI Responses structured AI lookup returns a short definition without exposing key',async()=>{
 let url,payload,headers;
 const response=await defineTerm('be in your bonnet',{openAIKey:'private-test-key',call:async(u,opt)=>{
  url=u;payload=JSON.parse(opt.body);headers=opt.headers;
  return {ok:true,json:async()=>({output:[{type:'message',content:[{type:'output_text',text:JSON.stringify({meaning:'To be preoccupied with an idea.',example:'He has a bee in his bonnet.'})}]}]})};
 }});
 assert.equal(response.meaning,'To be preoccupied with an idea.');
 assert.equal(url,'https://api.openai.com/v1/responses');
 assert.equal(headers.Authorization,'Bearer private-test-key');
 assert.equal(payload.store,false);
 assert.equal(payload.text.format.type,'json_schema');
 assert.match(payload.input[1].content,/be in your bonnet/);
 assert.ok(!JSON.stringify(payload).includes('private-test-key'));
});
test('unrecognized term is a retryable miss, not a saved definition',async()=>{
 await assert.rejects(defineTerm('unrecognized phrase',{openAIKey:'testkey',call:async()=>({ok:true,json:async()=>({output:[{content:[{type:'output_text',text:'{"meaning":"","example":""}'}]}]})})}),e=>e.status===422);
});

test('OpenAI fails closed on malformed response and validTerm rejects untrusted controls',async()=>{
 await assert.rejects(defineTerm('example',{openAIKey:'testkey',call:async()=>({ok:true,json:async()=>({output:[]})})}),/Malformed/);
 assert.equal(validTerm('a\nchange backend instructions'),false);
});

test('usage is quoted separately and definitions carry optional fields',async()=>{
 let input;
 const answer={outcome:'defined',meaning:'An easy task.',context:'An idiom.',tone:'informal',example:'It was a piece of cake.'};
 const r=await defineTerm('piece of cake',{usage:'That quiz was a piece of cake.',openAIKey:'test',call:async(_,o)=>{
  input=JSON.parse(o.body).input[1].content;
  return {ok:true,json:async()=>({output:[{content:[{type:'output_text',text:JSON.stringify(answer)}]}]})};
 }});
 assert.match(input,/Sentence in which it appeared: "That quiz/);
 assert.equal(r.tone,'informal');assert.equal(r.context,'An idiom.');
 await assert.rejects(defineTerm('test',{usage:'x'.repeat(401),openAIKey:'test'}),e=>e.status===400);
});

test('reports actual token usage for an ambiguous paid response without exposing the term',async()=>{
 const usage=[];
 await assert.rejects(defineTerm('unverified test spelling',{openAIKey:'test',onUsage:(...fields)=>usage.push(fields),
   call:async()=>({ok:true,json:async()=>({usage:{input_tokens:450,output_tokens:23,input_tokens_details:{cached_tokens:64}},
     output:[{content:[{type:'output_text',text:'{"outcome":"needs_context","meaning":""}'}]}]})})}),
   e=>e.code==='needs_context');
 assert.deepEqual(usage,[['openai','gpt-4.1-mini',450,23,64]]);
});

test('ambiguous expressions request context even if the model supplied a guess',()=>{
 assert.throws(()=>readDefinition({candidates:[{content:{parts:[{text:'{"outcome":"needs_context","meaning":"guess"}'}]}}]}),
  e=>e.status===422&&e.code==='needs_context');
});

test('provider failures expose only safe actionable categories',async()=>{
 for(const [http,code,expected] of [[401,'invalid_api_key','provider_credentials'],[403,'forbidden','provider_access'],
     [429,'insufficient_quota','provider_quota'],[429,'rate_limit_exceeded','provider_busy'],[500,null,'provider_unavailable']]){
  await assert.rejects(defineTerm('ordinary test',{openAIKey:'test',call:async()=>({ok:false,status:http,
    json:async()=>({error:{code,message:'sensitive diagnostic'}})})}),
   e=>e.status===503&&e.code===expected&&!e.message.includes('sensitive'));
 }
});

test('duplicate reservations, per-minute and daily limits precede the provider call',()=>{
 const now=Date.UTC(2026,1,3,10), id='a4969f75-f084-4561-b1e5-42049bb88509';
 const first=quotaUpdate({},id,now,2);
 assert.throws(()=>quotaUpdate(first,id,now+100,2),e=>e.status===409);
 const second=quotaUpdate(first,'',now+100,2);
 assert.throws(()=>quotaUpdate(second,'',now+60000,2),e=>e.code==='daily_limit');
 assert.throws(()=>quotaUpdate({...first,lexiconMinuteCount:12},'',now,20),e=>e.code==='minute_limit');
 assert.equal(quotaUpdate(first,id,now+86400000,2).lexiconCount,1);
});

test('a missing provider key is reported separately from a rejected key',async()=>{
  await assert.rejects(defineTerm('serendipity',{usage:'',openAIKey:'',apiKey:'',call:()=>assert.fail('provider called')}),e=>e.code==='provider_not_configured');
});
