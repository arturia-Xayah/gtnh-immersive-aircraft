package immersive_aircraft.network.c2s;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;

public class ControlMessage extends Message {

    private float x, y, z;
    private int planeId, seatId, sequence;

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
            if (b.readableBytes() != 12) throw new IllegalArgumentException("Invalid input length");
            planeId = b.readInt();
            seatId = b.readInt();
            sequence = b.readInt();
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
        }
    }

    @Override
    public void receive(EntityPlayer player) {
        Entity root = VehicleEntity.rootVehicle(player);
        if (sequence > 0) {
            if (root instanceof immersive_aircraft.entity.BiplaneEntity && root.getEntityId() == planeId)
                ((immersive_aircraft.entity.BiplaneEntity) root).flight.accept(player, seatId, sequence, x, y, z);
        } else if (root instanceof VehicleEntity) {
            ((VehicleEntity) root).acceptInputs(player, x, y, z);
        }
    }
}
