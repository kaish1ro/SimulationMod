package com.eternity.simulation.village;

import java.util.Scanner;

/** Boundary regression tests on the packaged apron, without loading a world. */
public final class NaturalVergeTest {
    public static void main(String[] args) {
        int[][] apron = new int[160][139];
        try (var in = new Scanner(NaturalVergeTest.class.getResourceAsStream("plot-village-apron.txt"))) {
            for (int[] row : apron) for (int i = 0; i < row.length; i++) row[i] = in.nextInt();
        }
        var field = new HarmonicVerge(-50, -50, 207, 228);
        int ring = 0;
        for (int z = -39; z < 128 + 39; z++) for (int x = -39; x < 107 + 39; x++) {
            double d = Math.hypot(Math.max(0, Math.max(-x, x - 106)), Math.max(0, Math.max(-z, z - 127)));
            if (d == 0 || d >= 40) continue;
            boolean authored = x >= -16 && x < 123 && z >= -16 && z < 144 && apron[z + 16][x + 16] >= 0;
            boolean road = authored && apron[z + 16][x + 16] >= 100;
            if (authored && d <= 1.5) ring++;
            field.sampleTerrain(x, z, authored, road, d, 80, 68);
        }
        check(ring == 474 && field.fenceCount() == ring && field.anchorCount() > ring, "missing anchors on packaged apron");
        field.solve();
        int[] sides = {field.target(50, -16, 80, 68, 16, 40), field.target(50, 143, 80, 68, 16, 40),
                field.target(-16, 64, 80, 68, 16, 40), field.target(122, 64, 80, 68, 16, 40)};
        for (int h : sides) check(h > 68 && h < 80, "transition has no effective boundary: " + h);
        check(field.target(37, -1, 80, 68, 1, 40) == 68, "fence moved");
        check(apron[146][59] < 100 && apron[146][99] >= 100, "stale south trail or missing mine road");
        check(field.target(83, 130, 80, 68, 3, 40) == 68, "gate moved");
        System.out.println("Packaged apron: " + ring + " inner columns, four transitions " + java.util.Arrays.toString(sides));
        profile(16);
        profile(-24);
        profile(0);
        for (int delta = -25; delta <= 16; delta++) checkPlacement(delta);
        check(HarmonicVerge.boundedHeight(80, 80, 88) == 80, "clearing expanded");
        check(HarmonicVerge.boundedHeight(80, 82, 59) == 80, "fill became a cut");
        check(HarmonicVerge.boundedHeight(80, 73, 50) >= 71, "cut beyond protection");
        check(HarmonicVerge.boundedHeight(80, 81, 94) <= 82, "overfilled outer step");
        ridge();
        var bump = new HarmonicVerge(0, 0, 22, 22);
        for (int z = 1; z <= 20; z++) for (int x = 1; x <= 20; x++) {
            bump.sampleTerrain(x, z, x <= 5, false, x, x == 10 && z == 10 ? 81 : 80, 80);
        }
        bump.solve();
        int tree = bump.resolvedHeight(10, 10, 81, 80, 10, 40, true);
        int soil = bump.resolvedHeight(10, 10, 81, 80, 10, 40, false);
        check(tree == 81 && tree == soil, "tree cleared above unchanged bump");
        check(HarmonicVerge.outerGrade(80, 79, 32, 40) == 80, "outer tree line gets cleared");
        check(HarmonicVerge.outerGrade(80, 74, 16, 40) == 74, "inner grade changed");
        check(HarmonicVerge.outerGrade(80, 86, 39, 40) == 80, "outer fill");
        System.out.println("Verified 42 grades, terrain limits, ridge detail and outer tree line");
        var empty = new HarmonicVerge(0, 0, 10, 10);
        empty.sampleTerrain(4, 4, false, false, 4, 72, 75);
        empty.solve();
        check(empty.target(4, 4, 72, 75, 4, 40) == 75, "missing anchors must use baseline");
    }

    private static void ridge() {
        var field = new HarmonicVerge(0, 0, 44, 75);
        for (int z = 1; z < 74; z++) for (int x = 1; x < 40; x++) {
            int ridge = z == 37 ? 3 : 0;
            field.sampleTerrain(x, z, x <= 8, false, x, 80 + ridge, grade(-12, x) + (x > 25 ? ridge : 0));
        }
        field.solve();
        int near = field.target(3, 37, 83, 68, 3, 40) - field.target(3, 36, 80, 68, 3, 40);
        int far = field.target(37, 37, 83, 83, 37, 40) - field.target(37, 36, 80, 80, 37, 40);
        check(Math.abs(near) <= 1 && far == 3, "ridge should soften near wall only: " + near + "/" + far);
    }

    private static void checkPlacement(int delta) {
        var field = new HarmonicVerge(0, 0, 44, 75);
        int[] planned = new int[40];
        int[] raw = new int[40];
        for (int x = 1; x < 40; x++) {
            double t = Math.min(1, (x - 1.0) / (delta > 0 ? Math.max(8, delta + 4) : 39));
            raw[x] = 80 + (int) Math.round(delta * (1 - t * t * (3 - 2 * t)));
            planned[x] = HarmonicVerge.outerGrade(80, raw[x], x, 40);
            for (int z = 1; z < 74; z++) field.sampleTerrain(x, z, x <= 8, false, x, 80, planned[x]);
        }
        field.solve();
        int prev = 80 + delta;
        for (int x = 1; x < 40; x++) {
            int h = HarmonicVerge.boundedHeight(80, planned[x], field.target(x, 37, 80, planned[x], x, 40));
            check(h == field.resolvedHeight(x, 37, 80, raw[x], x, 40, true)
                    && h == field.resolvedHeight(x, 37, 80, raw[x], x, 40, false), "clearing and soil disagree");
            check(Math.abs(h - prev) <= 2 && (h - prev) * delta <= 0,
                    "placed step " + delta + " at " + x + " jumps from " + prev + " to " + h);
            prev = h;
        }
        check(prev == 80, "placed outer edge");
    }

    private static void profile(int delta) {
        var field = new HarmonicVerge(0, 0, 44, 75);
        for (int z = 1; z < 74; z++) for (int x = 1; x < 40; x++) {
            field.sampleTerrain(x, z, x <= 8, false, x, 80, grade(delta, x));
        }
        field.solve();
        int prev = 80 + delta;
        for (int x = 1; x <= 39; x++) {
            int h = field.target(x, 37, 80, grade(delta, x), x, 40);
            check(Math.abs(h - prev) <= 2 && (h - prev) * delta <= 0, "uneven slope " + delta + " at " + x);
            check(h >= Math.min(80, 80 + delta) && h <= Math.max(80, 80 + delta), "overshoot");
            prev = h;
        }
        check(prev == 80, "outer edge moved");
    }

    private static int grade(int delta, int x) {
        double t = Math.min(1, (x - 1.0) / (delta > 0 ? 20 : 39));
        return 80 + (int) Math.round(delta * (1 - t * t * (3 - 2 * t)));
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
