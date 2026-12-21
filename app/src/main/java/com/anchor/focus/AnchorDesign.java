package com.anchor.focus;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * Anchor "Tidewater" design system: the single source for colour, type, spacing, radius and motion.
 *
 * Day: warm paper, deep-ink text, sea-glass actions. Night: deep-sea navy (never pure black).
 * One action colour (sea glass), one warm accent (brass) used sparingly for emphasis, one alert colour.
 * Headings use a serif display face; everything functional uses the system sans for legibility.
 */
final class AnchorDesign {
    private AnchorDesign() {}

    static final String PREFS = "anchor_design_v1", KEY_APPEARANCE = "appearance";
    static final int SYSTEM = 0, LIGHT = 1, DARK = 2;

    /** A resolved palette. Field names describe roles, not hues, so screens never pick raw colours. */
    static final class Palette {
        final boolean dark;
        final int bg, bgDeep, surface, raised, line, text, muted, soft, accent, onAccent, accentSoft, warm, alert, info;
        Palette(boolean dark, int bg, int bgDeep, int surface, int raised, int line, int text, int muted, int soft,
                int accent, int onAccent, int accentSoft, int warm, int alert, int info) {
            this.dark = dark; this.bg = bg; this.bgDeep = bgDeep; this.surface = surface; this.raised = raised; this.line = line;
            this.text = text; this.muted = muted; this.soft = soft; this.accent = accent; this.onAccent = onAccent;
            this.accentSoft = accentSoft; this.warm = warm; this.alert = alert; this.info = info;
        }
    }

    // Contrast checked against bg/surface: text >= 12:1, muted >= 5.5:1, accent-on-bg >= 4.5:1 for both palettes.
    static final Palette DAY = new Palette(false,
            0xFFF4EFE6, 0xFFE9E1D3, 0xFFFFFCF6, 0xFFF0E9DC, 0xFFDCD2C1,
            0xFF14232B, 0xFF4E5E63, 0xFF7A878A,
            0xFF1F6F66, 0xFFFFFFFF, 0xFFD6EAE4, 0xFF9A6418, 0xFFB3412F, 0xFF2E5E8C);
    // Night is Anchor's original (v46) dark green look, kept by user preference: deep teal-black, mint accent, gold.
    static final Palette NIGHT = new Palette(true,
            0xFF0A1014, 0xFF060B0E, 0xFF152027, 0xFF1C2A30, 0xFF293C42,
            0xFFEAF6EF, 0xFF94AAA5, 0xFF718B88,
            0xFF9BEFBC, 0xFF0A1014, 0xFF1F3A33, 0xFFF8CE88, 0xFFF4A29E, 0xFFA8D5F5);
    /** The original panels had a soft top-lit gradient; night surfaces keep it. */
    static int[] nightGradient(int fill) {
        if (fill == 0xFF152027) return new int[]{0xFF1A3038, 0xFF111E28};
        if (fill == 0xFF1C2A30) return new int[]{0xFF274048, 0xFF1B3037};
        return null;
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
    static int appearance(Context c) { return prefs(c).getInt(KEY_APPEARANCE, DARK); } // dark green is the default look
    static void setAppearance(Context c, int mode) { prefs(c).edit().putInt(KEY_APPEARANCE, mode).apply(); }
    static String appearanceLabel(int mode) { return mode == LIGHT ? "Light" : mode == DARK ? "Dark" : "Match system"; }

    /** An animated scene theme is designed for night skies, so choosing one implies the night palette. */
    static boolean isDark(Context c) {
        if (AnchorThemeView.current(c) >= 0) return true;
        int mode = appearance(c);
        if (mode == LIGHT) return false;
        if (mode == DARK) return true;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
    static Palette palette(Context c) { return NIGHT; } // v47 restore: Anchor keeps its original dark green identity

    // Type scale (sp). Display uses serif; the rest sans.
    static final int DISPLAY = 34, TITLE = 24, HEADLINE = 19, BODY = 15, LABEL = 13, CAPTION = 12, OVERLINE = 11;
    static Typeface display() { return Typeface.create("sans-serif", Typeface.NORMAL); } // original Anchor titles are sans-serif
    static Typeface medium() { return Typeface.create("sans-serif-medium", Typeface.NORMAL); }
    static Typeface regular() { return Typeface.create("sans-serif", Typeface.NORMAL); }

    // Spacing (dp) on a 4dp grid, and three radii only.
    static final int S1 = 4, S2 = 8, S3 = 12, S4 = 16, S5 = 20, S6 = 24, S8 = 32;
    static final int R_SMALL = 12, R_MEDIUM = 18, R_LARGE = 26;

    // Motion (ms). Short for feedback, medium for layout, long only for celebrations.
    static final int M_QUICK = 120, M_STANDARD = 240, M_EMPHASIS = 420;

    static int alpha(int color, float a) { return (Math.round(a * 255) << 24) | (color & 0x00FFFFFF); }

    /**
     * Static Tidewater backdrop: a soft vertical gradient and three faint contour lines, drawn once per size.
     * No animation loop, so it costs nothing while the screen is idle.
     */
    static final class Backdrop extends View {
        private final Paint fill = new Paint(), lines = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private Palette p;
        Backdrop(Context c) { super(c); lines.setStyle(Paint.Style.STROKE); setPalette(palette(c)); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void setPalette(Palette palette) { p = palette; shade(getHeight()); invalidate(); }
        private void shade(int h) { if (h > 0) fill.setShader(new LinearGradient(0, 0, 0, h, p.bg, p.bgDeep, Shader.TileMode.CLAMP)); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { shade(h); }
        @Override protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            canvas.drawRect(0, 0, w, h, fill);
            float density = getResources().getDisplayMetrics().density;
            lines.setStrokeWidth(density);
            for (int i = 0; i < 3; i++) {
                lines.setColor(alpha(p.accent, p.dark ? .06f - i * .015f : .08f - i * .02f));
                float base = h * (.70f + i * .085f), amp = density * (14 + i * 6);
                path.reset();
                path.moveTo(0, base);
                for (int x = 0; x <= w; x += Math.max(1, w / 24)) {
                    double t = x / (double) w * Math.PI * 2;
                    path.lineTo(x, base + (float) (Math.sin(t * 1.4 + i) * amp + Math.sin(t * 3.1 + i * 2) * amp * .35));
                }
                canvas.drawPath(path, lines);
            }
        }
    }
}
