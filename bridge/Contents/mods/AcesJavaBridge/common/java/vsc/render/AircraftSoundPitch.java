package vsc.render;

import se.krka.kahlua.integration.annotations.LuaMethod;
import zombie.audio.BaseSoundEmitter;

/** Keep the engine's pitch updates while silencing their per-instance trace on B42.22. */
public final class AircraftSoundPitch {
    private static final ThreadLocal<Boolean> updating = new ThreadLocal<>();

    private AircraftSoundPitch() {}

    @LuaMethod(name="VSCSetAircraftSoundPitch",global=true)
    public static void set(BaseSoundEmitter emitter,long channel,float pitch) {
        if (emitter == null || channel == 0 || !Float.isFinite(pitch)) return;
        updating.set(true);
        try { emitter.setPitch(channel,pitch); }
        finally { updating.remove(); }
    }

    public static boolean suppress(Object message) {
        return "Set pitch for Instance".equals(message) && updating.get() != null;
    }
}
