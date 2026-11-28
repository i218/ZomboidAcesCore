package vsc.render;
import java.util.*;
import se.krka.kahlua.integration.annotations.LuaMethod;
import zombie.characters.IsoPlayer;
import zombie.iso.*;
import zombie.network.*;
import zombie.vehicles.BaseVehicle;
/** Main-thread, bounded destination preparation; no permanent chunk leases. */
public final class AircraftTeleport {
 private AircraftTeleport(){}
 private static final Map<BaseVehicle,Long> held=new WeakHashMap<>();
 @LuaMethod(name="VSCRequestOrdnanceTile",global=true)
 public static boolean requestOrdnanceTile(double x,double y){
  if(!GameServer.server||ServerMap.instance==null||!Double.isFinite(x)||!Double.isFinite(y)
    ||Math.abs(x)>=10_000_000||Math.abs(y)>=10_000_000)return false;
  var map=ServerMap.instance;
  map.importantAreaIn(map.worldSquareToServerCellXY((int)Math.floor(x)),map.worldSquareToServerCellXY((int)Math.floor(y)));
  return true;
 }
 @LuaMethod(name="VSCPrepareAircraftTeleport",global=true)
 public static boolean prepare(double x,double y){
  if(!GameServer.server||ServerMap.instance==null||!Double.isFinite(x)||!Double.isFinite(y)
    ||Math.abs(x)>10_000_000||Math.abs(y)>10_000_000)return false;
  ServerMap map=ServerMap.instance;
  // Server cells, not the obsolete ten-square chunk coordinates. Keep the
  // aircraft's whole immediate physics neighbourhood relevant until commit.
  for(int cy=map.worldSquareToServerCellXY((int)Math.floor(y)-24);cy<=map.worldSquareToServerCellXY((int)Math.floor(y)+24);cy++)
   for(int cx=map.worldSquareToServerCellXY((int)Math.floor(x)-24);cx<=map.worldSquareToServerCellXY((int)Math.floor(x)+24);cx++)
    map.importantAreaIn(cx,cy);
  for(int dy=-24;dy<=24;dy+=8)for(int dx=-24;dx<=24;dx+=8)
   if(map.getGridSquare((int)Math.floor(x)+dx,(int)Math.floor(y)+dy,0)==null)return false;
  return true;
 }
 @LuaMethod(name="VSCHoldAircraftTeleport",global=true)
 public static void hold(BaseVehicle vehicle,boolean value){
  if(vehicle==null)return;
  if(!value){held.remove(vehicle);return;}
  if(!GameServer.server&&AircraftSpeed.registered(vehicle))held.put(vehicle,System.nanoTime());
 }
 public static boolean held(BaseVehicle vehicle){
  Long at=held.get(vehicle);if(at==null)return false;
  if(vehicle.isRemovedFromWorld()||!AircraftSpeed.registered(vehicle)||System.nanoTime()-at>60_000_000_000L){held.remove(vehicle);return false;}
  boolean local=false;
  for(int i=0;i<IsoPlayer.numPlayers;i++){
   IsoPlayer p=IsoPlayer.players[i];if(p!=null&&!p.isDead()&&p.getVehicle()==vehicle)local=true;
  }
  if(!local){held.remove(vehicle);return false;}
  return true;
 }
 @LuaMethod(name="VSCSyncAircraftTeleportSquare",global=true)
 public static boolean sync(BaseVehicle vehicle){
  if(vehicle==null)return false;
  IsoGridSquare square=GameServer.server?ServerMap.instance.getGridSquare((int)Math.floor(vehicle.getX()),(int)Math.floor(vehicle.getY()),0)
   :IsoWorld.instance.currentCell.getGridSquare((int)Math.floor(vehicle.getX()),(int)Math.floor(vehicle.getY()),0);
  if(square==null)return false;
  IsoChunk chunk=square.getChunk();if(chunk==null)return false;
  if(vehicle.chunk!=chunk){
   if(vehicle.chunk!=null)vehicle.chunk.vehicles.remove(vehicle);
   vehicle.chunk=chunk;if(!chunk.vehicles.contains(vehicle))chunk.vehicles.add(vehicle);
  }
  vehicle.setCurrentSquare(square);return true;
 }
}
