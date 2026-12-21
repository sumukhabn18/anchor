import {createHash,sign,createPrivateKey} from 'node:crypto';
export const PACKAGE='com.anchor.focus', PRODUCT='anchor_pro_lifetime', SUBSCRIPTION='anchor_plus_monthly';
export const hash=s=>createHash('sha256').update(s,'utf8').digest('hex');
export const validToken=t=>typeof t==='string'&&t.length>=8&&t.length<=4096&&!/[\u0000-\u001f\s]/.test(t);
export class HttpError extends Error {constructor(status,message){super(message);this.status=status;}}
// Play Developer API purchases.products.get response, never trust client-reported state.
export function purchaseDecision(p,owner){
 if(!p||p.obfuscatedExternalAccountId!==owner)throw new HttpError(409,'Account mismatch');
 if(p.productId&&p.productId!==PRODUCT)throw new HttpError(409,'Product mismatch');
 if(p.purchaseState===1)return 'revoked';
 if(p.purchaseState===2)return 'pending';
 if(p.purchaseState!==0||p.consumptionState!==0||(p.quantity!=null&&p.quantity!==1))throw new HttpError(409,'Invalid purchase');
 return p.acknowledgementState===1?'active':'verified';
}
/**
 * Anchor Plus monthly: purchases.subscriptionsv2.get response. Returns {state, expiry(ms), acknowledged}.
 * Entitled states: ACTIVE, IN_GRACE_PERIOD, and CANCELED until its paid period ends.
 * ON_HOLD, PAUSED, EXPIRED, PENDING and PENDING_PURCHASE_CANCELED are never entitled.
 */
export function subscriptionDecision(s,owner,now=Date.now()){
 if(!s||s.externalAccountIdentifiers?.obfuscatedExternalAccountId!==owner)throw new HttpError(409,'Account mismatch');
 const items=Array.isArray(s.lineItems)?s.lineItems.filter(i=>i?.productId===SUBSCRIPTION):[];
 if(!items.length)throw new HttpError(409,'Product mismatch');
 const expiry=Math.max(...items.map(i=>Date.parse(i.expiryTime)||0));
 const acknowledged=s.acknowledgementState==='ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED';
 const raw=String(s.subscriptionState||'');
 let state;
 switch(raw){
  case 'SUBSCRIPTION_STATE_ACTIVE': state=expiry>now?'active':'expired'; break;
  case 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD': state='grace'; break;
  case 'SUBSCRIPTION_STATE_CANCELED': state=expiry>now?'canceled':'expired'; break;
  case 'SUBSCRIPTION_STATE_ON_HOLD': state='on_hold'; break;
  case 'SUBSCRIPTION_STATE_PAUSED': state='paused'; break;
  case 'SUBSCRIPTION_STATE_PENDING': state='pending'; break;
  case 'SUBSCRIPTION_STATE_EXPIRED': case 'SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED': state='expired'; break;
  default: throw new HttpError(409,'Unknown subscription state');
 }
 return {state,expiry,acknowledged,linkedPurchaseToken:validToken(s.linkedPurchaseToken)?s.linkedPurchaseToken:null};
}
export const subscriptionEntitled=(state,expiry,now=Date.now())=>
 (state==='active'||state==='canceled'||state==='grace')&&(state==='grace'||expiry>now);
const WEEK=7*86400, GRACE_BUFFER=3*86400;
/** Proof lifetime is at most seven days, and never more than three days past a subscription's paid period. */
/**
 * Server-side grants (Firestore `anchorGrants/{firebaseUid}`, writable only with admin credentials).
 * Returns 'owner' for an active owner grant, otherwise null. Never derived from anything the client sends.
 */
export function grantType(doc){
 if(!doc||typeof doc!=='object')return null;
 if(doc.type==='owner'&&doc.active!==false)return 'owner';
 return null;
}
export function makeProof(uid,pro,privateKey,now=Math.floor(Date.now()/1000),opts={}){
 const product=opts.source==='subscription'?SUBSCRIPTION:PRODUCT;
 let exp=now+WEEK;
 if(pro&&opts.source==='subscription'&&Number.isFinite(opts.expiry))exp=Math.max(now+3600,Math.min(exp,Math.floor(opts.expiry/1000)+GRACE_BUFFER));
 const claims={uid,package:PACKAGE,product,tier:pro?'pro':'free',iat:now,exp};
 // Owner access is a grant, not a purchase: it is labelled so it can never be mistaken for paid revenue.
 if(pro&&opts.source==='owner')claims.grant='owner';
 if(opts.state)claims.state=opts.state;
 if(Number.isFinite(opts.expiry))claims.renews=Math.floor(opts.expiry/1000);
 const data=Buffer.from(JSON.stringify(claims)).toString('base64url');
 return data+'.'+sign('RSA-SHA256',Buffer.from(data,'ascii'),privateKey).toString('base64url');
}
export function parseSigningKey(pem){const k=createPrivateKey(pem);if(k.asymmetricKeyType!=='rsa'||k.asymmetricKeyDetails.modulusLength<2048)throw Error('RSA >=2048 required');return k;}
/** Returns {token, voided, kind:'inapp'|'subs'} or null. Every subscription event triggers a fresh subscriptionsv2 read. */
export function decodeEvent(body){try{const event=JSON.parse(Buffer.from(body.message.data,'base64').toString('utf8'));if(event.packageName!==PACKAGE)return null;
 const one=event.oneTimeProductNotification,subs=event.subscriptionNotification,voided=event.voidedPurchaseNotification;
 if(one&&one.sku===PRODUCT&&validToken(one.purchaseToken))return {token:one.purchaseToken,voided:false,kind:'inapp'};
 if(subs&&subs.subscriptionId===SUBSCRIPTION&&validToken(subs.purchaseToken))return {token:subs.purchaseToken,voided:false,kind:'subs'};
 if(voided&&validToken(voided.purchaseToken)){if(voided.productType===2)return {token:voided.purchaseToken,voided:true,kind:'inapp'};if(voided.productType===1)return {token:voided.purchaseToken,voided:true,kind:'subs'};}
 return null;}catch{return null;}}
