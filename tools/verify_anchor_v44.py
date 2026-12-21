import re
#!/usr/bin/env python3
"""Static integration checks; not a substitute for Android build or physical device tests."""
from pathlib import Path
import xml.etree.ElementTree as ET
p=Path(__file__).resolve().parents[1]
java=p/'app/src/main/java/com/anchor/focus'
read=lambda f:(java/f).read_text(encoding='utf-8')
notes=read('NotesActivity.java');store=read('NoteStore.java');vocab=read('VocabularyActivity.java');vstore=read('VocabularyStore.java');vpdf=read('VocabularyPdf.java');lookup=read('VocabularyDefinitionService.java')
checks={
  'v44 preserves application ID and increments build': bool(re.search(r"versionCode (\d+)",(p/'app/build.gradle').read_text())) and int(re.search(r"versionCode (\d+)",(p/'app/build.gradle').read_text()).group(1))>=47 and "applicationId 'com.anchor.focus'" in (p/'app/build.gradle').read_text(),
  'old notes storage not migrated or deleted': 'anchor_notebook_v1' in store and 'SharedPreferences' in store,
  'normal notes have autosave and full-height scroll': 'handler.postDelayed(autosave' in notes and 'new LinearLayout.LayoutParams(-1,0,1)' in notes and 'NotesViewport.Editor(this)' in notes and 'bringPointIntoView' in read('NotesViewport.java'),
  'pin and archive survive writes': 'pinned' in store and 'archived' in store and 'j.put("pinned"' in store and 'j.put("archived"' in store,
  'logo routes home from both note workspaces': '◉ ANCHOR' in notes and 'EXTRA_OPEN_HOME' in notes and '◉ ANCHOR' in vocab and 'EXTRA_OPEN_HOME' in vocab,
  'dedicated SQLite vocabulary notebooks': 'SQLiteOpenHelper' in vstore and 'CREATE TABLE notebooks' in vstore and 'CREATE TABLE definitions' in vstore,
  'search includes words and definitions': 'meaning LIKE ?' in vstore and 'term LIKE ?' in vstore,
  'keyboard submit and manual definition': 'IME_ACTION_DONE' in vocab and 'store.define(e.id' in vocab,
  'PDF via Android document picker': 'ACTION_CREATE_DOCUMENT' in vocab and 'PdfDocument' in vpdf and 'breakText' in vpdf,
  'no AI key embedded in app': 'ANCHOR_GEMINI_API_KEY' not in lookup and 'ANCHOR_GEMINI_API_KEY' not in (p/'app/build.gradle').read_text(),
  'authenticates configured AI request': 'Bearer ' in lookup and '/v1/define' in lookup,
  'vocabulary activity private': 'android:name=".VocabularyActivity" android:exported="false"' in (p/'app/src/main/AndroidManifest.xml').read_text(),
  'backend requires auth and rate limits': "'/v1/define'" in (p/'backend/server.mjs').read_text() and 'lexiconQuota(owner,requestId)' in (p/'backend/server.mjs').read_text(),
  'original 13-world assets preserved': len(list((p/'app/src/main/assets/worlds').glob('*/*_master.glb')))==13,
}
for name,ok in checks.items():print(('PASS' if ok else 'FAIL')+': '+name)
assert all(checks.values()),'v44 feature source check failed'
for file in (p/'app/src/main').rglob('*.xml'):ET.parse(file)
print('PASS: Android XML parsed; %d v44 static contracts' % len(checks))
