Anchor v33 â€” RESTORABLE SOURCE BACKUP

This archive was created from the actual local Android project; it is NOT an APK.
Keep the exact original Android signing keystore (outside this ZIP) to install future updates.
The private signing key, passwords, local.properties, generated build outputs, and
user data stored privately inside your installed Android app are NOT included.

To restore:
1. Extract the ZIP to a new directory. It contains one Anchor/ project folder.
2. Install Android Studio SDK and JDK 17 (as required by this project).
3. Set JAVA_HOME and ANDROID_HOME, restore local.properties only if necessary.
4. Run .\gradlew.bat assembleDebug first.
5. For an update APK, use the project's original signing script and the SAME keystore.
6. Before distributing, verify UI, Focus / alarms / UPI, and graphics on a real phone.

Do not commit signing keys or passwords to GitHub. Do not uninstall your working
app before confirming update signing compatibility and backing up on-device data.