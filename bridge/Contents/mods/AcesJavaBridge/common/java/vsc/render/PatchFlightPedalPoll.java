package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import org.lwjglx.input.GamepadState;

@Patch(className="org.lwjglx.input.Controllers", methodName="poll", strictMatch=true)
public final class PatchFlightPedalPoll {
    @Patch.OnExit
    public static void exit(@Patch.Argument(0) GamepadState[] states) {
        FlightPedalAxes.poll();
    }
}
