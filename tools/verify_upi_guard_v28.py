#!/usr/bin/env python3
"""Static contract checks only. Real Android/UPI behavior is not simulated here."""
from pathlib import Path
import xml.etree.ElementTree as ET
root=Path(__file__).resolve().parents[1]
src=root/'app/src/main/java/com/anchor/focus'
manifest=(root/'app/src/main/AndroidManifest.xml').read_text(encoding='utf-8')
main=(src/'MainActivity.java').read_text(encoding='utf-8')
service=(src/'FocusGuardService.java').read_text(encoding='utf-8')
policy=(src/'FocusGuardPolicy.java').read_text(encoding='utf-8')
gradle=(root/'app/build.gradle').read_text(encoding='utf-8')
checks={
 'Accessibility service absent': 'BIND_ACCESSIBILITY_SERVICE' not in manifest and '.FocusAccessibilityService' not in manifest and not (src/'FocusAccessibilityService.java').exists(),
 'Usage Access declared': 'android.permission.PACKAGE_USAGE_STATS' in manifest,
 'Overlay permission declared': 'android.permission.SYSTEM_ALERT_WINDOW' in manifest,
 'Special-use FGS declared': 'android.permission.FOREGROUND_SERVICE_SPECIAL_USE' in manifest and 'android:foregroundServiceType="specialUse"' in manifest,
 'Focus Guard registered': 'android:name=".FocusGuardService"' in manifest,
 'Saved app block selection retained': 'TaskStore.setBlocked(this,set)' in main,
 'Per-app limits preserved': 'TaskStore.setLimit(this' in main,
 'GOAL-only UX removed': 'GOAL  ›' not in main,
 'Service checks focus time': 'TaskStore.isBlocking' in service,
 'Payment apps never blocked': 'FocusGuardPolicy.protectedPackage(pkg)' in service,
 'Payment quick pause': 'Pause for payment' in service and 'TaskStore.pauseFocus(this)' in service,
 'Focus timer can start guard': 'FocusGuardService.start(this)' in main,
 'Exceptions supported': 'TaskStore.appTemporarilyAllowed' in service,
 'Original alarm challenge remains': (src/'WakeRingingActivity.java').exists(),
 'All worlds preserved': (root/'app/src/main/assets/worlds/infinity/infinity_master.glb').exists(),
 'v29 same app ID': "versionCode 47" in gradle and "applicationId 'com.anchor.focus'" in gradle,
 'No communication access': 'android.permission.BIND_ACCESSIBILITY_SERVICE' not in manifest,
 'Manifest parses': ET.fromstring(manifest) is not None,
}
for k,v in checks.items():print(('PASS' if v else 'FAIL'),k)
assert all(checks.values()),'UPI guard contract failed'
print('PASS',len(checks),'payment-focused source contracts; NOT a real-payment verification')
