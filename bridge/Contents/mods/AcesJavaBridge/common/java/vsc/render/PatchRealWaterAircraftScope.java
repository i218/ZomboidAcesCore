package vsc.render;
import me.zed_0xff.zombie_buddy.Patch;
@Patch(className="com.realwater.RwVehicles",methodName="update")
public final class PatchRealWaterAircraftScope {
 @Patch.OnEnter public static void enter(){AircraftRealWater.enter();}
 @Patch.OnExit(onThrowable=Throwable.class) public static void exit(){AircraftRealWater.exit();}
}
