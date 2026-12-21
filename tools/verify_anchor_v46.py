#!/usr/bin/env python3
"""Static integration assertions. This is NOT an Android/Cloud Run integration test."""
from pathlib import Path
root=Path(__file__).resolve().parents[1]
app=root/'app/src/main/java/com/anchor/focus'
read=lambda f:(app/f).read_text(encoding='utf-8')
srv=(root/'backend/server.mjs').read_text(encoding='utf-8')
lex=(root/'backend/lexicon.mjs').read_text(encoding='utf-8')
android=read('VocabularyDefinitionService.java')
auth=read('VocabularyAuth.java')
ui=read('VocabularyActivity.java')
store=read('VocabularyStore.java')
gradle=(root/'app/build.gradle').read_text()
docker=(root/'backend/Dockerfile').read_text()
checks={
 'v46 Android version':(int(__import__('re').search(r'versionCode (\d+)',gradle).group(1))>=47) and "versionName '" in gradle,
 'vocabulary AI independent of paid features':"buildConfigField 'boolean', 'VOCAB_AI_ENABLED'" in gradle and 'Commerce.enabled()' not in android,
 'never ship provider secrets in APK':'OPENAI_API_KEY' not in android and 'ANCHOR_GEMINI_API_KEY' not in android and 'OPENAI_API_KEY' not in gradle,
 'AI backend over HTTPS':'https://' in gradle and '/v1/define' in android and 'Bearer ' in android,
 'anonymous Firebase identity': 'signInAnonymously()' in auth and 'anchor-vocabulary' in auth,
 'anonymous lookup permitted but purchases still require email':"if(req.url==='/v1/define')" in srv and srv.index("const definition=await defineTerm") < srv.index("if(user.email_verified!==true)"),
 'backend does not need Play signing keys in vocab mode':"'vocab'" in srv and "mode==='api'?parseSigningKey" in srv,
 'OpenAI structured output supported': 'json_schema' in lex and 'https://api.openai.com/v1/responses' in lex,
 'Gemini still an alternative provider':'generativelanguage.googleapis.com' in lex,
 'AI handles phrases':'termPrompt(term, usage)' in lex and 'defineTerm' in srv,
 'Docker image ships lexicon':'lexicon.mjs' in docker,
 'offline cache maintained':'store.savedDefinition(word,entry.usage)' in ui and 'store.cachedLookup(term,usage)' in android and 'static Meaning offline' in android,
 'failed lookups can be retried':'markPending' in store and 'private void retry(' in ui,
 'Enter remains on notebook':'entryEditor.setOnEditorActionListener' in ui and 'submitTerm(term);' in ui,
 'existing app ID unchanged':"applicationId 'com.anchor.focus'" in gradle,
 'PDF export remains available':'VocabularyPdf.export(' in ui,
}
for k,v in checks.items():print(('PASS' if v else 'FAIL')+': '+k)
assert all(checks.values())
print('PASS: v46 vocabulary static checks (%s)'%len(checks))
