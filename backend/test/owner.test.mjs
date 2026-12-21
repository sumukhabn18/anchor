import test from 'node:test';import assert from 'node:assert/strict';import {generateKeyPairSync} from 'node:crypto';import {readFileSync} from 'node:fs';
import {grantType,makeProof,parseSigningKey,PRODUCT} from '../core.mjs';
const {privateKey}=generateKeyPairSync('rsa',{modulusLength:2048});const key=parseSigningKey(privateKey.export({format:'pem',type:'pkcs8'}));
const claims=p=>JSON.parse(Buffer.from(p.split('.')[0],'base64url'));
test('only an explicit, active owner grant counts',()=>{
  assert.equal(grantType({type:'owner'}),'owner');
  assert.equal(grantType({type:'owner',active:true}),'owner');
  assert.equal(grantType({type:'owner',active:false}),null);
  for(const bad of [null,undefined,{},{type:'Owner'},{type:'admin'},{owner:true},'owner',{type:['owner']}])assert.equal(grantType(bad),null,JSON.stringify(bad));
});
test('owner proof is Plus, labelled as a grant, and renewable like other proofs',()=>{
  const iat=1_800_000_000;const c=claims(makeProof('uidOwner',true,key,iat,{source:'owner'}));
  assert.equal(c.tier,'pro');assert.equal(c.grant,'owner');assert.equal(c.product,PRODUCT);assert.equal(c.exp,iat+604800);
  const paid=claims(makeProof('uidPaid',true,key,iat,{source:'subscription',expiry:(iat+86400)*1000}));assert.equal(paid.grant,undefined);
  const free=claims(makeProof('uidFree',false,key,iat,{source:'owner'}));assert.equal(free.grant,undefined,'a free proof never carries a grant');
});
test('server reads grants by authenticated uid only, never from the request body',()=>{
  const src=readFileSync(new URL('../server.mjs',import.meta.url),'utf8');
  assert.match(src,/grants\.doc\(uid\)/);assert.match(src,/currentTier\(owner,user\.uid\)/);
  assert.doesNotMatch(src,/body\.(owner|grant|uid)/);
});
