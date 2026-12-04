package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.vehicles.BaseVehicle;

@Patch(className="zombie.vehicles.BaseVehicle",methodName="applyAccumulatedImpulsesFromHitObjectsToPhysics",strictMatch=true)
public final class PatchAircraftControlImpulse {
    @Patch.OnEnter
    public static void enter(@Patch.This BaseVehicle vehicle) {
        AircraftControlImpulse.beforeNativeDrain(vehicle);
    }
}
