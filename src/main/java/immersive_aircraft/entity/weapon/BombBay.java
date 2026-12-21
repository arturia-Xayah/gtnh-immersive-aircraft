package immersive_aircraft.entity.weapon;

import java.util.Collections;

import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.bullet.TinyTNT;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.network.c2s.FireMessage;

public class BombBay extends BulletWeapon {

    private static final float MAX_COOLDOWN = 1.0f;
    private float cooldown = 0.0f;

    public static final java.util.Map<String, Integer> AMMUNITION = Collections.singletonMap("minecraft:tnt", 100);

    public BombBay(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        super(entity, stack, mount, slot);
    }

    @Override
    protected float getBarrelLength() {
        return 0.25f;
    }

    @Override
    protected immersive_aircraft.compat.Vector4f getBarrelOffset() {
        return new immersive_aircraft.compat.Vector4f(0.0f, -0.8f, 0.0f, 1.0f);
    }

    public float getVelocity() {
        return 0.0f;
    }

    @Override
    protected Entity getBullet(Entity shooter, double x, double y, double z, Vec3d direction) {
        ItemStack stack = getAmmoStack();

        String id = stack == null ? null
            : immersive_aircraft.config.Config.getInstance().bombBayEntity
                .get(net.minecraft.item.Item.itemRegistry.getNameForObject(stack.getItem()));
        Entity entity = id == null ? null : net.minecraft.entity.EntityList.createEntityByName(id, shooter.worldObj);
        if (entity == null) entity = new TinyTNT(shooter.worldObj);
        entity.setPosition(x, y, z);
        entity.motionX = direction.x * getVelocity();
        entity.motionY = direction.y * getVelocity();
        entity.motionZ = direction.z * getVelocity();
        return entity;
    }

    @Override
    protected int getMinFireInterval() {
        // the client cooldown is 20 ticks
        return 15;
    }

    @Override
    public void tick() {
        cooldown -= 1.0f / 20.0f;
    }

    @Override
    public void fire(Vec3d direction) {
        if (spentAmmo(immersive_aircraft.config.Config.getInstance().bombBayAmmunition, 20)) {
            super.fire(direction);
        }
    }

    @Override
    public void clientFire(int index) {
        if (cooldown <= 0.0f) {
            cooldown = MAX_COOLDOWN;
            NetworkHandler
                .sendToServer(new FireMessage(getSlot(), index, getDirection()).from(getEntity(), getOperator()));
        }
    }

    private Vec3d getDirection() {
        immersive_aircraft.compat.Vec3f direction = new immersive_aircraft.compat.Vec3f(0, 1.0f, 0);
        direction.transform(new immersive_aircraft.compat.Matrix3f(getMount().transform()));
        direction.transform(getEntity().getVehicleNormalTransform());
        return new Vec3d(direction.getX(), direction.getY(), direction.getZ());
    }
}
