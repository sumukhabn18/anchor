import test from 'node:test';
import assert from 'node:assert/strict';
import {VocabularyBudget,ProviderSlots,paidLimits,rejectedBeforeGeneration} from '../vocab-budget.mjs';
import {VocabularyIssue} from '../lexicon.mjs';

// Simulate atomic, serializable transaction commits without a cloud account or provider calls.
function transactionFixture() {
  const data = new Map();
  const path = key => ({
    key, collection:name => path(key + '/' + name), doc:id => path(key + '/' + id)
  });
  let tail = Promise.resolve();
  const db = {collection:path, runTransaction(work) {
    const pending = tail.then(async () => {
      const writes = new Map();
      const tx = {
        getAll:async (...refs) => refs.map(ref => ({exists:data.has(ref.key), data:() => data.get(ref.key)})),
        set:(ref, value, options) => writes.set(ref.key, options?.merge ? {...data.get(ref.key), ...value} : value),
        create:(ref,value) => {assert.ok(!data.has(ref.key)); writes.set(ref.key,value);},
        update:(ref,value) => {assert.ok(data.has(ref.key)); writes.set(ref.key,{...data.get(ref.key), ...value});}
      };
      const result = await work(tx);
      for(const [key,value] of writes)data.set(key,value);
      return result;
    });
    tail = pending.catch(() => {});
    return pending;
  }};
  return {budget:new VocabularyBudget(db), data};
}

test('bounded paid settings honor canonical limit, legacy limit, and explicit suspension', () => {
  assert.deepEqual(paidLimits({}), {account:10,service:600});
  assert.equal(paidLimits({ANCHOR_DAILY_LIMIT:'10'}).account,10);
  assert.equal(paidLimits({ANCHOR_DAILY_LIMIT:'10',ANCHOR_LEXICON_DAILY_LIMIT:'100'}).account,100);
  assert.deepEqual(paidLimits({ANCHOR_LEXICON_DAILY_LIMIT:'0',ANCHOR_LEXICON_GLOBAL_DAILY_LIMIT:'0'}),{account:0,service:0});
  for(const value of ['','-1','abc','1.5','601'])assert.throws(()=>paidLimits({ANCHOR_LEXICON_GLOBAL_DAILY_LIMIT:value}),
    e=>e.code==='quota_config');
});

test('one shared 600-call daily cap holds across 620 distinct concurrent anonymous accounts', async () => {
  const {budget,data}=transactionFixture();
  const calls=Array.from({length:620}, (_,i)=>budget.reserve('user-'+i,'test-id',paidLimits({})));
  const outcomes=await Promise.allSettled(calls);
  assert.equal(outcomes.filter(item=>item.status==='fulfilled').length,600);
  assert.equal(outcomes.filter(item=>item.reason?.code==='global_daily_limit' && item.reason.retryAfterSeconds>0).length,20);
  const shared=[...data.entries()].filter(([key])=>key.startsWith('anchorVocabularyBudget/'));
  assert.equal(shared.length,1);
  assert.equal(shared[0][1].count,600);
});

test('duplicate submissions reserve once and even cross-day retries cannot replay an opaque receipt',async()=>{
  const {budget,data}=transactionFixture();
  const limits=paidLimits({});
  const pair=await Promise.allSettled([budget.reserve('user','id',limits),budget.reserve('user','id',limits)]);
  assert.equal(pair.filter(x=>x.status==='fulfilled').length,1);
  assert.equal(pair.filter(x=>x.reason?.code==='already_submitted').length,1);
  data.set('anchorAccounts/user',{lexiconDay:'2001-01-01',lexiconCount:0,lexiconRequestIds:[]});
  await assert.rejects(budget.reserve('user','id',limits),e=>e.code==='already_submitted');
});

test('account caps preserve existing counters; credential refunds leave rate and replay protection intact',async()=>{
  const {budget,data}=transactionFixture();
  const limits={account:100,service:600};
  const day=new Date().toISOString().slice(0,10);
  data.set('anchorAccounts/user',{lexiconDay:day,lexiconCount:99,paidEntitlement:'preserved'});
  const reservation=await budget.reserve('user','a',limits);
  await assert.rejects(budget.reserve('user','b',limits),e=>e.code==='daily_limit'&&e.retryAfterSeconds>0);
  await Promise.all([budget.refund(reservation),budget.refund(reservation)]);
  const saved=data.get('anchorAccounts/user');
  assert.equal(saved.lexiconCount,99);
  assert.equal(saved.lexiconMinuteCount,1);
  assert.equal(saved.rateCount,undefined);
  assert.equal(saved.paidEntitlement,'preserved');
  assert.equal(data.get(reservation.shared.key).count,0);
  await assert.rejects(budget.reserve('user','a',limits),e=>e.code==='already_submitted');
  await budget.reserve('user','b',limits);
  assert.equal(data.get(reservation.shared.key).count,1);
  for(const code of ['provider_credentials','provider_access','provider_busy','provider_quota'])assert.ok(rejectedBeforeGeneration(code));
  for(const code of ['provider_timeout','provider_unavailable','invalid_response','needs_context'])assert.ok(!rejectedBeforeGeneration(code));
});

test('instance limits four concurrent calls and stops hits during a provider credential outage',async()=>{
  const slots=new ProviderSlots();
  let release;
  const barrier=new Promise(resolve=>{release=resolve;});
  const pending=Array.from({length:4},()=>slots.run(()=>barrier));
  await assert.rejects(slots.run(()=>assert.fail('provider called')),e=>e.code==='service_busy'&&e.retryAfterSeconds===3);
  release();
  await Promise.all(pending);
  await assert.rejects(slots.run(()=>{throw new VocabularyIssue(503,'provider_credentials','Invalid server key');}));
  await assert.rejects(slots.run(()=>assert.fail('provider called')),e=>e.code==='provider_credentials');
});
