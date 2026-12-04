package vsc.render;
import me.zed_0xff.zombie_buddy.Patch;
import zombie.inventory.ItemContainer;

/** Inventory pages can retain the old seat container through a native vehicle lifecycle change. */
@Patch(className="zombie.inventory.ItemContainer",methodName="isOccupiedVehicleSeat")
public final class PatchDetachedSeatQuery {
 @Patch.OnEnter(skipOn=true)
 public static boolean enter(@Patch.This ItemContainer container){
  var part=container.getVehiclePart();
  return part!=null && part.getVehicle()==null;
 }
}
