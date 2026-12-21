package com.anchor.focus;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.android.billingclient.api.*;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Anchor Plus: a monthly Google Play subscription. Price and terms always come from Play's product details;
 * nothing here hardcodes a charge. Entitlement is decided by the backend and arrives as a signed proof.
 * Existing lifetime Pro owners keep Plus. Core Anchor never needs an account or a network connection.
 */
public final class AnchorProActivity extends Activity {
    private LinearLayout root;
    private TextView state, subscribe;
    private BillingClient billing;
    private ProductDetails details;
    private ProductDetails.SubscriptionOfferDetails offer;
    private String price = "";
    private boolean busy, ready, closed;
    private String notice = "";
    private AnchorDesign.Palette p;

    private int d(float x) { return Math.round(x * getResources().getDisplayMetrics().density); }

    private TextView text(String s, int size, int color, boolean medium) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(medium ? AnchorDesign.medium() : AnchorDesign.regular()); t.setLineSpacing(0, 1.15f); return t;
    }
    private TextView button(String name, boolean primary, Runnable click) {
        TextView v = text(name, AnchorDesign.BODY, primary ? p.onAccent : p.text, true); v.setGravity(Gravity.CENTER); v.setMinHeight(d(52));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(primary ? p.accent : p.surface); bg.setCornerRadius(d(AnchorDesign.R_MEDIUM));
        if (!primary) bg.setStroke(d(1), p.line);
        v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(AnchorDesign.alpha(p.text, .12f)), bg, null));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = d(10); root.addView(v, lp);
        v.setOnClickListener(w -> click.run()); AnchorMotion.touch(v); return v;
    }
    private TextView link(String name, Runnable click) {
        TextView v = text(name, AnchorDesign.LABEL, p.accent, true); v.setGravity(Gravity.CENTER); v.setMinHeight(d(48));
        v.setOnClickListener(w -> click.run()); root.addView(v, new LinearLayout.LayoutParams(-1, -2)); return v;
    }
    private void gap(int h) { View v = new View(this); root.addView(v, new LinearLayout.LayoutParams(1, d(h))); }

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        p = AnchorDesign.palette(this);
        getWindow().setStatusBarColor(p.bg); getWindow().setNavigationBarColor(p.bg);
        if (Build.VERSION.SDK_INT >= 26 && !p.dark)
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll = new ScrollView(this); scroll.setBackgroundColor(p.bg);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(d(22), d(18), d(22), d(40));
        scroll.addView(root); setContentView(scroll);
        // Android 15 draws edge-to-edge for this target SDK: keep content clear of the system bars.
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = Build.VERSION.SDK_INT >= 30 ? insets.getInsets(android.view.WindowInsets.Type.systemBars()).top : insets.getSystemWindowInsetTop();
            int bottom = Build.VERSION.SDK_INT >= 30 ? insets.getInsets(android.view.WindowInsets.Type.systemBars()).bottom : insets.getSystemWindowInsetBottom();
            v.setPadding(0, top, 0, 0); root.setPadding(d(22), d(18), d(22), d(40) + bottom); return insets; });
        draw();
    }

    private void draw() {
        if (closed) return;
        subscribe = null; root.removeAllViews();
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = text("‹  Settings", AnchorDesign.LABEL, p.accent, true); back.setMinHeight(d(48)); back.setGravity(Gravity.CENTER_VERTICAL);
        back.setContentDescription("Close Anchor Plus"); back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(0, -2, 1));
        TextView close = text("Not now", AnchorDesign.LABEL, p.muted, true); close.setMinHeight(d(48)); close.setGravity(Gravity.CENTER_VERTICAL);
        close.setOnClickListener(v -> finish()); top.addView(close);
        root.addView(top); gap(14);

        TextView over = text("ANCHOR PLUS", AnchorDesign.OVERLINE, p.warm, true); over.setLetterSpacing(.16f); root.addView(over); gap(6);
        TextView title = text(Commerce.pro(this) ? "Thank you for\nsupporting Anchor." : "More of the world\nyou are building.", AnchorDesign.DISPLAY, p.text, false);
        title.setTypeface(AnchorDesign.display()); root.addView(title); gap(10);
        root.addView(text("Everything you rely on daily stays free. Plus adds personalisation and helps fund Anchor's development.", AnchorDesign.BODY, p.muted, false));
        gap(22);

        root.addView(compare()); gap(18);

        state = text(Commerce.status(this) + (notice.isEmpty() ? "" : "\n" + notice), AnchorDesign.LABEL, p.accent, true);
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); root.addView(state);

        if (!Commerce.enabled()) {
            gap(8);
            root.addView(text("This development build has Google Play purchases turned off. Subscriptions become available in the Play Store edition once the product is configured.", AnchorDesign.LABEL, p.muted, false));
            footer(); return;
        }
        FirebaseUser u = Commerce.user(this);
        if (u == null) {
            gap(6);
            root.addView(text("An Anchor account links your subscription so it can be verified and restored on a new phone. Your tasks, notes and worlds stay on this device.", AnchorDesign.LABEL, p.muted, false));
            button("Sign in or create account", true, () -> credentials(false));
            button("Reset password", false, () -> credentials(true));
            footer(); return;
        }
        root.addView(text(u.getEmail() == null ? "Signed in" : "Signed in as " + u.getEmail(), AnchorDesign.CAPTION, p.soft, false));
        if (!u.isEmailVerified()) {
            button("Send verification email", true, () -> u.sendEmailVerification().addOnCompleteListener(t -> say(t.isSuccessful() ? "Verification email sent. Check your inbox." : "Unable to send email right now.")));
            button("I have verified my email", false, () -> u.reload().addOnCompleteListener(t -> { if (!t.isSuccessful()) say("Unable to refresh account."); else { draw(); connect(); refresh(); } }));
        } else {
            subscribe = button("Loading price from Google Play…", true, this::purchase); subscribe.setEnabled(false);
            root.addView(disclosure());
            button("Restore purchases", false, this::restore);
            if (Commerce.subscribed(this)) button("Manage subscription", false, this::manage);
            if (Commerce.pro(this)) button("Personal Today line", false, this::customLine);
            if (ready) showOffer();
        }
        gap(10);
        link("Sign out", () -> { endBilling(); Commerce.auth(this).signOut(); Commerce.clear(this); notice = "Signed out. Everything on this phone remains."; draw(); });
        link("Delete online account", this::confirmDelete);
        footer();
    }

    private LinearLayout compare() {
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(d(18), d(16), d(18), d(16));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(p.surface); bg.setCornerRadius(d(AnchorDesign.R_LARGE)); bg.setStroke(d(1), p.line); box.setBackground(bg);
        String[][] rows = {
                {"Tasks, reminders, notes", "Free"},
                {"Alarms, timer, stopwatch", "Free"},
                {"Focus sessions and sound mixing", "Free"},
                {"All 13 worlds and your progress", "Free"},
                {"Offline dictionary · saved vocabulary", "Free"},
                {"Export and restore your data", "Free, always"},
                {"11 animated scene themes", "Plus"},
                {"Extra Sound Studio presets", "Plus"},
                {"Your own line on Today", "Plus"},
        };
        for (String[] r : rows) {
            LinearLayout line = new LinearLayout(this); line.setGravity(Gravity.CENTER_VERTICAL); line.setMinimumHeight(d(40));
            line.addView(text(r[0], AnchorDesign.LABEL, p.text, false), new LinearLayout.LayoutParams(0, -2, 1));
            boolean plus = "Plus".equals(r[1]);
            TextView tag = text(r[1], AnchorDesign.CAPTION, plus ? p.warm : p.accent, true); line.addView(tag);
            line.setContentDescription(r[0] + ": " + r[1]); box.addView(line);
        }
        return box;
    }

    /** Auto-renewal disclosure shown next to the button, using Play's own price string. */
    private TextView disclosure() {
        String shown = price.isEmpty() ? "the price shown by Google Play" : price;
        TextView t = text("Renews every month at " + shown + " until you cancel. Payment is charged to your Google Play account at confirmation. "
                + "Cancel anytime in Google Play → Payments & subscriptions; Plus stays active until the end of the period you paid for.",
                AnchorDesign.CAPTION, p.soft, false);
        t.setPadding(0, d(10), 0, d(4)); return t;
    }

    private void footer() {
        gap(16);
        link("Privacy policy", () -> startActivity(new Intent(this, PrivacyPolicyActivity.class)));
        link("Google Play terms of service", () -> open("https://play.google.com/about/play-terms/"));
    }

    private void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (android.content.ActivityNotFoundException e) { say("No browser available."); }
    }
    private void manage() { open("https://play.google.com/store/account/subscriptions?sku=" + Commerce.SUBSCRIPTION + "&package=" + getPackageName()); }

    private void say(String s) { if (closed) return; notice = s; if (state != null) state.setText(Commerce.status(this) + "\n" + s); }

    private void confirmDelete() {
        new AlertDialog.Builder(this).setTitle("Delete online account?")
                .setMessage("Deletes your Anchor account and its link to Plus. This does not cancel a Google Play subscription: cancel it in Google Play first to stop renewal. Tasks, notes and worlds on this phone are not erased.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (x, y) -> Commerce.request(this, "delete", null, null, (ok, msg) -> {
                    if (closed) return; if (ok) { endBilling(); Commerce.auth(this).signOut(); Commerce.clear(this); } notice = msg; draw(); }))
                .show();
    }

    private void credentials(boolean reset) {
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL); form.setPadding(d(20), 0, d(20), 0);
        EditText email = new EditText(this); email.setHint("Email"); email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS); form.addView(email);
        EditText pw = new EditText(this); pw.setHint("Password (at least 6 characters)"); pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); if (!reset) form.addView(pw);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle(reset ? "Reset password" : "Anchor account").setView(form).setNegativeButton("Cancel", null);
        if (reset) dialog.setPositiveButton("Send", (a, b) -> Commerce.auth(this).sendPasswordResetEmail(email.getText().toString().trim()).addOnCompleteListener(t -> say("If the account exists, a reset email is on its way.")));
        else dialog.setPositiveButton("Sign in", (a, b) -> login(email, pw, false)).setNeutralButton("Create", (a, b) -> login(email, pw, true));
        dialog.show();
    }
    private void login(EditText email, EditText pw, boolean create) {
        String e = email.getText().toString().trim(), pass = pw.getText().toString(); pw.setText("");
        if (e.isEmpty() || pass.length() < 6) { say("Enter a valid email and a password of at least 6 characters."); return; }
        FirebaseAuth a = Commerce.auth(this);
        (create ? a.createUserWithEmailAndPassword(e, pass) : a.signInWithEmailAndPassword(e, pass)).addOnCompleteListener(t -> {
            if (closed) return;
            if (!t.isSuccessful()) { say("Sign-in failed. Check your details or reset your password."); return; }
            Commerce.clear(this); notice = "Signed in."; FirebaseUser u = a.getCurrentUser(); if (create && u != null) u.sendEmailVerification();
            draw(); connect(); refresh();
        });
    }
    private void customLine() {
        EditText e = new EditText(this); e.setSingleLine(true); e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(48)});
        e.setText(Commerce.prefs(this).getString("home_line", ""));
        new AlertDialog.Builder(this).setTitle("Your Today line").setMessage("Leave empty for rotating lines.").setView(e)
                .setPositiveButton("Save", (a, b) -> Commerce.prefs(this).edit().putString("home_line", e.getText().toString().trim()).apply())
                .setNegativeButton("Cancel", null).show();
    }

    @Override protected void onResume() { super.onResume(); connect(); if (ready) restore(); }

    private void endBilling() { if (billing != null) { billing.endConnection(); billing = null; } ready = false; details = null; offer = null; }

    private void connect() {
        FirebaseUser u = Commerce.user(this);
        if (!Commerce.enabled() || u == null || !u.isEmailVerified() || closed || billing != null) return;
        billing = BillingClient.newBuilder(this).setListener((result, purchases) -> {
            if (closed) return;
            int code = result.getResponseCode();
            if (code == BillingClient.BillingResponseCode.OK && purchases != null) handle(purchases);
            else if (code == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) restore();
            else if (code == BillingClient.BillingResponseCode.USER_CANCELED) say("Purchase cancelled. Nothing was charged.");
            else say("Google Play could not complete the purchase. Try Restore purchases.");
        }).enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).enableAutoServiceReconnection().build();
        billing.startConnection(new BillingClientStateListener() {
            public void onBillingSetupFinished(BillingResult result) {
                runOnUiThread(() -> {
                    if (closed) return;
                    ready = result.getResponseCode() == BillingClient.BillingResponseCode.OK;
                    if (ready) { loadOffer(); restore(); }
                    else { say("Google Play billing is unavailable on this device."); endBilling(); }
                });
            }
            public void onBillingServiceDisconnected() { ready = false; }
        });
    }

    private void loadOffer() {
        QueryProductDetailsParams.Product item = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(Commerce.SUBSCRIPTION).setProductType(BillingClient.ProductType.SUBS).build();
        billing.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(Collections.singletonList(item)).build(), (res, list) -> runOnUiThread(() -> {
            if (closed) return;
            details = null; offer = null; price = "";
            if (res.getResponseCode() == BillingClient.BillingResponseCode.OK) {
                for (ProductDetails pd : list.getProductDetailsList()) {
                    if (!Commerce.SUBSCRIPTION.equals(pd.getProductId()) || pd.getSubscriptionOfferDetails() == null) continue;
                    details = pd;
                    // Prefer the base plan (no offer ID) so the disclosed price is the recurring price.
                    for (ProductDetails.SubscriptionOfferDetails o : pd.getSubscriptionOfferDetails()) {
                        if (o.getOfferId() == null) { offer = o; break; }
                    }
                    if (offer == null && !pd.getSubscriptionOfferDetails().isEmpty()) offer = pd.getSubscriptionOfferDetails().get(0);
                    if (offer != null) {
                        List<ProductDetails.PricingPhase> phases = offer.getPricingPhases().getPricingPhaseList();
                        if (!phases.isEmpty()) price = phases.get(phases.size() - 1).getFormattedPrice() + "/month";
                    }
                }
            }
            draw();
        }));
    }
    private void showOffer() {
        if (subscribe == null) return;
        boolean owned = Commerce.pro(this);
        subscribe.setText(owned ? "Plus is active" : offer == null ? "Subscription not available yet" : "Subscribe · " + price);
        subscribe.setEnabled(ready && offer != null && !owned && !busy);
        subscribe.setAlpha(subscribe.isEnabled() || owned ? 1f : .55f);
    }
    private void purchase() {
        FirebaseUser u = Commerce.user(this);
        if (u == null || !u.isEmailVerified() || !ready || offer == null || details == null || busy) return;
        busy = true; showOffer();
        Commerce.request(this, "status", null, null, (ok, msg) -> {
            busy = false; if (closed) return; showOffer();
            if (!ok || Commerce.pro(this) || !ready || billing == null || offer == null || details == null) { say(msg); return; }
            FirebaseUser current = Commerce.user(this); if (current == null || !current.getUid().equals(u.getUid())) return;
            BillingFlowParams.ProductDetailsParams item = BillingFlowParams.ProductDetailsParams.newBuilder()
                    .setProductDetails(details).setOfferToken(offer.getOfferToken()).build();
            BillingResult r = billing.launchBillingFlow(this, BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(Collections.singletonList(item))
                    .setObfuscatedAccountId(EntitlementProof.accountHash(u.getUid())).build());
            if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) say("Google Play could not open checkout.");
        });
    }
    /** Restores both the subscription and any earlier lifetime purchase. */
    private void restore() {
        if (!ready || billing == null || busy) { if (!ready) { connect(); say("Connecting to Google Play…"); } return; }
        FirebaseUser u = Commerce.user(this); if (u == null || !u.isEmailVerified()) return;
        List<Purchase> found = new ArrayList<>();
        billing.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(), (r1, subs) -> {
            if (r1.getResponseCode() == BillingClient.BillingResponseCode.OK) found.addAll(subs);
            billing.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(), (r2, inapp) -> runOnUiThread(() -> {
                if (closed) return;
                if (r2.getResponseCode() == BillingClient.BillingResponseCode.OK) found.addAll(inapp);
                if (r1.getResponseCode() != BillingClient.BillingResponseCode.OK && r2.getResponseCode() != BillingClient.BillingResponseCode.OK) say("Unable to reach Google Play purchases.");
                else handle(found);
            }));
        });
    }
    private void handle(List<Purchase> list) {
        if (busy) return;
        for (Purchase pur : list) {
            boolean sub = pur.getProducts().contains(Commerce.SUBSCRIPTION), life = pur.getProducts().contains(Commerce.PRODUCT);
            if (!sub && !life) continue;
            if (pur.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
                // Acknowledgement happens on the server after verification, never on the client.
                busy = true; showOffer();
                Commerce.request(this, "verify", pur.getPurchaseToken(), sub ? "subs" : "inapp", (ok, msg) -> { if (closed) return; busy = false; notice = msg; draw(); });
                return;
            }
            if (pur.getPurchaseState() == Purchase.PurchaseState.PENDING) { say("Payment pending. Plus starts once Google Play confirms payment."); return; }
        }
        refresh();
    }
    private void refresh() {
        FirebaseUser u = Commerce.user(this); if (u == null || !u.isEmailVerified() || busy) return;
        busy = true;
        Commerce.request(this, "status", null, null, (ok, msg) -> { if (closed) return; busy = false; notice = msg; draw(); });
    }
    @Override protected void onDestroy() { closed = true; if (billing != null) billing.endConnection(); super.onDestroy(); }
}
