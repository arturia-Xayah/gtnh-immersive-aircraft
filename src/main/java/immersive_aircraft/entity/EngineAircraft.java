package immersive_aircraft.entity;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import immersive_aircraft.Main;
import immersive_aircraft.Sounds;
import immersive_aircraft.backport.SoundEvent;
import immersive_aircraft.backport.sync.DataParameter;
import immersive_aircraft.backport.sync.DataSerializers;
import immersive_aircraft.backport.sync.EntityDataManager;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.item.upgrade.AircraftStat;
import immersive_aircraft.network.c2s.EnginePowerMessage;
import immersive_aircraft.util.InterpolatedFloat;

/**
 * Simulated engine behavior
 */
public abstract class EngineAircraft extends AircraftEntity {

    protected static final DataParameter<Float> ENGINE = EntityDataManager
        .createKey(EngineAircraft.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> UTILIZATION = EntityDataManager
        .createKey(EngineAircraft.class, DataSerializers.FLOAT);
    private static final DataParameter<Boolean> LOW_ON_FUEL = EntityDataManager
        .createKey(EngineAircraft.class, DataSerializers.BOOLEAN);

    public final InterpolatedFloat engineRotation = new InterpolatedFloat();
    public final InterpolatedFloat enginePower = new InterpolatedFloat(20.0f);

    public enum Cautions {
        PULL_UP,
        VOID,
        DAMAGED
    }

    public int mainWarning, mslWarning;
    public final java.util.EnumMap<Cautions, Integer> cautions = new java.util.EnumMap<>(Cautions.class);
    public float engineSpinUpStrength = 0.0f;
    public float engineSound = 0.0f;

    protected enum FuelState {
        NEVER,
        EMPTY,
        FUELED,
        LOW
    }

    FuelState lastFuelState = FuelState.NEVER;

    public final static int TARGET_FUEL = 1000;
    public final static int LOW_FUEL = 900;

    private final int[] fuel;

    public enum GUI_STYLE {
        NONE,
        ENGINE
    }

    public GUI_STYLE getGuiStyle() {
        return GUI_STYLE.ENGINE;
    }

    public EngineAircraft(World worldObj) {
        super(worldObj);

        for (Cautions caution : Cautions.values()) cautions.put(caution, 0);
        fuel = new int[getInventoryDescription().getSlots(VehicleInventoryDescription.SlotType.BOILER)
            .size()];
    }

    protected SoundEvent getEngineStartSound() {
        return Sounds.ENGINE_START.get();
    }

    protected SoundEvent getEngineSound() {
        return Sounds.PROPELLER.get();
    }

    protected float getEnginePitch() {
        return 1.0f;
    }

    protected float getStabilizer() {
        return getProperties().getAdditive(immersive_aircraft.item.upgrade.AircraftStat.STABILIZER);
    }

    protected float getBaseFuelConsumption() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FUEL);
    }

    protected float getEngineReactionSpeed() {
        return 20.0f;
    }

    @Override
    protected void entityInit() {
        super.entityInit();

        dataManager.register(ENGINE, 0.0f);
        dataManager.register(UTILIZATION, 0.0f);
        dataManager.register(LOW_ON_FUEL, false);
    }

    /**
     * Flight-physics trace, off unless the JVM is started with
     * {@code -Dimmersive_aircraft.debugFlight=true}. Logs the state each side actually
     * simulates, which is the only way to tell a physics problem apart from a
     * client/server authority problem.
     */
    private static final boolean DEBUG_FLIGHT = Boolean.getBoolean("immersive_aircraft.debugFlight");

    private void debugFlight() {
        if (ticksExisted % 5 != 0 || !isBeingRidden()) {
            return;
        }
        Main.LOGGER.info(
            String.format(
                "[IA] %s steer=%b onGround=%b pitch=%.1f roll=%.1f speed=%.4f motionY=%+.4f engine=%.2f/%.2f fuel=%.2f in=(%.0f,%.0f,%.0f)",
                worldObj.isRemote ? "CLIENT" : "SERVER",
                isLogicalSideForUpdatingMovement(),
                onGround,
                getPitch(),
                getRoll(),
                getVelocity().length(),
                motionY,
                enginePower.getSmooth(),
                getEngineTarget(),
                getFuelUtilization(),
                movementX,
                movementY,
                movementZ));
    }

    @Override
    public void onUpdate() {
        mainWarning = Math.max(0, mainWarning - 1);
        mslWarning = Math.max(0, mslWarning - 1);
        for (Cautions c : Cautions.values()) cautions.put(c, Math.max(0, cautions.get(c) - 1));
        double altRate = motionY * 10;
        if (getEnginePower() >= 0.5 && altRate < -2 && posY + altRate * 3 < worldObj.provider.getAverageGroundLevel())
            cautions.put(Cautions.PULL_UP, 40);
        if (posY < 0) {
            cautions.put(Cautions.VOID, 10);
            mainWarning = 6;
        }
        if (getHealth() < 0.2) {
            cautions.put(Cautions.DAMAGED, 10);
            mainWarning = 6;
        }

        super.onUpdate();

        if (DEBUG_FLIGHT) {
            debugFlight();
        }

        // adapt engine reaction time
        enginePower.setSteps(
            getEngineReactionSpeed() / (this instanceof BiplaneEntity ? getProperties().get(AircraftStat.ACCELERATION)
                : getTotalUpgrade(AircraftStat.ACCELERATION)));

        // spin up the engine
        enginePower.update(getEngineTarget() * (inWater && !worksUnderWater() ? 0.1f : 1.0f));

        // simulate spin up
        engineSpinUpStrength = Math.max(0.0f, engineSpinUpStrength + enginePower.getDiff() - 0.01f);

        // rotate propeller
        if (worldObj.isRemote) {
            engineRotation.update((engineRotation.getValue() + getEnginePower()) % 1000);
        }

        // shutdown
        if (!worldObj.isRemote && !isBeingRidden() && getEngineTarget() > 0) {
            setEngineTarget(0.0f);
        }

        // Engine sounds
        if (worldObj.isRemote) {
            engineSound += getEnginePower() * 0.25f;
            if (engineSound > 1.0f) {
                engineSound--;
                if (isFuelLow()) {
                    engineSound -= rand.nextInt(2);
                }
                immersive_aircraft.backport.SoundEvent.play(
                    worldObj,
                    getX(),
                    getY(),
                    getZ(),
                    getEngineSound(),
                    Math.min(1.0f, 0.25f + engineSpinUpStrength),
                    (rand.nextFloat() * 0.1f + 0.95f) * getEnginePitch(),
                    false);
            }
        }

        // Fuel
        if (!worldObj.isRemote && fuel.length > 0 && !fuelExempt()) {
            float consumption = getFuelConsumption();
            if (consumption > 0) {
                // whole units plus a random chance for the fraction, computed at once instead of
                // looping per unit so that an absurd consumption cannot stall the server tick
                int burnt = (int) consumption;
                if (burnt < Integer.MAX_VALUE && rand.nextFloat() < consumption - burnt) {
                    burnt++;
                }
                for (int i = 0; i < fuel.length; i++) {
                    fuel[i] = Math.max(0, fuel[i] - burnt);
                }
            }
        }

        // Refuel
        if (isBeingRidden()) {
            // the inventory belongs to the server, the client copy is only synced
            if (!worldObj.isRemote && !fuelExempt()) {
                refuel();
            }

            // Fuel notification
            if (getControllingPassenger() instanceof EntityPlayerMP) {
                EntityPlayerMP player = (EntityPlayerMP) getControllingPassenger();
                float utilization = getFuelUtilization();
                if (utilization > 0 && isFuelLow()) {
                    if (lastFuelState != FuelState.LOW) {
                        player.addChatMessage(
                            new ChatComponentTranslation("immersive_aircraft." + getFuelType() + ".low"));
                        lastFuelState = FuelState.LOW;
                    }
                } else if (utilization > 0) {
                    lastFuelState = FuelState.FUELED;
                } else {
                    if (lastFuelState != FuelState.EMPTY) {
                        player.addChatMessage(
                            new ChatComponentTranslation(
                                "immersive_aircraft." + getFuelType()
                                    + "."
                                    + (lastFuelState == FuelState.FUELED ? "out" : "none")));
                        lastFuelState = FuelState.EMPTY;
                    }
                }
            }
        } else {
            lastFuelState = FuelState.NEVER;
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);

        // the boiler count may differ from the saved one if the slot layout changed
        int[] saved = nbt.getIntArray("Fuel");
        System.arraycopy(saved, 0, fuel, 0, Math.min(saved.length, fuel.length));
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);

        nbt.setIntArray("Fuel", fuel.clone());
    }

    private boolean fuelExempt() {
        Config config = Config.getInstance();
        return config.fuelConsumption == 0 || !config.burnFuelInCreative && isPilotCreative();
    }

    protected boolean isFuelLow() {
        if (fuel.length == 0 || fuelExempt()) return false;
        if (worldObj.isRemote) {
            return dataManager.get(LOW_ON_FUEL);
        } else {
            boolean low = true;
            for (int i : fuel) {
                if (i > LOW_FUEL) {
                    low = false;
                    break;
                }
            }
            dataManager.set(LOW_ON_FUEL, low);
            return low;
        }
    }

    protected String getFuelType() {
        return "fuel";
    }

    float getFuelConsumption() {
        return getEngineTarget() * getBaseFuelConsumption() * Config.getInstance().fuelConsumption;
    }

    private void refuel(int i) {
        List<VehicleInventoryDescription.Slot> slots = getInventoryDescription()
            .getSlots(VehicleInventoryDescription.SlotType.BOILER);
        while (i < slots.size() && fuel[i] <= TARGET_FUEL) {
            ItemStack stack = inventory.getStack(slots.get(i).index);
            int time = getItemFuelTime(stack);
            if (time > 0) {
                Item item = stack.getItem();
                immersive_aircraft.backport.Stacks.shrink(stack, 1);
                if (immersive_aircraft.backport.Stacks.empty(stack)) {
                    Item item2 = item.getContainerItem();
                    inventory.setStack(slots.get(i).index, item2 == null ? null : new ItemStack(item2));
                }
            } else {
                time = immersive_aircraft.backport.FluidFuel.refuel(inventory, slots.get(i).index);
                if (time <= 0) break;
            }
            fuel[i] = (int) Math.min(Integer.MAX_VALUE, (long) fuel[i] + time);
            if (getControllingPassenger() instanceof EntityPlayer)
                ((EntityPlayer) getControllingPassenger()).addStat(immersive_aircraft.AircraftStats.FUEL_BURNED, time);
        }
    }

    private void refuel() {
        for (int i = 0; i < fuel.length; i++) {
            refuel(i);
        }
    }

    @Override
    protected void updateController() {
        // left-right
        setYaw(getYaw() - getProperties().getYawSpeed() * pressingInterpolatedX.getSmooth());

        // forwards-backwards
        if (!onGround) {
            setPitch(getPitch() + getProperties().getPitchSpeed() * pressingInterpolatedZ.getSmooth());
        }
        setPitch(getPitch() * (1.0f - getStabilizer()));
    }

    @Override
    protected void updateVelocity() {
        super.updateVelocity();

        // AircraftEntity already applies the biplane landing pitch once.
        if (onGround && !(this instanceof BiplaneEntity)) {
            setPitch((getPitch() + getProperties().getGroundPitch()) * 0.9f - getProperties().getGroundPitch());
        }
    }

    public boolean worksUnderWater() {
        return false;
    }

    public float getEnginePower() {
        return (float) (enginePower.getSmooth() * Math.sqrt(getFuelUtilization()));
    }

    public float getEngineTarget() {
        return dataManager.get(ENGINE);
    }

    public void setEngineTarget(float engineTarget) {
        if (!Float.isFinite(engineTarget)) return;
        engineTarget = Math.max(0, Math.min(1, engineTarget));
        if (!worldObj.isRemote && getEngineTarget() == 0 && engineTarget > 0 && getFuelUtilization() > 0)
            worldObj.playSoundEffect(
                posX,
                posY,
                posZ,
                getEngineStartSound().getSoundName()
                    .toString(),
                1,
                getEnginePitch());
        if (getFuelUtilization() > 0 || engineTarget == 0) {
            if (worldObj.isRemote) {
                if (getEngineTarget() != engineTarget) {
                    NetworkHandler.sendToServer(new EnginePowerMessage(engineTarget));
                }
                if (getFuelUtilization() > 0 && getEngineTarget() == 0.0 && engineTarget > 0) {
                    immersive_aircraft.backport.SoundEvent
                        .play(worldObj, getX(), getY(), getZ(), getEngineStartSound(), 1.0f, getEnginePitch(), false);
                }
            }
            dataManager.set(ENGINE, engineTarget);
        }
    }

    public static int getFuelTime(ItemStack fuel) {
        int time = getItemFuelTime(fuel);
        return time > 0 ? time : immersive_aircraft.backport.FluidFuel.fuelTime(fuel);
    }

    public static int getItemFuelTime(ItemStack fuel) {
        if (immersive_aircraft.backport.Stacks.empty(fuel)) return 0;
        Integer custom = Config.getInstance().fuelList.get(Item.itemRegistry.getNameForObject(fuel.getItem()));
        if (custom != null) return Math.max(0, custom);
        return Config.getInstance().acceptVanillaFuel ? TileEntityFurnace.getItemBurnTime(fuel) : 0;
    }

    public float getFuelUtilization() {
        if (fuel.length == 0 || fuelExempt()) return 1.0f;
        if (worldObj.isRemote) {
            return dataManager.get(UTILIZATION);
        } else {
            int running = 0;
            for (int i : fuel) {
                if (i > 0) {
                    running++;
                }
            }
            float utilization = (float) running / fuel.length * (isFuelLow() ? 0.75f : 1.0f);
            dataManager.set(UTILIZATION, utilization);
            return utilization;
        }
    }
}
