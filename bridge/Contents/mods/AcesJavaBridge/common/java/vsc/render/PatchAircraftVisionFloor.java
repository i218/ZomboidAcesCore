package vsc.render;
import me.zed_0xff.zombie_buddy.Patch;
import zombie.characters.IsoPlayer;
import zombie.iso.IsoMovingObject;

@Patch(className="zombie.iso.IsoMovingObject",methodName="getZ",strictMatch=true)
public final class PatchAircraftVisionFloor {
 @Patch.OnExit public static void exit(@Patch.This IsoMovingObject object,@Patch.Return(readOnly=false) float height){
  if(object instanceof IsoPlayer player)height=AircraftVision.floor(player,height);
 }
}
