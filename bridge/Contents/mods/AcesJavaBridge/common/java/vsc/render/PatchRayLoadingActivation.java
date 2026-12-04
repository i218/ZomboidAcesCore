package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.iso.IsoChunk;
import zombie.iso.IsoChunkMap;

@Patch(className="zombie.iso.IsoChunkMap",methodName="setChunkDirect",strictMatch=true)
public final class PatchRayLoadingActivation {
 @Patch.OnEnter(skipOn=true)
 public static boolean enter(@Patch.This IsoChunkMap map,@Patch.Argument(0) IsoChunk chunk){
  return AircraftRayLoading.syntheticOnly(map,chunk);
 }
}
