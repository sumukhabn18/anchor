package com.anchor.focus;

import android.graphics.Typeface;

/** Page colours for each living scene, and the serif used for headings. */
final class ScenePalette {
    final int page, card, ink, muted, strong, onStrong, panel, heading; private final int[] fills;
    private ScenePalette(int page, int card, int ink, int muted, int strong, int onStrong, int panel, int heading, int... fills) {
        this.page = page; this.card = card; this.ink = ink; this.muted = muted; this.strong = strong; this.onStrong = onStrong; this.panel = panel; this.heading = heading; this.fills = fills;
    }
    private static final int[] PASTEL = {0xFFF3BCAD, 0xFFF3C08C, 0xFFCFBDEB, 0xFFB5D3EC, 0xFFBEDDAE, 0xFFF1DC98}, DUSK = {0xFF70424E, 0xFF75502F, 0xFF4B437C, 0xFF2D567A, 0xFF2C6250, 0xFF6A5C2B};
    private static final ScenePalette[] ALL = {
        new ScenePalette(0xFFDFEAD2, 0xFFF6F4E4, 0xFF1C2B21, 0xFF546253, 0xFF1F3A2A, 0xFFF6F4E4, 0xFF1D3529, 0xFF17324A, PASTEL),
        new ScenePalette(0xFFF4E3CF, 0xFFFCF4E8, 0xFF33231B, 0xFF725B4C, 0xFF45291E, 0xFFFCF4E8, 0xFF16324D, 0xFFFFFFFF, PASTEL),
        new ScenePalette(0xFFF5DFE9, 0xFFFDF3F7, 0xFF35182A, 0xFF755468, 0xFF6B1D47, 0xFFFDF3F7, 0xFF43183A, 0xFFFFFFFF, PASTEL),
        new ScenePalette(0xFF0A1420, 0xFF182936, 0xFFEAF6EF, 0xFFA4B8B6, 0xFF9BEFBC, 0xFF0B1A17, 0xFF152733, 0xFFFFFFFF, DUSK)};
    static ScenePalette of(int scene) { return ALL[scene]; }
    boolean dark() { return page == 0xFF0A1420; }
    int fill(int index) { return fills[index % fills.length]; }
    /** The system serif, narrowed: an editorial heading without shipping a font file. */
    static void serif(android.widget.TextView t) { t.setTypeface(Typeface.create("serif", Typeface.NORMAL)); t.setTextScaleX(.86f); t.setLetterSpacing(-.02f); }
}
