package com.eternity.simulation.village;

import java.util.concurrent.CompletableFuture;

/** Screened harmonic correction. Only captured numbers are accessed by the worker. */
final class HarmonicVerge {
    private static final byte FREE = 1;
    private static final byte ANCHOR = 2;
    private final int minX, minZ, width, length;
    private final byte[] mask;
    private final double[] correction;
    private final int[] height, planned;
    private final double[] smoothing;
    private static final double SCREEN = .018;
    private int anchors, fenceAnchors, relaxed;
    private CompletableFuture<Void> finished;

    HarmonicVerge(int minX, int minZ, int width, int length) {
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        this.length = length;
        this.mask = new byte[width * length];
        this.correction = new double[mask.length];
        this.height = new int[mask.length];
        this.planned = new int[mask.length];
        this.smoothing = new double[mask.length];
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

    void sampleTerrain(int x, int z, boolean authored, boolean fixed, double distance, int ground, int adjusted) {
        int i = index(x, z);
        if (i < 0 || mask[i] != 0) return;
        // The entire first ring belongs to the template. Its grass beyond the
        // ring can move with the soil via PlaceApronColumns, unlike gate paths.
        int delta = adjusted - ground;
        sample(x, z, distance <= 1.5 || fixed, delta);
        if (distance <= 1.5) fenceAnchors++;
        height[i] = ground;
        planned[i] = delta;
        // Ease out of the flat apron into the original local steps and ridges.
        smoothing[i] = (authored ? .95 : .85) * Math.max(0, 1 - distance / 32)
                * Math.min(1, Math.abs(delta) / 4.0);
    }

    private double slope(int i, int neighbor) {
        // Limit the influence of a ravine or a cliff on its dry bank.
        int rise = Math.max(-3, Math.min(3, height[neighbor] - height[i]));
        return rise * Math.min(smoothing[i], smoothing[neighbor]);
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
        if (anchors == 0) return;
        int[] free = new int[mask.length];
        double[] forcing = new double[mask.length];
        int count = 0;
        for (int i = 0; i < mask.length; i++) {
            if (mask[i] != FREE) continue;
            free[count++] = i;
            // Blend the gradients of the final surface near the fence and of
            // the correction farther out. A weak prior limits long earthworks.
            forcing[i] = slope(i, i - 1) + slope(i, i + 1) + slope(i, i - width) + slope(i, i + width)
                    + SCREEN * .85 * planned[i];
        }
        for (int pass = 0; pass < 360; pass++) {
            double max = 0;
            for (int j = 0; j < count; j++) {
                int i = free[j];
                double average = (correction[i - 1] + correction[i + 1]
                        + correction[i - width] + correction[i + width] + forcing[i]) / (4 + SCREEN);
                double update = 1.65 * (average - correction[i]);
                correction[i] += update;
                max = Math.max(max, Math.abs(update));
            }
            if (max < .001) break;
        }
    }

    static int outerGrade(int ground, int baseline, double distance, double reach) {
        // Also applied *before* clearing so shallow edits fading to zero
        // don't remove the trees above the unchanged surface.
        double t = Math.max(0, Math.min(1, 2 * (1 - distance / reach)));
        return ground + (int) Math.round((baseline - ground) * t * t * (3 - 2 * t));
    }

    int anchorCount() { return anchors; }
    int fenceCount() { return fenceAnchors; }
    int relaxedColumns() { return relaxed; }

    int resolvedHeight(int x, int z, int ground, int baseline, double distance, double reach, boolean clearing) {
        int i = index(x, z);
        if (i < 0 || mask[i] != FREE || anchors == 0) return baseline;
        int outer = outerGrade(ground, baseline, distance, reach);
        int result = boundedHeight(ground, outer, target(x, z, ground, outer, distance, reach));
        if (!clearing && result != baseline) relaxed++;
        return result;
    }

    static int boundedHeight(int ground, int baseline, int solved) {
        // Only relax an existing cut/fill toward native soil. This also keeps
        // the last one-block step from turning into a ledge at the clearing.
        return Math.max(Math.min(ground, baseline), Math.min(Math.max(ground, baseline), solved));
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
