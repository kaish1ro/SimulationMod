package com.eternity.simulation.village;

import net.minecraft.core.BlockPos;

public final class ReplayStateTest {
    public static void main(String[] args) throws Exception {
        var data = new PlotVillageData();
        data.origin = new BlockPos(-1584, 45, 160);
        data.searchVersion = 21001;
        PlotVillageTerrain.prepare(data);
        if (!PlotVillageTerrain.status(data).contains("приостановлено") || PlotVillageTerrain.canSearch(data))
            throw new AssertionError("Raw terrain is not paused");
        PlotVillageTerrain.place(null, data);
        if (data.ready || data.checkedChunks != 0) throw new AssertionError("Paused state advanced");
        data.searchVersion = 21002;
        if (!PlotVillageTerrain.canSearch(data)) throw new AssertionError("Rebuild cannot advance");
        var reject = PlotVillageTerrain.class.getDeclaredMethod("rejectMeasured", net.minecraft.server.level.ServerLevel.class,
                PlotVillageData.class, int.class, int.class, int.class, String.class);
        reject.setAccessible(true);
        reject.invoke(null, null, data, 0, 0, 0, "test rejection");
        if (data.searchVersion != 21003 || data.origin == null || PlotVillageTerrain.canSearch(data))
            throw new AssertionError("Rejection must pause at the same site");
        PlotVillageTerrain.place(null, data);
        data.searchVersion = 21002;
        var done = PlotVillageTerrain.class.getDeclaredMethod("markReady", PlotVillageData.class);
        done.setAccessible(true);
        done.invoke(null, data);
        if (data.searchVersion != 21 || !data.ready || data.origin.m_123341_() != -1584)
            throw new AssertionError("Completion must preserve the site and restore normal state");
        System.out.println("Replay: paused, resumed, normal completion");
    }
}
