package vsc.render;
import java.util.*;
import zombie.vehicles.BaseVehicle;
/** Real Water owns cars; aircraft already have their own water-contact model. */
public final class AircraftRealWater {
 private AircraftRealWater(){}
 private static final ThreadLocal<Integer> scope=ThreadLocal.withInitial(()->0);
 public static void enter(){scope.set(scope.get()+1);}
 public static void exit(){int depth=scope.get()-1;if(depth<=0)scope.remove();else scope.set(depth);}
 public static Set<BaseVehicle> vehicles(Set<BaseVehicle> original){
  if(scope.get()==0||original==null)return original;
  Set<BaseVehicle> filtered=null;
  for(BaseVehicle v:original)if(AircraftSpeed.registered(v)){
   if(filtered==null)filtered=new HashSet<>(original);filtered.remove(v);
  }
  return filtered==null?original:filtered;
 }
}
