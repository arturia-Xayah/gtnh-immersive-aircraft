package immersive_aircraft.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.world.World;

import immersive_aircraft.Items;
import immersive_aircraft.backport.Particles;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.compat.Matrix3f;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Vec3f;
import immersive_aircraft.compat.Vector4f;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.WeaponMount;

public class BiplaneEntity extends AirplaneEntity {

    private static final VehicleInventoryDescription inventoryDescription = new VehicleInventoryDescription()
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 8 + 9, 8 + 22)
        .addSlot(VehicleInventoryDescription.SlotType.BOOSTER, 8 + 9, 8 + 48)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 8 + 18 * 2 + 6, 8 + 6)
        .addSlot(VehicleInventoryDescription.SlotType.BANNER, 8 + 18 * 2 + 28, 8 + 6)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 6, 8 + 6 + 22)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 28, 8 + 6 + 22)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 6, 8 + 6 + 22 * 2)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 28, 8 + 6 + 22 * 2)
        .addSlots(VehicleInventoryDescription.SlotType.INVENTORY, 8 + 18 * 5, 8, 4, 4)
        .build();

    @Override
    public VehicleInventoryDescription getInventoryDescription() {
        return immersive_aircraft.resources.AircraftData.of(this).inventory;
    }

    private static final List<Map<WeaponMount.Type, List<WeaponMount>>> WEAPON_MOUNTS = buildWeaponMounts();

    private static List<Map<WeaponMount.Type, List<WeaponMount>>> buildWeaponMounts() {
        List<Map<WeaponMount.Type, List<WeaponMount>>> list = new ArrayList<>();
        Map<WeaponMount.Type, List<WeaponMount>> slot0 = new EnumMap<>(WeaponMount.Type.class);
        slot0.put(WeaponMount.Type.ROTATING, Collections.singletonList(WeaponMount.of(0, 0.9f, -1.1875f, 0, 0, 0)));
        slot0.put(
            WeaponMount.Type.FRONT,
            Arrays.asList(
                WeaponMount.of(-1.0f, 0.3375f, 1.125f, 0, 0, 0),
                WeaponMount.of(1.0f, 0.3375f, 1.125f, 0, 0, 0)));
        slot0.put(
            WeaponMount.Type.DROP,
            Arrays.asList(WeaponMount.of(-1.25f, 0.3f, 1.125f, 0, 0, 0), WeaponMount.of(1.25f, 0.3f, 1.125f, 0, 0, 0)));
        list.add(slot0);
        return list;
    }

    @Override
    protected List<Map<WeaponMount.Type, List<WeaponMount>>> getWeaponMountDefinitions() {
        return immersive_aircraft.resources.AircraftData.of(this).mounts;
    }

    public final BiplaneFlight flight = new BiplaneFlight(this);

    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    @Override
    public void setVelocity(double x, double y, double z) {
        // Vanilla tracker velocity belongs to an older position. The pilot receives paired corrections instead.
        if (!flight.local()) setMotion(x, y, z);
    }

    float syncedThrottle() {
        return super.getEngineTarget();
    }

    @Override
    public float getEngineTarget() {
        return flight != null && flight.local() ? flight.throttle : super.getEngineTarget();
    }

    @Override
    public void setEngineTarget(float target) {
        if (flight != null && flight.local()) {
            if (Float.isFinite(target) && (target <= 0 || getFuelUtilization() > 0))
                flight.throttle = Math.max(0, Math.min(1, target));
            return;
        }
        super.setEngineTarget(target);
    }

    public BiplaneEntity(World worldObj) {
        super(worldObj);
        // 1.16 EntityType dimensions: 1.75 x 0.85, fire immune
        setSize(1.75f, 0.85f);
        isImmuneToFire = false;
    }

    @Override
    protected float getBaseFuelConsumption() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FUEL);
    }

    final List<List<Vec3d>> PASSENGER_POSITIONS = Collections
        .singletonList(Collections.singletonList(new Vec3d(0.0f, 0.05f, -0.6f)));

    protected List<List<Vec3d>> getPassengerPositions() {
        return immersive_aircraft.resources.AircraftData.of(this).passengers;
    }

    @Override
    public Item asItem() {
        return Items.BIPLANE.get();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        flight.finishTick();

        if (worldObj.isRemote) {
            if (isWithinParticleRange()) {
                Matrix4f transform = getVehicleTransform();
                Matrix3f normalTransform = getVehicleNormalTransform();

                // Smoke
                float power = getEnginePower();
                if (power > 0.05) {
                    Vector4f p = transformPosition(
                        transform,
                        0.325f * (ticksExisted % 4 == 0 ? -1.0f : 1.0f),
                        0.5f,
                        0.8f);
                    Vec3f vel = transformVector(
                        normalTransform,
                        0.2f * (ticksExisted % 4 == 0 ? -1.0f : 1.0f),
                        0.0f,
                        0.0f);
                    Vec3d velocity = getVelocity();
                    worldObj.spawnParticle(
                        Particles.SMOKE_NORMAL,
                        p.getX(),
                        p.getY(),
                        p.getZ(),
                        vel.getX() + velocity.x,
                        vel.getY() + velocity.y,
                        vel.getZ() + velocity.z);
                }
            }
        }
    }
}
