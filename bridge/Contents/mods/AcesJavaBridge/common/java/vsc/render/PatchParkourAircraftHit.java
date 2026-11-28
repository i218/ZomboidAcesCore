package vsc.render;
import me.zed_0xff.zombie_buddy.Patch;
import zombie.characters.IsoGameCharacter;
import zombie.iso.Vector2;
import zombie.vehicles.BaseVehicle;
@Patch(className="sourcemove.Floors",methodName="onVehicleHitTest",strictMatch=true)
public class PatchParkourAircraftHit {
 @Patch.OnExit public static void exit(@Patch.Argument(0) BaseVehicle v,@Patch.Argument(1) IsoGameCharacter c,@Patch.Return(readOnly=false) Vector2 value){if(c instanceof zombie.characters.IsoPlayer&&AircraftWalkSurface.above(v,c.getX(),c.getY(),c.getZ()))value=null;}
}
