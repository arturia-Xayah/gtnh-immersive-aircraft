package immersive_aircraft.mixin;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(EntityArrow.class)
public class ArrowHitboxMixin {

    @Redirect(
        method = "onUpdate",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/World;getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/AxisAlignedBB;)Ljava/util/List;"))
    private List immersiveAircraft$additionalTargets(World world, Entity arrow, AxisAlignedBB region) {
        return immersive_aircraft.backport.AircraftHitboxes
            .query(world, arrow, region, world.getEntitiesWithinAABBExcludingEntity(arrow, region));
    }
}
