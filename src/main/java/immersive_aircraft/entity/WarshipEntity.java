package immersive_aircraft.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import immersive_aircraft.Items;
import immersive_aircraft.Sounds;
import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.backport.SoundEvent;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.compat.Matrix3f;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Vec3f;
import immersive_aircraft.entity.misc.AircraftProperties;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.entity.weapon.HeavyCrossbow;
import immersive_aircraft.util.InterpolatedFloat;

public class WarshipEntity extends DyeableVehicleEntity {

    private final HeavyCrossbow turret;

    private final AircraftProperties properties = new AircraftProperties(this);

    private static final VehicleInventoryDescription inventoryDescription = new VehicleInventoryDescription()
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 32, 70)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 54, 70)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 76, 70)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 102, 70)
        .addSlot(VehicleInventoryDescription.SlotType.DYE, 128, 70)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 32, 92)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 54, 92)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 76, 92)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 102, 92)
        .addSlot(VehicleInventoryDescription.SlotType.BOOSTER, 128, 92)
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 40, 40)
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 80, 40)
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 120, 40)
        .addBoxedSlots(VehicleInventoryDescription.SlotType.INVENTORY, -62, 8, 3, 11)
        .addBoxedSlots(VehicleInventoryDescription.SlotType.INVENTORY, 186, 8, 3, 11)
        .build();

    @Override
    public VehicleInventoryDescription getInventoryDescription() {
        return immersive_aircraft.resources.AircraftData.of(this).inventory;
    }

    private static final List<Map<WeaponMount.Type, List<WeaponMount>>> WEAPON_MOUNTS = buildWeaponMounts();

    private static List<Map<WeaponMount.Type, List<WeaponMount>>> buildWeaponMounts() {
        List<Map<WeaponMount.Type, List<WeaponMount>>> list = new ArrayList<>();
        Map<WeaponMount.Type, List<WeaponMount>> slot0 = new EnumMap<>(WeaponMount.Type.class);
        slot0.put(
            WeaponMount.Type.ROTATING,
            Arrays.asList(
                WeaponMount.of(-3.875f, 4.625f, 1.825f, 90, -90, 0),
                WeaponMount.of(3.875f, 4.625f, 1.825f, -90, -90, 0),
                WeaponMount.of(-3.875f, 4.625f, -1.825f, 90, -90, 0),
                WeaponMount.of(3.875f, 4.625f, -1.825f, -90, -90, 0)));
        slot0.put(
            WeaponMount.Type.FRONT,
            Arrays.asList(
                WeaponMount.of(-3.875f, 4.625f, 1.825f, 0, 0, 90),
                WeaponMount.of(3.875f, 4.625f, 1.825f, 0, 0, -90),
                WeaponMount.of(-3.875f, 4.625f, -1.825f, 0, 0, 90),
                WeaponMount.of(3.875f, 4.625f, -1.825f, 0, 0, -90)));
        slot0.put(
            WeaponMount.Type.DROP,
            Arrays.asList(
                WeaponMount.of(-3.875f, 4.625f, 1.825f, 90, 90, 0),
                WeaponMount.of(3.875f, 4.625f, 1.825f, -90, 90, 0),
                WeaponMount.of(-3.875f, 4.625f, -1.825f, 90, 90, 0),
                WeaponMount.of(3.875f, 4.625f, -1.825f, -90, 90, 0)));
        list.add(slot0);
        Map<WeaponMount.Type, List<WeaponMount>> slot1 = new EnumMap<>(WeaponMount.Type.class);
        slot1.put(
            WeaponMount.Type.ROTATING,
            Arrays.asList(
                WeaponMount.of(-2.375f, 4.625f, 4.625f, 0, 90, 0),
                WeaponMount.of(2.375f, 4.625f, 4.625f, 0, 90, 0)));
        slot1.put(
            WeaponMount.Type.FRONT,
            Arrays.asList(
                WeaponMount.of(-2.375f, 4.875f, 4.375f, 0, 0, 0),
                WeaponMount.of(2.375f, 4.875f, 4.375f, 0, 0, 0)));
        slot1.put(
            WeaponMount.Type.DROP,
            Arrays
                .asList(WeaponMount.of(-2.375f, 4.25f, 4.25f, 0, 0, 0), WeaponMount.of(2.375f, 4.25f, 4.25f, 0, 0, 0)));
        list.add(slot1);
        return list;
    }

    @Override
    protected List<Map<WeaponMount.Type, List<WeaponMount>>> getWeaponMountDefinitions() {
        return immersive_aircraft.resources.AircraftData.of(this).mounts;
    }

    public WarshipEntity(World worldObj) {
        super(worldObj);
        // 1.20.1 EntityType dimensions: 5.0 x 6.5, fire immune
        setSize(5.0f, 6.5f);
        isImmuneToFire = false;

        // The built-in bow turret (velocity 5.0, no inaccuracy; slot -1)
        turret = new HeavyCrossbow(
            this,
            new ItemStack(Items.HEAVY_CROSSBOW.get()),
            new WeaponMount(Matrix4f.scale(1.0f, 1.0f, 1.0f), false),
            -1,
            5.0f,
            0.0f) {

            @Override
            public Entity getOperator() {
                return getTurretGunner();
            }
        };
    }

    public HeavyCrossbow getTurret() {
        return turret;
    }

    public final InterpolatedFloat turretYaw = new InterpolatedFloat(5);
    public final InterpolatedFloat turretPitch = new InterpolatedFloat(5);

    @Override
    public Item asItem() {
        return Items.WARSHIP.get();
    }

    @Override
    public double getZoom() {
        return 5.0f + enginePower.getSmooth() * 5.0f;
    }

    @Override
    public AircraftProperties getProperties() {
        return properties;
    }

    @Override
    protected float getEngineReactionSpeed() {
        return 100.0f;
    }

    @Override
    protected float getBaseFuelConsumption() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FUEL);
    }

    @Override
    protected float getDurability() {
        return immersive_aircraft.resources.AircraftData.of(this).properties.get("durability")
            * getTotalUpgrade(immersive_aircraft.item.upgrade.AircraftStat.DURABILITY);
    }

    @Override
    protected SoundEvent getEngineSound() {
        return Sounds.WARSHIP.get();
    }

    @Override
    protected SoundEvent getEngineStartSound() {
        return Sounds.ENGINE_START_WARSHIP.get();
    }

    @Override
    protected float getGroundVelocityDecay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.GROUND_FRICTION);
    }

    @Override
    protected float getHorizontalVelocityDelay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.HORIZONTAL_DECAY);
    }

    @Override
    protected float getVerticalVelocityDelay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.VERTICAL_DECAY);
    }

    final List<List<Vec3d>> PASSENGER_POSITIONS = Arrays.asList(
        Arrays.asList(new Vec3d(0.0, 0.626, 0.6)),
        Arrays.asList(new Vec3d(0.0, 0.626, 0.6), new Vec3d(0.0, 0.0, 0.0)),
        Arrays.asList(new Vec3d(0.0, 0.626, 0.6), new Vec3d(0.0, 0.0, 0.0), new Vec3d(0.0, 0.626, -0.3)),
        Arrays.asList(
            new Vec3d(0.0, 0.626, 0.6),
            new Vec3d(0.0, 0.0, 0.0),
            new Vec3d(0.3, 0.626, -0.25),
            new Vec3d(-0.3, 0.626, -0.35)));

    @Override
    protected List<List<Vec3d>> getPassengerPositions() {
        return immersive_aircraft.resources.AircraftData.of(this).passengers;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        // Built-in turret weapon (the gunner is the second passenger)
        turret.tick();

        Entity gunner = getTurretGunner();
        if (gunner != null) {
            turretYaw
                .update(MathHelper.clamp(MathHelper.wrapDegrees(gunner.getRotationYawHead() - getYaw()), -75f, 75f));
            turretPitch.update(MathHelper.clamp(gunner.rotationPitch, -30f, 30f));
        } else {
            turretYaw.update(0.0f);
            turretPitch.update(0.0f);
        }

        // Rotate turret mount
        Vec3d gunnerPosition = getGunnerPosition(1);
        if (gunner != null) positionGunner(gunner, gunnerPosition);
        Matrix4f mountTransform = turret.getMount()
            .transform();
        mountTransform.loadIdentity();
        mountTransform
            .multiplyByTranslation((float) gunnerPosition.x, (float) gunnerPosition.y, (float) gunnerPosition.z);
        mountTransform.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-turretYaw.get(1.0f)));
        mountTransform.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(turretPitch.get(1.0f)));

    }

    @Override
    public void clientFireWeapons(Entity entity) {
        if (isTurretGunner(entity)) {
            turret.clientFire(-1);
        } else {
            super.clientFireWeapons(entity);
        }
    }

    @Override
    public void fireWeapon(net.minecraft.entity.player.EntityPlayer player, int slot, int index, Vec3d direction) {
        if (slot == -1) {
            if (!worldObj.isRemote && index == -1 && getTurretGunner() == player) turret.serverFire(direction);
        } else {
            super.fireWeapon(player, slot, index, direction);
        }
    }

    public Entity getTurretGunner() {
        return getPassengerInSeat(1);
    }

    public boolean isTurretGunner(Entity entity) {
        return getTurretGunner() == entity;
    }

    @Override
    public void updatePassenger(Entity passenger) {
        if (isTurretGunner(passenger)) {
            positionGunner(passenger, getGunnerPosition(1));
            copyEntityData(passenger);
        } else {
            super.updatePassenger(passenger);
        }
    }

    private void positionGunner(Entity passenger, Vec3d current) {
        // The turret moves relative to the hull. Keep both local offsets for the rider's render interval.
        AircraftSeat
            .place(this, passenger, worldObj.isRemote ? getGunnerPosition(0) : current, current, worldObj.isRemote);
    }

    private Vec3d getGunnerPosition(float delta) {
        float pitch = turretPitch.getSmooth(delta) / 180.0f * (float) Math.PI;
        float yaw = turretYaw.getSmooth(delta) / 180.0f * (float) Math.PI;

        float[] position = new float[] { 0.0f, 0.5f, 2.5f };
        boneOffset(position, new float[] { 0.0f, -yaw, 0.0f }, new float[] { 0.0f, 0.5f, 2.0f });
        boneOffset(position, new float[] { pitch, 0.0f, 0.0f }, new float[] { 0.0f, 0.5f, 0.9f });

        return new Vec3d(position[0], position[1], position[2]);
    }

    private void boneOffset(float[] position, float[] rotation, float[] origin) {
        float deg = (float) (180.0 / Math.PI);
        Matrix3f m = Matrix3f.scale(1.0f, 1.0f, 1.0f);
        m.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(rotation[2] * deg));
        m.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(rotation[1] * deg));
        m.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(rotation[0] * deg));

        Vec3f v = new Vec3f(position[0] - origin[0], position[1] - origin[1], position[2] - origin[2]);
        v.transform(m);
        position[0] = v.getX() + origin[0];
        position[1] = v.getY() + origin[1];
        position[2] = v.getZ() + origin[2];
    }

    @Override
    protected void copyEntityData(Entity entity) {
        if (isTurretGunner(entity)) {
            if (entity instanceof EntityLivingBase) {
                ((EntityLivingBase) entity).renderYawOffset = getYaw() + turretYaw.getSmooth(1.0f);
            }

            float py = MathHelper.wrapDegrees(entity.rotationYaw - getYaw());
            float cpy = MathHelper.clamp(py, -45f, 45f);
            entity.prevRotationYaw += cpy - py;
            entity.rotationYaw = entity.rotationYaw + cpy - py;
            setHeadYaw(entity, entity.rotationYaw);

            float pp = MathHelper.wrapDegrees(entity.rotationPitch - getPitch());
            float cpp = MathHelper.clamp(pp, -30f, 30f);
            entity.prevRotationPitch += cpp - pp;
            entity.rotationPitch = entity.rotationPitch + cpp - pp;
        } else {
            super.copyEntityData(entity);
        }
    }
}
