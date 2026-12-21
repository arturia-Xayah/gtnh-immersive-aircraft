package immersive_aircraft.network.c2s;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.VehicleEntity;

public class ControlMessage extends Message {

    private float x, y, z;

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
    }

    @Override
    public void encode(PacketBuffer b) {
        b.writeFloat(x);
        b.writeFloat(y);
        b.writeFloat(z);
    }

    @Override
    public void receive(EntityPlayer player) {
        Entity root = VehicleEntity.rootVehicle(player);
        if (root instanceof VehicleEntity) ((VehicleEntity) root).acceptInputs(player, x, y, z);
    }
}
