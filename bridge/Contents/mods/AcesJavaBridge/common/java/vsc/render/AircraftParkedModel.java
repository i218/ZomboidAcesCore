package vsc.render;

import java.util.WeakHashMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import zombie.core.skinnedmodel.model.ModelSlotRenderData;
import zombie.vehicles.BaseVehicle;

/** Stabilize small suspension changes in an external parked aircraft pose. */
public final class AircraftParkedModel {
    private static final float MAX_DRIFT=.06f;
    private static final float MAX_AXIS_DRIFT=.0088f; // approximately half a degree
    private static final WeakHashMap<BaseVehicle,Matrix4f> parked=new WeakHashMap<>();

    private AircraftParkedModel() {}

    public static boolean samePose(Matrix4f previous,Matrix4f current) {
        return new Vector3f(previous.m30(),previous.m31(),previous.m32())
                .distanceSquared(current.m30(),current.m31(),current.m32()) <= MAX_DRIFT*MAX_DRIFT
                && axisDrift(previous.m00(),previous.m01(),previous.m02(),current.m00(),current.m01(),current.m02())
                && axisDrift(previous.m10(),previous.m11(),previous.m12(),current.m10(),current.m11(),current.m12())
                && axisDrift(previous.m20(),previous.m21(),previous.m22(),current.m20(),current.m21(),current.m22());
    }

    private static boolean axisDrift(float ax,float ay,float az,float bx,float by,float bz) {
        float x=ax-bx,y=ay-by,z=az-bz;
        return x*x+y*y+z*z<=MAX_AXIS_DRIFT*MAX_AXIS_DRIFT;
    }

    public static void apply(Object frame,ModelSlotRenderData slot,BaseVehicle v) throws Exception {
        if(AircraftRender.profile(v)==null)return;
        if(AircraftCameraFrame.active(frame) || v.getDriver()!=null || v.jniLinearVelocity.lengthSquared()>.0225f ||
                AircraftRender.elevated(v) || slot.modelData.isEmpty()){
            parked.remove(v);return;
        }
        var root=slot.modelData.get(0).xfrm;
        if(root==null || !root.isFinite() || Math.abs(root.determinant3x3())<1e-7f)return;
        Class<?> capture=Class.forName("viewpoint.models.VehicleCapture");
        Matrix4f place=(Matrix4f)AircraftRender.field(capture,"place").get(null);
        Object scene=AircraftRender.get(frame,"scene");
        // Remove the camera origin and relief datum before comparing positions.
        float x=-AircraftRender.number(frame,"camX");
        float y=AircraftRender.number(frame,"camZ")*AircraftRender.HEIGHT_SCALE+AircraftModelMotion.sink(scene);
        float z=-AircraftRender.number(frame,"camY");
        Matrix4f world=new Matrix4f(place).mul(root).translateLocal(x,y,z);
        if(!world.isFinite())return;
        Matrix4f previous=parked.get(v);
        if(previous==null || !samePose(previous,world)){parked.put(v,world);return;}
        // Correct the shared placement before the renderer captures the model,
        // lamps and individual animation transforms.
        place.set(previous).translateLocal(-x,-y,-z).mul(new Matrix4f(root).invertAffine());
    }
}
