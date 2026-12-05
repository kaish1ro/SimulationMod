package com.eternity.simulation.village;

public final class HarmonicVergeTest {
    public static void main(String[] args) {
        var field = new HarmonicVerge(0, 0, 33, 33);
        for (int z = 1; z < 32; z++) for (int x = 1; x < 32; x++) {
            if (x != 15 || z != 16) field.sample(x, z, x == 1, x == 1 ? 12 : 0);
        }
        field.solve();
        int a = field.target(6, 16, 80, 80, 6, 32);
        int b = field.target(10, 16, 80, 80, 10, 32);
        if (!(a > b && b > 80 && a <= 92)) throw new AssertionError("harmonic falloff: " + a + "/" + b);
        if (field.target(6, 16, 85, 85, 6, 32) - a != 5) throw new AssertionError("original height not retained");
        if (field.target(15, 16, 80, 77, 15, 32) != 77) throw new AssertionError("masked column edited");
        if (field.target(31, 16, 80, 79, 31, 32) != 80) throw new AssertionError("outer edge not restored");
        var flat = new HarmonicVerge(0, 0, 5, 5);
        flat.sample(1, 2, true, 0);
        flat.sample(2, 2, false, 0);
        flat.solve();
        if (flat.target(2, 2, 80, 80, 2, 12) != 80) throw new AssertionError("flat seam changed");
        System.out.println("HarmonicVergeTest passed");
    }
}
