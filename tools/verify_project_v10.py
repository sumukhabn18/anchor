#!/usr/bin/env python3
"""Static integrity checker; does not replace Gradle compilation or phone tests."""
from pathlib import Path
import re, sys, xml.etree.ElementTree as ET

root=Path(__file__).resolve().parent.parent
src=root/'app/src/main'
java=list((src/'java').rglob('*.java'))
xml=list((src/'res').rglob('*.xml'))+[src/'AndroidManifest.xml']
fail=[]
android='{http://schemas.android.com/apk/res/android}'
for f in xml:
    try: ET.parse(f)
    except ET.ParseError as e: fail.append(f'Invalid XML {f.relative_to(root)}: {e}')
ids=set()
for f in xml:
    tree=ET.parse(f)
    for node in tree.iter():
        v=node.attrib.get(android+'id','')
        if v.startswith('@+id/'):ids.add(v.rsplit('/',1)[-1])
layouts={f.stem for f in (src/'res/layout').glob('*.xml')}
drawables={f.stem for f in (src/'res/drawable').glob('*.xml')}
resources={'id':ids,'layout':layouts,'drawable':drawables,
           'xml':{f.stem for f in (src/'res/xml').glob('*.xml')}}
combined='\n'.join(f.read_text(encoding='utf-8') for f in java)
for kind,values in resources.items():
    for name in sorted(set(re.findall(r'(?<!\.)R\.'+kind+r'\.([A-Za-z0-9_]+)',combined))):
        if name not in values:fail.append('Missing R.'+kind+'.'+name)
manifest=ET.parse(src/'AndroidManifest.xml').getroot()
app=manifest.find('application')
classes={f.stem for f in java}
for tag in ('activity','service','receiver'):
    for node in app.findall(tag):
        name=node.attrib.get(android+'name','')
        if name.startswith('.') and name[1:] not in classes:
            fail.append('Manifest references missing class '+name)
if (root/'app/build.gradle').read_text().count("applicationId 'com.anchor.focus'") != 1:
    fail.append('Unexpected application ID')
if 'Quick routine templates' in (src/'java/com/anchor/focus/MainActivity.java').read_text(encoding='utf-8'):
    fail.append('Obsolete routine templates still present')
for required in ('RoutinesActivity.java','CoreRules.java','FocusCompletionNotifier.java',
                 'WakeAlarmStore.java','TaskWidgetService.java','FocusGuardService.java'):
    if not (src/'java/com/anchor/focus'/required).exists():fail.append('Missing '+required)
for required in ('widget_all_tasks.xml','widget_focus_timer.xml','widget_alarms.xml','widget_tasks_compact.xml'):
    if required not in {f.name for f in (src/'res/layout').glob('*.xml')}:
        fail.append('Missing widget '+required)
if fail:
    print('FAIL:')
    for line in fail:print(' - '+line)
    sys.exit(1)
print(f'PASS: {len(java)} Java sources, {len(xml)} valid XML files, all R references and manifest components')
