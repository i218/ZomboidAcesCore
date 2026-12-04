package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;

@Patch(className="zombie.debug.DebugLog",methodName="log")
public final class PatchAircraftSoundPitchLog {
    @Patch.OnEnter(skipOn=true)
    public static boolean enter(@Patch.Argument(0) Object message) {
        return AircraftSoundPitch.suppress(message);
    }
}
