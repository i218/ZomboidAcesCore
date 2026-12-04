package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.iso.IsoChunk;

@Patch(className="zombie.iso.WorldReuserThread",methodName="reuseGridSquares",strictMatch=true)
public final class PatchRayLoadingRecycle {
 @Patch.OnEnter(skipOn=true)
 public static boolean enter(@Patch.Argument(0) IsoChunk chunk){return AircraftRayLoading.skipRecycled(chunk);}
}
