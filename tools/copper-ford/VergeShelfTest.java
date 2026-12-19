package com.eternity.simulation.village;

public final class VergeShelfTest {
    public static void main(String[] args) {
        // -1155 -1086: solid 114..123, air 104..113, lower bank at 103.
        // A neighbour cut down to 102 exposed the whole underside.
        if (!VergeRelief.nearRoute(3, true, false, false, 123, 110, d -> false)
                || !VergeRelief.nearRoute(5, false, false, false, 122, 111, d -> d == 3)
                || VergeRelief.nearRoute(5, false, false, false, 122, 111, d -> false)
                || VergeRelief.nearRoute(5, true, true, false, 122, 111, d -> true)
                || VergeRelief.nearRoute(5, true, false, true, 122, 111, d -> true))
            throw new AssertionError("road, dry shoulder, isolated cave, well or platform");
        int support = VergeRelief.supportFloor(123, 110, y -> y >= 114 || y <= 103,
                y -> y >= 104 && y <= 113);
        if (support != 103) throw new AssertionError("unfilled shelf over grass, floor=" + support);
        if (VergeRelief.supportFloor(123, 110, y -> y >= 114 || y <= 103,
                y -> y >= 104 && y <= 113 && y != 107) != Integer.MIN_VALUE)
            throw new AssertionError("water or construction in gap");
        if (VergeRelief.supportFloor(123, 110, y -> y >= 114 || y <= 85,
                y -> y < 114 && y > 85) != Integer.MIN_VALUE)
            throw new AssertionError("deep cave");
        if (VergeRelief.supportFloor(123, 110, y -> y >= 114 || y == 103,
                y -> y < 114 && y > 103) != Integer.MIN_VALUE)
            throw new AssertionError("unstable base");
        if (VergeRelief.supportFloor(123, 110, y -> y >= 105, y -> y < 105) != Integer.MIN_VALUE)
            throw new AssertionError("intact roof");
        if (VergeRelief.supportFloor(123, 110, y -> y >= 108 || y <= 98,
                y -> y < 108 && y > 98) != Integer.MIN_VALUE)
            throw new AssertionError("three intact blocks over an existing cave");
        if (VergeRelief.supportFloor(123, 110, y -> y >= 114 || y <= 103,
                y -> y >= 105 && y <= 113 || y == 104 && VergeRelief.openGap(true, false, true)) != 103
                || VergeRelief.openGap(false, false, true))
            throw new AssertionError("dry cover and submerged plants");
        System.out.println("Shelf support checks passed");
    }
}
