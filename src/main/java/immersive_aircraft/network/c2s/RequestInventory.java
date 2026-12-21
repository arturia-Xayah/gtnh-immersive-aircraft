package immersive_aircraft.network.c2s;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.network.s2c.InventoryUpdateMessage;

public class RequestInventory extends Message {

    private int vehicleId;

    public RequestInventory() {}

    public RequestInventory(int id) {
        this.vehicleId = id;
    }

    @Override
    protected void decode(PacketBuffer b) {
        vehicleId = b.readInt();
    }

    @Override
    public void encode(PacketBuffer b) {
        b.writeInt(vehicleId);
    }

    @Override
    public void receive(EntityPlayer e) {
        Entity entity = e.worldObj.getEntityByID(vehicleId);
        if (e instanceof EntityPlayerMP && entity instanceof InventoryVehicleEntity
            && !entity.isDead
            && NetworkHandler.getTrackingPlayers(entity)
                .contains(e)) {
            InventoryVehicleEntity vehicle = (InventoryVehicleEntity) entity;
            for (int i = 0; i < vehicle.getInventoryDescription()
                .getLastSyncIndex(); i++) {
                ItemStack stack = vehicle.getInventory()
                    .getStack(i);
                // the client copy starts out empty, so empty slots need no update
                if (!immersive_aircraft.backport.Stacks.empty(stack)) {
                    NetworkHandler
                        .sendToPlayer(new InventoryUpdateMessage(this.vehicleId, i, stack), (EntityPlayerMP) e);
                }
            }
        }
    }
}
