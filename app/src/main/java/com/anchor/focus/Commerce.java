package com.anchor.focus;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import org.json.JSONObject;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Account/payment operations are opt-in. Local productivity data never enters these requests. */
final class Commerce {
    static final String PRODUCT="anchor_pro_lifetime",SUBSCRIPTION="anchor_plus_monthly",PACKAGE="com.anchor.focus";
    private static final String PREF="anchor_commerce_v1";
    private static FirebaseAuth auth;
    private static final ExecutorService NETWORK=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    interface Callback{void done(boolean ok,String message);}
    static boolean enabled(){return BuildConfig.COMMERCE_ENABLED;}
    static synchronized FirebaseAuth auth(Context c){
        if(!enabled())return null;
        if(auth==null){FirebaseApp app;try{app=FirebaseApp.getInstance("anchor-commerce");}catch(IllegalStateException missing){
            FirebaseOptions o=new FirebaseOptions.Builder().setApplicationId(BuildConfig.ANCHOR_FIREBASE_APP_ID).setApiKey(BuildConfig.ANCHOR_FIREBASE_API_KEY).setProjectId(BuildConfig.ANCHOR_FIREBASE_PROJECT).build();
            app=FirebaseApp.initializeApp(c.getApplicationContext(),o,"anchor-commerce");}
            auth=FirebaseAuth.getInstance(app);
        }return auth;
    }
    static FirebaseUser user(Context c){try{FirebaseAuth a=auth(c);return a==null?null:a.getCurrentUser();}catch(RuntimeException e){return null;}}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    private static JSONObject claims(Context c,String proof,String uid)throws Exception{
        JSONObject o=new JSONObject(new String(EntitlementProof.verified(proof,BuildConfig.ANCHOR_ENTITLEMENT_PUBLIC_KEY),StandardCharsets.UTF_8));
        if(!uid.equals(o.optString("uid"))||!PACKAGE.equals(o.optString("package"))||!(PRODUCT.equals(o.optString("product"))||SUBSCRIPTION.equals(o.optString("product")))||!EntitlementProof.validWindow(o.optLong("iat"),o.optLong("exp"),System.currentTimeMillis()/1000L))throw new SecurityException("Entitlement claims invalid");
        if(!"pro".equals(o.optString("tier"))&&!"free".equals(o.optString("tier")))throw new SecurityException("Unknown tier");return o;
    }
    private static JSONObject current(Context c){FirebaseUser u=user(c);if(u==null)return null;try{return claims(c,prefs(c).getString("proof",""),u.getUid());}catch(Exception e){return null;}}
    static boolean pro(Context c){JSONObject o=current(c);return o!=null&&"pro".equals(o.optString("tier"));}
    /** True when Plus comes from the monthly subscription rather than an earlier lifetime purchase. */
    static boolean subscribed(Context c){JSONObject o=current(c);return o!=null&&SUBSCRIPTION.equals(o.optString("product"))&&"pro".equals(o.optString("tier"));}
    /** Owner access is granted server-side (Firestore anchorGrants/{uid}); the app only reads the signed claim. */
    static boolean ownerGrant(Context c){JSONObject o=current(c);return o!=null&&"owner".equals(o.optString("grant"))&&"pro".equals(o.optString("tier"));}
    static boolean restricted(Context c){return false;} // Anchor is fully free: every theme, mix and feature is unlocked
    static String status(Context c){
        if(!enabled())return "Development edition · purchases off";
        JSONObject o=current(c);
        if(o==null||!"pro".equals(o.optString("tier")))return "Free · Plus is optional";
        if("owner".equals(o.optString("grant")))return "Plus · owner access (free, no subscription)";
        if(!SUBSCRIPTION.equals(o.optString("product")))return "Plus · lifetime purchase";
        String renews=o.optLong("renews",0)>0?java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new java.util.Date(o.optLong("renews")*1000L)):"";
        switch(o.optString("state")){
            case "canceled": return "Plus · cancelled, active until "+renews;
            case "grace": return "Plus · payment issue, update it in Google Play";
            default: return renews.isEmpty()?"Plus · active":"Plus · renews "+renews;
        }
    }
    static String homeLine(Context c,String fallback){String custom=prefs(c).getString("home_line","");return !custom.trim().isEmpty()?custom:fallback;}
    static void clear(Context c){prefs(c).edit().remove("proof").remove("last_attempt").remove("last_uid").apply();}
    static void refreshIfDue(Context c){FirebaseUser u=user(c);if(u==null||!u.isEmailVerified())return;SharedPreferences p=prefs(c);long now=System.currentTimeMillis();long last=p.getLong("last_attempt",0);if(u.getUid().equals(p.getString("last_uid",""))&&now>=last&&now-last<6L*3600*1000)return;
        p.edit().putLong("last_attempt",now).putString("last_uid",u.getUid()).apply();request(c,"status",null,null,(ok,msg)->{});}
    static void request(Context context,String action,String purchaseToken,String kind,Callback cb){Context c=context.getApplicationContext();FirebaseUser u=user(c);if(u==null){cb.done(false,"Sign in first.");return;}
        final String uid=u.getUid();u.getIdToken(true).addOnCompleteListener(task->{if(!task.isSuccessful()||task.getResult()==null){cb.done(false,"Account verification unavailable. Try again online.");return;}String id=task.getResult().getToken();
            NETWORK.execute(()->{boolean ok=false;String message="Could not reach the purchase service. Try again later.";
                try{JSONObject body=new JSONObject();if(purchaseToken!=null)body.put("purchaseToken",purchaseToken);if(kind!=null)body.put("kind",kind);JSONObject reply=post(action,id,body);
                    FirebaseUser current=user(c);if(current==null||!uid.equals(current.getUid()))throw new SecurityException("Account changed");
                    if("delete".equals(action)){clear(c);ok=true;message="Account deleted.";}
                    else {String proof=reply.getString("proof");JSONObject verified=claims(c,proof,uid);prefs(c).edit().putString("proof",proof).putLong("last_attempt",System.currentTimeMillis()).putString("last_uid",uid).apply();ok=true;message="pro".equals(verified.optString("tier"))?"Anchor Plus verified.":"No active Plus subscription found.";}
                }catch(Exception ex){if(ex instanceof ApiFailure)message=ex.getMessage();}
                final boolean success=ok;final String msg=message;MAIN.post(()->cb.done(success,msg));});});}
    private static final class ApiFailure extends Exception{ApiFailure(String msg){super(msg);}}
    private static JSONObject post(String action,String id,JSONObject body)throws Exception{
        if(!enabled()||!BuildConfig.ANCHOR_API_URL.startsWith("https://"))throw new SecurityException("Unconfigured backend");
        HttpsURLConnection h=(HttpsURLConnection)new URL(BuildConfig.ANCHOR_API_URL.replaceAll("/+$","")+"/v1/"+action).openConnection();
        try{h.setConnectTimeout(12000);h.setReadTimeout(20000);h.setInstanceFollowRedirects(false);h.setRequestMethod("POST");h.setRequestProperty("Authorization","Bearer "+id);h.setRequestProperty("Content-Type","application/json");h.setDoOutput(true);try(java.io.OutputStream out=h.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}
            int code=h.getResponseCode();if(code!=200){if(code==409)throw new ApiFailure("Not active: the payment may be pending or on hold, the subscription expired, or it belongs to another Anchor account.");if(code==429)throw new ApiFailure("Too many requests. Please try again later.");if(code==403)throw new ApiFailure("Verify your email or sign in again before continuing.");throw new ApiFailure("Purchase service returned an error. Try again later.");}
            try(InputStream in=h.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>32768)throw new SecurityException("Oversized response");out.write(b,0,n);}return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));}
        }finally{h.disconnect();}
    }
}
