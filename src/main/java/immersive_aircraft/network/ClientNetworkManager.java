package immersive_aircraft.network;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.network.s2c.FireResponse;
import immersive_aircraft.network.s2c.InventoryUpdateMessage;

public class ClientNetworkManager implements NetworkManager {

    @Override
    public void handleInventoryUpdate(InventoryUpdateMessage message) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.theWorld != null && client.thePlayer != null) {
            Entity entity = client.theWorld.getEntityByID(message.getVehicle());
            if (entity instanceof InventoryVehicleEntity) {
                InventoryVehicleEntity vehicle = (InventoryVehicleEntity) entity;
                if (message.getIndex() >= 0 && message.getIndex() < vehicle.getInventoryDescription()
                    .getLastSyncIndex()) vehicle.getInventory()
                        .setStack(message.getIndex(), message.getStack());
            }
        }
    }

    @Override
    public void handleFire(FireResponse response) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.theWorld != null) {
            // Particles
            java.util.Random random = client.theWorld.rand;
            double r = 0.1;
            for (int t = 0; t < 2; ++t) {
                for (int i = 0; i < 5; ++i) {
                    client.theWorld.spawnParticle(
                        t == 0 ? immersive_aircraft.backport.Particles.FLAME
                            : immersive_aircraft.backport.Particles.SMOKE_NORMAL,
                        response.x,
                        response.y,
                        response.z,
                        response.vx + (random.nextDouble() - 0.5) * r,
                        response.vy + (random.nextDouble() - 0.5) * r,
                        response.vz + (random.nextDouble() - 0.5) * r);
                }
            }
        }
    }
}
