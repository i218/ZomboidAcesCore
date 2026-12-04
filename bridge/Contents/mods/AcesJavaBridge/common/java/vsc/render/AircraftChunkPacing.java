package vsc.render;

import zombie.characters.IsoPlayer;
import zombie.iso.IsoChunk;
import zombie.network.GameServer;
import zombie.util.CappedConcurrentQueue;

/** Keep Viewpoint's repeated full-queue ranking out of local aircraft chunk activation. */
public final class AircraftChunkPacing {
    private static final long BASE_BUDGET_NANOS = 4_000_000L;
    private static final long EXTRA_PER_WAITING_NANOS = 100_000L;
    private static final long MAX_BUDGET_NANOS = 8_000_000L;
    private static final ThreadLocal<Pass> active = new ThreadLocal<>();

    private static final class Pass {
        final long started = System.nanoTime();
        final long budget = Math.min(MAX_BUDGET_NANOS,
                BASE_BUDGET_NANOS + EXTRA_PER_WAITING_NANOS * IsoChunk.loadGridSquare.size());
        boolean polled;
    }

    private AircraftChunkPacing() {}

    public static void begin() {
        if (GameServer.server) return;
        IsoPlayer player = IsoPlayer.getInstance();
        var aircraft = AircraftRender.aircraft(player);
        if (aircraft != null && aircraft.getDriver() == player && AircraftRender.viewpointEnabled())
            active.set(new Pass());
    }

    public static void end() { active.remove(); }

    public static boolean nativeOrder() { return active.get() != null; }

    public static boolean defer(CappedConcurrentQueue<?> queue) {
        if (queue != IsoChunk.loadGridSquare) return false;
        Pass pass = active.get();
        if (pass == null) return false;
        // Always allow progress, even if the first chunk takes longer than the budget.
        if (pass.polled && System.nanoTime() - pass.started >= pass.budget) return true;
        pass.polled = true;
        return false;
    }
}
