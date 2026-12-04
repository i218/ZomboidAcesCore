package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;

@Patch(className="fmod.fmod.FMODSoundEmitter",methodName="playAmbientSound",strictMatch=true)
public final class PatchAircraftAmbientPlayback {
 @Patch.OnEnter(skipOn=true)
 public static boolean enter(@Patch.Argument(0) String name){
  return StockMenuAudio.blockEffect(name) || AircraftCabin.blockWildlife(name);
 }
}
