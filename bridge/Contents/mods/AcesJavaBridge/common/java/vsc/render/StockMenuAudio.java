package vsc.render;

import fmod.fmod.FMODSoundEmitter;
import se.krka.kahlua.integration.annotations.LuaMethod;
import se.krka.kahlua.vm.KahluaTable;
import zombie.GameSounds;
import zombie.GameWindow;
import zombie.Lua.LuaManager;
import zombie.SoundManager;
import zombie.audio.GameSound;
import zombie.gameStates.MainScreenState;

public final class StockMenuAudio {
    private static volatile KahluaTable owner;
    private static boolean unsupported;

    private StockMenuAudio() {}

    @LuaMethod(name="VSCSetStockMenuAudioMuted", global=true)
    public static void setMuted(boolean muted) {
        owner = muted ? LuaManager.env : null;
    }

    @LuaMethod(name="VSCIsStockMenuMusic", global=true)
    public static boolean isStockMusic() {
        return isStock(GameSounds.getSound("MusicCombined"));
    }

    static boolean isStock(GameSound sound) {
        if (sound == null || sound.clips.size() != 1 || !"Music".equals(sound.getMasterName())) return false;
        var clip = sound.clips.get(0);
        String file = clip.getFile();
        String event = clip.getEvent();
        return (file == null || file.isEmpty())
            && ("Music/Main".equals(event) || "event:/Music/Main".equals(event));
    }

    public static void beforeTick(FMODSoundEmitter emitter) {
        KahluaTable session = owner;
        if (unsupported || session == null || session != LuaManager.env
            || GameWindow.states == null || !(GameWindow.states.current instanceof MainScreenState)
            || !(SoundManager.instance instanceof SoundManager manager)) return;
        try {
            if (AircraftRender.get(manager, "musicEmitter") != emitter) return;
            long event = (Long)AircraftRender.get(manager, "musicCombinedEvent");
            if (event != 0 && isStockMusic()) emitter.setVolume(event, 0);
        } catch (RuntimeException | LinkageError failure) {
            unsupported = true;
            AircraftRender.failure("stock menu audio", failure);
        }
    }
}
