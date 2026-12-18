package com.eternity.simulation.village;

/** Reserved searchVersion values only written by the closed-world tool. */
final class ReplayMode {
    static final int PAUSED = 21001;
    static final int REBUILD = 21002;
    static final int REJECTED = 21003;

    static boolean stopped(int version) {
        return version == PAUSED || version == REJECTED;
    }
}
