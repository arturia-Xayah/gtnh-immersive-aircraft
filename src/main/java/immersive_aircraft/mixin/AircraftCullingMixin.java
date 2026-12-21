package immersive_aircraft.mixin;

import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import immersive_aircraft.entity.VehicleEntity;

/** Keep wings/balloons visible when the central collision box is outside the camera frustum. */
@Mixin(RenderGlobal.class)
public class AircraftCullingMixin {

    @Redirect(
        method = "renderEntities",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/entity/Entity;boundingBox:Lnet/minecraft/util/AxisAlignedBB;",
            opcode = 180))
    private AxisAlignedBB immersiveAircraft$renderBounds(Entity entity) {
        return entity instanceof VehicleEntity ? ((VehicleEntity) entity).getAircraftRenderBounds()
            : entity.boundingBox;
    }
}
