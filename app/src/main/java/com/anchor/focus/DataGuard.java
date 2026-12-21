package com.anchor.focus;

import android.content.SharedPreferences;

/**
 * Keeps the first unreadable copy of a stored value before normal saving can overwrite it.
 * Copies live beside the original as {@code <key>_recovery_copy} and are never deleted automatically.
 */
final class DataGuard {
    private DataGuard() {}
    static void preserve(SharedPreferences prefs, String key, String raw, String what) {
        if (raw == null || prefs.contains(key + "_recovery_copy")) return;
        prefs.edit().putString(key + "_recovery_copy", raw).putLong(key + "_recovery_at", System.currentTimeMillis()).apply();
        android.util.Log.w("Anchor", "Damaged " + what + " preserved for recovery");
    }
    /** True if a CSV of numbers is genuinely all zeros (a real empty state, not a parse failure). */
    static boolean zeroCsv(String raw) { return raw != null && raw.matches("[0,\s]*"); }
    static boolean allZero(int[] values) { for (int v : values) if (v != 0) return false; return true; }
}
