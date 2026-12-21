package com.anchor.focus;

/**
 * The art direction of each realm: sky, sun, haze, drifting particles and a material palette.
 * All thirteen realms share one modular building kit, so identity comes from here: the same "slate roof"
 * becomes glazed jade tiles in Jade Dragon Peaks, terracotta in Sol Dorado and moon-silver in Moonlit Labyrinth.
 * Pure data and math (no Android types), so it is unit-tested on the JVM.
 */
final class RealmAtmosphere {
    enum Particles { NONE, PETALS, DUST, MIST, FIREFLIES, SPARKS, SNOW, LANTERNS, STARS }

    /** Material classes of the shared kit, matched by suffix of the glTF material name. */
    static final String[] CLASSES = {"basalt", "white_marble", "slate_roof", "patina_copper", "wood", "moss_stone",
            "water", "window", "foliage", "sandstone", "gold", "amethyst", "cherry"};

    static final class Look {
        final int zenith, horizon, ground;          // sky gradient and bounce light (sRGB)
        final float sunElevation, sunAzimuth;       // degrees; the realm's signature light angle
        final int sunColor;                         // sRGB
        final float sunStrength, fogDensity;        // relative sun strength 0.7..1.3, fog 0..0.3
        final Particles particles;
        final int[] palette;                        // sRGB per CLASSES entry
        final float[] roughness, metallic;          // per CLASSES entry
        Look(int zenith, int horizon, int ground, float sunElevation, float sunAzimuth, int sunColor, float sunStrength,
             float fogDensity, Particles particles, int[] palette, float[] roughness, float[] metallic) {
            this.zenith = zenith; this.horizon = horizon; this.ground = ground; this.sunElevation = sunElevation;
            this.sunAzimuth = sunAzimuth; this.sunColor = sunColor; this.sunStrength = sunStrength; this.fogDensity = fogDensity;
            this.particles = particles; this.palette = palette; this.roughness = roughness; this.metallic = metallic;
        }
    }

    //                                   basalt  marble  roof    copper  wood    ground  water   window  foliage sand    gold    accent  blossom
    private static final float[] ROUGH = {.86f,   .38f,   .55f,   .42f,   .74f,   .93f,   .07f,   .12f,   .82f,   .88f,   .28f,   .30f,   .70f};
    private static final float[] METAL = {0f,     0f,     .05f,   .75f,   0f,     0f,     0f,     .10f,   0f,     0f,     1f,     .15f,   0f};

    private static Look look(int zenith, int horizon, int ground, float elev, float az, int sun, float strength, float fog,
                             Particles p, int... palette) {
        return new Look(zenith, horizon, ground, elev, az, sun, strength, fog, p, palette, ROUGH, METAL);
    }

