package immersive_aircraft.entity;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import immersive_aircraft.Items;
import immersive_aircraft.Sounds;
import immersive_aircraft.backport.DyeColor;
import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.backport.Particles;
import immersive_aircraft.backport.SoundEvent;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.backport.sync.DataParameter;
import immersive_aircraft.backport.sync.DataSerializers;
import immersive_aircraft.backport.sync.EntityDataManager;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Vector4f;
import immersive_aircraft.entity.misc.AircraftProperties;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.WeaponMount;

public class AirshipEntity extends Rotorcraft {

    protected static final DataParameter<Integer> DYE_COLOR = EntityDataManager
        .createKey(AirshipEntity.class, DataSerializers.VARINT);

    @Override
    protected void entityInit() {
        super.entityInit();

        dataManager.register(DYE_COLOR, -1);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);

        if (nbt.hasKey("Color")) {
            setDyeColor(nbt.getInteger("Color"));
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);

        nbt.setInteger("Color", getDyeColor());
    }

    @Override
    protected ItemStack createDropStack() {
        ItemStack stack = super.createDropStack();
        if (getDyeColor() >= 0) {
            immersive_aircraft.backport.Stacks.subOrCreate(stack, "display")
                .setInteger("color", getDyeColor());
        }
        return stack;
    }

    @Override
    public boolean interactFirst(EntityPlayer player) {
        ItemStack held = player.getHeldItem();
        if (held != null && held.getItem() instanceof ItemDye) {
            if (!worldObj.isRemote) {
                setDyeColor(getColorValue(DyeColor.byDyeDamage(held.getItemDamage())));
                if (!player.capabilities.isCreativeMode) {
                    immersive_aircraft.backport.Stacks.shrink(held, 1);
                }
            }
            return true;
        }
        return super.interactFirst(player);
    }

    /**
     * {@link DyeColor#getColorValue()} is {@code @SideOnly(CLIENT)}; the component values hold
     * the same color divided by 255 and exist on both sides.
     */
    private static int getColorValue(DyeColor color) {
        float[] c = color.getColorComponentValues();
        return Math.round(c[0] * 255.0f) << 16 | Math.round(c[1] * 255.0f) << 8 | Math.round(c[2] * 255.0f);
    }

    @Override
    public void addItemTag(ItemStack stack) {
        super.addItemTag(stack);
        if (getDyeColor() >= 0) immersive_aircraft.backport.Stacks.subOrCreate(stack, "display")
            .setInteger("color", getDyeColor());
    }

    @Override
    public void readItemTag(ItemStack stack) {
        super.readItemTag(stack);
        NBTTagCompound display = immersive_aircraft.backport.Stacks.sub(stack, "display");
        if (display != null && display.hasKey("color")) setDyeColor(display.getInteger("color"));
    }

    public int getDyeColor() {
        return dataManager.get(DYE_COLOR);
    }

    public void setDyeColor(int v) {
        dataManager.set(DYE_COLOR, v);
    }

    public int getBodyColor() {
        // Gets dye color and separates it into RGB, then turns that into HSB
        int[] rgb = hexToRGB(getDyeColor() < 0 ? getDefaultDyeColor() : getDyeColor());
        float[] hsb = Color.RGBtoHSB(rgb[0], rgb[1], rgb[2], null);

        // Clamps Brightness value to prevent color from being too dark
        hsb[2] = MathHelper.clamp(hsb[2], 0.18f, 0.95f);

        // Turns color back into decimal and returns outcome
        Color resultColor = Color.getHSBColor(hsb[0], hsb[1], hsb[2]);
        return resultColor.getRGB();
    }

    public int getHighlightColor() {
        // Gets dye color and separates it into RGB, then turns that into HSB
        int[] rgb = hexToRGB(getBodyColor());
        float[] hsb = Color.RGBtoHSB(rgb[0], rgb[1], rgb[2], null);

        // Multiplies Saturation (hsb[1]) and Brightness (hsb[2]) by a factor
        hsb[1] = MathHelper.clamp(hsb[1] * 0.88311f, 0, 1);
        hsb[2] = MathHelper.clamp(hsb[2] * 1.11494f, 0, 1);

        // Turns color back into decimal and returns outcome
        Color resultColor = Color.getHSBColor(hsb[0], hsb[1], hsb[2]);
        return resultColor.getRGB();
    }

    public int getDefaultDyeColor() {
        return 0xFFFFFF;
    }

    public static int[] hexToRGB(int color) {
        int r = (color & 0xff0000) >> 16;
        int g = (color & 0x00ff00) >> 8;
        int b = (color & 0x0000ff);

        return new int[] { r, g, b };
    }

    public static float[] hexToDecimalRGB(int color) {
        float r = ((color & 0xff0000) >> 16) / 255f;
        float g = ((color & 0x00ff00) >> 8) / 255f;
        float b = ((color & 0x0000ff)) / 255f;

        return new float[] { r, g, b };
    }

    private final AircraftProperties properties = new AircraftProperties(this);

    private static final VehicleInventoryDescription inventoryDescription = new VehicleInventoryDescription()
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 8 + 9, 8 + 36)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 8 + 18 * 2 + 6, 8 + 6)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 8 + 18 * 2 + 28, 8 + 6)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 6, 8 + 6 + 22)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 28, 8 + 6 + 22)
        .addSlot(VehicleInventoryDescription.SlotType.BANNER, 8 + 18 * 2 + 6, 8 + 6 + 22 * 2)
        .addSlot(VehicleInventoryDescription.SlotType.DYE, 8 + 18 * 2 + 28, 8 + 6 + 22 * 2)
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
        slot0.put(WeaponMount.Type.ROTATING, Collections.singletonList(WeaponMount.of(0, 0.3875f, 1.001f, 0, 0, 0)));
        slot0.put(
            WeaponMount.Type.FRONT,
            Arrays.asList(WeaponMount.of(-0.5f, 0.375f, 0, 0, 0, 90), WeaponMount.of(0.5f, 0.375f, 0, 0, 0, -90)));
        slot0.put(
            WeaponMount.Type.DROP,
            Arrays.asList(WeaponMount.of(-0.5f, 0.375f, 0, 0, 0, -90), WeaponMount.of(0.5f, 0.375f, 0, 0, 0, 90)));
        list.add(slot0);
        return list;
    }

    @Override
    protected List<Map<WeaponMount.Type, List<WeaponMount>>> getWeaponMountDefinitions() {
        return immersive_aircraft.resources.AircraftData.of(this).mounts;
    }

    public AirshipEntity(World worldObj) {
        super(worldObj);
        // 1.16 EntityType dimensions: 1.5 x 2.5, fire immune
        setSize(1.5f, 3.0f);
        isImmuneToFire = false;
    }

    @Override
    protected float getEngineReactionSpeed() {
        return 50.0f;
    }

    protected SoundEvent getEngineSound() {
        return Sounds.PROPELLER_SMALL.get();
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
        return Items.AIRSHIP.get();
    }

    final List<List<Vec3d>> PASSENGER_POSITIONS = Arrays.asList(
        Collections.singletonList(new Vec3d(0.0f, -0.1f, 0.0f)),
        Arrays.asList(new Vec3d(0.0f, -0.1f, 0.4f), new Vec3d(0.0f, -0.1f, -0.3f)));

    protected List<List<Vec3d>> getPassengerPositions() {
        return immersive_aircraft.resources.AircraftData.of(this).passengers;
    }

    @Override
    protected float getGravity() {
        return inWater ? -0.04f : (1.0f - getEnginePower()) * super.getGravity();
    }

    @Override
    protected void updateController() {
        super.updateController();

        setEngineTarget(1.0f);

        // up and down
        setVelocity(
            getVelocity()
                .add(0.0f, getEnginePower() * properties.getVerticalSpeed() * pressingInterpolatedY.getSmooth(), 0.0f));

        // get pointing direction
        Vec3d direction = getDirection();

        // accelerate
        float thrust = (float) (Math.pow(getEnginePower(), 5.0) * properties.getEngineSpeed())
            * pressingInterpolatedZ.getSmooth();
        setVelocity(getVelocity().add(direction.scale(thrust)));
    }

    @Override
    public void onUpdate() {
        super.onUpdate();

        float power = getEnginePower();

        if (worldObj.isRemote) {
            if (isWithinParticleRange() && power > 0.01) {
                Matrix4f transform = getVehicleTransform();

                // Smoke
                if (ticksExisted % 2 == 0) {
                    Vector4f p = transformPosition(transform, (rand.nextFloat() - 0.5f) * 0.4f, 0.8f, -0.8f);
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
        }
    }

}
