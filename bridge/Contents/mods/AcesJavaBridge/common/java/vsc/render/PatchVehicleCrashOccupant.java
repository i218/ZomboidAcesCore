package vsc.render;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.characters.IsoGameCharacter;

@Patch(className="zombie.vehicles.BaseVehicle",methodName="addRandomDamageFromCrash",strictMatch=true)
public final class PatchVehicleCrashOccupant {
 @Patch.OnEnter(skipOn=true)
 public static boolean skipMissingBodyDamage(@Patch.Argument(0) IsoGameCharacter occupant){
  // Some modded NPCs occupy a real vehicle seat without a vanilla injury model.
  return occupant!=null && occupant.getBodyDamage()==null;
 }
}