    static final Look[] REALMS = {
        // 0 Sakura Sanctuary: soft spring morning, vermilion and dark cedar, pink blossom drifting
        look(0x5A90D2, 0xE9C3C8, 0x6E8F5C, 34, 120, 0xFFF1E0, 1.0f, .06f, Particles.PETALS,
             0x4A4646, 0xF2EEE6, 0x3B4250, 0xB0423A, 0x5A3A2A, 0x5F8A4E, 0x3C7FA0, 0xFFD9A0, 0x4F7F3F, 0xCDBB9A, 0xD9A94A, 0x9E5C8C, 0xF3B6C8),
        // 1 Sol Dorado: high desert noon, terracotta and gold, heat haze dust
        look(0x3E7FD0, 0xF3D7A6, 0xC79A5E, 62, 200, 0xFFF4DA, 1.25f, .05f, Particles.DUST,
             0x8C5A3C, 0xEADBC0, 0xB4552F, 0x3E8F80, 0x6B4428, 0xC49A62, 0x2E8FA3, 0xFFE0A8, 0x7E8B3E, 0xE0B776, 0xF0B42A, 0x2C7A8C, 0xE07A4A),
        // 2 Jade Dragon Peaks: cool mountain mist, glazed jade roofs, grey limestone
        look(0x6F93AE, 0xCBD8D4, 0x50685C, 24, 70, 0xE9F0EC, 0.85f, .14f, Particles.MIST,
             0x5B625F, 0xE4E6DF, 0x2F7A62, 0x8A3B2C, 0x4A3226, 0x4E6D55, 0x497F86, 0xFFE1AE, 0x3F6A4A, 0xB8B39E, 0xC79A3B, 0x8A2F2F, 0xE7C6CE),
        // 3 Chola Mandalam: warm granite temple city, gopuram ochre, lotus-tank water at golden light
        look(0x5E8FC8, 0xF6C98F, 0x9C7A4C, 28, 250, 0xFFDDB0, 1.1f, .07f, Particles.LANTERNS,
             0x6E5E52, 0xEEE2CF, 0xA8642E, 0x3D7D6C, 0x5C3B24, 0x7A8A4E, 0x2F7F7A, 0xFFC981, 0x4E7A3A, 0xCFA46A, 0xE5B02E, 0xB2304A, 0xF0A7B8),
        // 4 Emerald Ziggurat: humid jungle, mossy ruins, green light and fireflies
        look(0x5A9070, 0xD8E6B8, 0x3C5A30, 46, 150, 0xF6F7DA, 0.95f, .16f, Particles.FIREFLIES,
             0x4E5A44, 0xD2D6B8, 0x5C6A3C, 0x3A8A6E, 0x4A3A22, 0x3F6A33, 0x2F7A5E, 0xFFE6A0, 0x2F6A2A, 0xA8A070, 0xC9A23A, 0x2E6E8A, 0xE0B0C0),
        // 5 Lotus City: luminous dawn over sacred water, white and rose, pearl light
        look(0x8FB0E0, 0xF8E0EA, 0x88A0A8, 18, 95, 0xFFE8EE, 0.9f, .10f, Particles.PETALS,
             0x7A7280, 0xFAF5F2, 0xD6A5B5, 0x7FB5A8, 0x6A4A40, 0x8AA88A, 0x5E9FBF, 0xFFE3C2, 0x5E8E6A, 0xE6D2C2, 0xE8C46A, 0xC86A9A, 0xF7B8D2),
        // 6 Arcane Academy: violet twilight, slate and brass, drifting magic sparks
        look(0x2A2F6A, 0xC79ACB, 0x3E3A52, 14, 290, 0xFFD2B8, 0.8f, .09f, Particles.SPARKS,
             0x3A3A4A, 0xD8D2E0, 0x2D3152, 0x9A7A3A, 0x3E2A22, 0x4A5A48, 0x3B4F8A, 0xFFC27A, 0x3E5A44, 0xA89CB0, 0xD6A64A, 0x8A5ACF, 0xD9A0D0),
        // 7 Moonlit Labyrinth: silver moonlight, indigo hedges, reflecting pools
        look(0x0E1A3A, 0x55688F, 0x24304A, 30, 40, 0xC8D8FF, 0.6f, .12f, Particles.FIREFLIES,
             0x3A4050, 0xC8D0DE, 0x40506E, 0x7FA8B8, 0x3A3036, 0x2E4A44, 0x2A4A78, 0xFFD89A, 0x22463C, 0x8C92A0, 0xBFC8D8, 0x6A7AD0, 0xC0B8E0),
        // 8 Celestial Citadels: bright high-altitude light above clouds, white and gold
        look(0x3C7FE0, 0xEAF3FF, 0xB8C8D8, 52, 175, 0xFFFFF4, 1.2f, .04f, Particles.SNOW,
             0x8A94A4, 0xFFFFFF, 0x6C8AB8, 0x8AC0C8, 0x7A5A44, 0xA8C0A0, 0x6AA8E0, 0xFFF0C8, 0x6A9A72, 0xE8E0D0, 0xF6CF4A, 0x7AB0F0, 0xF4D0E0),
        // 9 Skyglass Metropolis: cool city dusk, glass and steel, lit windows
        look(0x1E3D6E, 0xF0B48A, 0x3A4A5E, 10, 260, 0xFFC890, 0.85f, .07f, Particles.STARS,
             0x40454E, 0xDCE2EA, 0x2E3A4A, 0x9AB8C8, 0x4A3A30, 0x4A5A52, 0x3A6A9A, 0xFFE2A8, 0x3E6650, 0xB0B4BC, 0xE6C070, 0x4AC0E0, 0xE0A8C0),
        // 10 Astral Bazaar: dusk market, saturated awnings, lanterns and star canals
        look(0x2A2050, 0xE88A6A, 0x4A3048, 12, 230, 0xFFB880, 0.8f, .08f, Particles.LANTERNS,
             0x4A3C44, 0xE8D8C8, 0x8A2E4A, 0x2E8A8A, 0x5A3424, 0x5A5A3A, 0x2A4A8A, 0xFFC070, 0x3E6A3A, 0xD0A070, 0xF0B83A, 0x3AA0D0, 0xF08AB0),
        // 11 Infinity Castle: deep night beyond the stars, obsidian and violet glow
        look(0x05060F, 0x2A2050, 0x14121E, 40, 320, 0xB8B0FF, 0.55f, .10f, Particles.STARS,
             0x26242E, 0xB8B4C8, 0x2A2440, 0x6A5AA8, 0x2E2228, 0x2A3030, 0x2A2A6A, 0xD0B0FF, 0x26402E, 0x6E6880, 0xC8A8F0, 0x9A6AFF, 0xC090E0),
        // 12 Aether Crown: golden afternoon over cloud cliffs, brass airships, waterfalls
        look(0x4F86C8, 0xFBE2B0, 0x8A8A70, 26, 215, 0xFFE2B0, 1.05f, .06f, Particles.SPARKS,
             0x5A5652, 0xF4EEE2, 0x4A5A6E, 0xB07A3A, 0x6A4A2E, 0x6E8A52, 0x4A90B8, 0xFFDAA0, 0x557F44, 0xD8C29A, 0xF2C04A, 0x8A6ACF, 0xF0B8C8),
    };

