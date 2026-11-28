package vsc.render;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Base64;
import se.krka.kahlua.integration.annotations.LuaMethod;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.LuaManager;
import zombie.ZomboidFileSystem;
import zombie.core.logger.ExceptionLogger;
import zombie.core.physics.Transform;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;
import zombie.iso.IsoWorld;
import zombie.network.GameClient;
import zombie.scripting.ScriptManager;
import zombie.vehicles.BaseVehicle;
import zombie.vehicles.VehiclesDB2;

/** Full stock vehicle save format for server-owned transport. Lua owns the transaction. */
public final class VehicleTransport {
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final int SEGMENT = 8192;
    private VehicleTransport() {}

    @LuaMethod(name="VSCCaptureVehicleTransport", global=true)
    public static KahluaTable capture(BaseVehicle vehicle) {
        if (GameClient.client || vehicle == null || vehicle.getCurrentSquare() == null) return null;
        try {
            var bytes = ByteBuffer.allocate(MAX_BYTES);
            vehicle.save(bytes, false);
            String encoded = Base64.getEncoder().encodeToString(
                java.util.Arrays.copyOf(bytes.array(), bytes.position()));
            KahluaTable snapshot = LuaManager.platform.newTable();
            snapshot.rawset("version", (double) IsoWorld.getWorldVersion());
            float height = vehicle.jniTransform.origin.y
                - vehicle.getCurrentSquare().getZ() * BaseVehicle.PHYSICS_Z_SCALE * 3f;
            snapshot.rawset("height", (double) height);
            for (int i = 0; i < encoded.length(); i += SEGMENT)
                snapshot.rawset(1 + i / SEGMENT, encoded.substring(i, Math.min(i + SEGMENT, encoded.length())));
            return snapshot;
        } catch (Exception ex) {
            ExceptionLogger.logException(ex);
            return null;
        }
    }

    @LuaMethod(name="VSCSpawnVehicleTransport", global=true)
    public static BaseVehicle spawn(KahluaTable snapshot, String script, IsoGridSquare square, double heading) {
        if (GameClient.client || snapshot == null || square == null || !square.TreatAsSolidFloor()
                || !Double.isFinite(heading) || ScriptManager.instance.getVehicle(script) == null) return null;
        BaseVehicle vehicle = null;
        boolean published = false;
        try {
            vehicle = decode(snapshot,square);
            if (vehicle == null || !script.equals(vehicle.getScriptName())) return null;
            vehicle.setScript(script);
            vehicle.setPreviouslyEntered(true);
            int level = square.getZ();
            vehicle.setX(square.getX() + .5f);
            vehicle.setY(square.getY() + .5f);
            vehicle.setZ(level);
            float height = ((Number) snapshot.rawget("height")).floatValue();
            vehicle.savedPhysicsZ = level * BaseVehicle.PHYSICS_Z_SCALE * 3f + height;
            vehicle.savedRot.rotationY((float) Math.toRadians(heading));
            vehicle.jniTransform.setRotation(vehicle.savedRot);
            vehicle.chunk = square.getChunk();
            vehicle.setCurrentSquare(square);
            VehiclesDB2.instance.setVehicleLoaded(vehicle);
            VehiclesDB2.instance.setVehicleUnloaded(vehicle);
            vehicle.chunk.vehicles.add(vehicle);
            published = true;
            vehicle.addToWorld();
            if (Float.isFinite(height)) {
                Transform transform = vehicle.getWorldTransform(new Transform());
                transform.origin.y = vehicle.savedPhysicsZ;
                vehicle.setWorldTransform(transform);
            }
            vehicle.setZ(level);
            vehicle.setCurrentSquare(square);
            return vehicle;
        } catch (Exception ex) {
            if (published && vehicle != null) vehicle.permanentlyRemove();
            ExceptionLogger.logException(ex);
            return null;
        }
    }

