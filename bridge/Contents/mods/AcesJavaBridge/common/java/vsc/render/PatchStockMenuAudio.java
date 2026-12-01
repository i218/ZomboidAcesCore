package vsc.render;

import fmod.fmod.FMODSoundEmitter;
import me.zed_0xff.zombie_buddy.Patch;

@Patch(className="fmod.fmod.FMODSoundEmitter", methodName="tick", strictMatch=true)
public final class PatchStockMenuAudio {
    @Patch.OnEnter
    public static void enter(@Patch.This FMODSoundEmitter emitter) {
        // SoundManager has already set the vanilla volume for the current tick.
        StockMenuAudio.beforeTick(emitter);
    }
}
