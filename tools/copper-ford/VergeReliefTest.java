package com.eternity.simulation.village;

import java.util.Arrays;

public final class VergeReliefTest {
    public static void main(String[] args) {
        // South rim of seed -2078424795667477053, x=-323..-315 and z=2038..2046.
        int[][] terrain = {
            {82,82,82,82,81,81,81,81,87},
            {82,82,82,82,83,82,87,87,87},
            {82,82,82,83,87,87,87,87,87},
            {82,82,83,86,87,87,87,87,87},
            {82,82,82,86,62,87,87,88,88},
            {82,82,82,80,78,87,87,88,88},
            {82,82,82,82,81,87,87,88,88},
            {82,82,83,83,82,84,87,89,89},
            {82,82,82,83,84,85,86,89,89}
        };
        int w = 9;
        var h = Arrays.stream(terrain).flatMapToInt(Arrays::stream).toArray();
        int[] plan = VergeRelief.plan(h, w, i -> true);
        if (plan[40] < 82 || plan[40] > 87) throw new AssertionError("exposed shaft at -319 2042");
        for (int i : new int[]{40, 49, 39, 50, 48})
            for (int side : new int[]{1, -1, w, -w})
                if (Math.abs(plan[i] - plan[i + side]) > 2) throw new AssertionError("cliff at " + i);
        if (VergeRelief.plan(h, w, i -> i != 40)[40] != 62) throw new AssertionError("protected");
        for (int i = 0; i < h.length; i++) h[i] = 90 + (i % w) / 2;
        if (!Arrays.equals(h, VergeRelief.plan(h, w, i -> true))) throw new AssertionError("normal steps");
        h[40] = 105;
        if (VergeRelief.plan(h, w, i -> true)[40] > 93) throw new AssertionError("pillar");
        for (int i = 0; i < h.length; i++) h[i] = i % w < 4 ? 65 : 90;
        if (!Arrays.equals(h, VergeRelief.plan(h, w, i -> true))) throw new AssertionError("broad cliff");
        Arrays.fill(h, 84);
        for (int i : new int[]{40, 41, 49, 50}) h[i] = 56;
        int[] covered = VergeRelief.plan(h, w, i -> true);
        for (int i : new int[]{40, 41, 49, 50})
            if (covered[i] != 84) throw new AssertionError("2x2 hole");
        if (VergeRelief.safeBank(80, 78, y -> y == 80)) throw new AssertionError("pond drains");
        if (!VergeRelief.safeBank(80, 78, y -> y <= 78)) throw new AssertionError("intact low bank");
        if (VergeRelief.pinhole(100, 111, 108, 110, 110) != 109
                || VergeRelief.pinhole(50, 55, 72, 55, 72) != 55
                || VergeRelief.pinhole(84, 89, 89, 89, 89) != 89)
            throw new AssertionError("isolated holes after vegetation cleanup");
        if (VergeRelief.pinhole(80, 90, 90, 81, 89) != 80
                || VergeRelief.pinhole(80, 89, 90, Integer.MIN_VALUE, 90) != 80
                || VergeRelief.pinhole(32, 90, 92, 90, 90) != 32)
            throw new AssertionError("open, unknown or deep cave");
        // Snowy mineshaft and the nest on a lone column on seed -3425612649747439869.
        if (!VergeRelief.removeLooseSnow(true, false, true, 19)
                || VergeRelief.removeLooseSnow(true, true, true, 19)
                || VergeRelief.removeLooseSnow(true, false, false, 19)
                || VergeRelief.removeLooseSnow(true, false, true, 0)
                || VergeRelief.removeLooseSnow(true, false, true, 25))
            throw new AssertionError("unsupported snow in protected mine margin");
        if (VergeRelief.nestGround(104, 93, 92, 93, 93) != 93
                || VergeRelief.nestGround(104, 103, 92, 93, 93) != 103
                || VergeRelief.nestGround(104, 93, 80, 93, 93) != 103)
            throw new AssertionError("lone soil pillar under bee nest");
        if (!VergeRelief.naturalFloor("darkerdepths:mossy_grimestone")
                || !VergeRelief.naturalFloor("quark:shale")
                || VergeRelief.naturalFloor("quark:shale_bricks")
                || VergeRelief.naturalFloor("minecraft:stone_bricks"))
            throw new AssertionError("modded cave floor mistaken for construction");
        if (VergeRelief.nestGround(104, 94, 92, 92, 92) < 94)
            throw new AssertionError("nest exit obstructed on high side");
        if (VergeRelief.nestY(105, true) != 104 || VergeRelief.nestY(104, false) != 104)
            throw new AssertionError("nest under snow");
        System.out.println("Verge relief checks passed");
    }
}
