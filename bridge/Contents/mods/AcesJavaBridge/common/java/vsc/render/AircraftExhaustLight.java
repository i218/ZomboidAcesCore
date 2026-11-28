package vsc.render;
import java.util.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zombie.vehicles.BaseVehicle;
import zombie.core.skinnedmodel.model.ModelSlotRenderData;
import se.krka.kahlua.integration.annotations.LuaMethod;
/** Immutable model-frame positions, using Viewpoint's bounded native point lights. */
public final class AircraftExhaustLight {
 private AircraftExhaustLight(){}
 private record Spec(Vector3f point,float heat,float radius){}
 private record Light(Vector3f point,float red,float green,float blue,float radius){}
 private record Point(Vector3f point,float red,float green,float blue,float radius){}
 private static final Map<BaseVehicle,Map<Integer,Point>> points=Collections.synchronizedMap(new WeakHashMap<>());
 @LuaMethod(name="VSCSetAircraftPointLight",global=true)
 public static synchronized void point(BaseVehicle v,int id,double x,double y,double z,double red,double green,double blue,double radius){
  if(v==null||id<0||id>15)return;
  if(radius<=0){var entries=points.get(v);if(entries!=null){entries.remove(id);if(entries.isEmpty())points.remove(v);}return;}
  if(!AircraftSpeed.registered(v)||!Double.isFinite(x+y+z+red+green+blue+radius)||Math.abs(x)+Math.abs(y)+Math.abs(z)>100||Math.min(red,Math.min(green,blue))<0||Math.max(red,Math.max(green,blue))>2||radius>8)return;
  points.computeIfAbsent(v,k->new HashMap<>()).put(id,new Point(new Vector3f((float)x,(float)y,(float)z),(float)red,(float)green,(float)blue,(float)radius));
 }
 private static final Map<BaseVehicle,Spec> sources=Collections.synchronizedMap(new WeakHashMap<>());
 private static final Map<Object,Snapshot> scenes=new WeakHashMap<>();
 private static volatile java.lang.reflect.Method round;
 private static final class Snapshot {long frame;boolean applied;Map<Integer,Light> lights=new LinkedHashMap<>();Snapshot(long n){frame=n;}}
 public static synchronized void begin(Object frame){
  try {
   Object scene=AircraftRender.get(frame,"scene");long number=((Number)AircraftRender.get(frame,"number")).longValue();
   if(sources.isEmpty()&&points.isEmpty()){scenes.remove(scene);return;}
   Snapshot old=scenes.get(scene);if(old==null || old.frame!=number)scenes.put(scene,new Snapshot(number));
  }catch(Throwable t){AircraftRender.failure("exhaust light frame",t);}
 }
 @LuaMethod(name="VSCSetAircraftExhaustLight",global=true)
 public static void update(BaseVehicle v,double x,double y,double z,double heat,double radius){
  if(v==null)return;if(heat<=0){sources.remove(v);return;}
  if(!AircraftSpeed.registered(v) || !Double.isFinite(x+y+z+heat+radius) || Math.abs(x)+Math.abs(y)+Math.abs(z)>100 || heat>2 || radius<1 || radius>8)return;
  sources.put(v,new Spec(new Vector3f((float)x,(float)y,(float)z),(float)heat,(float)radius));
 }
 public static synchronized void stage(Object scene,long frame,int id,Vector3f point,float heat,float radius){
  Snapshot snapshot=scenes.get(scene);if(snapshot==null || snapshot.frame!=frame){snapshot=new Snapshot(frame);scenes.put(scene,snapshot);}
  if(snapshot.lights.size()<32 || snapshot.lights.containsKey(id))snapshot.lights.put(id,new Light(new Vector3f(point),heat,heat*.42f,heat*.12f,radius));
 }
 public static void capture(Object frame,ModelSlotRenderData slot,BaseVehicle v){
  try {
   Spec spec=sources.get(v);var extras=points.get(v);if(spec==null&&extras==null || slot==null || slot.modelData.isEmpty())return;
   var root=slot.modelData.get(0);if(root.xfrm==null)return;
   Class<?> capture=Class.forName("viewpoint.models.VehicleCapture");
   Matrix4f place=new Matrix4f((Matrix4f)AircraftRender.field(capture,"place").get(null)).mul(root.xfrm);
   Object scene=AircraftRender.get(frame,"scene");long number=((Number)AircraftRender.get(frame,"number")).longValue();
   if(spec!=null){Vector3f point=place.transformPosition(new Vector3f(spec.point));if(point.isFinite())stage(scene,number,v.getId()*17,point,spec.heat,spec.radius);}
   if(extras!=null)synchronized(AircraftExhaustLight.class){
    Snapshot snapshot=scenes.get(scene);if(snapshot!=null)for(var e:extras.entrySet()){
     var light=e.getValue();Vector3f point=place.transformPosition(new Vector3f(light.point));
     if(point.isFinite()&&snapshot.lights.size()<32)snapshot.lights.put(v.getId()*17+e.getKey()+1,new Light(point,light.red,light.green,light.blue,light.radius));
    }
   }
  }catch(Throwable t){AircraftRender.failure("exhaust light snapshot",t);}
 }
 public static synchronized void render(Object scene){
  Snapshot snapshot=scenes.get(scene);if(snapshot==null || snapshot.applied)return;snapshot.applied=true;
  try {
   if(round==null){round=Class.forName("viewpoint.light.Torches").getDeclaredMethod("round",scene.getClass(),float.class,float.class,float.class,float.class,float.class,float.class,float.class);round.setAccessible(true);}
   for(Light light:snapshot.lights.values()) {
    Vector3f p=light.point;
    if(!(Boolean)round.invoke(null,scene,p.x,p.y,p.z,light.radius,light.red,light.green,light.blue))break;
   }
  }catch(Throwable t){AircraftRender.failure("exhaust point light",t);}
 }
}
