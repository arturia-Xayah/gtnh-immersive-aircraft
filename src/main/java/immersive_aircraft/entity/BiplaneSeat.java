package immersive_aircraft.entity;

import net.minecraft.entity.Entity;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.compat.Matrix3f;
import immersive_aircraft.compat.Vec3f;

/** Keep the camera and aircraft on the same pair of tick poses, independent of rider update order. */
final class BiplaneSeat {

    private BiplaneSeat() {}

    private static Vec3f offset(Vec3d local, float yaw, float pitch, float roll) {
        Matrix3f rotation = Matrix3f.scale(1, 1, 1);
        rotation.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-yaw));
        rotation.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(pitch));
        rotation.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(roll));
        Vec3f result = new Vec3f(local);
        result.transform(rotation);
        return result;
    }

    static void place(VehicleEntity plane, Entity rider, Vec3d local, boolean client) {
        // Only the small seat offset belongs in the float matrix. Keep world coordinates as doubles.
        Vec3f now = offset(local, plane.getYaw(), plane.getPitch(), plane.getRoll());
        rider.setPosition(plane.posX + now.getX(), plane.posY + now.getY(), plane.posZ + now.getZ());
        if (!client || plane.ticksExisted == 0) return;

        // In 1.7.10 updateRidden may snapshot the rider after the plane already moved its seat.
        Vec3f before = offset(local, plane.prevRotationYaw, plane.prevRotationPitch, plane.prevRoll);
        rider.prevPosX = rider.lastTickPosX = plane.lastTickPosX + before.getX();
        rider.prevPosY = rider.lastTickPosY = plane.lastTickPosY + before.getY();
        rider.prevPosZ = rider.lastTickPosZ = plane.lastTickPosZ + before.getZ();
    }
}
