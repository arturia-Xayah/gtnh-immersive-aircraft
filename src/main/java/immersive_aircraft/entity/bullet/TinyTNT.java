package immersive_aircraft.entity.bullet;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import immersive_aircraft.backport.Particles;

/**
 * 1.20.1 TinyTNT port: small falling TNT with a short fuse (burns 5x faster on ground).
 * Explosion strength 4.0; block damage gated on the (1.20.1-config, here constant)
 * weaponsAreDestructive flag.
 */
public class TinyTNT extends Entity {

    /**
     * 1.20.1 Config.weaponsAreDestructive (false)
     */
    public static final boolean WEAPONS_ARE_DESTRUCTIVE = false;

    private static final int FUSE = 10;

    public TinyTNT(World worldObj) {
        super(worldObj);
        isImmuneToFire = true;
        setSize(0.375f, 0.375f);
    }

    @Override
    protected void entityInit() {
        dataWatcher.addObject(FUSE, 80);
    }

    public int getFuse() {
        return dataWatcher.getWatchableObjectInt(FUSE);
    }

    public void setFuse(int fuse) {
        dataWatcher.updateObject(FUSE, fuse);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        this.motionY -= 0.04;
        this.moveEntity(this.motionX, this.motionY, this.motionZ);
        this.motionX *= 0.98;
        this.motionY *= 0.98;
        this.motionZ *= 0.98;
        if (this.onGround) {
            this.motionX *= 0.7;
            this.motionZ *= 0.7;
            this.motionY *= -0.5;
        }

        setFuse(getFuse() - (onGround ? 5 : 1));
        if (getFuse() <= 0) {
            setDead();
            if (!this.worldObj.isRemote) {
                boom();
            }
        } else {
            handleWaterMovement();
            if (this.worldObj.isRemote) {
                this.worldObj.spawnParticle(Particles.SMOKE_NORMAL, posX, posY + 0.5, posZ, 0.0, 0.0, 0.0);
            }
        }
    }

    private void boom() {
        this.worldObj.newExplosion(
            this,
            posX,
            posY + (double) (height * 0.0625f),
            posZ,
            4.0f,
            false,
            immersive_aircraft.config.Config.getInstance().weaponsAreDestructive);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound compound) {
        compound.setShort("Fuse", (short) getFuse());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound compound) {
        setFuse(compound.getShort("Fuse"));
    }
}
