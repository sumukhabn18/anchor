package com.anchor.focus;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

/**
 * Android 13+ notification permission, asked in context and never nagged.
 * Explains first, asks once per reason, and after a refusal offers system settings instead of re-prompting.
 */
final class NotificationAccess {
    static final int REQUEST = 427;
    private static final String PREFS = "anchor_notification_access_v1";
    private NotificationAccess() {}

    static boolean granted(Context c) {
        return Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Asks once for this reason, with an explanation. Silent if granted, or if the user already declined. */
    static void askInContext(Activity a, String reason) {
        if (granted(a) || a.isFinishing()) return;
        android.content.SharedPreferences p = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (p.getBoolean("declined", false) || p.getBoolean("asked_" + reason, false)) return;
        p.edit().putBoolean("asked_" + reason, true).apply();
        new AlertDialog.Builder(a).setTitle("Allow notifications?")
                .setMessage(explanation(reason))
                .setNegativeButton("Not now", (d, w) -> p.edit().putBoolean("declined", true).apply())
                .setPositiveButton("Continue", (d, w) -> request(a)).show();
    }

    /** From an explicit Settings tap: request if Android still allows it, otherwise open system settings. */
    static void requestOrOpenSettings(Activity a) {
        if (granted(a)) { openSettings(a); return; }
        boolean everAsked = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("requested", false);
        if (everAsked && Build.VERSION.SDK_INT >= 33 && !a.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) openSettings(a);
        else request(a);
    }

    private static void request(Activity a) {
        if (Build.VERSION.SDK_INT < 33) return;
        a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("requested", true).apply();
        a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST);
    }

    /** Call from onRequestPermissionsResult. Returns true if it handled the request code. */
    static boolean onResult(Activity a, int code, String[] permissions, int[] results) {
        boolean ours = false;
        for (int i = 0; i < permissions.length; i++) {
            if (!Manifest.permission.POST_NOTIFICATIONS.equals(permissions[i])) continue;
            ours = true;
            if (results.length > i && results[i] == PackageManager.PERMISSION_GRANTED) {
                a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("declined").apply();
                return true;
            }
        }
        if (!ours) return false;
        a.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("declined", true).apply();
        Toast.makeText(a, "Notifications are off. Reminders and timer alerts won't appear; alarms still ring. You can turn them on in Settings.", Toast.LENGTH_LONG).show();
        return true;
    }

    static void openSettings(Context c) {
        try {
            c.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName())
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            Toast.makeText(c, "Open Anchor's notification settings from Android Settings.", Toast.LENGTH_LONG).show();
        }
    }

    static String status(Context c) { return granted(c) ? "On" : "Off · reminders and timer alerts are hidden"; }

    private static String explanation(String reason) {
        switch (reason) {
            case "reminder": return "Anchor uses a notification to remind you about this task at its time. Nothing else is sent.";
            case "focus": return "Anchor shows a quiet notification while Focus runs and tells you when the session ends.";
            case "timer": return "Anchor tells you when your timer finishes, even if the app is closed.";
            default: return "Anchor uses notifications for reminders, Focus and timer alerts.";
        }
    }
}
