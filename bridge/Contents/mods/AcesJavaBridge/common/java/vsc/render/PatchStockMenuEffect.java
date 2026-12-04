package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.audio.GameSoundClip;

@Patch(className="fmod.fmod.FMODSoundEmitter",methodName="playClip",strictMatch=true)
public final class PatchStockMenuEffect {
 @Patch.OnEnter(skipOn=true)
 public static boolean enter(@Patch.Argument(0) GameSoundClip clip){
  return StockMenuAudio.blockEffectClip(clip);
 }
}
