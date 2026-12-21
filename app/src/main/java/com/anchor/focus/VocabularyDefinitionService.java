package com.anchor.focus;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.net.ConnectivityManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeoutException;

/** Saved notebook entries are checked by the caller. Only dictionary misses and phrases need AI. */
final class VocabularyDefinitionService {
    interface Callback { void done(Result result); }
    static final class Meaning {
        final String meaning, example;
        Meaning(String meaning, String example) { this.meaning = meaning; this.example = example; }
    }
    private static final ExecutorService EXEC = Executors.newFixedThreadPool(4);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    // Accessed on the main thread. Multiple open notebooks can share the same outstanding request.
    private static final Map<String, Request> pending = new HashMap<>();
    private static VocabularyStore persistent;
    private static volatile long resumeAiAt;
    private static volatile Result serviceIssue;
    private VocabularyDefinitionService() {}
    /** Small, curated instant dictionary. The online service handles terms absent from this list. */
    private static final Map<String,Meaning> LOCAL=makeLocal();
    private static Map<String,Meaning> makeLocal(){
        Map<String,Meaning> d=new HashMap<>();
        String[][] words={
            {"carpe diem","Seize the day; make the most of the present."},
            {"prudent","Careful and sensible about future consequences."},
            {"ensnare","To trap or catch someone or something."},
            {"formidable","Inspiring respect or fear through strength or difficulty."},
            {"enunciate","To pronounce words clearly and distinctly."},
            {"splendid","Excellent, impressive or very beautiful."},
            {"dreadful","Extremely bad, unpleasant or frightening."},
            {"mangled","Severely damaged or distorted."},
            {"persuasive","Good at convincing others to believe or act."},
            {"whilst","While; during the time that."},
            {"divination","An attempt to discover hidden or future events."},
            {"woolly","Made of wool; or vague and unclear."},
            {"runes","Ancient characters, often used as symbols or letters."},
            {"dementor","A fictional creature in the Harry Potter stories that drains happiness."},
            {"linger","To stay or continue longer than expected."},
            {"nocturnal","Active or occurring at night."},
            {"enshrine","To preserve or protect as something important."},
            {"quidditch","A fictional sport played on flying broomsticks."},
            {"severus","A Latin name meaning stern or serious."},
            {"fanciful","Imaginative but not necessarily realistic."},
            {"vermin","Small animals considered harmful pests."},
            {"persnickety","Very particular or fussy about small details."},
            {"rudimentary","Basic, simple or not fully developed."},
            {"serendipity","Finding something valuable without looking for it."},
            {"ubiquitous","Present or found almost everywhere."},
            {"ephemeral","Lasting for a very short time."},
            {"meticulous","Showing extreme care and attention to detail."},
            {"resilient","Able to recover quickly from difficulties."},
            {"lucid","Clear and easy to understand."},
            {"tenacious","Persistent and unwilling to give up."},
            {"arduous","Demanding great effort; difficult and tiring."},
            {"eloquent","Fluent, expressive and persuasive in speech or writing."},
            {"nuance","A small but meaningful difference in meaning or tone."},
            {"ambiguous","Open to more than one interpretation."},
            {"concise","Expressing much in few words."},
            {"coherent","Logical, consistent and easy to follow."},
            {"articulate","Able to express ideas clearly."},
            {"pragmatic","Focused on practical results."},
            {"diligent","Careful, steady and hardworking."},
            {"vivid","Producing a clear, powerful mental image."},
            {"astute","Quick to understand and judge accurately."},
            {"feasible","Possible and practical to achieve."},
            {"scrutinize","To examine closely and carefully."},
            {"mitigate","To reduce the severity or harmful effect of something."},
            {"optimize","To make something as effective as possible."},
            {"profound","Very deep, important or insightful."},
            {"paradox","A statement or situation that seems contradictory but may be true."},
            {"hypothesis","A proposed explanation that can be tested."},
            {"empirical","Based on observation or experience."},
            {"inference","A conclusion reached from evidence and reasoning."},
            {"perseverance","Continued effort despite difficulty."},
            {"carpe noctem","Seize the night; a playful variation of carpe diem."},
            {"in a nutshell","In very few words; briefly."},
            {"break the ice","To make people feel more comfortable socially."},
            {"once in a blue moon","Very rarely."},
            {"off you go","A friendly way to tell someone to begin or leave."},
            {"mandrake","A plant with a forked root, associated with folklore."},
            {"carpe","Seize or pluck (Latin imperative)."},
            {"demure","Reserved, modest or shy in manner."},
            {"melancholy","A quiet, lasting sadness."},
            {"quintessential","The most typical or perfect example of something."},
            {"revere","To feel deep respect or admiration for someone."},
            {"intricate","Very detailed or complicated."},
            {"magnanimous","Generous, especially toward someone less powerful."},
            {"oblivious","Unaware of what is happening nearby."},
            {"eloquence","Fluent and persuasive expression."},
            {"maverick","A person who acts independently of a group."},
            {"candid","Honest, direct and open."}
        };
        for(String[] w:words)d.put(w[0],new Meaning(w[1],""));
        return Collections.unmodifiableMap(d);
    }
    static Meaning offline(String term){return LOCAL.get(term.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," "));}

    static final class Result {
        final String meaning, context, example, tone, source, status;
        private Result(String meaning,String context,String example,String tone,String source,String status) {
            this.meaning=meaning; this.context=context; this.example=example; this.tone=tone; this.source=source; this.status=status;
        }
        static Result defined(String meaning,String context,String example,String tone,String source) {
            return new Result(meaning,context,example,tone,source,"verified");
        }
        static Result error(String message) { return new Result(message,"","","","","unknown"); }
        static Result needsContext() {
            return new Result("Add the sentence where you saw this expression to identify its meaning.","","","","","needs_context");
        }
        boolean success() { return "verified".equals(status); }
    }

    static void lookup(Context context,VocabularyStore.Entry entry,Callback cb) {
        String normalized=entry.term.trim().toLowerCase(Locale.ROOT);
        // Keep contextual answers and initialisms distinct from bare lowercase words.
        String key=(isInitialism(entry.term)?entry.term:normalized)+"\u0000"+entry.usage;
        boolean dictionaryOnly=VocabularyStore.FREE_PENDING.equals(entry.status);
        String pendingKey=(dictionaryOnly?"dictionary":"full")+"\u0000"+key;
        Request request=pending.get(pendingKey);
        if(request!=null){request.callbacks.add(cb);return;}
        new Request(context.getApplicationContext(),key,pendingKey,entry,dictionaryOnly,cb).start();
    }
    private static synchronized VocabularyStore cache(Context context){
        if(persistent==null)persistent=new VocabularyStore(context.getApplicationContext());
        return persistent;
    }
    static Result saved(VocabularyStore.Entry e){
        return Result.defined(e.meaning,e.context,e.example,e.tone,e.source);
    }
    static boolean isInitialism(String term) {
        return term.length()>1 && term.length()<=5 && term.matches("[A-Z]+");
    }

    private static final class Request {
        final Context context;
        final String key,pendingKey,term,usage,requestId;
        final boolean dictionaryOnly;
        final ArrayList<Callback> callbacks=new ArrayList<>();
        final Runnable timeout=()->finish(Result.error("Lookup timed out. Check your connection and retry."));
        Future<?> work;
        volatile boolean finished;
        Request(Context context,String key,String pendingKey,VocabularyStore.Entry entry,boolean dictionaryOnly,Callback cb) {
            this.context=context;this.key=key;this.pendingKey=pendingKey;this.dictionaryOnly=dictionaryOnly;
            term=entry.term;usage=entry.usage;requestId=entry.requestId();
            callbacks.add(cb);
        }
        void start() {
            pending.put(pendingKey,this);
            UI.postDelayed(timeout,30000);
            work=EXEC.submit(()->{
                Result result;
                try { result=resolve(); }
                catch(java.net.SocketTimeoutException e){result=Result.error("The connection timed out. Please retry.");}
                catch(Exception e){result=Result.error("Lookup unavailable. Check your connection and retry.");}
                final Result answer=result;
                UI.post(()->finish(answer));
            });
        }
        void finish(Result result) {
            if(finished)return;
            finished=true;
            UI.removeCallbacks(timeout);
            pending.remove(pendingKey);
            if(work!=null)work.cancel(true);
            for(Callback cb:callbacks)cb.done(result);
            callbacks.clear();
        }
        Result resolve() throws Exception {
            VocabularyStore store=cache(context);
            VocabularyStore.Entry savedEntry=store.savedDefinition(term,usage);
            if(savedEntry!=null)return saved(savedEntry);
            VocabularyStore.Entry previous=store.cachedLookup(term,usage);
            if(previous!=null)return saved(previous);
            Result local=OfflineDictionary.lookup(context,term,usage);
            if(local!=null)return local;
            if(usage.isEmpty() && !isInitialism(term)){
                Meaning legacy=offline(term);
                if(legacy!=null)return Result.defined(legacy.meaning,"",legacy.example,"","Anchor offline dictionary");
            }
            String keyTerm=OfflineDictionary.key(term);
            boolean needsSpelling=usage.isEmpty() && ("aquistic".equals(keyTerm)||"spit bowling".equals(keyTerm));
            boolean connected=true;
            try{ConnectivityManager network=(ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
                if(network!=null)connected=network.getActiveNetwork()!=null;
            }catch(SecurityException unavailable){ /* Let the dictionary request check connectivity. */ }
            if(connected) {
                String word=term.toLowerCase(Locale.ROOT);
                // A free dictionary can also recognize a phrase or abbreviation. Keep original case
                // for abbreviations so e.g. US does not silently acquire the sense of "us".
                String headword=isInitialism(term)?term:word;
                for(int attempt=0;attempt<3 && !finished;attempt++){
                    try {
                        Result found=dictionary(headword,usage);
                        if(found!=null)return found;
                        break;
                    } catch(TransientDictionaryError temporary) {
                        // Only replay an idempotent GET after an explicit transient server error.
                        if(attempt<2)Thread.sleep(180L << attempt);
                    } catch(IOException | org.json.JSONException unavailable) { break; }
                }
            }
            if(needsSpelling){
                String message="spit bowling".equals(keyTerm)?"No verified entry for this spelling. Did you mean “spitballing”? Add the original sentence to clarify.":
                        "No verified entry for “Aquistic”. Check the spelling or add the original sentence.";
                return new Result(message,"","","","","needs_context");
            }
            if(dictionaryOnly)return Result.error("Saved without a dictionary definition. Tap Retry to look up this entry with AI.");
            Result blocked=dailyPause(context);
            if(blocked!=null)return blocked;
            if(!connected)return Result.error("Saved. No matching offline meaning. Connect and tap Retry to look it up.");
            if(android.os.SystemClock.elapsedRealtime()<resumeAiAt && serviceIssue!=null)return serviceIssue;
            if(!BuildConfig.VOCAB_AI_ENABLED)return Result.error("No dictionary result. AI is unavailable in this build.");
            for(int attempt=0;attempt<2 && !finished;attempt++){
                String token;
                try { token=VocabularyAuth.token(context,attempt!=0); }
                catch(TimeoutException e){return Result.error("Vocabulary sign-in timed out. Please retry.");}
                catch(Exception e){return Result.error("Vocabulary sign-in failed. Check your connection and retry.");}
                if(finished||Thread.currentThread().isInterrupted())break;
                try { return ai(context,term,usage,requestId,token); }
                catch(Unauthorized e){
                    if(attempt!=0)return Result.error("The server could not verify your vocabulary session.");
                }
            }
            return Result.error("Lookup timed out. Please retry.");
        }
    }

    private static final class TransientDictionaryError extends IOException {}
    static Result dictionary(String word) throws Exception {return dictionary(word,"");}
    static Result dictionary(String word,String usage) throws Exception {
        URL url = new URL("https://api.dictionaryapi.dev/api/v2/entries/en/" + URLEncoder.encode(word, "UTF-8").replace("+", "%20"));
        HttpURLConnection c = (HttpURLConnection)url.openConnection();
        try {
            c.setConnectTimeout(2500);
            c.setReadTimeout(3500);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", "AnchorVocabulary/46.0 (Android dictionary lookup)");
            c.setRequestProperty("Accept", "application/json");
            int status=c.getResponseCode();
            if(status==502||status==503||status==504)throw new TransientDictionaryError();
            if(status!=200)return null;
            JSONArray entries = new JSONArray(read(c.getInputStream(), 512 * 1024));
            java.util.Set<String> clues=OfflineDictionary.keywords(usage);clues.removeAll(OfflineDictionary.keywords(word));
            java.util.Set<String> meanings=new java.util.HashSet<>();
            Result first=null,best=null;int highest=0;boolean tied=false;
            for (int i = 0; i < entries.length(); i++) {
                JSONObject entry = entries.optJSONObject(i);
                if(entry!=null && isInitialism(word) && !word.equals(string(entry,"word")))continue;
                JSONArray groups = entry == null ? null : entry.optJSONArray("meanings");
                if (groups == null) continue;
                JSONObject license=entry.optJSONObject("license");
                String licenseUrl=license==null?"":string(license,"url").replaceAll("/+$","");
                String licenseName;
                if(licenseUrl.equals("https://creativecommons.org/licenses/by-sa/3.0"))licenseName="CC BY-SA 3.0";
                else if(licenseUrl.equals("https://creativecommons.org/licenses/by-sa/4.0"))licenseName="CC BY-SA 4.0";
                else continue;
                JSONArray sources=entry.optJSONArray("sourceUrls");
                String page=sources==null?"":sources.optString(0,"");
                if(!page.startsWith("https://en.wiktionary.org/wiki/"))continue;
                String credit="English dictionary · Wiktionary · "+licenseName+"\n"+page;
                for (int j = 0; j < groups.length(); j++) {
                    JSONObject group = groups.optJSONObject(j);
                    JSONArray defs = group == null ? null : group.optJSONArray("definitions");
                    if (defs == null) continue;
                    for (int k = 0; k < defs.length(); k++) {
                        JSONObject def = defs.optJSONObject(k);
                        if (def == null) continue;
                        String meaning = firstSentence(string(def, "definition"));
                        if (meaning.isEmpty()) continue;
                        String pos = string(group, "partOfSpeech");
                        // Online examples do not distinguish third-party quotations from editor-written examples.
                        Result candidate=Result.defined(pos.isEmpty()?meaning:pos+" · "+meaning,"","","",credit);
                        if(usage.isEmpty())return candidate;
                        if(!meanings.add(meaning))continue;
                        if(first==null)first=candidate;
                        java.util.Set<String> matched=OfflineDictionary.keywords(meaning);
                        matched.retainAll(clues);
                        if(matched.size()>highest){highest=matched.size();best=candidate;tied=false;}
                        else if(matched.size()==highest)tied=true;
                    }
                }
            }
            if(meanings.size()==1)return first;
            return highest>0&&!tied?best:null;
        } finally { c.disconnect(); }
    }

    private static String firstSentence(String definition) {
        if (definition.length() <= 160) return definition;
        BreakIterator sentences = BreakIterator.getSentenceInstance(Locale.ENGLISH);
        sentences.setText(definition);
        int end = sentences.next();
        return end == BreakIterator.DONE ? definition : definition.substring(0, end).trim();
    }

    private static String string(JSONObject object, String field) {
        Object value = object.opt(field);
        return value instanceof String ? ((String)value).trim() : "";
    }

    private static final class Unauthorized extends IOException {}
    private static Result ai(Context context,String term, String usage, String requestId, String token) throws Exception {
        URL url = new URL(BuildConfig.ANCHOR_API_URL.replaceAll("/+$", "") + "/v1/define");
        HttpURLConnection c = (HttpURLConnection)url.openConnection();
        try {
            c.setConnectTimeout(4000);
            c.setReadTimeout(17500);
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod("POST");
            c.setRequestProperty("Authorization", "Bearer " + token);
            c.setRequestProperty("Content-Type", "application/json");
            c.setDoOutput(true);
            JSONObject body=new JSONObject().put("term",term).put("requestId",requestId);
            if(!usage.isEmpty())body.put("usage",usage);
            byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
            c.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            int status = c.getResponseCode();
            if (status == 401) throw new Unauthorized();
            if(status!=200){
                Result result=failure(context,c,status);
                if((status==429||status==503) && !ACCOUNT_DAILY.equals(result.meaning) && !SERVICE_DAILY.equals(result.meaning))
                    pauseAi(result,status,c.getHeaderField("Retry-After"));
                return result;
            }
            JSONObject answer = new JSONObject(read(c.getInputStream(), 8192));
            String meaning = string(answer, "meaning");
            return meaning.isEmpty() ? Result.error("The AI service returned no definition.") :
                    Result.defined(meaning,string(answer,"context"),string(answer,"example"),string(answer,"tone"),"Anchor AI · generated definition");
        } finally { c.disconnect(); }
    }

    private static synchronized void pauseAi(Result reason,int status,String retryAfter){
        long seconds=status==429?60:15;
        if(retryAfter!=null)try{
            seconds=Math.min(86400,Math.max(1,Long.parseLong(retryAfter)));
        }catch(NumberFormatException ignored){ /* Use the short default for an unrecognized header. */ }
        long until=android.os.SystemClock.elapsedRealtime()+seconds*1000L;
        if(until>=resumeAiAt){serviceIssue=reason;resumeAiAt=until;}
    }

    private static final String ACCOUNT_DAILY="Your daily AI allowance is used. Your entry is saved. Try AI again after 00:00 UTC.";
    private static final String SERVICE_DAILY="The service's daily AI allowance is used. Your entry is saved. Try AI again after 00:00 UTC.";
    private static android.content.SharedPreferences quotaPrefs(Context c){return c.getSharedPreferences("anchor_vocabulary_ai_budget",Context.MODE_PRIVATE);}
    static Result recordDailyPause(Context c,boolean global){
        long now=System.currentTimeMillis();
        long midnight=now-now%86400000L+86400000L;
        quotaPrefs(c).edit().putLong(global?"global":"user-"+VocabularyAuth.accountId(c),midnight).commit();
        return Result.error(global?SERVICE_DAILY:ACCOUNT_DAILY);
    }
    /**
     * A user's explicit Retry may re-ask the server about a remembered daily pause, at most once per
     * ten minutes. The server rejects an exhausted allowance before any paid generation, so this costs
     * nothing, and it recovers promptly if the limit was raised or the stored pause was stale.
     */
    static void userRetry(Context c){
        android.content.SharedPreferences prefs=quotaPrefs(c);
        long now=System.currentTimeMillis();
        if(now-prefs.getLong("recheck_at",0)<10*60*1000L)return;
        prefs.edit().putLong("recheck_at",now).remove("global").remove("user-"+VocabularyAuth.accountId(c)).apply();
    }
    static Result dailyPause(Context c){
        long now=System.currentTimeMillis();
        android.content.SharedPreferences prefs=quotaPrefs(c);
        if(prefs.getLong("global",0)>now)return Result.error(SERVICE_DAILY);
        if(prefs.contains("user-"+VocabularyAuth.accountId(c)) && prefs.getLong("user-"+VocabularyAuth.accountId(c),0)>now)return Result.error(ACCOUNT_DAILY);
        return null;
    }
    private static Result failure(Context context,HttpURLConnection c,int status) {
        String code="",message="";
        InputStream error=c.getErrorStream();
        if(error!=null)try{
            JSONObject details=new JSONObject(read(error,8192));
            code=string(details,"code");message=string(details,"error");
        }catch(Exception ignored){ /* Cloud Run can return HTML on transport failures. */ }
        if(status==422)return Result.needsContext();
        if(status==403)return Result.error("Access to the vocabulary service was denied.");
        if(status==429){
            if("global_daily_limit".equals(code))return recordDailyPause(context,true);
            if("daily_limit".equals(code)||message.toLowerCase(Locale.ROOT).contains("daily"))
                return recordDailyPause(context,false);
            if("service_busy".equals(code))return Result.error("The AI service is busy. Your entry is saved. Retry shortly.");
            return Result.error("AI requests are arriving too quickly. Your entry is saved. Retry in a minute.");
        }
        if(status==409)return Result.error("This lookup was already sent. Retry for a fresh definition.");
        if(status==400)return Result.error("Check the word or the length of its usage sentence.");
        switch(code){
            case "provider_credentials": return Result.error("AI definitions are offline: the AI provider rejected Anchor's service key. Your entry is saved and the offline dictionary still works. This is not your daily allowance.");
            case "provider_not_configured": return Result.error("AI definitions are not set up on Anchor's server yet. Your entry is saved and the offline dictionary still works.");
            case "provider_quota": return Result.error("The AI provider has reached its quota or billing limit. Your entry is saved.");
            case "provider_access": return Result.error("The vocabulary service cannot access its AI model.");
            case "provider_busy": return Result.error("The AI provider is busy. Retry in a minute.");
            case "auth_unavailable": return Result.error("Vocabulary sign-in verification is temporarily unavailable.");
            case "quota_store": return Result.error("The vocabulary service cannot check its usage limits. Retry later.");
            default:
                if(status==504)return Result.error("The AI provider timed out. Please retry.");
                if(status==500)return Result.error("The vocabulary server could not finish the lookup. Please retry.");
                return Result.error("The AI service is unavailable (HTTP "+status+"). Try again later.");
        }
    }
    private static String read(InputStream stream, int limit) throws IOException {
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (out.size() + n > limit) throw new IOException("Response too large");
                out.write(buffer, 0, n);
            }
            return out.toString("UTF-8");
        }
    }
}
