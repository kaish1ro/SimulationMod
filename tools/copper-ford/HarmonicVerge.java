package com.eternity.simulation.village;

import java.util.concurrent.CompletableFuture;

/** Harmonic correction to the original heightmap, not a reconstruction of its heights. */
final class HarmonicVerge {
    private static final byte FREE = 1;
    private static final byte ANCHOR = 2;
    private final int minX, minZ, width, length;
    private final byte[] mask;
    private final double[] correction;
    private int anchors;
    private CompletableFuture<Void> finished;

    HarmonicVerge(int minX, int minZ, int width, int length) {
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        this.length = length;
        this.mask = new byte[width * length];
        this.correction = new double[mask.length];
    }

    private int index(int x, int z) {
        int dx = x - minX, dz = z - minZ;
        return dx > 0 && dx < width - 1 && dz > 0 && dz < length - 1 ? dz * width + dx : -1;
    }

    void sample(int x, int z, boolean anchor, double delta) {
        int i = index(x, z);
        if (i < 0 || mask[i] != 0) return;
        mask[i] = anchor ? ANCHOR : FREE;
        if (anchor) anchors++;
        correction[i] = delta;
    }

    boolean ready() {
        if (finished == null) {
            finished = anchors == 0 ? CompletableFuture.completedFuture(null)
                    : CompletableFuture.runAsync(this::solve);
        }
        if (!finished.isDone()) return false;
        finished.join();
        return true;
    }

    void solve() {
        int[] free = new int[mask.length];
        int count = 0;
        for (int i = 0; i < mask.length; i++) if (mask[i] == FREE) free[count++] = i;
        for (int pass = 0; pass < 360; pass++) {
            double max = 0;
            for (int j = 0; j < count; j++) {
                int i = free[j];
                double average = .25 * (correction[i - 1] + correction[i + 1]
                        + correction[i - width] + correction[i + width]);
                double update = 1.65 * (average - correction[i]);
                correction[i] += update;
                max = Math.max(max, Math.abs(update));
            }
            if (max < .01) break;
        }
    }

    int target(int x, int z, int original, int baseline, double distance, double reach) {
        int i = index(x, z);
        if (i < 0 || mask[i] != FREE || anchors == 0) return baseline;
        // Zero derivative at the outer boundary, where a raw harmonic field can leave a shoulder.
        double t = Math.max(0, Math.min(1, (reach - distance - 1) / 8.0));
        double taper = t * t * (3 - 2 * t);
        return original + (int) Math.round(correction[i] * taper);
    }
}
