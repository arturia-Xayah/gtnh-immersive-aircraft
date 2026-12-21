package immersive_aircraft.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.world.World;

import immersive_aircraft.Items;
import immersive_aircraft.Sounds;
import immersive_aircraft.backport.SoundEvent;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.entity.misc.AircraftProperties;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.WeaponMount;

public class QuadrocopterEntity extends Rotorcraft {

    private final AircraftProperties properties = new AircraftProperties(this);

    private static final VehicleInventoryDescription inventoryDescription = new VehicleInventoryDescription()
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 8 + 9, 8 + 14)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 8 + 18 * 2 + 6, 8 + 6)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 6 + 22, 8 + 6)
        .addSlots(VehicleInventoryDescription.SlotType.INVENTORY, 8 + 18 * 5, 8, 3, 2)
        .build();

    @Override
    public VehicleInventoryDescription getInventoryDescription() {
        return immersive_aircraft.resources.AircraftData.of(this).inventory;
    }

    private static final List<Map<WeaponMount.Type, List<WeaponMount>>> WEAPON_MOUNTS = buildWeaponMounts();

    private static List<Map<WeaponMount.Type, List<WeaponMount>>> buildWeaponMounts() {
        List<Map<WeaponMount.Type, List<WeaponMount>>> list = new ArrayList<>();
        Map<WeaponMount.Type, List<WeaponMount>> slot0 = new EnumMap<>(WeaponMount.Type.class);
        slot0
            .put(WeaponMount.Type.ROTATING, Collections.singletonList(WeaponMount.of(0, 0.875f, -0.5f, 0, 0, 0, true)));
        slot0.put(WeaponMount.Type.FRONT, Collections.singletonList(WeaponMount.of(0, 0.375f, 1.0f, 0, 0, 0)));
        slot0.put(WeaponMount.Type.DROP, Collections.singletonList(WeaponMount.of(0, 0.375f, 0, 0, 0, 0)));
        list.add(slot0);
        return list;
    }

    @Override
    protected List<Map<WeaponMount.Type, List<WeaponMount>>> getWeaponMountDefinitions() {
        return immersive_aircraft.resources.AircraftData.of(this).mounts;
    }

    public QuadrocopterEntity(World worldObj) {
        super(worldObj);
        // 1.16 EntityType dimensions: 1.5 x 0.5, fire immune
        setSize(1.5f, 0.5f);
        isImmuneToFire = false;
    }

    @Override
    protected float getBaseFuelConsumption() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FUEL);
    }

    @Override
    protected float getInputInterpolationSteps() {
        return 5;
    }

    protected SoundEvent getEngineSound() {
        return Sounds.PROPELLER_TINY.get();
    }

    @Override
    protected float getEnginePitch() {
        return 1.0f;
    }

    @Override
    public AircraftProperties getProperties() {
        return properties;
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

    @Override
    protected float getStabilizer() {
        return getProperties().getAdditive(immersive_aircraft.item.upgrade.AircraftStat.STABILIZER);
    }

    @Override
    public Item asItem() {
        return Items.QUADROCOPTER.get();
    }

    final List<List<Vec3d>> PASSENGER_POSITIONS = Collections
        .singletonList(Collections.singletonList(new Vec3d(0.0f, 0.275f, -0.1f)));

    protected List<List<Vec3d>> getPassengerPositions() {
        return immersive_aircraft.resources.AircraftData.of(this).passengers;
    }

    @Override
    protected float getGravity() {
        return inWater ? -0.04f : (1.0f - getEnginePower()) * super.getGravity();
    }

    @Override
    protected void updateController() {
        setEngineTarget(1.0f);

        if (!onGround) setPitch(getPitch() + properties.getPitchSpeed() * pressingInterpolatedZ.getSmooth());
        setPitch(getPitch() * (1.0f - getStabilizer()));

        // up and down
        setVelocity(
            getVelocity()
                .add(0.0f, getEnginePower() * properties.getVerticalSpeed() * pressingInterpolatedY.getSmooth(), 0.0f));

        // The official quadrocopter follows the pilot's view; A/D strafe instead of yawing.
        net.minecraft.entity.Entity pilot = getControllingPassenger();
        if (pilot != null) {
            float headYaw = pilot instanceof net.minecraft.entity.EntityLivingBase
                ? ((net.minecraft.entity.EntityLivingBase) pilot).rotationYawHead
                : pilot.rotationYaw;
            float turn = immersive_aircraft.backport.MathHelper.wrapDegrees(headYaw - getYaw())
                * properties.getYawSpeed();
            if (Math.abs(turn) < 60) setYaw(getYaw() + turn);
        }
        float thrust = (float) (Math.pow(getEnginePower(), 5.0) * properties.getEngineSpeed());
        double yaw = Math.toRadians(getYaw());
        Vec3d right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        setVelocity(
            getVelocity().add(right.scale(thrust * pressingInterpolatedX.getSmooth()))
                .add(getDirection().scale(thrust * pressingInterpolatedZ.getSmooth())));
    }

    @Override
    protected boolean adaptsPassengerRotation() {
        return false;
    }

    @Override
    protected void convertPower(Vec3d direction) {
        // Official quadrocopters preserve lateral velocity instead of converting it to forward thrust.
    }
}
