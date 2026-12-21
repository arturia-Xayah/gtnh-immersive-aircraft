package immersive_aircraft.entity.weapon;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.network.c2s.FireMessage;

public class HeavyCrossbow extends BulletWeapon {

    private static final float MAX_COOLDOWN = 1.0f;
    private float cooldown = 0.0f;

    /**
     * 1.20.1 Config.heavyCrossBowVelocity (3.0); the velocity also determines the arrow's damage
     */
    public static final float DEFAULT_VELOCITY = 3.0f;

    public static final Map<String, Integer> AMMUNITION;

    static {
        Map<String, Integer> map = new HashMap<>();
        map.put("minecraft:arrow", 100);
        map.put("etfuturum:tipped_arrow", 100);
        AMMUNITION = Collections.unmodifiableMap(map);
    }

    private final float velocity;
    private final float inaccuracy;

    public HeavyCrossbow(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot) {
        this(entity, stack, mount, slot, immersive_aircraft.config.Config.getInstance().heavyCrossBowVelocity, 0.0f);
    }

    public HeavyCrossbow(VehicleEntity entity, ItemStack stack, WeaponMount mount, int slot, float velocity,
        float inaccuracy) {
        super(entity, stack, mount, slot);

        this.velocity = velocity;
        this.inaccuracy = inaccuracy;
    }

    @Override
    protected float getBarrelLength() {
        return 1.25f;
    }

    @Override
    protected immersive_aircraft.compat.Vector4f getBarrelOffset() {
        return new immersive_aircraft.compat.Vector4f(0.0f, 0.3f, 0.0f, 1.0f);
    }

    public float getVelocity() {
        return velocity;
    }

    public float getInaccuracy() {
        return inaccuracy;
    }

    @Override
    protected Entity getBullet(Entity shooter, double x, double y, double z, Vec3d direction) {
        ItemStack ammoStack = getAmmoStack();
        EntityArrow arrow = immersive_aircraft.backport.ArrowFactory.create(shooter.worldObj, ammoStack);
        arrow.setPosition(x, y, z);
        arrow.canBePickedUp = 0;
        arrow.shootingEntity = getOperator();
        arrow.setThrowableHeading(direction.x, direction.y + 0.1f, direction.z, getVelocity(), getInaccuracy());
        return arrow;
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
        if (spentAmmo(immersive_aircraft.config.Config.getInstance().arrowAmmunition, 50)) {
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
        immersive_aircraft.compat.Vec3f direction = new immersive_aircraft.compat.Vec3f(0, 0, 1.0f);
        direction.transform(new immersive_aircraft.compat.Matrix3f(getMount().transform()));
        direction.transform(getEntity().getVehicleNormalTransform());
        return new Vec3d(direction.getX(), direction.getY(), direction.getZ());
    }

    public float getCooldown() {
        return Math.max(0.0f, cooldown / MAX_COOLDOWN);
    }
}
