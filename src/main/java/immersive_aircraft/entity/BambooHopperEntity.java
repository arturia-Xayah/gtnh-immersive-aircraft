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
import immersive_aircraft.Sounds;
import immersive_aircraft.backport.Particles;
import immersive_aircraft.backport.SoundEvent;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Vector4f;
import immersive_aircraft.entity.misc.AircraftProperties;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.WeaponMount;

public class BambooHopperEntity extends AirplaneEntity {

    private final AircraftProperties properties = new AircraftProperties(this);

    private static final VehicleInventoryDescription inventoryDescription = new VehicleInventoryDescription()
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 80, 42)
        .addSlot(VehicleInventoryDescription.SlotType.BOOSTER, 80, 70)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 48, 21)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 112, 21)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 48, 44)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 112, 44)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 48, 67)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 112, 67)
        .addSlots(VehicleInventoryDescription.SlotType.INVENTORY, 8, 18, 2, 4)
        .addSlots(VehicleInventoryDescription.SlotType.INVENTORY, 134, 18, 2, 4)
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
                WeaponMount.of(3.4375f, 2.0625f, 0.75f, 0, 0, 0),
                WeaponMount.of(-3.4375f, 2.0625f, 0.75f, 0, 0, 0)));
        slot0.put(
            WeaponMount.Type.FRONT,
            Arrays.asList(WeaponMount.of(-2.0f, 1.5f, 1.5f, 0, 0, 180), WeaponMount.of(2.0f, 1.5f, 1.5f, 0, 0, 180)));
        slot0.put(
            WeaponMount.Type.DROP,
            Arrays.asList(WeaponMount.of(-2.0f, 1.5f, 1.5f, 0, 0, 0), WeaponMount.of(2.0f, 1.5f, 1.5f, 0, 0, 0)));
        list.add(slot0);
        Map<WeaponMount.Type, List<WeaponMount>> slot1 = new EnumMap<>(WeaponMount.Type.class);
        slot1.put(
            WeaponMount.Type.ROTATING,
            Arrays.asList(
                WeaponMount.of(3.4375f, 1.9375f, -1.5f, 0, 0, 0),
                WeaponMount.of(-3.4375f, 1.9375f, -1.5f, 0, 0, 0)));
        slot1.put(
            WeaponMount.Type.FRONT,
            Arrays.asList(WeaponMount.of(-5.0f, 1.5f, 1.5f, 0, 0, 180), WeaponMount.of(5.0f, 1.5f, 1.5f, 0, 0, 180)));
        slot1.put(
            WeaponMount.Type.DROP,
            Arrays.asList(WeaponMount.of(-5.0f, 1.5f, 1.5f, 0, 0, 0), WeaponMount.of(5.0f, 1.5f, 1.5f, 0, 0, 0)));
        list.add(slot1);
        return list;
    }

    @Override
    protected List<Map<WeaponMount.Type, List<WeaponMount>>> getWeaponMountDefinitions() {
        return immersive_aircraft.resources.AircraftData.of(this).mounts;
    }

    private boolean wasInWater = false;

    public BambooHopperEntity(World worldObj) {
        super(worldObj);
        // 1.20.1 EntityType dimensions: 3.0 x 1.5, fire immune
        setSize(3.0f, 1.5f);
        isImmuneToFire = false;
    }

    @Override
    public Item asItem() {
        return Items.BAMBOO_HOPPER.get();
    }

    @Override
    public double getZoom() {
        return 6.0;
    }

    @Override
    public AircraftProperties getProperties() {
        return properties;
    }

    @Override
    protected float getBaseFuelConsumption() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FUEL);
    }

    @Override
    protected float getGroundVelocityDecay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.GROUND_FRICTION);
    }

    @Override
    protected SoundEvent getEngineStartSound() {
        return Sounds.ENGINE_START_BAMBOO_HOPPER.get();
    }

    @Override
    protected SoundEvent getEngineSound() {
        return Sounds.PROPELLER_BAMBOO_HOPPER.get();
    }

    final List<List<Vec3d>> PASSENGER_POSITIONS = Arrays.asList(
        Collections.singletonList(new Vec3d(0.0, 0.625, 0.9375)),
        Arrays.asList(new Vec3d(0.0, 0.625, 0.9375), new Vec3d(0.4375, 0.625, -0.25)),
        Arrays
            .asList(new Vec3d(0.0, 0.625, 0.9375), new Vec3d(0.4375, 0.625, -0.25), new Vec3d(-0.4375, 0.625, -0.25)));

    @Override
    protected List<List<Vec3d>> getPassengerPositions() {
        return immersive_aircraft.resources.AircraftData.of(this).passengers;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        if (worldObj.isRemote) {
            if (isWithinParticleRange()) {
                Matrix4f transform = getVehicleTransform();

                // Smoke
                emitSmokeParticle(transform, 3.4375f, 1.125f, -0.25f);
                emitSmokeParticle(transform, -3.4375f, 1.125f, -0.25f);

                float fluid = getFluidHeight();
                if (fluid > 0) {
                    emitSplashParticle(transform, 3.4375f, fluid, -0.5f);
                    emitSplashParticle(transform, -3.4375f, fluid, -0.5f);
                }
            }
        }

        wasInWater = inWater;
    }

    private void emitSmokeParticle(Matrix4f transform, float x, float y, float z) {
        float power = getEnginePower();
        if (power > 0.05) {
            Vector4f p = transformPosition(transform, x, y, z);
            Vec3d velocity = getVelocity();
            worldObj.spawnParticle(
                Particles.SMOKE_NORMAL,
                p.getX(),
                p.getY(),
                p.getZ(),
                velocity.x,
                velocity.y,
                velocity.z);
        }
    }

    private void emitSplashParticle(Matrix4f transform, float x, float y, float z) {
        double length = Math.min(100, getVelocity().length() * 20.0f);
        while (length > 1.0) {
            length--;
            if (length > rand.nextFloat()) {
                Vector4f p = transformPosition(
                    transform,
                    x + (rand.nextFloat() - 0.5f),
                    y,
                    z - (rand.nextFloat() - 0.0f));
                worldObj.spawnParticle(Particles.WATER_BUBBLE, p.getX(), p.getY(), p.getZ(), 0.0, 0.0, 0.0);
                worldObj.spawnParticle(Particles.WATER_SPLASH, p.getX(), p.getY(), p.getZ(), 0.0, 0.0, 0.0);
            }
        }
    }

    private int fluidHeightTick = Integer.MIN_VALUE;
    private float cachedFluidHeight;

    public float getFluidHeight() {
        if (fluidHeightTick == ticksExisted) return cachedFluidHeight;
        fluidHeightTick = ticksExisted;
        cachedFluidHeight = 0;
        net.minecraft.util.AxisAlignedBB box = boundingBox.contract(0.001, 0.001, 0.001);
        for (int x = (int) Math.floor(box.minX); x < Math.ceil(box.maxX); x++)
            for (int z = (int) Math.floor(box.minZ); z < Math.ceil(box.maxZ); z++) {
                if (!worldObj.blockExists(x, (int) box.minY, z)) continue;
                for (int y = (int) Math.floor(box.minY); y < Math.ceil(box.maxY); y++) {
                    net.minecraft.block.Block block = worldObj.getBlock(x, y, z);
                    double depth = 0;
                    if (block instanceof net.minecraftforge.fluids.IFluidBlock) depth = Math
                        .abs(((net.minecraftforge.fluids.IFluidBlock) block).getFilledPercentage(worldObj, x, y, z));
                    else if (block.getMaterial()
                        .isLiquid())
                        depth = worldObj.getBlock(x, y + 1, z)
                            .getMaterial() == block.getMaterial() ? 1
                                : 1 - net.minecraft.block.BlockLiquid
                                    .getLiquidHeightPercent(worldObj.getBlockMetadata(x, y, z));
                    if (depth > 0) cachedFluidHeight = Math.max(cachedFluidHeight, (float) (y + depth - box.minY));
                }
            }
        return cachedFluidHeight;
    }

    @Override
    public boolean worksUnderWater() {
        return true;
    }

    @Override
    protected float getGravity() {
        float fluid = getFluidHeight();
        return fluid > 0 ? 0.04f * fluid : super.getGravity();
    }

    @Override
    protected void updateVelocity() {
        super.updateVelocity();

        // Landing on water
        if (wasInWater) {
            setPitch((getPitch() + getProperties().getGroundPitch()) * 0.9f - getProperties().getGroundPitch());
        }
    }
}
