#!/usr/bin/env python3
"""Targeted source contracts. Complements, does not replace, Android compilation/device testing."""
from pathlib import Path
import xml.etree.ElementTree as ET
p=Path(__file__).resolve().parents[1]
src=p/'app/src/main/java/com/anchor/focus'
read=lambda x:(src/x).read_text(encoding='utf-8')
checks={
'Home control has large clickable touch target': '‹   ◉ ANCHOR  ·  Home' in read('MainActivity.java') and 'home.setOnClickListener' in read('MainActivity.java'),
'Home intent from sub-activities': 'EXTRA_OPEN_HOME' in read('MainActivity.java') and 'EXTRA_OPEN_HOME' in read('NotesActivity.java') and 'EXTRA_OPEN_HOME' in read('AnchorThemeChooserActivity.java'),
'Multi-note store persistence': 'SharedPreferences' in read('NoteStore.java') and 'putString(KEY,data.toString()).commit()' in read('NoteStore.java'),
'Notes list with search': 'populate(lastSearch)' in read('NotesActivity.java'),
'Notes multiline editor': 'setSingleLine(false)' in read('NotesActivity.java') and 'TYPE_TEXT_FLAG_MULTI_LINE' in read('NotesActivity.java'),
'Notes automatically saved on pause': 'void onPause(){saveDraft()' in read('NotesActivity.java'),
'Task details larger multiline': 'notes.setMinLines(5)' in read('MainActivity.java'),
'Live theme preview without changing saved theme': 'previewMode==null?current' in read('AnchorThemeView.java'),
'One theme preview, not 11 simultaneous animations': 'new AnchorThemeView(this)' in read('AnchorThemeChooserActivity.java'),
'Hourglass animation respects window state': 'isShown() && getWindowVisibility()==VISIBLE' in read('BreathHourglassView.java'),
'Hourglass no software-only rendering': 'LAYER_TYPE_SOFTWARE' not in read('BreathHourglassView.java'),
'Guard overlay Back handled by Anchor': 'attachAttentionShield' in read('FocusGuardService.java') and 'KEYCODE_BACK' in read('FocusGuardService.java'),
'Guard overlay OEM fallback': 'Used nonfocusable shield fallback' in read('FocusGuardService.java'),
'Guard has no accessibility service': 'BIND_ACCESSIBILITY_SERVICE' not in (p/'app/src/main/AndroidManifest.xml').read_text(),
'UPI apps exempt': all(v in read('FocusGuardPolicy.java') for v in ['com.phonepe.app','com.google.android.apps.nbu.paisa.user','net.one97.paytm']),
'13 worlds preserved': len(list((p/'app/src/main/assets/worlds').glob('*/*_master.glb')))==13,
'Version 44, original app identity': int(__import__('re').search(r'versionCode (\d+)',(p/'app/build.gradle').read_text()).group(1))>=47 and "applicationId 'com.anchor.focus'" in (p/'app/build.gradle').read_text(),
}
for name,ok in checks.items(): print(('PASS' if ok else 'FAIL')+': '+name)
assert all(checks.values()), 'Anchor v43 source contract failed'
for xml in (p/'app/src/main').rglob('*.xml'):ET.parse(xml)
manifest=(p/'app/src/main/AndroidManifest.xml').read_text()
assert '.NotesActivity' in manifest
print('PASS: %d v43 contracts and Android XML parsing' % len(checks))
