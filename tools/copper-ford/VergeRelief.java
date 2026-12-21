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

    // A cut through a thin cave roof can leave several adjacent low columns.
    // Require two similar banks with a second supporting column behind each.
    record Span(int left, int right, int a, int b) {
        int target(int d) {
            return a + (int)Math.round((b - a) * (double)(d - left) / (right - left));
        }
    }

    interface Fillable {
        boolean test(int offset, int target);
    }

    static int slot(java.util.function.IntUnaryOperator row) {
        Span span = span(row, (offset, target) -> true);
        return span == null ? row.applyAsInt(0) : span.target(0);
    }

    static Span span(java.util.function.IntUnaryOperator row, Fillable allowed) {
        return span(row, allowed, d -> false);
    }

    static Span span(java.util.function.IntUnaryOperator row, Fillable allowed, IntPredicate supportedRoof) {
        int bottom = row.applyAsInt(0);
        if (bottom == Integer.MIN_VALUE) return null;
        int left = bank(row, bottom, -1, supportedRoof), right = bank(row, bottom, 1, supportedRoof);
        if (left == 0 || right == 0 || right - left > 7) return null;
        int a = row.applyAsInt(left), b = row.applyAsInt(right);
        if (Math.abs(a - b) > 3 || Math.max(a, b) - bottom > 32) return null;
        Span span = new Span(left, right, a, b);
        for (int d = left + 1; d < right; d++) {
            int y = row.applyAsInt(d), target = span.target(d);
            if (y == Integer.MIN_VALUE || target - y < 3 || target - y > 32 || !allowed.test(d, target))
                return null;
        }
        return span;
    }

    private static int bank(java.util.function.IntUnaryOperator row, int bottom, int sign, IntPredicate supportedRoof) {
        for (int d = 1; d <= 6; d++) {
            int h = row.applyAsInt(d * sign);
            if (h == Integer.MIN_VALUE) return 0;
            if (h < bottom + 4) continue;
            int back = row.applyAsInt((d + 1) * sign);
            if (back != Integer.MIN_VALUE && Math.abs(back - h) <= 2) return d * sign;
            return supportedRoof.test(d * sign) ? d * sign : 0;
        }
        return 0;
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
        for (int pass = 0; pass < 6; pass++) {
            int[] next = out.clone();
            for (int z = 1; z < rows - 1; z++) for (int x = 1; x < width - 1; x++) {
                int i = z * width + x, y = out[i];
                if (y == Integer.MIN_VALUE || !eligible.test(i)) continue;
                int sum = 0, count = 0, jump = 0;
                for (int side : sides) {
                    int h = out[i + side];
                    if (h == Integer.MIN_VALUE || Math.abs(h - y) > 12) continue;
                    sum += h - y;
                    count++;
                    jump = Math.max(jump, Math.abs(h - y));
                }
                if (count >= 3 && jump >= 3) {
                    int delta = (int) Math.round(sum / (count + 1.0));
                    // Let the shoulders move before a four-block ledge stalls.
                    if (delta == 0 && Math.abs(sum) >= 2) delta = Integer.signum(sum);
                    next[i] += delta;
                }
            }
            out = next;
        }
        return out;
    }
}
