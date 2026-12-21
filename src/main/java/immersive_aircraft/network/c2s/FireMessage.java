package immersive_aircraft.network.c2s;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.InventoryVehicleEntity;

public class FireMessage extends Message {

    private SeatContext context;

    public FireMessage from(immersive_aircraft.entity.VehicleEntity vehicle, net.minecraft.entity.Entity operator) {
        context = new SeatContext(vehicle, operator);
        return this;
    }

    private int slot;
    private int index;
    public Vec3d direction;

    public FireMessage() {}

    public FireMessage(int slot, int index, Vec3d direction) {
        this.slot = slot;
        this.index = index;
        this.direction = direction;
    }

    public int getSlot() {
        return slot;
    }

    public int getIndex() {
        return index;
    }

    @Override
    protected void decode(PacketBuffer b) {
        slot = b.readInt();
        index = b.readInt();
        direction = new Vec3d(b.readFloat(), b.readFloat(), b.readFloat());
        context = SeatContext.read(b);
    }

    @Override
    public void encode(PacketBuffer b) {
        b.writeInt(slot);
        b.writeInt(index);
        b.writeFloat((float) direction.x);
        b.writeFloat((float) direction.y);
        b.writeFloat((float) direction.z);
        if (context != null) context.write(b);
    }

    @Override
    public void receive(EntityPlayer e) {
        if (context != null && !context.matches(e)) return;
        // the direction comes straight from the client
        double length = direction.length();
        if (!Double.isFinite(length) || length < 1.0e-4) {
            return;
        }
        net.minecraft.entity.Entity root = immersive_aircraft.entity.VehicleEntity.rootVehicle(e);
        if (root instanceof InventoryVehicleEntity && ((InventoryVehicleEntity) root).isPassenger(e)) {
            ((InventoryVehicleEntity) root).fireWeapon(e, slot, index, direction.scale(1.0 / length));
        }
    }
}
