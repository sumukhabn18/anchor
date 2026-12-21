package com.anchor.focus;

/** Every realm has a complete, distinct art direction and a physically sensible sky and sun. */
public final class RealmAtmosphereTest {
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    private static double dist(int a, int b) {
        double s = 0; for (int sh = 0; sh <= 16; sh += 8) { double d = ((a >> sh) & 255) - ((b >> sh) & 255); s += d * d; } return Math.sqrt(s);
    }
    public static void main(String[] args) {
        check(RealmAtmosphere.REALMS.length == RealmCatalog.COUNT, "one look per realm");
        for (int r = 0; r < RealmCatalog.COUNT; r++) {
            RealmAtmosphere.Look l = RealmAtmosphere.of(r);
            check(l.palette.length == RealmAtmosphere.CLASSES.length, "palette complete for realm " + r);
            check(l.roughness.length == RealmAtmosphere.CLASSES.length && l.metallic.length == RealmAtmosphere.CLASSES.length, "surfaces complete " + r);
            float[] d = RealmAtmosphere.lightDirection(l, false);
            check(Math.abs(d[0] * d[0] + d[1] * d[1] + d[2] * d[2] - 1) < 1e-4, "unit sun " + r);
            check(d[1] < 0, "daylight comes from above " + r);
            check(RealmAtmosphere.lightDirection(l, true)[1] < 0, "moonlight from above " + r);
            float[] sun = {-d[0], -d[1], -d[2]};
            float[] zen = RealmAtmosphere.sky(l, 0, 1, 0, sun, false), hor = RealmAtmosphere.sky(l, 1, 0.001f, 0, sun, false);
            float zl = zen[0] + zen[1] + zen[2], hl = hor[0] + hor[1] + hor[2];
            check(zl >= 0 && zl <= 3 && hl >= 0 && hl <= 3, "sky in range " + r);
            float[] toward = RealmAtmosphere.sky(l, sun[0], sun[1], sun[2], sun, false);
            check(toward[0] + toward[1] + toward[2] > zl - 1e-3 || sun[1] > .99f, "sun is the brightest point " + r);
            float[] night = RealmAtmosphere.sky(l, 0, 1, 0, sun, true);
            check(night[0] + night[1] + night[2] <= zl + 1e-4, "night sky never brighter " + r);
            for (int q = r + 1; q < RealmCatalog.COUNT; q++) {
                RealmAtmosphere.Look o = RealmAtmosphere.of(q);
                double palette = 0; for (int i = 0; i < l.palette.length; i++) palette += dist(l.palette[i], o.palette[i]);
                check(palette / l.palette.length > 25, "realms " + r + " and " + q + " need distinct materials");
                check(dist(l.zenith, o.zenith) + dist(l.horizon, o.horizon) > 30, "realms " + r + " and " + q + " need distinct skies");
            }
        }
        check(RealmAtmosphere.classOf("jade_moss_stone_dark") == 5, "variant suffix");
        check(RealmAtmosphere.classOf("sakura_white_marble") == 1, "marble");
        check(RealmAtmosphere.classOf("sakura_water_glint") == 6, "glint maps to water");
        check(RealmAtmosphere.classOf("Jade mountain mist") == -1 && RealmAtmosphere.classOf("lotus_regional_glow") == -1, "authored effects untouched");
        check(RealmAtmosphere.shadeOf("x_dark") < 1 && RealmAtmosphere.shadeOf("x_light") > 1, "variants keep contrast");
        java.util.Set<RealmAtmosphere.Particles> kinds = new java.util.HashSet<>();
        for (RealmAtmosphere.Look l : RealmAtmosphere.REALMS) kinds.add(l.particles);
        check(kinds.size() >= 7, "varied ambient motion");
        check(Math.abs(RealmAtmosphere.linear(255) - 1) < 1e-6 && RealmAtmosphere.linear(0) == 0, "sRGB decode");
        System.out.println("RealmAtmosphereTest passed");
    }
}
