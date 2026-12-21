package immersive_aircraft.mixin;

import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.EntityLivingBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import immersive_aircraft.backport.client.GlStateManager;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.VehicleEntity;

/**
 * Port of the 1.16 {@code LivingEntityRendererMixin}: a passenger is rendered banked and pitched
 * with the aircraft instead of standing bolt upright. 1.16's {@code setupTransforms} is
 * {@code applyRotations} here, and the matrix stack is the GL matrix.
 */
@Mixin(RendererLivingEntity.class)
public abstract class RenderLivingBaseMixin<T extends EntityLivingBase> {

    @Inject(method = "rotateCorpse", at = @At("TAIL"))
    private void immersiveAircraft$rotateWithAircraft(T entity, float ageInTicks, float rotationYaw, float partialTicks,
        CallbackInfo ci) {
        net.minecraft.entity.Entity root = VehicleEntity.rootVehicle(entity);
        if (root instanceof AircraftEntity) {
            AircraftEntity aircraft = (AircraftEntity) root;
            // Vanilla has already rotated into the rider's body axes. Tilt in the plane's
            // axes even when the player looks sideways or the body yaw is a frame behind.
            float relativeYaw = aircraft instanceof BiplaneEntity
                ? immersive_aircraft.backport.MathHelper.wrapDegrees(rotationYaw - aircraft.getYaw(partialTicks))
                : 0;
            if (relativeYaw != 0) GlStateManager.rotate(relativeYaw, 0, 1, 0);
            GlStateManager.rotate(-aircraft.getPitch(partialTicks), 1.0f, 0.0f, 0.0f);
            GlStateManager.rotate(-aircraft.getRoll(partialTicks), 0.0f, 0.0f, 1.0f);
            if (relativeYaw != 0) GlStateManager.rotate(-relativeYaw, 0, 1, 0);
        }
    }
}
