import http from 'node:http';
import {page,deletionScript} from './public.mjs';
import {defineTerm,validTerm,validUsage,VocabularyIssue} from './lexicon.mjs';
import {VocabularyBudget,ProviderSlots,paidLimits,rejectedBeforeGeneration} from './vocab-budget.mjs';
import {initializeApp,applicationDefault} from 'firebase-admin/app';
import {getAuth} from 'firebase-admin/auth';
import {getFirestore,FieldValue,FieldPath} from 'firebase-admin/firestore';
import {GoogleAuth} from 'google-auth-library';
import {PACKAGE,PRODUCT,SUBSCRIPTION,hash,validToken,HttpError,purchaseDecision,subscriptionDecision,subscriptionEntitled,makeProof,parseSigningKey,decodeEvent,grantType} from './core.mjs';
// Deploy API publicly (Firebase ID token required) and RTDN as a SEPARATE private Cloud Run service.
// The private service uses Cloud Run IAM to authenticate the Pub/Sub push service account.
const mode=process.env.ANCHOR_MODE||'api';if(!['api','rtdn','vocab'].includes(mode))throw Error('Invalid mode');
const project=process.env.GOOGLE_CLOUD_PROJECT;if(!project)throw Error('GOOGLE_CLOUD_PROJECT required');
const signingKey=mode==='api'?parseSigningKey(process.env.ANCHOR_SIGNING_PRIVATE_KEY||''):null;
const app=initializeApp({credential:applicationDefault(),projectId:project});
const auth=getAuth(app);
const db=mode==='vocab' ? getFirestore(app,process.env.ANCHOR_FIRESTORE_DATABASE || 'default') : getFirestore(app);
const google=new GoogleAuth({scopes:['https://www.googleapis.com/auth/androidpublisher']});
const accounts=db.collection('anchorAccounts'),purchases=db.collection('anchorPurchases'),grants=db.collection('anchorGrants');
const endpoint='https://androidpublisher.googleapis.com/androidpublisher/v3/applications/'+PACKAGE+'/purchases/products/'+PRODUCT+'/tokens/';
async function playGet(token){const client=await google.getClient();const response=await client.request({url:endpoint+encodeURIComponent(token),method:'GET',timeout:15000});return response.data;}
const subsEndpoint='https://androidpublisher.googleapis.com/androidpublisher/v3/applications/'+PACKAGE+'/purchases/subscriptionsv2/tokens/';
const subsAckEndpoint='https://androidpublisher.googleapis.com/androidpublisher/v3/applications/'+PACKAGE+'/purchases/subscriptions/'+SUBSCRIPTION+'/tokens/';
async function subsGet(token){const client=await google.getClient();const response=await client.request({url:subsEndpoint+encodeURIComponent(token),method:'GET',timeout:15000});return response.data;}
async function subsAck(token){const client=await google.getClient();await client.request({url:subsAckEndpoint+encodeURIComponent(token)+':acknowledge',method:'POST',data:{},timeout:15000});}
async function playAck(token){const client=await google.getClient();await client.request({url:endpoint+encodeURIComponent(token)+':acknowledge',method:'POST',data:{},timeout:15000});}
async function account(uid){const owner=hash(uid),ref=accounts.doc(owner);await db.runTransaction(async tx=>{const snap=await tx.get(ref);if(snap.exists&&snap.data().deleted)throw new HttpError(403,'Account deleted');if(!snap.exists)tx.create(ref,{createdAt:FieldValue.serverTimestamp(),deleted:false});});return owner;}
async function rate(owner){const ref=accounts.doc(owner);await db.runTransaction(async tx=>{const s=await tx.get(ref);if(!s.exists||s.data().deleted)throw new HttpError(403,'Account unavailable');const minute=Math.floor(Date.now()/60000),old=s.data();let n=old.rateMinute===minute?(old.rateCount||0):0;if(n>=12)throw new HttpError(429,'Rate limit');tx.update(ref,{rateMinute:minute,rateCount:n+1});});}
const budget=new VocabularyBudget(db);
const providerSlots=new ProviderSlots();
async function lexiconQuota(owner,requestId){
  try{return await budget.reserve(owner,requestId,paidLimits(process.env));}
  catch(e){
    if(e instanceof HttpError)throw e;
    console.error('Vocabulary quota store unavailable',{code:typeof e.code==='number'?e.code:'unknown'});
    throw new VocabularyIssue(503,'quota_store','The vocabulary service cannot reach its quota database.');
  }
}
async function writeState(owner,token,state,extra={}){const ref=purchases.doc(hash(token)),acc=accounts.doc(owner);return db.runTransaction(async tx=>{const [a,s]=await Promise.all([tx.get(acc),tx.get(ref)]);if(!a.exists||a.data().deleted)throw new HttpError(403,'Account unavailable');const old=s.data();if(old&&old.owner!==owner)throw new HttpError(409,'Token already linked');if(old?.state==='revoked'||old?.state==='deleted')return old.state;tx.set(ref,{owner,product:extra.kind==='subs'?SUBSCRIPTION:PRODUCT,kind:extra.kind||'inapp',...(Number.isFinite(extra.expiry)?{expiry:extra.expiry}:{}),state,token:state==='revoked'?FieldValue.delete():token,updatedAt:FieldValue.serverTimestamp()},{merge:true});return state;});}
async function verify(owner,token,p=null){if(!validToken(token))throw new HttpError(400,'Invalid token');p=p||await playGet(token);let state=purchaseDecision(p,owner);if(state==='pending')return state;state=await writeState(owner,token,state);if(state==='verified'){
  // Durable verified record exists before acknowledgement. Retry by restore or Pub/Sub on failures.
  try{await playAck(token);}catch(e){const current=await playGet(token);if(purchaseDecision(current,owner)!=='active')throw e;}
  const confirmed=await playGet(token);state=purchaseDecision(confirmed,owner);if(state!=='active'&&state!=='revoked')throw new HttpError(503,'Acknowledgement not confirmed');state=await writeState(owner,token,state);
 }return state;}