    static Look of(int realm) { return REALMS[Math.max(0, Math.min(REALMS.length - 1, realm))]; }

    /** Index into CLASSES for a glTF material name such as "jade_moss_stone_dark", or -1. */
    static int classOf(String material) {
        if (material == null) return -1;
        String m = material.toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
        if (m.endsWith("_light")) m = m.substring(0, m.length() - 6); else if (m.endsWith("_dark")) m = m.substring(0, m.length() - 5);
        if (m.endsWith("_glint")) m = m.substring(0, m.length() - 6);
        for (int i = 0; i < CLASSES.length; i++) if (m.endsWith(CLASSES[i])) return i;
        return -1;
    }
    /** Variants keep their authored contrast: "_dark" sits lower, "_light" higher. */
    static float shadeOf(String material) {
        if (material == null) return 1f;
        if (material.endsWith("_dark")) return .72f;
        if (material.endsWith("_light")) return 1.18f;
        return 1f;
    }

    /** sRGB 0..255 channel to linear 0..1. */
    static float linear(int channel) {
        float c = channel / 255f;
        return c <= 0.04045f ? c / 12.92f : (float) Math.pow((c + 0.055f) / 1.055f, 2.4f);
    }
    static float[] linearRgb(int rgb) { return new float[]{linear((rgb >> 16) & 255), linear((rgb >> 8) & 255), linear(rgb & 255)}; }

    /**
     * Sky radiance (sRGB 0..1) in direction (x,y,z), y up, with the sun at unit vector sun.
     * Horizon glow, a soft sun halo and a bright disc; below the horizon fades into haze.
     */
    static float[] sky(Look look, float x, float y, float z, float[] sun, boolean night) {
        int zen = night ? nightZenith(look) : look.zenith, hor = night ? nightHorizon(look) : look.horizon;
        float up = Math.max(0f, y);
        float t = (float) Math.pow(up, 0.45);
        float[] out = new float[3];
        for (int c = 0; c < 3; c++) {
            int shift = 16 - 8 * c;
            float a = ((hor >> shift) & 255) / 255f, b = ((zen >> shift) & 255) / 255f;
            float v = a + (b - a) * t;
            if (y < 0) v = a * (1f + y * 0.55f); // haze below the horizon
            out[c] = v;
        }
        float dot = x * sun[0] + y * sun[1] + z * sun[2];
        if (dot > 0) {
            float halo = (float) Math.pow(dot, night ? 60 : 12) * (night ? .18f : .35f);
            float disc = dot > (night ? 0.9994f : 0.9990f) ? 1f : (float) Math.pow(dot, 900) * .9f;
            for (int c = 0; c < 3; c++) {
                float sc = ((look.sunColor >> (16 - 8 * c)) & 255) / 255f;
                out[c] = Math.min(1f, out[c] + sc * (halo + disc));
            }
        }
        if (night) {
            // A sparse, fixed star field (hash of direction), only above the horizon.
            int h = (int) (x * 211f) * 73856093 ^ (int) (y * 211f) * 19349663 ^ (int) (z * 211f) * 83492791;
            if (y > 0.08f && (h & 1023) == 7) for (int c = 0; c < 3; c++) out[c] = Math.min(1f, out[c] + .7f);
        }
        return out;
    }
    static int nightZenith(Look look) { return darker(look.zenith, mix(look.zenith, 0x060A18, .82f)); }
    static int nightHorizon(Look look) { return darker(look.horizon, mix(look.horizon, 0x1A2440, .78f)); }
    /** Night never brightens a realm that is already dark (Infinity Castle). */
    private static int darker(int a, int b) {
        return (Math.min((a >> 16) & 255, (b >> 16) & 255) << 16) | (Math.min((a >> 8) & 255, (b >> 8) & 255) << 8) | Math.min(a & 255, b & 255);
    }
    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }
    /** Sun direction (pointing from the sun toward the scene) for Filament's directional light. */
    static float[] lightDirection(Look look, boolean night) {
        double el = Math.toRadians(night ? Math.max(25, look.sunElevation) : look.sunElevation), az = Math.toRadians(look.sunAzimuth);
        float x = (float) (Math.cos(el) * Math.sin(az)), y = (float) Math.sin(el), z = (float) (Math.cos(el) * Math.cos(az));
        return new float[]{-x, -y, -z};
    }
}
