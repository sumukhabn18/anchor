import test from 'node:test';import assert from 'node:assert/strict';import {generateKeyPairSync} from 'node:crypto';
import {hash,subscriptionDecision,subscriptionEntitled,makeProof,parseSigningKey,decodeEvent,PACKAGE,SUBSCRIPTION,PRODUCT} from '../core.mjs';
const owner=hash('uid1'),now=Date.parse('2026-12-10T00:00:00Z'),future='2027-01-10T00:00:00Z',past='2026-12-01T00:00:00Z';
const sub=(state,expiry=future,extra={})=>({subscriptionState:'SUBSCRIPTION_STATE_'+state,acknowledgementState:'ACKNOWLEDGEMENT_STATE_PENDING',externalAccountIdentifiers:{obfuscatedExternalAccountId:owner},lineItems:[{productId:SUBSCRIPTION,expiryTime:expiry}],...extra});
test('subscription states map to entitlement',()=>{
  const cases={ACTIVE:['active',true],IN_GRACE_PERIOD:['grace',true],CANCELED:['canceled',true],ON_HOLD:['on_hold',false],PAUSED:['paused',false],PENDING:['pending',false],EXPIRED:['expired',false],PENDING_PURCHASE_CANCELED:['expired',false]};
  for(const [raw,[state,entitled]] of Object.entries(cases)){const d=subscriptionDecision(sub(raw),owner,now);assert.equal(d.state,state,raw);assert.equal(subscriptionEntitled(d.state,d.expiry,now),entitled,raw);}
});
test('canceled or active past expiry is not entitled',()=>{for(const raw of ['CANCELED','ACTIVE']){const d=subscriptionDecision(sub(raw,past),owner,now);assert.equal(d.state,'expired');assert.equal(subscriptionEntitled(d.state,d.expiry,now),false);}});
test('account, product and unknown state are rejected',()=>{
  assert.throws(()=>subscriptionDecision(sub('ACTIVE',future,{externalAccountIdentifiers:{obfuscatedExternalAccountId:hash('other')}}),owner,now));
  assert.throws(()=>subscriptionDecision(sub('ACTIVE',future,{lineItems:[{productId:'other',expiryTime:future}]}),owner,now));
  assert.throws(()=>subscriptionDecision(sub('WHATEVER'),owner,now));
  assert.throws(()=>subscriptionDecision(null,owner,now));
});
test('acknowledgement and linked token are reported',()=>{const d=subscriptionDecision(sub('ACTIVE',future,{acknowledgementState:'ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED',linkedPurchaseToken:'oldtoken123'}),owner,now);assert.equal(d.acknowledged,true);assert.equal(d.linkedPurchaseToken,'oldtoken123');});
test('subscription proof expiry is capped near the paid period',()=>{
  const {privateKey}=generateKeyPairSync('rsa',{modulusLength:2048});const key=parseSigningKey(privateKey.export({format:'pem',type:'pkcs8'}));
  const iat=1_800_000_000,expiry=(iat+86400)*1000;
  const claims=p=>JSON.parse(Buffer.from(p.split('.')[0],'base64url'));
  const c=claims(makeProof('uid1',true,key,iat,{source:'subscription',state:'canceled',expiry}));
  assert.equal(c.product,SUBSCRIPTION);assert.equal(c.tier,'pro');assert.equal(c.exp,iat+86400+3*86400);assert.equal(c.state,'canceled');
  const life=claims(makeProof('uid1',true,key,iat));assert.equal(life.product,PRODUCT);assert.equal(life.exp,iat+604800);
  const free=claims(makeProof('uid1',false,key,iat,{pro:false}));assert.equal(free.tier,'free');
});
test('RTDN subscription and voided subscription events',()=>{const msg=x=>({message:{data:Buffer.from(JSON.stringify(x)).toString('base64')}});
  assert.deepEqual(decodeEvent(msg({packageName:PACKAGE,subscriptionNotification:{notificationType:2,subscriptionId:SUBSCRIPTION,purchaseToken:'12345678'}})),{token:'12345678',voided:false,kind:'subs'});
  assert.equal(decodeEvent(msg({packageName:PACKAGE,subscriptionNotification:{subscriptionId:'other',purchaseToken:'12345678'}})),null);
  assert.deepEqual(decodeEvent(msg({packageName:PACKAGE,voidedPurchaseNotification:{productType:1,purchaseToken:'12345678'}})),{token:'12345678',voided:true,kind:'subs'});
});
