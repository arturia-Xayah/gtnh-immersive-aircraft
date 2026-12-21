package immersive_aircraft.network.c2s;

import net.minecraft.entity.Entity;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.entity.VehicleEntity;

/** Actions can cross a seat swap in transit. Check the mount and its logical role before dispatch. */
final class SeatContext {

    private final int vehicleId, mountId, order;

    SeatContext(VehicleEntity vehicle, Entity operator) {
        vehicleId = vehicle.getEntityId();
        order = vehicle.getPassengerSeat(operator);
        mountId = order < 0 ? -1 : operator.ridingEntity.getEntityId();
    }

    private SeatContext(PacketBuffer buffer) {
        vehicleId = buffer.readInt();
        mountId = buffer.readInt();
        order = buffer.readInt();
    }

    static SeatContext read(PacketBuffer buffer) {
        // Older clients sent no trailer. Their requests still require normal server-side authorization.
        if (buffer.readableBytes() == 0) return null;
        if (buffer.readableBytes() != 12) throw new IllegalArgumentException("Invalid seat context");
        return new SeatContext(buffer);
    }

    void write(PacketBuffer buffer) {
        buffer.writeInt(vehicleId);
        buffer.writeInt(mountId);
        buffer.writeInt(order);
    }

    boolean matches(Entity operator) {
        Entity root = VehicleEntity.rootVehicle(operator);
        return order >= 0 && root instanceof VehicleEntity
            && !root.isDead
            && operator.isEntityAlive()
            && root.getEntityId() == vehicleId
            && operator.ridingEntity != null
            && operator.ridingEntity.getEntityId() == mountId
            && ((VehicleEntity) root).getPassengerSeat(operator) == order;
    }
}
