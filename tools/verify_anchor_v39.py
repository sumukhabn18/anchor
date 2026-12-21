from pathlib import Path
import xml.etree.ElementTree as ET
r=Path(__file__).resolve().parents[1];s=r/'app/src/main/java/com/anchor/focus';read=lambda n:(s/n).read_text(encoding='utf-8')
u=read('UsageReader.java');t=read('UsageTimeline.java');g=read('FocusGuardService.java');m=read('MainActivity.java');v=read('FocusTrendsView.java')
checks={
 'no expanded aggregate bucket reads': 'queryAndAggregateUsageStats' not in u and 'queryUsageStats(' not in u and 'queryEvents(' in u,
 'calendar boundaries and clipping': 'Calendar.DAY_OF_MONTH' in u and 'Math.min(end,b[i+1])-Math.max(start,b[i])' in t,
 'missing history reported': 'day.available?-1' in m and 'if(!d.available)continue' in t,
 'separate social durations': 'day.instagram' in m and 'day.youtube' in m,
 'interactive chart': 'onTouchEvent' in v and 'listener.changed(i)' in v,
 'single dashboard tabs': 'String[] names={"Focus","Screen","Social"}' in m,
 'fresh foreground visits': 'mindfulGate.transition(pkg)' in g and 'eventKeys.add(key)' in g,
 'no timer bypass on paused focus': 'if (TaskStore.isFocusing(this)) {hide();return;}' not in g,
 'explicit elapsed-time continue check': 'mindfulGate.grant(pkg,android.os.SystemClock.elapsedRealtime())' in g,
 'select installed apps': 'UsageReader.installed(this)' in m,
 'guard status exposed': 'FocusGuardService.mindfulHealthy(this)' in m,
 'payment exemptions': 'FocusGuardPolicy.protectedPackage(pkg)' in g and 'isHomeLauncher(pkg)' in g,
 'no accessibility': 'BIND_ACCESSIBILITY_SERVICE' not in (r/'app/src/main/AndroidManifest.xml').read_text(),
 'correct package version': (int(__import__('re').search(r'versionCode (\d+)',(r/'app/build.gradle').read_text()).group(1))>=47) and "applicationId 'com.anchor.focus'" in (r/'app/build.gradle').read_text(),
}
for k,x in checks.items():print(('PASS' if x else 'FAIL'),k)
assert all(checks.values())
for f in (r/'app/src/main').rglob('*.xml'):ET.parse(f)
print('PASS',len(checks),'v39 source contracts + XML syntax')