// Anchor Plus: Google Play is the source of truth. Every status check re-reads the subscription,
// so renewals, cancellations, grace periods, holds, expiry and refunds are reflected within one proof refresh.
async function verifySubscription(owner,token,s=null){
 if(!validToken(token))throw new HttpError(400,'Invalid token');
 s=s||await subsGet(token);
 const d=subscriptionDecision(s,owner);
 if(d.state==='pending')return d;
 if(d.linkedPurchaseToken){await purchases.doc(hash(d.linkedPurchaseToken)).set({state:'superseded',token:FieldValue.delete(),updatedAt:FieldValue.serverTimestamp()},{merge:true});}
 const stored=await writeState(owner,token,d.state,{kind:'subs',expiry:d.expiry});
 if(stored==='revoked'||stored==='deleted')return {...d,state:stored};
 if(subscriptionEntitled(d.state,d.expiry)&&!d.acknowledged){
   // Unacknowledged purchases are refunded by Google after three days. Retry on the next status check or RTDN.
   try{await subsAck(token);}catch(e){console.error('Subscription acknowledgement failed',e?.name||'Error');}
 }
 return d;
}
async function currentTier(owner,uid){
 if(uid){const g=await grants.doc(uid).get();if(g.exists&&grantType(g.data())==='owner')return {pro:true,source:'owner'};}
 const snapshot=await purchases.where('owner','==',owner).limit(100).get();let best={pro:false};
 for(const doc of snapshot.docs){const d=doc.data();if(!validToken(d.token))continue;
  if(d.kind==='subs'){if(['revoked','deleted','superseded','expired'].includes(d.state))continue;const s=await verifySubscription(owner,d.token);if(subscriptionEntitled(s.state,s.expiry))best={pro:true,source:'subscription',state:s.state,expiry:s.expiry};continue;}
  if(!['active','verified'].includes(d.state))continue;const status=await verify(owner,d.token);if(status==='active')return {pro:true,source:'lifetime'};}
 return best;}
