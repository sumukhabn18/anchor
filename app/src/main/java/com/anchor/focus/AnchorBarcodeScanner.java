package com.anchor.focus;

import android.app.Activity;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

/** Optional Google Play services scanner; fails visibly and never silently dismisses an alarm. */
final class AnchorBarcodeScanner {
    interface Callback { void scanned(String raw); void unavailable(String reason); }
    static void scan(Activity activity, Callback cb) {
        try {
            GmsBarcodeScanning.getClient(activity).startScan()
                .addOnSuccessListener(code -> {
                    String raw = code.getRawValue();
                    if (raw != null && !raw.isEmpty()) cb.scanned(raw);
                    else cb.unavailable("The code contained no readable value.");
                })
                .addOnFailureListener(ex -> cb.unavailable("Scanner unavailable: " + ex.getMessage()));
        } catch (Exception ex) { cb.unavailable("Scanner unavailable on this phone."); }
    }
}
