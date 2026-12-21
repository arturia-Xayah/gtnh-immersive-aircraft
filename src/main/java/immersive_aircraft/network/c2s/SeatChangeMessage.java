package immersive_aircraft.network.c2s;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;

/** Official SeatChangeMessage adapted to the 1.7 FML server-thread ingress. */
public final class SeatChangeMessage extends Message {

    private SeatContext context;

    public SeatChangeMessage from(VehicleEntity vehicle, Entity operator) {
        context = new SeatContext(vehicle, operator);
        return this;
    }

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
        context = SeatContext.read(buffer);
    }

    @Override
    public void encode(PacketBuffer buffer) {
        buffer.writeInt(vehicleId);
        buffer.writeInt(seat);
        if (context != null) context.write(buffer);
    }

    @Override
    public void receive(EntityPlayer player) {
        if (context != null && !context.matches(player)) return;
        Entity vehicle = VehicleEntity.rootVehicle(player);
        if (vehicle instanceof VehicleEntity && vehicle.getEntityId() == vehicleId
            && player.worldObj.getEntityByID(vehicleId) == vehicle) {
            ((VehicleEntity) vehicle).changeSeat(player, seat);
        }
    }
}
