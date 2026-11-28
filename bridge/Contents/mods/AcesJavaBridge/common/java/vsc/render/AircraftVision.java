package vsc.render;
import zombie.characters.IsoPlayer;
import zombie.vehicles.BaseVehicle;
/** Only native LOS input: never change real speed, physics or manual head look. */
public final class AircraftVision {
 private AircraftVision(){}
 private static final ThreadLocal<BaseVehicle> scope=new ThreadLocal<>();
 public static BaseVehicle enter(int index){
  BaseVehicle previous=scope.get();BaseVehicle current=null;
  if(index>=0 && index<IsoPlayer.players.length){var p=IsoPlayer.players[index];if(p!=null)current=p.getVehicle();}
  if(current!=null && AircraftSpeed.registered(current))scope.set(current);else scope.remove();return previous;
 }
 public static void exit(BaseVehicle previous){if(previous==null)scope.remove();else scope.set(previous);}
 public static float speed(BaseVehicle vehicle,float actual){return scope.get()==vehicle && vehicle!=null?Math.abs(actual):actual;}
}