async function deleteAccount(user){if(Date.now()/1000-user.auth_time>300)throw new HttpError(403,'Recent sign-in required');const owner=hash(user.uid);const ref=accounts.doc(owner);await ref.set({deleted:true,deletedAt:FieldValue.serverTimestamp()},{merge:true});
 // Delete raw purchase tokens; retain pseudonymous ledger tombstones for anti-replay/accounting.
 let cursor=null;while(true){let q=purchases.where('owner','==',owner).orderBy(FieldPath.documentId()).limit(400);if(cursor)q=q.startAfter(cursor);const rows=await q.get();if(rows.empty)break;const batch=db.batch();for(const d of rows.docs)batch.set(d.ref,{state:'deleted',token:FieldValue.delete(),updatedAt:FieldValue.serverTimestamp()},{merge:true});await batch.commit();cursor=rows.docs.at(-1);if(rows.size<400)break;}
 await auth.deleteUser(user.uid);}
async function event(body){const data=decodeEvent(body);if(!data)return;const ref=purchases.doc(hash(data.token));if(data.voided){await db.runTransaction(async tx=>{const s=await tx.get(ref);if(!s.exists||s.data().state!=='deleted')tx.set(ref,{state:'revoked',token:FieldValue.delete(),updatedAt:FieldValue.serverTimestamp()},{merge:true});});return;}
 if(data.kind==='subs'){const s=await subsGet(data.token),owner=s?.externalAccountIdentifiers?.obfuscatedExternalAccountId;if(typeof owner!=='string'||!/^[a-f0-9]{64}$/.test(owner))return;const a=await accounts.doc(owner).get();if(!a.exists||a.data().deleted)return;await verifySubscription(owner,data.token,s);return;}
 const p=await playGet(data.token),owner=p.obfuscatedExternalAccountId;if(typeof owner!=='string'||!/^[a-f0-9]{64}$/.test(owner))return;const a=await accounts.doc(owner).get();if(!a.exists||a.data().deleted)return;await verify(owner,data.token,p);}
