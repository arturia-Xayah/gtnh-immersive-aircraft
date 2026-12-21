package immersive_aircraft.network.c2s;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;

/** Official SeatChangeMessage adapted to the 1.7 FML server-thread ingress. */
public final class SeatChangeMessage extends Message {

    private int vehicleId;
    private int seat;

    public SeatChangeMessage() {}

    public SeatChangeMessage(int vehicleId, int seat) {
        this.vehicleId = vehicleId;
        this.seat = seat;
    }

    @Override
    protected void decode(PacketBuffer buffer) {
        vehicleId = buffer.readInt();
        seat = buffer.readInt();
    }

    @Override
    public void encode(PacketBuffer buffer) {
        buffer.writeInt(vehicleId);
        buffer.writeInt(seat);
    }

    @Override
    public void receive(EntityPlayer player) {
        Entity vehicle = VehicleEntity.rootVehicle(player);
        if (vehicle instanceof VehicleEntity && vehicle.getEntityId() == vehicleId
            && player.worldObj.getEntityByID(vehicleId) == vehicle) {
            ((VehicleEntity) vehicle).changeSeat(player, seat);
        }
    }
}