    private static BaseVehicle decode(KahluaTable snapshot, IsoGridSquare square) throws java.io.IOException {
        StringBuilder encoded = new StringBuilder();
        for (int i = 1; snapshot.rawget(i) instanceof String segment; i++) {
            if (segment.length() > SEGMENT || encoded.length() > (MAX_BYTES * 4 / 3 + 4)) return null;
            encoded.append(segment);
        }
        return decode(Base64.getDecoder().decode(encoded.toString()),
            ((Number) snapshot.rawget("version")).intValue(),square);
    }

    private static BaseVehicle decode(byte[] payload,int version,IsoGridSquare square) throws java.io.IOException {
        if (payload.length == 0 || payload.length > MAX_BYTES) return null;
        var bytes = ByteBuffer.wrap(payload);
        if (!(IsoObject.factoryFromFileInput(square.getCell(), bytes) instanceof BaseVehicle vehicle)) return null;
        vehicle.load(bytes,version,false);
        return bytes.hasRemaining() ? null : vehicle;
    }

    @LuaMethod(name="VSCVerifyVehicleTransport",global=true)
    public static boolean verify(KahluaTable snapshot, BaseVehicle actual) {
        if (GameClient.client || snapshot == null || actual == null || actual.getCurrentSquare() == null) return false;
        try {
            return sameStoredParts(decode(snapshot,actual.getCurrentSquare()),actual);
        } catch (Exception ex) {
            ExceptionLogger.logException(ex);
            return false;
        }
    }

    /** Existing transport mods can verify their stock payload before publishing a replacement. */
    @LuaMethod(name="VSCVerifyVehicleTransportPayload",global=true)
    public static boolean verifyPayload(byte[] payload, int version, IsoGridSquare square, BaseVehicle actual) {
        if (GameClient.client || payload==null || square==null || actual==null) return false;
        try {
            return sameStoredParts(decode(payload,version,square),actual);
        } catch (Exception ex) {
            ExceptionLogger.logException(ex);
            return false;
        }
    }

    private static boolean sameStoredParts(BaseVehicle expected,BaseVehicle actual) throws java.io.IOException {
        if (expected==null || !expected.getScriptName().equals(actual.getScriptName())
                || expected.getPartCount()!=actual.getPartCount()) return false;
        var left=ByteBuffer.allocate(MAX_BYTES);
        var right=ByteBuffer.allocate(MAX_BYTES);
        if (expected.getCurrentKey()!=null) expected.getCurrentKey().saveWithSize(left,false);
        if (actual.getCurrentKey()!=null) actual.getCurrentKey().saveWithSize(right,false);
        if (!left.flip().equals(right.flip())) return false;
        for (int i=0;i<expected.getPartCount();i++) {
            var part=expected.getPartByIndex(i);
            var restored=actual.getPartById(part.getId());
            if (restored==null) return false;
            left.clear();right.clear();
            part.save(left);
            restored.save(right);
            if (!left.flip().equals(right.flip())) return false;
        }
        return true;
    }

    @LuaMethod(name="VSCSaveVehicleTransport",global=true)
    public static int save(BaseVehicle vehicle) {
        if (GameClient.client || vehicle==null || !VehiclesDB2.instance.isVehicleLoaded(vehicle)) return -1;
        VehiclesDB2.instance.updateVehicle(vehicle);
        return vehicle.getSqlId();
    }

    @LuaMethod(name="VSCVehicleTransportSaved",global=true)
    public static boolean saved(int id, String receipt) {
        if (GameClient.client || id < 1 || receipt == null || receipt.length() != 36) return false;
        var path=Path.of(ZomboidFileSystem.instance.getCurrentSaveDir()).toAbsolutePath().resolve("vehicles.db");
        if (!Files.isRegularFile(path)) return false;
        try (var connection=DriverManager.getConnection("jdbc:sqlite:"+path.toUri()+"?mode=ro");
             var query=connection.prepareStatement("SELECT 1 FROM vehicles WHERE id=? AND instr(data,?)>0")) {
            query.setQueryTimeout(1);
            query.setInt(1,id);
            query.setBytes(2,receipt.getBytes(StandardCharsets.UTF_8));
            try (var rows=query.executeQuery()) { return rows.next(); }
        } catch (java.sql.SQLException ex) {
            return false;
        }
    }
}
