package com.anchor.focus;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** On-device privacy policy that works entirely offline, also reachable without Accessibility. */
public final class PrivacyPolicyActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF0A1014);
        getWindow().setNavigationBarColor(0xFF0A1014);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF0A1014);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding=(int)(20*getResources().getDisplayMetrics().density);
        layout.setPadding(padding,padding,padding,padding);
        TextView back = new TextView(this);
        back.setText("‹  Back"); back.setTextSize(17); back.setTextColor(0xFF9BEFBC);
        back.setMinHeight(padding*3); back.setGravity(Gravity.CENTER_VERTICAL);
        back.setOnClickListener(v->finish()); layout.addView(back);
        TextView body = new TextView(this);
        body.setText(readPolicy()); body.setTextSize(16); body.setLineSpacing(5,1.05f);
        body.setTextColor(0xFFEAF6EF); body.setTextIsSelectable(true);
        layout.addView(body);
        scroll.addView(layout); setContentView(scroll);
    }
    private String readPolicy() {
        try (InputStream input=getAssets().open("privacy_policy.txt");
             ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] bytes=new byte[4096];int count;
            while ((count=input.read(bytes))!=-1) out.write(bytes,0,count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch(Exception e) {
            return "Privacy information not available. Please contact the app developer.";
        }
    }
}
