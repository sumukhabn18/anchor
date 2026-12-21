# What changed in Anchor Studio 16

**Home:** a 2 × 2 portal launcher (Tasks, Focus, World, Alarms) replaces the huge scrollable dashboard; only the animated aurora/particle backdrop remains. A Settings gear is in the top-right corner. Home has no bottom navigation duplication; the other screens retain simple navigation.

**Focus:** task selection, session timer, pause/stop and an optional expandable insights panel. Removed independent timer, notification permissions and unrelated operations from the daily path.

**Alarms:** dedicated tab with quick create/enable/next alarm and direct Timer/Stopwatch link. The alarm editor is button-based, not nine visible spinners; basic settings and seven repeat-day selectors are shown first. Snooze caps, optional wake checks, gentle volume ramp and camera/QR references are under Advanced.

**Alarm safety:** full-screen intent is requested only if permitted on the device; a high-importance notification exposes Solve / Dismiss and Stop Alarm. The ringing screen has both a top STOP action and a visible emergency Stop button lower down. The alarm tab and widget expose a Stop action while ringing. After save, a short confirmation shows the time remaining. Newly created alarms start at normal volume by default; ramping is opt-in. An inaccessible alarm is automatically silenced after five minutes as a safety backstop.

**Widgets:** scrollable task and alarm collections and focus/timer widgets are retained with cleaner labeling. Widgets use native Android RemoteViews and Chronometer; continuous 3D animation in launcher widgets is not implemented because it is not supported robustly across launchers.

**World:** original existing OpenGL fantasy island, interactive items, biomes, rivers, mountains, castles and progression economy retained, with no new paid assets or synthetic size padding.

**Build:** source-only project with direct Gradle Windows scripts and GitHub CI. Uses Android SDK 36, Java 17, Gradle 8.11.1, AGP 8.10.1. Debug package is separate from old Anchor builds.

**Still mandatory:** Android Gradle build and real-device alarm tests before distribution.
