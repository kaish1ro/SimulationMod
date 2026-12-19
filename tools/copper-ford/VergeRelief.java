package com.eternity.simulation.village;
import java.util.Arrays;
import java.util.function.IntPredicate;

final class VergeRelief {
    static boolean nearRoute(double distance, boolean fixed, boolean well, boolean ramp, int high, int target,
            IntPredicate roadAtOffset) {
        if (distance > 12 || well || ramp || high <= target) return false;
        if (fixed) return true;
        for (int d = -5; d <= 5; d++) if (roadAtOffset.test(d)) return true;
        return false;
    }

    // Keep one planned grade across a shallow cavity. Choosing the nearest solid
    // block independently can alternate between its roof and its floor.
    static int supportFloor(int high, int target, IntPredicate rock, IntPredicate air) {
        if (high - target < 2 || high - target > 32) return Integer.MIN_VALUE;
        int y = high;
        while (y >= target - 2 && rock.test(y)) y--;
        if (y < target - 2 || y == high) return Integer.MIN_VALUE;
        int ceiling = y + 1;
        while (y > target - 12 && air.test(y)) y--;
        if (y >= target || ceiling - y > 21) return Integer.MIN_VALUE;
        for (int d = 0; d < 4; d++) if (!rock.test(y - d)) return Integer.MIN_VALUE;
        return y;
    }

    static boolean openGap(boolean dry, boolean air, boolean groundCover) {
        return dry && (air || groundCover);
    }

    static boolean naturalFloor(String id) {
        return id.equals("darkerdepths:mossy_grimestone") || id.equals("darkerdepths:grimestone")
                || id.equals("quark:shale");
    }

    static boolean removeLooseSnow(boolean snow, boolean inhabited, boolean airBelow, double distance) {
        return snow && airBelow && !inhabited && distance > 0 && distance <= 24;
    }

    static int nestY(int top, boolean snowLayer) {
        return snowLayer ? top - 1 : top;
    }

    static int nestGround(int nest, int west, int east, int north, int south) {
        int low = Math.min(Math.min(west, east), Math.min(north, south));
        int high = Math.max(Math.max(west, east), Math.max(north, south));
        if (low < nest - 21 || high > nest - 5 || high - low > 2) return nest - 1;
        return high;
    }

    static int pinhole(int y, int a, int b, int c, int d) {
        int low = Math.min(Math.min(a, b), Math.min(c, d));
        if (y == Integer.MIN_VALUE || low < y + 4 || low > y + 32) return y;
        int high = Math.max(Math.max(a, b), Math.max(c, d));
        return low + (high - low >= 2 && high - low <= 4 && low < y + 32 ? 1 : 0);
    }

    static boolean safeBank(int top, int target, IntPredicate wetNeighbor) {
        for (int y = top; y > target; y--) if (wetNeighbor.test(y)) return false;
        return true;
    }

    static int[] plan(int[] heights, int width, IntPredicate eligible) {
        int[] out = heights.clone();
        int[] patch = new int[25];
        int[] sides = {-1, 1, -width, width};
        int rows = heights.length / width;
        // Fill only narrow notches and trim narrow spikes. Broad ravines keep both banks.
        for (int z = 2; z < rows - 2; z++) for (int x = 2; x < width - 2; x++) {
            int i = z * width + x;
            if (heights[i] == Integer.MIN_VALUE || !eligible.test(i)) continue;
            int n = 0;
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                int h = heights[i + dz * width + dx];
                if (h != Integer.MIN_VALUE) patch[n++] = h;
            }
            if (n < 20) continue;
            Arrays.sort(patch, 0, n);
            int median = patch[n / 2], delta = median - heights[i];
            if (Math.abs(delta) < 3 || delta > 32 || delta < -20) continue;
            int banks = 0;
            for (int side : sides) {
                for (int step = 1; step <= 2; step++) {
                    int h = heights[i + side * step];
                    if (h != Integer.MIN_VALUE && Math.abs(h - median) <= 3) { banks++; break; }
                }
            }
            if (banks >= 3) out[i] = median;
        }
        // Relax small, sharp seams without propagating edits across large height jumps.
        for (int pass = 0; pass < 4; pass++) {
            int[] next = out.clone();
            for (int z = 1; z < rows - 1; z++) for (int x = 1; x < width - 1; x++) {
                int i = z * width + x, y = out[i];
                if (y == Integer.MIN_VALUE || !eligible.test(i)) continue;
                int sum = 0, count = 0, jump = 0;
                for (int side : sides) {
                    int h = out[i + side];
                    if (h == Integer.MIN_VALUE || Math.abs(h - y) > 8) continue;
                    sum += h - y;
                    count++;
                    jump = Math.max(jump, Math.abs(h - y));
                }
                if (count >= 3 && jump >= 3) next[i] += (int) Math.round(sum / (count + 1.0));
            }
            out = next;
        }
        return out;
    }
}
