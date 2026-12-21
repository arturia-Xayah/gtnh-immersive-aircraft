package immersive_aircraft.mixin;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import immersive_aircraft.entity.VehicleEntity;

/**
 * Port of the 1.16 {@code PlayerEntityRendererMixin}: the player model must not use the sneaking
 * pose while riding, since the sneak key doubles as the throttle. 1.16's {@code setModelPose} is
 * {@code setModelVisibilities} here.
 */
@Mixin(RenderPlayer.class)
public abstract class RenderPlayerMixin {

    @org.spongepowered.asm.mixin.Shadow
    private net.minecraft.client.model.ModelBiped modelBipedMain;
    @org.spongepowered.asm.mixin.Shadow
    private net.minecraft.client.model.ModelBiped modelArmor;
    @org.spongepowered.asm.mixin.Shadow
    private net.minecraft.client.model.ModelBiped modelArmorChestplate;

    @Inject(
        method = "doRender(Lnet/minecraft/client/entity/AbstractClientPlayer;DDDFF)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RendererLivingEntity;doRender(Lnet/minecraft/entity/EntityLivingBase;DDDFF)V"))
    private void immersiveAircraft$noSneakingModel(AbstractClientPlayer player, double x, double y, double z, float yaw,
        float delta, CallbackInfo ci) {
        if (VehicleEntity.rootVehicle(player) instanceof VehicleEntity) {
            // Vanilla subtracts interpolated player position from a delayed world-space cape anchor.
            // Match both endpoints after updateRidden, including remote passengers and seat changes.
            player.field_71091_bM = player.prevPosX;
            player.field_71096_bN = player.prevPosY;
            player.field_71097_bO = player.prevPosZ;
            player.field_71094_bP = player.posX;
            player.field_71095_bQ = player.posY;
            player.field_71085_bR = player.posZ;
            modelBipedMain.isSneak = modelArmor.isSneak = modelArmorChestplate.isSneak = false;
        }
    }
}