function json(res,status,body){res.writeHead(status,{'Content-Type':'application/json','Cache-Control':'no-store','X-Content-Type-Options':'nosniff'});res.end(JSON.stringify(body));}
async function readBody(req){let len=0,parts=[];for await(const b of req){len+=b.length;if(len>16384)throw new HttpError(413,'Request too large');parts.push(b);}try{return JSON.parse(Buffer.concat(parts).toString('utf8')||'{}');}catch{throw new HttpError(400,'Invalid JSON');}}
const server=http.createServer(async(req,res)=>{try{if(req.method==='GET'&&req.url==='/health')return json(res,200,{ok:true});
 if(mode==='api'&&req.method==='GET'){
  const content=page(req.url,process.env);const headers={'Cache-Control':'no-store','X-Content-Type-Options':'nosniff','Referrer-Policy':'no-referrer','Content-Security-Policy':"default-src 'none'; style-src 'unsafe-inline'; script-src 'self'; connect-src 'self' https://identitytoolkit.googleapis.com; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"};
  if(content){res.writeHead(200,{...headers,'Content-Type':'text/html; charset=utf-8'});return res.end(content);}
  if(req.url==='/delete-account.js'){res.writeHead(200,{...headers,'Content-Type':'text/javascript; charset=utf-8'});return res.end(deletionScript);}
  if(req.url==='/public-config')return json(res,200,{firebaseApiKey:process.env.ANCHOR_FIREBASE_API_KEY||''});
 }if(req.method!=='POST')throw new HttpError(404,'Not found');
 if(mode==='rtdn'){if(req.url!=='/rtdn')throw new HttpError(404,'Not found');await event(await readBody(req));return json(res,200,{ok:true});}
 if(!(mode==='vocab'?req.url==='/v1/define':['/v1/status','/v1/verify','/v1/delete','/v1/define'].includes(req.url)))throw new HttpError(404,'Not found');const bearer=req.headers.authorization;if(typeof bearer!=='string'||!bearer.startsWith('Bearer '))throw new HttpError(401,'Authentication required');let user;try{user=await auth.verifyIdToken(bearer.slice(7),true);}catch(e){
   if(req.url==='/v1/define'){
     if(e.code==='auth/user-disabled')throw new HttpError(403,'Vocabulary account disabled');
     const invalid=['auth/argument-error','auth/invalid-id-token','auth/id-token-expired','auth/id-token-revoked','auth/user-not-found'];
     if(!invalid.includes(e.code))throw new VocabularyIssue(503,'auth_unavailable','Vocabulary session verification is unavailable.');
   }
   throw new HttpError(401,'Invalid account');
 }
 if(req.url==='/v1/delete'){await readBody(req);await deleteAccount(user);return json(res,200,{ok:true});}
 // Anonymous Firebase users can define words; verified-email requirement stays for purchases.
 if(req.url==='/v1/define'){
   const body=await readBody(req);
   if(!validTerm(body?.term))throw new HttpError(400,'Term must be between 1 and 180 characters');
   const usage=body.usage??'';
   const requestId=body.requestId??'';
   if(!validUsage(usage)||typeof requestId!=='string'||(requestId&&!/^[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i.test(requestId)))
     throw new HttpError(400,'Invalid usage sentence or lookup ID');
   const owner=hash(user.uid);
   const started=Date.now();
   const metric={event:'anchor_vocabulary_lookup',outcome:'defined',allowance:'not_reserved'};
   const onUsage=(provider,model,input,output,cached)=>{
     metric.provider=provider;metric.model=model;
     for(const [name,value] of [['inputTokens',input],['outputTokens',output],['cachedInputTokens',cached]]){
       if(Number.isSafeInteger(value) && value>=0)metric[name]=value;
     }
   };
   try{
     const answer=await providerSlots.run(async()=>{
       const reservation=await lexiconQuota(owner,requestId);
       metric.allowance='reserved';
       metric.accountCountAtReservation=reservation.accountUsed;
       metric.serviceCountAtReservation=reservation.serviceUsed;
       try{
         const definition=await defineTerm(body.term,{usage,onUsage});
         return definition;
       }catch(e){
         if(rejectedBeforeGeneration(e.code)){
           try{await budget.refund(reservation);metric.allowance='refunded';}
           catch {metric.allowance='refund_failed';}
         }
         throw e;
       }
     });
     return json(res,200,answer);
   }catch(e){
     metric.outcome=e instanceof VocabularyIssue?e.code:'server_error';
     throw e;
   }finally{
     // Deliberately exclude submitted text, answers, account IDs, tokens and errors from telemetry.
     console.log(JSON.stringify({...metric,latencyMs:Date.now()-started}));
   }
 }
 if(user.email_verified!==true)throw new HttpError(403,'Verify email first');
 const owner=await account(user.uid);await rate(owner);const body=await readBody(req);
 if(req.url==='/v1/verify'){
   if(body.kind==='subs'){const s=await verifySubscription(owner,body.purchaseToken);if(s.state==='pending')throw new HttpError(409,'Purchase pending');if(!subscriptionEntitled(s.state,s.expiry))throw new HttpError(409,'Subscription not active');}
   else{const s=await verify(owner,body.purchaseToken);if(s!=='active')throw new HttpError(409,'Purchase not active');}
 }
 const tier=await currentTier(owner,user.uid);return json(res,200,{proof:makeProof(user.uid,tier.pro,signingKey,undefined,tier)});
 }catch(e){
 if(e instanceof VocabularyIssue && req.url==='/v1/define'){
   const body={error:e.message,code:e.code};
   if(e.retryAfterSeconds){body.retryAfterSeconds=e.retryAfterSeconds;res.setHeader('Retry-After',String(e.retryAfterSeconds));}
   return json(res,e.status,body);
 }
 const status=e instanceof HttpError?e.status:503; // Never log raw URLs, purchase tokens, credentials or request bodies.
 if(status===503)console.error('Commerce operation failed',e?.name||'Error');if(!res.headersSent)json(res,status,{error:status===503?'Temporary service failure':e.message});else res.end();}});
server.requestTimeout=30000;server.headersTimeout=15000;server.listen(Number(process.env.PORT||8080),'0.0.0.0');
