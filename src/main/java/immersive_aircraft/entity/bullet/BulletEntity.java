package immersive_aircraft.entity.bullet;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import cpw.mods.fml.common.registry.IEntityAdditionalSpawnData;
import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.backport.Vec3d;
import io.netty.buffer.ByteBuf;

/**
 * 1.20.1 BulletEntity port: gravity-less straight-flying projectile that damages the
 * first entity hit and dies on any impact. 1.12.2 has no AbstractHurtingProjectile
 * equivalent with this behavior, so the tick is hand-rolled (arrow-style hit scan).
 */
public class BulletEntity extends Entity implements IEntityAdditionalSpawnData {

    private float damage = 1.0f;
    private Entity owner;

    /**
     * Bullets fly without gravity or drag, so without a lifetime a miss keeps flying until it
     * reaches unloaded chunks and is saved there forever.
     */
    private static final int MAX_AGE = 200;
    private int age;

    public BulletEntity(World worldObj) {
        super(worldObj);
        isImmuneToFire = true;
        setSize(0.25f, 0.25f);
    }

    @Override
    protected void entityInit() {}

    // FML's normal spawn packet omits motion for non-throwables. Its throwable encoding
    // also clips velocity at 3.9, below the cannon's 4 blocks/tick even before aircraft motion.
    @Override
    public void writeSpawnData(ByteBuf data) {
        data.writeDouble(motionX)
            .writeDouble(motionY)
            .writeDouble(motionZ);
    }

    @Override
    public void readSpawnData(ByteBuf data) {
        if (data.readableBytes() < 24) return; // Older servers send velocity separately.
        motionX = data.readDouble();
        motionY = data.readDouble();
        motionZ = data.readDouble();
    }

    public float getScale() {
        return 0.25f;
    }

    public float getDamage() {
        return damage;
    }

    public void setDamage(float damage) {
        this.damage = damage;
    }

    public void setOwner(Entity owner) {
        this.owner = owner;
    }

    public Entity getOwner() {
        return owner;
    }

    /**
     * EntityArrow-style shoot: aim along (x, y, z) with the given velocity and inaccuracy.
     */
    public void shoot(double x, double y, double z, float velocity, float inaccuracy) {
        float f = MathHelper.sqrt(x * x + y * y + z * z);
        x = x / f;
        y = y / f;
        z = z / f;
        x = x + this.rand.nextGaussian() * 0.0075 * inaccuracy;
        y = y + this.rand.nextGaussian() * 0.0075 * inaccuracy;
        z = z + this.rand.nextGaussian() * 0.0075 * inaccuracy;
        this.motionX = x * velocity;
        this.motionY = y * velocity;
        this.motionZ = z * velocity;
        float f1 = MathHelper.sqrt(x * x + z * z);
        this.rotationYaw = (float) (MathHelper.atan2(x, z) * (180.0 / Math.PI));
        this.rotationPitch = (float) (MathHelper.atan2(y, f1) * (180.0 / Math.PI));
        this.prevRotationYaw = this.rotationYaw;
        this.prevRotationPitch = this.rotationPitch;
    }

    protected boolean canHitEntity(Entity target) {
        if (!target.isEntityAlive() || !target.canBeCollidedWith()) {
            return false;
        }
        return owner == null || immersive_aircraft.entity.VehicleEntity.rootVehicle(owner)
            != immersive_aircraft.entity.VehicleEntity.rootVehicle(target);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        if (++age > MAX_AGE) {
            setDead();
            return;
        }

        if (motionX * motionX + motionY * motionY + motionZ * motionZ < 0.1) {
            setDead();
            return;
        }

        Vec3d from = new Vec3d(posX, posY, posZ);
        Vec3d to = new Vec3d(posX + motionX, posY + motionY, posZ + motionZ);

        // Block collision
        // Minecraft 1.7 mutates the ray start while traversing blocks. Preserve the entity ray.
        MovingObjectPosition blockHit = worldObj.func_147447_a(new Vec3d(from), new Vec3d(to), false, true, false);
        if (blockHit != null) {
            to = new Vec3d(blockHit.hitVec);
        }

        // Entity collision
        if (!worldObj.isRemote) {
            Entity hitEntity = null;
            double hitDistance = Double.MAX_VALUE;
            List<Entity> list = immersive_aircraft.backport.AircraftHitboxes.query(
                worldObj,
                this,
                boundingBox.addCoord(motionX, motionY, motionZ)
                    .expand(1, 1, 1),
                worldObj.getEntitiesWithinAABBExcludingEntity(
                    this,
                    boundingBox.addCoord(motionX, motionY, motionZ)
                        .expand(1, 1, 1)));
            for (Entity entity : list) {
                if (!canHitEntity(entity)) {
                    continue;
                }
                AxisAlignedBB box = entity.boundingBox.expand(0.3, 0.3, 0.3);
                MovingObjectPosition result = box.calculateIntercept(from, to);
                if (result != null) {
                    double distance = from.distanceTo(result.hitVec);
                    if (distance < hitDistance) {
                        hitEntity = entity;
                        hitDistance = distance;
                    }
                }
            }

            if (hitEntity != null) {
                hitEntity.attackEntityFrom(DamageSource.causeThrownDamage(this, owner), damage);
                setDead();
                return;
            }
        }

        if (blockHit != null) {
            if (!worldObj.isRemote) {
                setDead();
            }
            return;
        }

        posX += motionX;
        posY += motionY;
        posZ += motionZ;
        setPosition(posX, posY, posZ);
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInRangeToRenderDist(double distance) {
        double d = boundingBox.getAverageEdgeLength() * 10.0;
        if (Double.isNaN(d)) {
            d = 10.0;
        }
        d *= 64.0;
        return distance < d * d * getScale();
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound compound) {
        compound.setFloat("damage", damage);
        compound.setShort("age", (short) age);
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound compound) {
        damage = compound.getFloat("damage");
        age = compound.getShort("age");
    }
}
