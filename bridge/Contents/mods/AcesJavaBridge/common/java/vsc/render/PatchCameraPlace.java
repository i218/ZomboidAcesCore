package vsc.render;
import me.zed_0xff.zombie_buddy.Patch;
@Patch(className="viewpoint.camera.CameraView",methodName="place")
public class PatchCameraPlace {
 @Patch.OnEnter(skipOn=true) public static boolean enter(@Patch.Argument(0) Object frame,@Patch.Argument(1) float yaw,@Patch.Argument(2) float pitch,@Patch.Argument(3) Object out,@Patch.Local("vscChaseHandled") boolean handled) {
  try{handled=AircraftChase.place(frame,yaw,pitch,(float[])out);return handled;}catch(Throwable t){AircraftRender.failure("aircraft chase placement",t);return false;}
 }
 @Patch.OnExit public static void exit(@Patch.Local("vscChaseHandled") boolean handled,@Patch.Return(readOnly=false) boolean result){if(handled)result=true;}
}
