package com.anchor.focus;

import java.util.Locale;
import java.util.Set;

/** Conservative, local-only app protection rules for the Usage Access focus guard.
 * These protections are applied even if old saved settings include a payment app. */
public final class FocusGuardPolicy {
    private FocusGuardPolicy() {}

    /** Always protect payments, settings, emergency services and system UI.
     * Users should leave any additional banking apps unchecked. */
    public static boolean protectedPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return true;
        String p = pkg.toLowerCase(Locale.ROOT);
        if (p.equals("android") || (p.startsWith("com.android.") && !p.equals("com.android.chrome")) ||
            p.startsWith("com.google.android.packageinstaller") ||
            p.startsWith("com.google.android.permissioncontroller") ||
            p.equals("com.google.android.apps.nexuslauncher") ||
            p.equals("com.sec.android.app.launcher") ||
            p.equals("com.miui.home") ||
            p.equals("com.anchor.focus") ||
            p.equals("com.anchor.focus.studio18")) return true;
        switch (p) {
            case "com.google.android.apps.nbu.paisa.user": // GPay India
            case "com.google.android.apps.walletnfcrel": // Wallet
            case "com.phonepe.app":
            case "net.one97.paytm":
            case "in.org.npci.upiapp":
            case "in.amazon.mshop.android.shopping":
            case "com.amazon.mshop.android.shopping":
            case "com.mobikwik_new":
            case "com.freecharge.android":
            case "com.axis.mobile":
            case "com.sbi.lotusintouch":
            case "com.google.android.dialer":
            case "com.google.android.apps.messaging":
            case "com.samsung.android.dialer":
            case "com.huawei.contacts":
                return true;
            default: return false;
        }
    }

    public static boolean shouldInterrupt(String pkg, boolean focusActive,
            Set<String> selected, boolean limitExceeded, boolean temporaryAllowance) {
        return focusActive && !temporaryAllowance && !protectedPackage(pkg) &&
            ((selected != null && selected.contains(pkg)) || limitExceeded);
    }
}
