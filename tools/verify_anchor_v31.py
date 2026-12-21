"""v32 Focus + native renderer source-level regression checks (not phone tests)."""
from pathlib import Path
r=Path(__file__).resolve().parents[1]
src=r/'app/src/main/java/com/anchor/focus'
read=lambda n:(src/n).read_text(encoding='utf-8')
gradle=(r/'app/build.gradle').read_text()
service=read('FocusGuardService.java')
usage=read('UsageReader.java')
ui=read('MainActivity.java')
world=read('RealmFilamentView.java')
checks={
    'version 32 + unchanged package identity': (int(__import__('re').search(r'versionCode (\d+)',gradle).group(1))>=47) and "applicationId 'com.anchor.focus'" in gradle,
    'guard redirects Home immediately after overlay': 'requestHome();\n            scheduledRetry' in service,
    'blocked app hidden with opaque shield': 'shield.setBackgroundColor(0xFF07141C)' in service,
    'compact warning at bottom': 'Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL' in service,
    'guard remains active while timer runs': 'return START_STICKY' in service,
    'payments never intentionally overlaid': 'FocusGuardPolicy.protectedPackage(pkg)' in service,
    'no Accessibility service': 'BIND_ACCESSIBILITY_SERVICE' not in (r/'app/src/main/AndroidManifest.xml').read_text(),
    'UPI payment package exemptions': all(x in read('FocusGuardPolicy.java') for x in ('com.phonepe.app','net.one97.paytm','in.org.npci.upiapp')),
    'usage stats offers time not reel views': 'instagramYouTubeMinutesBetween' in usage and 'Social time includes all Instagram and YouTube activity' in ui,
    'missing reels counts shown as unavailable': 'Individual Reels / Shorts counts unavailable' in ui,
    'Filament util JNI initialized before manipulator': world.index('System.loadLibrary("filament-utils-jni")') < world.index('new Manipulator.Builder()'),
    'widget starts blocking service': 'FocusGuardService.start(context)' in read('WidgetActions.java'),
    'previous focus alarm banner retained': 'showNextAlarmBanner' in read('WakeAlarmsActivity.java'),
}
for k,v in checks.items():print(('PASS' if v else 'FAIL'),k)
if not all(checks.values()):raise SystemExit(1)
print(f'PASS {len(checks)} v32 regression checks')
