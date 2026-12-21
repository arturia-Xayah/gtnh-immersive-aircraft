package immersive_aircraft.network.c2s;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;

public class ControlMessage extends Message {

    private float x, y, z;
    private int planeId, seatId, sequence;
    private boolean hasView;
    private float viewYaw;

    public void withViewYaw(float yaw) {
        hasView = true;
        viewYaw = yaw;
    }

    public ControlMessage(float x, float y, float z, int planeId, int seatId, int sequence) {
        this(x, y, z);
        this.planeId = planeId;
        this.seatId = seatId;
        this.sequence = sequence;
    }

    public ControlMessage() {}

    public ControlMessage(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    protected void decode(PacketBuffer b) {
        x = b.readFloat();
        y = b.readFloat();
        z = b.readFloat();
        if (b.readableBytes() != 0) {
            if (b.readableBytes() != 12 && b.readableBytes() != 16)
                throw new IllegalArgumentException("Invalid input length");
            planeId = b.readInt();
            seatId = b.readInt();
            sequence = b.readInt();
            if (b.readableBytes() == 4) withViewYaw(b.readFloat());
            if (sequence <= 0) throw new IllegalArgumentException("Invalid input frame");
        }
    }

    @Override
    public void encode(PacketBuffer b) {
        b.writeFloat(x);
        b.writeFloat(y);
        b.writeFloat(z);
        if (sequence > 0) {
            b.writeInt(planeId);
            b.writeInt(seatId);
            b.writeInt(sequence);
            if (hasView) b.writeFloat(viewYaw);
        }
    }

    @Override
    public void receive(EntityPlayer player) {
        Entity root = VehicleEntity.rootVehicle(player);
        if (sequence > 0) {
            if (root instanceof immersive_aircraft.entity.EngineAircraft && root.getEntityId() == planeId)
                ((immersive_aircraft.entity.EngineAircraft) root).flight
                    .accept(player, seatId, sequence, x, y, z, hasView ? viewYaw : player.rotationYaw);
        } else if (root instanceof VehicleEntity) {
            ((VehicleEntity) root).acceptLegacyInputs(player, x, y, z);
        }
    }
}
