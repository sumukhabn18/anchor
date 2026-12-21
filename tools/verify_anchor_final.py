#!/usr/bin/env python3
"""Offline source, UI and resource contract checks for Anchor.

This does NOT replace an Android Gradle build or locked-screen device testing.
"""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parent.parent
src=root/'app/src/main/java/com/anchor/focus'
res=root/'app/src/main/res'
errors=[]
def read(name): return (src/name).read_text(encoding='utf-8')
def check(description,condition):
    if not condition: errors.append(description)
main=read('MainActivity.java')
alarm=read('WakeAlarmsActivity.java')
ring=read('WakeRingingActivity.java')
service=read('WakeAlarmService.java')
widget=read('AlarmWidget.java')
schedule=read('WakeAlarmScheduler.java')
world=read('LivingWorldView.java')
gradle=(root/'app/build.gradle').read_text()
for phrase in ['private void today()', 'private void focus()', 'private void alarms()',
               'private void settings()', 'new PortalIconView(this,target)',
               'if(tab==0)return;', 'new AmbientMotionView(this)']:
    check('Missing streamlined navigation: '+phrase, phrase in main)
check('Home should have four portals', 'String[] titles={"Tasks","Focus","World","Alarms"}' in main)
check('Ringing alarm must launch challenge from alarms tab', 'WakeAlarmService.requestStop(this)' not in main and 'OPEN WAKE-UP CHALLENGE' in main)
check('Timer must be in alarms tab', '"◷  Timer & stopwatch' in main)
check('Timer must not appear in focus mode', 'SEPARATE TIMER & STOPWATCH' not in main)
check('Optional insights toggle missing', 'showFocusInsights' in main)
check('Unnecessary header illustrations still active','AnchorHeroView art=new AnchorHeroView' not in main)
check('Alarm editor still uses dropdown Spinners','new Spinner(this)' not in alarm)
check('Advanced alarm options not collapsible','advanced.setVisibility(View.GONE)' in alarm)
check('Alarm countdown confirmation missing','"Alarm scheduled · rings in "' in alarm)
check('Ringing screen must not expose emergency stop','STOP ALARM (EMERGENCY)' not in ring and 'stopTop=' not in ring)
check('Colour tile answer mode missing','buildColorChoices()' in ring and 'COLORS[k].equals(expected)' in ring)
check('No alarm diagnostic log','AlarmEvents.report(this)' in main)
check('Alarm time calculation not isolated',(src/'AlarmTimeMath.java').exists())
check('Answer validation not isolated',(src/'AlarmChallengeRules.java').exists())
check('No world GPU error handling','setRenderErrorListener' in read('LivingWorldActivity.java'))
check('No live next alarm countdown','alarm_widget_countdown' in widget)
check('Too many actions on the alarm landing screen','Test ringing screen and stop button' not in alarm)
check('Locked-screen alarm attributes missing','setShowWhenLocked(true)' in ring and 'setTurnScreenOn(true)' in ring)
check('Alarm notification must open challenge','OPEN CHALLENGE' in service)
check('Alarm notification must not contain a STOP action','addAction(android.R.drawable.ic_menu_close_clear_cancel' not in service)
check('Alarm stop action does not stop audio/vibration','stopSound(); activeId = ""' in service)
check('Alarm full-screen intent permission not checked','canUseFullScreenIntent()' in service)
check('Alarm stop fallback missing','static void requestStop(Context c)' in service)
stop=read('WakeAlarmStopReceiver.java')
check('Service must retain bounded safe shutdown',
    'handler.postDelayed(timeout, 5L * 60L * 1000L)' in service)
check('Emergency Stop cannot depend on starting a new foreground service',
    'c.stopService(new Intent(c,WakeAlarmService.class))' in service)
check('Stop receiver must be registered in manifest',
    '.WakeAlarmStopReceiver' in (root/'app/src/main/AndroidManifest.xml').read_text(encoding='utf-8'))
