package com.anchor.focus;
/** Sound Studio noise engine: loudness calibration, spectral colour, stereo width, no clipping, no zipper steps. */
public final class NoiseEngineTest {
    static final int RATE = 32000;
    private static void yes(boolean v, String m) { if (!v) throw new AssertionError(m); }
    private static short[] render(double w, double p, double b, int seconds) {
        NoiseEngine e = new NoiseEngine(RATE, 42);
        e.setLevels(w, p, b);
        short[] warm = new short[RATE * 2]; e.render(warm, RATE); // let the level glide and filters settle
        short[] out = new short[RATE * seconds * 2]; e.render(out, RATE * seconds); return out;
    }
    private static double rms(short[] s) { double sum = 0; for (short v : s) sum += (v / 32767.0) * (v / 32767.0); return Math.sqrt(sum / s.length); }
    /** Fraction of energy below ~150 Hz (one-pole low-pass on the left channel). */
    private static double lowShare(short[] s) {
        double a = 1 - Math.exp(-2 * Math.PI * 150.0 / RATE), lp = 0, low = 0, all = 0;
        for (int i = 0; i < s.length; i += 2) { double x = s[i] / 32767.0; lp += (x - lp) * a; low += lp * lp; all += x * x; }
        return low / all;
    }
    private static double correlation(short[] s) {
        double lr = 0, ll = 0, rr = 0;
        for (int i = 0; i < s.length; i += 2) { lr += (double) s[i] * s[i + 1]; ll += (double) s[i] * s[i]; rr += (double) s[i + 1] * s[i + 1]; }
        return lr / Math.sqrt(ll * rr);
    }
    public static void main(String[] args) {
        int checks = 0;
        String[] names = {"white", "pink", "brown"};
        double[] low = new double[3];
        for (int c = 0; c < 3; c++) {
            short[] s = render(c == 0 ? 1 : 0, c == 1 ? 1 : 0, c == 2 ? 1 : 0, 10);
            double r = rms(s);
            System.out.printf("  %s rms=%.4f (target %.3f) low-share=%.3f stereo-corr=%.3f%n", names[c], r, NoiseEngine.TARGET_RMS, lowShare(s), correlation(s));
            yes(Math.abs(r - NoiseEngine.TARGET_RMS) < NoiseEngine.TARGET_RMS * 0.12, names[c] + " loudness off calibration");checks++;
            yes(Math.abs(correlation(s)) < 0.05, names[c] + " left/right are not independent");checks++;
            low[c] = lowShare(s);
        }
        yes(low[0] < low[1] && low[1] < low[2], "spectral tilt must be white < pink < brown in bass energy");checks++;
        yes(low[2] > 0.5, "brown noise should be mostly low-frequency");checks++;
        // Everything at full level must stay well under clipping.
        short[] all = render(1, 1, 1, 5); int peak = 0; for (short v : all) peak = Math.max(peak, Math.abs((int) v));
        yes(peak < 0.9 * 32767, "clipping at full mix");checks++;
        // Silence is truly silent.
        short[] none = render(0, 0, 0, 1); boolean zero = true; for (short v : none) zero &= v == 0;
        yes(zero, "zero levels must render silence");checks++;
        // A slider jump glides: the average level over the first 2 ms is far below the final level.
        NoiseEngine e = new NoiseEngine(RATE, 7); e.setLevels(0, 0, 0); e.render(new short[2000], 1000);
        e.setLevels(1, 0, 0); short[] step = new short[64 * 2]; e.render(step, 64);
        yes(rms(step) < NoiseEngine.TARGET_RMS * 0.25, "level change is not smoothed (zipper risk)");checks++;
        // Deterministic for a given seed (reproducible tests), different across seeds.
        yes(java.util.Arrays.equals(render(0, 1, 0, 1), render(0, 1, 0, 1)), "same seed must render identically");checks++;
        System.out.println("PASS " + checks + " noise engine checks (calibration, spectrum, stereo, headroom, glide)");
    }
}
