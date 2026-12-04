package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;

@Patch(className="zombie.iso.IsoChunkMap",methodName="updateInternal",strictMatch=true)
public final class PatchAircraftChunkPacing {
    @Patch.OnEnter public static void enter() { AircraftChunkPacing.begin(); }
    @Patch.OnExit(onThrowable=Throwable.class) public static void exit() { AircraftChunkPacing.end(); }
}
