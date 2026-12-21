package com.anchor.focus;

/**
 * Live white, pink and brown noise for Sound Studio. Pure Java (no Android types) so it is unit-tested on the JVM.
 *
 * Generated rather than looped: no repeating 24-second pattern and no click at a loop seam. Left and right
 * use independent generators, which sounds wider and less fatiguing on headphones than mono.
 * Levels glide per sample, so moving a slider never produces zipper noise.
 */
final class NoiseEngine {
    static final int WHITE = 0, PINK = 1, BROWN = 2, COLORS = 3;
    /** Matches the RMS of the bundled 24 s noise loops (~0.044), so saved mixes keep their loudness. */
    static final double TARGET_RMS = 0.044;
    // Per-colour scale so each colour reaches TARGET_RMS at level 1 (calibrated by NoiseEngineTest).
    private static final double WHITE_SCALE = TARGET_RMS / 0.5774, PINK_SCALE = TARGET_RMS / 0.1908, BROWN_SCALE = TARGET_RMS / 0.0570;

    private final Channel left, right;
    private final double glide;
    private final double[] target = new double[COLORS], current = new double[COLORS];

    NoiseEngine(int sampleRate, long seed) {
        left = new Channel(seed);
        right = new Channel(seed * 0x9E3779B97F4A7C15L + 1);
        glide = 1.0 - Math.exp(-1.0 / (0.040 * sampleRate)); // ~40 ms level glide
    }

    /** Levels are 0..1 linear gains, already including the mix headroom, fades and ducking. */
    synchronized void setLevels(double white, double pink, double brown) {
        target[WHITE] = clamp(white); target[PINK] = clamp(pink); target[BROWN] = clamp(brown);
    }

    boolean silent() {
        for (int i = 0; i < COLORS; i++) if (target[i] > 0 || current[i] > 1e-5) return false;
        return true;
    }

    /** Fills {@code out} with interleaved stereo 16-bit PCM: frames * 2 samples. */
    void render(short[] out, int frames) {
        double[] goal;
        synchronized (this) { goal = target.clone(); }
        for (int f = 0; f < frames; f++) {
            for (int i = 0; i < COLORS; i++) current[i] += (goal[i] - current[i]) * glide;
            out[2 * f] = pcm(left.next(current));
            out[2 * f + 1] = pcm(right.next(current));
        }
    }

    private static short pcm(double v) {
        // Soft knee only near full scale; normal levels are far below it and stay linear.
        double limited = Math.abs(v) < 0.6 ? v : Math.signum(v) * (0.6 + 0.3 * Math.tanh((Math.abs(v) - 0.6) / 0.3));
        return (short) Math.round(Math.max(-0.9, Math.min(0.9, limited)) * 32767);
    }

    private static double clamp(double v) { return Double.isNaN(v) ? 0 : Math.max(0, Math.min(1, v)); }

    /** One ear: xorshift white noise feeding Paul Kellet's pink filter and a leaky-integrator brown filter. */
    private static final class Channel {
        private long state;
        private double b0, b1, b2, b3, b4, b5, b6, brown;
        Channel(long seed) { state = seed == 0 ? 0x2545F4914F6CDD1DL : seed; }

        private double white() {
            state ^= state << 13; state ^= state >>> 7; state ^= state << 17;
            return ((state >>> 11) * 0x1.0p-53) * 2.0 - 1.0; // uniform in [-1, 1)
        }

        double next(double[] level) {
            double w = white();
            b0 = 0.99886 * b0 + w * 0.0555179;
            b1 = 0.99332 * b1 + w * 0.0750759;
            b2 = 0.96900 * b2 + w * 0.1538520;
            b3 = 0.86650 * b3 + w * 0.3104856;
            b4 = 0.55000 * b4 + w * 0.5329522;
            b5 = -0.7616 * b5 - w * 0.0168980;
            double pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362) * 0.11;
            b6 = w * 0.115926;
            brown = (brown + 0.02 * w) / 1.02; // -6 dB/octave, bounded (no DC drift)
            return level[WHITE] * w * WHITE_SCALE + level[PINK] * pink * PINK_SCALE + level[BROWN] * brown * BROWN_SCALE;
        }
    }
}
