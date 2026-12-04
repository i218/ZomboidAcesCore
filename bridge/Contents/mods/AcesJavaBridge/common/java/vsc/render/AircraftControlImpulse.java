package vsc.render;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import se.krka.kahlua.integration.annotations.LuaMethod;
import zombie.vehicles.BaseVehicle;

/** Expire only the angular impulses queued by the local flight solver. */
public final class AircraftControlImpulse {
    private static final long MAX_AGE_NANOS = 75_000_000L;
    private static final Map<BaseVehicle,Map<Object,Long>> pending = new WeakHashMap<>();
    private record QueueAccess(Field impulses, Method release) {}
    private static final QueueAccess access = resolve();

    private AircraftControlImpulse() {}

    private static QueueAccess resolve() {
        try {
            Field impulses = BaseVehicle.class.getDeclaredField("impulsesFromHitObjects");
            Class<?> impulse = Class.forName("zombie.vehicles.BaseVehicle$VehicleImpulse");
            Method release = impulse.getDeclaredMethod("release");
            impulses.setAccessible(true);
            release.setAccessible(true);
            return new QueueAccess(impulses,release);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            AircraftRender.failure("flight control impulse queue",failure);
            return null;
        }
    }

    private static ArrayList<?> queue(BaseVehicle vehicle) throws IllegalAccessException {
        return (ArrayList<?>)access.impulses.get(vehicle);
    }

    @LuaMethod(name="VSCApplyAircraftControlCouple",global=true)
    public static boolean apply(BaseVehicle vehicle,float x1,float y1,float z1,float x2,float y2,float z2,
            float dx,float dy,float dz,float amount,boolean fullDebug)
            throws IllegalAccessException {
        if (access == null || !AircraftSpeed.registered(vehicle)) return false;
        var queue = queue(vehicle);
        int before = queue.size();
        long at = System.nanoTime();
        if (!AircraftImpulseLog.apply(vehicle,x1,y1,z1,dx,dy,dz,amount,fullDebug)) return false;
        int middle = queue.size();
        if (!AircraftImpulseLog.apply(vehicle,x2,y2,z2,-dx,-dy,-dz,amount,fullDebug))
            throw new IllegalStateException("Aircraft authority changed while queuing a torque couple");
        // Use one timestamp for both halves. Expiring only one would turn the
        // torque into a net force. Leave an altered native enqueue path alone.
        if (middle == before+1 && queue.size() == middle+1) {
            remember(vehicle,queue.get(before),at);
            remember(vehicle,queue.get(middle),at);
        }
        return true;
    }

    static synchronized void remember(BaseVehicle vehicle,Object impulse,long at) {
        pending.computeIfAbsent(vehicle,v -> new IdentityHashMap<>()).put(impulse,at);
    }

    public static void beforeNativeDrain(BaseVehicle vehicle) {
        try { discardExpired(vehicle,System.nanoTime()); }
        catch (ReflectiveOperationException | RuntimeException failure) {
            AircraftRender.failure("discard expired flight control impulse",failure);
        }
    }

    static void discardExpired(BaseVehicle vehicle,long now) throws ReflectiveOperationException {
        Map<Object,Long> entries;
        // The native consumer drains the remainder in this call, including
        // on clients without authority. Never track a pooled object past it.
        synchronized (AircraftControlImpulse.class) { entries = pending.remove(vehicle); }
        if (entries == null) return;
        boolean waiting = AircraftStreamingMotion.waitingForChunks(vehicle);
        var iterator = queue(vehicle).iterator();
        while (iterator.hasNext()) {
            Object impulse = iterator.next();
            Long at = entries.get(impulse);
            if (at != null && (waiting || now-at >= MAX_AGE_NANOS)) {
                iterator.remove();
                access.release.invoke(impulse);
            }
        }
    }
}
