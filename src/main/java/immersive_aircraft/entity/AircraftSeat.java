package immersive_aircraft.entity;

import net.minecraft.entity.Entity;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.compat.Matrix3f;
import immersive_aircraft.compat.Vec3f;

/** Keep the camera and aircraft on the same pair of tick poses, independent of rider update order. */
final class AircraftSeat {

    private AircraftSeat() {}

    private static Vec3f offset(Vec3d local, float yaw, float pitch, float roll) {
        Matrix3f rotation = Matrix3f.scale(1, 1, 1);
        rotation.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-yaw));
        rotation.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(pitch));
        rotation.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(roll));
        Vec3f result = new Vec3f(local);
        result.transform(rotation);
        return result;
    }

    /** 1.7 stores the player's entity origin above its feet. Express the mount relative to those feet. */
    private static double getVehicleAttachmentPointY(Entity rider) {
        return rider.yOffset - rider.getYOffset();
    }

    static void place(VehicleEntity plane, Entity rider, Vec3d local, boolean client) {
        place(plane, rider, local, local, client);
    }

    static void place(VehicleEntity plane, Entity rider, Vec3d previous, Vec3d local, boolean client) {
        // Only the small seat offset belongs in the float matrix. Keep world coordinates as doubles.
        // RenderPlayer subtracts yOffset in world space before rotating the rider model.
        // Rotate only the seat-to-feet offset, then restore the vanilla entity origin vertically.
        double height = rider.yOffset;
        double attachment = getVehicleAttachmentPointY(rider);
        Vec3d base = local.add(0, -attachment, 0);
        Vec3f now = offset(base, plane.getYaw(), plane.getPitch(), plane.getRoll());
        rider.setPosition(plane.posX + now.getX(), plane.posY + now.getY() + height, plane.posZ + now.getZ());
        if (!client || plane.ticksExisted == 0) return;

        // In 1.7.10 updateRidden may snapshot the rider after the plane already moved its seat.
        Vec3f before = offset(
            previous == local ? base : previous.add(0, -attachment, 0),
            plane.prevRotationYaw,
            plane.prevRotationPitch,
            plane.prevRoll);
        rider.prevPosX = rider.lastTickPosX = plane.lastTickPosX + before.getX();
        rider.prevPosY = rider.lastTickPosY = plane.lastTickPosY + before.getY() + height;
        rider.prevPosZ = rider.lastTickPosZ = plane.lastTickPosZ + before.getZ();
    }
}
