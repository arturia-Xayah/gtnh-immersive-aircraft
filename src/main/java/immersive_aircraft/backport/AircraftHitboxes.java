package immersive_aircraft.backport;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import immersive_aircraft.entity.VehicleEntity;

/** Ephemeral projectile targets forward damage to the real aircraft; never spawned or saved. */
public final class AircraftHitboxes {

    @SuppressWarnings("unchecked")
    public static List<Entity> query(World world, Entity projectile, AxisAlignedBB region, List<Entity> ordinary) {
        List<Entity> result = new ArrayList<>(ordinary);
        for (Object candidate : world.getEntitiesWithinAABB(VehicleEntity.class, region.expand(16, 16, 16))) {
            VehicleEntity aircraft = (VehicleEntity) candidate;
            if (aircraft.isDead || VehicleEntity.rootVehicle(projectile) == aircraft) continue;
            if (projectile instanceof net.minecraft.entity.projectile.EntityArrow
                && VehicleEntity.rootVehicle(((net.minecraft.entity.projectile.EntityArrow) projectile).shootingEntity)
                    == aircraft)
                continue;
            if (projectile instanceof immersive_aircraft.entity.bullet.BulletEntity
                && VehicleEntity.rootVehicle(((immersive_aircraft.entity.bullet.BulletEntity) projectile).getOwner())
                    == aircraft)
                continue;
            for (AxisAlignedBB box : aircraft.getAdditionalShapes())
                if (box.intersectsWith(region)) result.add(new Part(aircraft, box));
        }
        return result;
    }

    private static final class Part extends Entity {

        final VehicleEntity aircraft;

        Part(VehicleEntity aircraft, AxisAlignedBB box) {
            super(aircraft.worldObj);
            this.aircraft = aircraft;
            setPosition((box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2, (box.minZ + box.maxZ) / 2);
            boundingBox.setBB(box);
            setEntityId(aircraft.getEntityId());
        }

        @Override
        public boolean canBeCollidedWith() {
            return !aircraft.isDead;
        }

        @Override
        public boolean attackEntityFrom(DamageSource source, float amount) {
            return aircraft.attackEntityFrom(source, amount);
        }

        @Override
        public boolean isEntityEqual(Entity entity) {
            return entity == this || entity == aircraft;
        }

        @Override
        protected void entityInit() {}

        @Override
        protected void readEntityFromNBT(NBTTagCompound tag) {
            throw new UnsupportedOperationException("Transient aircraft hitbox");
        }

        @Override
        protected void writeEntityToNBT(NBTTagCompound tag) {
            throw new UnsupportedOperationException("Transient aircraft hitbox");
        }
    }
}
