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
        if (immersive_aircraft.entity.VehicleEntity.rootVehicle(player) instanceof VehicleEntity) {
            modelBipedMain.isSneak = modelArmor.isSneak = modelArmorChestplate.isSneak = false;
        }
    }
}
