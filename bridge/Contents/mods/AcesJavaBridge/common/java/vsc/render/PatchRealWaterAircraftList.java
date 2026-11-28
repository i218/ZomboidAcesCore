package vsc.render;
import java.util.Set;
import zombie.vehicles.BaseVehicle;
import me.zed_0xff.zombie_buddy.Patch;
@Patch(className="zombie.iso.IsoCell",methodName="getVehicles",strictMatch=true)
public final class PatchRealWaterAircraftList {
 @Patch.OnExit public static void exit(@Patch.Return(readOnly=false) Set<BaseVehicle> vehicles){vehicles=AircraftRealWater.vehicles(vehicles);}
}
