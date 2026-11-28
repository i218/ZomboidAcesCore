package vsc.render;
import me.zed_0xff.zombie_buddy.Patch;
import zombie.vehicles.BaseVehicle;
@Patch(className="zombie.iso.LightingJNI",methodName="updatePlayer",strictMatch=true)
public class PatchAircraftVisionScope {
 @Patch.OnEnter public static void enter(@Patch.Argument(0) int index,@Patch.Local("vscPriorVision") BaseVehicle prior){prior=AircraftVision.enter(index);}
 @Patch.OnExit(onThrowable=Throwable.class) public static void exit(@Patch.Local("vscPriorVision") BaseVehicle prior){AircraftVision.exit(prior);}
}
