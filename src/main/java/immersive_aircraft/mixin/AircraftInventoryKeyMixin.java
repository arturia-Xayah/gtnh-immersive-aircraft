package immersive_aircraft.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiInventory;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.network.c2s.CommandMessage;

/** Route the vanilla inventory shortcut to the authoritative aircraft container. */
@Mixin(Minecraft.class)
public class AircraftInventoryKeyMixin {

    @Inject(method = "displayGuiScreen", at = @At("HEAD"), cancellable = true)
    private void immersiveAircraft$inventory(GuiScreen screen, CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (screen instanceof GuiInventory && client.thePlayer != null) {
            // Leave the vanilla inventory available until both ends of the seat attachment agree.
            net.minecraft.entity.Entity root = VehicleEntity.rootVehicle(client.thePlayer);
            if (!(root instanceof InventoryVehicleEntity) || !((VehicleEntity) root).isPassenger(client.thePlayer))
                return;
            NetworkHandler.sendToServer(
                new CommandMessage(CommandMessage.Key.INVENTORY, immersive_aircraft.backport.Vec3d.ZERO)
                    .from((VehicleEntity) root, client.thePlayer));
            ci.cancel();
        }
    }
}
