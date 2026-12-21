"""Anchor v30 targeted regression tests (source-level, NOT Android device simulation)."""
from pathlib import Path
r=Path(__file__).resolve().parents[1]
src=r/'app/src/main/java/com/anchor/focus'
read=lambda name:(src/name).read_text(encoding='utf-8')
gradle=(r/'app/build.gradle').read_text(encoding='utf-8')
widget=read('WidgetActions.java')
service=read('FocusGuardService.java')
alarm=read('WakeAlarmsActivity.java')
policy=read('FocusGuardPolicy.java')
world=read('RealmFilamentView.java')
checks={
  'version 30 same application identity': (int(__import__('re').search(r'versionCode (\d+)',gradle).group(1))>=47) and "applicationId 'com.anchor.focus'" in gradle,
  'widget start launches guard': widget.count('FocusGuardService.start(context)')>=2,
  'widget pause stops guard': 'FocusGuardService.stop(context)' in widget,
  'guard checks selected apps': 'TaskStore.blocked(this)' in service,
  'foreground service persisted': 'return START_STICKY' in service,
  'no Accessibility declaration': 'BIND_ACCESSIBILITY_SERVICE' not in (r/'app/src/main/AndroidManifest.xml').read_text(),
  'UPI exemption retained': all(x in policy for x in ['com.phonepe.app','in.org.npci.upiapp','net.one97.paytm']),
  'WhatsApp not blanket-exempted': 'case "com.whatsapp"' not in policy,
  'banner persists five seconds': 'bannerHandler.postDelayed' in alarm and '},5000)' in alarm,
  'banner shows remaining hours': '"Alarm rings in "' in alarm and 'showNextAlarmBanner' in alarm,
  'renderer OpenGL and auto fallback': 'Engine.Backend.OPENGL' in world and 'engine=Engine.create()' in world,
  'renderer retry is available': 'retryGraphics()' in world,
}
for k,v in checks.items():print(('PASS' if v else 'FAIL'),k)
assert all(checks.values())
print('PASS 12 v30 focused source checks')