check('Stop receiver action not protected', 'ACTION_STOP.equals(intent.getAction())' in stop)
check('Colour answer tiles should be constructed exactly once per question',ring.count('buildColorChoices();')==1)
check('Alarm save must report real scheduler result', 'boolean scheduled=WakeAlarmStore.put(this,value)' in alarm)
check('Alarm challenge must be launchable from home widget', 'WakeAlarmService.challengeIntent(c)' in widget)
check('Home kinetic portal missing',(src/'PortalIconView.java').exists())
check('App-opening PIN still present',not (src/'PinGateActivity.java').exists() and 'PinGateActivity' not in read('AnchorApplication.java') and 'Change app PIN' not in read('MainActivity.java'))
check('PIN must not block ringing activity','a instanceof WakeRingingActivity' in read('AnchorApplication.java'))
check('Full-screen challenge missing','FLAG_FULLSCREEN' in ring)
check('World renderer must cap automatic draw cadence', 'frameHandler.postDelayed(this,isShown()?33L:250L)' in world)
check('Alarm widget must offer SOLVE rather than STOP','WakeAlarmService.isRinging(c)' in widget and 'ringing(c,id)' in widget and 'stop(c,id)' not in widget)
check('Precise alarm clock missing','setAlarmClock(' in schedule)
check('World 3D interaction missing','onTouchEvent(' in world)
check('World is no longer retained','new WorldBurstView' in read('LivingWorldActivity.java'))
check('Six bundled original alarm tones missing',all((res/'raw'/f'alarm_{n}.ogg').exists() for n in ('aurora','beacon','crystal','dawn','pulse','riverbell')))
import re as _re
_vc=_re.search(r'versionCode (\d+)',gradle)
check('Gradle version incorrect',bool(_vc) and int(_vc.group(1))>=47)
check('Side-by-side install not configured',"applicationIdSuffix '.studio18'" in gradle)
check('Release shrinking missing','minifyEnabled true' in gradle and 'shrinkResources true' in gradle)
manifest_source=(root/'app/src/main/AndroidManifest.xml').read_text(encoding='utf-8')
guard=(src/'FocusGuardService.java').read_text(encoding='utf-8')
policy=(src/'FocusGuardPolicy.java').read_text(encoding='utf-8')
check('App blocker must not request Accessibility', 'BIND_ACCESSIBILITY_SERVICE' not in manifest_source and '.FocusAccessibilityService' not in manifest_source)
check('Opt-in overlay permission missing','android.permission.SYSTEM_ALERT_WINDOW' in manifest_source)
check('Usage Access permission missing','android.permission.PACKAGE_USAGE_STATS' in manifest_source)
check('Foreground service permission missing','android.permission.FOREGROUND_SERVICE_SPECIAL_USE' in manifest_source)
check('Focus guard service must be registered','android:name=".FocusGuardService"' in manifest_source)
check('Payment applications must be exempt', all(x in policy for x in ('com.google.android.apps.nbu.paisa.user','com.phonepe.app','net.one97.paytm','in.org.npci.upiapp')))
check('Blocking guard not linked to Focus time','TaskStore.isBlocking' in guard)
check('App blocking must be excluded from payment apps','FocusGuardPolicy.protectedPackage(pkg)' in guard)
check('Emergency pause missing','TaskStore.pauseFocus' in guard)
check('Focus guard starts from timer','FocusGuardService.start(this)' in main)
check('Legacy information-only goals still present','GOAL  ›' not in main)
for file in (res).rglob('*.xml'):
    try:ET.parse(file)
    except Exception as exc:errors.append('Invalid Android resource '+str(file)+': '+str(exc))
try:ET.parse(root/'app/src/main/AndroidManifest.xml')
except Exception as exc:errors.append('Invalid manifest: '+str(exc))
for required in ['widget_all_tasks.xml','widget_focus_timer.xml','widget_alarms.xml','widget_timer.xml']:
    check('Missing widget '+required,(res/'layout'/required).exists())
for required in ['WorldCatalog.java','WorldGameStore.java','TaskStore.java','FocusGuardService.java','WakeAlarmService.java']:
    check('Missing core code '+required,(src/required).exists())
if errors:
    print('FAILED:')
    for e in errors:print(' - '+e)
    sys.exit(1)
print('PASS: Anchor navigation, four portals, dedicated Settings, timer placement')
print('PASS: alarm modes, challenge-only notification, lock-screen flags and safety timeout')
print('PASS: local 3D World, widgets, payment-aware Focus guard, resources and release configuration')
print('NOTE: Android SDK compilation and physical phone alarm behavior remain UNVERIFIED here.')
