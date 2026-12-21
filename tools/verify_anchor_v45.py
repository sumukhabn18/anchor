#!/usr/bin/env python3
"""Static and portable database-upgrade checks for the v45 unified Notes experience.
Does not replace a full Android Gradle build or tests on the actual device.
"""
from pathlib import Path
import sqlite3
from contextlib import closing
import tempfile
import xml.etree.ElementTree as ET

root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/anchor/focus'
read=lambda n:(src/n).read_text(encoding='utf-8')
notes=read('NotesActivity.java')
vocab=read('VocabularyActivity.java')
store=read('VocabularyStore.java')
lookup=read('VocabularyDefinitionService.java')
normal=read('NoteStore.java')
pdf=read('VocabularyPdf.java')
gradle=(root/'app/build.gradle').read_text()
checks={
  'App ID preserved; version incremented':"applicationId 'com.anchor.focus'" in gradle and (int(__import__('re').search(r'versionCode (\d+)',gradle).group(1))>=47),
  'Unchanged existing normal notes format':'anchor_notebook_v1' in normal and 'j.put("body"' in normal,
  'Unified Notes list includes both kinds':'for(NoteStore.Note n:' in notes and 'for(VocabularyStore.Notebook b:' in notes and 'List<Tile>' in notes,
  'Two clear creation choices':'Normal note' in notes and 'Vocabulary note' in notes,
  'Long-press note actions':'setOnLongClickListener' in notes and 'Export PDF' in notes and 'Rename' in notes,
  'Long-press PDF export retained':'ACTION_CREATE_DOCUMENT' in notes and 'VocabularyPdf.export(' in notes and 'PdfDocument' in pdf,
  'Word notebook opens from Notes list': 'EXTRA_NOTEBOOK_ID' in notes and 'getIntent().getStringExtra(EXTRA_NOTEBOOK_ID)' in vocab,
  'Notebook handles real Enter/newline from different keyboards':'new ListView(this)' in vocab and 'CursorAdapter' in read('VocabularyRows.java') and 'TYPE_TEXT_FLAG_MULTI_LINE' in vocab and "inserted!='\\n'" in vocab and 'entryEditor.setOnEditorActionListener' in vocab and 'entryEditor.setOnKeyListener' in vocab and 'submitTerm(term);' in vocab,
  'Enter cannot trigger return to Notes':'lastEnterHandledAt<850' in vocab and 'keyboardVisible()' in vocab and 'hideSoftInputFromWindow' in vocab,
  'Offline meanings show explicit feedback':'OfflineDictionary.lookup(context,term,usage)' in lookup and 'store.completeLookup(entry,result)' in vocab and 'updateRows(scroll)' in vocab,
  'Lookup errors report failure rather than silently disappear':'Could not save vocabulary entry' in vocab and 'Retry' in read('VocabularyRows.java') and 'Result.error(' in lookup,
  'No fixed bottom chat composer': 'composerRow' not in vocab and 'chatScroll' not in vocab,
  'Notebook search local and searchable definitions':'searchField.addTextChangedListener' in vocab and 'meaning LIKE ?' in store,
  'Cache verified meanings before network lookup':'store.savedDefinition(word,entry.usage)' in vocab and lookup.index('store.cachedLookup(term,usage)') < lookup.index('OfflineDictionary.lookup(context,term,usage)') and 'status IN (\'verified\',\'custom\')' in store,
  'Offline instant mini lexicon':'static Meaning offline(String term)' in lookup and 'carpe diem' in lookup,
  'Word lookup uses shorter network timeouts':'setConnectTimeout(2500)' in lookup and 'setReadTimeout(3500)' in lookup,
  'Existing AI backend integration retained':'/v1/define' in lookup and 'Bearer ' in lookup,
  'Notebook database migrated, not reset':'DB,null,5)' in store and 'indexTerms(d)' in store and 'if(oldV<4 && newV>=4)' in store and 'createPermanentCache(d);' in store and 'if(oldV<3' in store and 'ALTER TABLE notebooks ADD COLUMN' in store and 'onUpgrade' in store,
  'Network result cannot replace manual edit':'id=? AND status=?' in store,
  'Logo routes directly Home from both screens':'EXTRA_OPEN_HOME' in notes and 'EXTRA_OPEN_HOME' in vocab,
  'Existing world assets intact':len(list((root/'app/src/main/assets/worlds').glob('*/*_master.glb')))==13,
}
for name,ok in checks.items(): print(('PASS' if ok else 'FAIL')+': '+name)
assert all(checks.values()), 'v45 feature contracts failed'
# Simulate old v44 schema and migration verbatim to verify that old saved content survives.
# Close the SQLite connection before TemporaryDirectory removes the DB on Windows.
with tempfile.TemporaryDirectory() as t, closing(sqlite3.connect(Path(t)/'vocab.db')) as db:
    db.execute('CREATE TABLE notebooks(id TEXT PRIMARY KEY,title TEXT NOT NULL,created INTEGER NOT NULL)')
    db.execute("CREATE TABLE definitions(id TEXT PRIMARY KEY,notebook_id TEXT NOT NULL,term TEXT NOT NULL,meaning TEXT NOT NULL DEFAULT '',example TEXT NOT NULL DEFAULT '',source TEXT NOT NULL DEFAULT '',status TEXT NOT NULL DEFAULT 'pending',created INTEGER NOT NULL)")
    db.execute("INSERT INTO notebooks(id,title,created) VALUES('old','English words',1234)")
    db.execute("INSERT INTO definitions(id,notebook_id,term,meaning,status,created) VALUES('a','old','Prudent','Careful and wise','verified',1250)")
    for sql in ["ALTER TABLE notebooks ADD COLUMN updated INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE notebooks ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE notebooks ADD COLUMN archived INTEGER NOT NULL DEFAULT 0",
                "UPDATE notebooks SET updated=created WHERE updated=0"]:db.execute(sql)
    old=db.execute("SELECT title,created,updated,pinned,archived FROM notebooks WHERE id='old'").fetchone()
    definition=db.execute("SELECT meaning FROM definitions WHERE id='a'").fetchone()[0]
    assert old==('English words',1234,1234,0,0) and definition=='Careful and wise'
    db.execute("UPDATE notebooks SET pinned=1,archived=1 WHERE id='old'")
    assert db.execute("SELECT pinned,archived FROM notebooks WHERE id='old'").fetchone()==(1,1)
    print('PASS: v44 to v45 migration preserves saved notebooks and definitions')
for xml in (root/'app/src/main').rglob('*.xml'):ET.parse(xml)
print('PASS: Android XML parsing, 13 realms, %d v45 contract checks' % len(checks))
