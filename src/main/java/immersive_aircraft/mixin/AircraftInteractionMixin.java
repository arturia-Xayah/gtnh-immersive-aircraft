package immersive_aircraft.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import immersive_aircraft.entity.VehicleEntity;

@Mixin(NetHandlerPlayServer.class)
public class AircraftInteractionMixin {

    @Redirect(
        method = "processUseEntity",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/player/EntityPlayerMP;getDistanceSqToEntity(Lnet/minecraft/entity/Entity;)D"))
    private double immersiveAircraft$shapeReach(EntityPlayerMP player, Entity target) {
        return target instanceof VehicleEntity
            ? ((VehicleEntity) target)
                .distanceToShapesSquared(player.posX, player.posY + player.getEyeHeight(), player.posZ)
            : player.getDistanceSqToEntity(target);
    }
}
