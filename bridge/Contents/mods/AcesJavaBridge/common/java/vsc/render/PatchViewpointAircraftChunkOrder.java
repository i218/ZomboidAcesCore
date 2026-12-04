package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;

@Patch(className="viewpoint.game.ChunkLoads",methodName="taking",strictMatch=true)
public final class PatchViewpointAircraftChunkOrder {
    @Patch.OnEnter(skipOn=true)
    public static boolean enter() { return AircraftChunkPacing.nativeOrder(); }
}
