package immersive_aircraft.entity;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.backport.SoundEvents;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.backport.sync.DataParameter;
import immersive_aircraft.backport.sync.DataSerializers;
import immersive_aircraft.backport.sync.EntityDataManager;
import immersive_aircraft.compat.Matrix3f;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Vec3f;
import immersive_aircraft.compat.Vector4f;
import immersive_aircraft.config.Config;
import immersive_aircraft.util.InterpolatedFloat;
import immersive_aircraft.util.Utils;

/**
 * Abstract vehicle which handles player input, collisions, passengers and destruction
 *
 * 1.12.2 port notes:
 * - DataTracker -> EntityDataManager, tick() -> onUpdate(), motion via motionX/Y/Z
 * - Native seats, safe exit positioning and dimension transfer preserve rider assignments.
 */
public abstract class VehicleEntity extends Entity {

    protected EntityDataManager dataManager;
    private final java.util.List<SeatEntity> seats = new java.util.ArrayList<>();
    private Entity inputPilot;
    private static final DataParameter<String> CUSTOM_NAME = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.STRING);
    private int lastInputTick;
    private int inFireDamageCooldown;
    private static final DataParameter<Float> HEALTH = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> ROLL = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> INPUT_X = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> INPUT_Y = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.FLOAT);
    private static final DataParameter<Float> INPUT_Z = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.FLOAT);

    protected static final DataParameter<Integer> DAMAGE_WOBBLE_TICKS = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.VARINT);
    protected static final DataParameter<Integer> DAMAGE_WOBBLE_SIDE = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.VARINT);
    protected static final DataParameter<Float> DAMAGE_WOBBLE_STRENGTH = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.FLOAT);

    protected static final DataParameter<Integer> BOOST = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.VARINT);
    private static final DataParameter<Boolean> GROUNDED = EntityDataManager
        .createKey(VehicleEntity.class, DataSerializers.BOOLEAN);

    protected int interpolationSteps;
    private int biplaneRotationSteps;
    private float biplanePitchRate;

    protected double x;
    protected double y;
    protected double z;

    protected double clientYaw;
    protected double clientPitch;

    protected float movementX;
    protected float movementY;
    protected float movementZ;

    public final InterpolatedFloat pressingInterpolatedX;
    public final InterpolatedFloat pressingInterpolatedY;
    public final InterpolatedFloat pressingInterpolatedZ;

    public float roll;
    public float prevRoll;

    public float getRoll() {
        return roll;
    }

    public float getRoll(float tickDelta) {
        return Utils.lerp(tickDelta, prevRoll, getRoll());
    }

    public void boost() {
        if (worldObj.isRemote || !canBoost()) return;
        boost(100);
    }

    protected void boost(int ticks) {
        dataManager.set(BOOST, Math.max(0, ticks));
        worldObj.playSoundEffect(
            posX,
            posY,
            posZ,
            SoundEvents.ENTITY_FIREWORK_LAUNCH.getSoundName()
                .toString(),
            1,
            1);
    }

    protected void applyBoost() {

    }

    public boolean canBoost() {
        return false;
    }

    public int getBoost() {
        return dataManager.get(BOOST);
    }

    abstract protected List<List<Vec3d>> getPassengerPositions();

    protected int getPassengerSpace() {
        return getPassengerPositions().size();
    }

    public void setPitch(float pitch) {
        float loops = (float) (Math.floor((pitch + 180f) / 360f) * 360f);
        pitch -= loops;
        prevRotationPitch -= loops;
        this.rotationPitch = pitch;
    }

    public VehicleEntity(World worldObj) {
        super(worldObj);
        stepHeight = 0.55f;

        pressingInterpolatedX = new InterpolatedFloat(getInputInterpolationSteps());
        pressingInterpolatedY = new InterpolatedFloat(getInputInterpolationSteps());
        pressingInterpolatedZ = new InterpolatedFloat(getInputInterpolationSteps());
    }

    protected float getInputInterpolationSteps() {
        return 10;
    }

    @Override
    public float getEyeHeight() {
        return this.height;
    }

    @Override
    protected void entityInit() {
        dataManager = new EntityDataManager(dataWatcher);
        dataManager.register(CUSTOM_NAME, "");
        dataManager.register(HEALTH, 1.0f);
        dataManager.register(ROLL, 0.0f);
        dataManager.register(INPUT_X, 0.0f);
        dataManager.register(INPUT_Y, 0.0f);
        dataManager.register(INPUT_Z, 0.0f);
        dataManager.register(DAMAGE_WOBBLE_TICKS, 0);
        dataManager.register(DAMAGE_WOBBLE_SIDE, 1);
        dataManager.register(DAMAGE_WOBBLE_STRENGTH, 0.0f);
        dataManager.register(BOOST, 0);
        dataManager.register(GROUNDED, false);
    }

    public static boolean canCollide(Entity entity, Entity other) {
        return (other.canBeCollidedWith() || other.canBePushed()) && rootVehicle(entity) != rootVehicle(other);
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean canBePushed() {
        return true;
    }

    @Override
    public boolean hitByEntity(Entity attacker) {
        return isPassenger(attacker) || super.hitByEntity(attacker);
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (isEntityInvulnerable() || !Float.isFinite(amount) || amount <= 0) return false;
        if (source.isFireDamage()) {
            amount *= 1.0f - MathHelper.clamp(getFireResistance(), 0, 1);
            if (amount <= 0) return false;
        }
        if (worldObj.isRemote || isDead) return true;
        if (source == DamageSource.inFire) {
            if (inFireDamageCooldown > 0) return false;
            inFireDamageCooldown = 10;
        }
        if (source.getEntity() instanceof EntityPlayer
            && ((EntityPlayer) source.getEntity()).capabilities.isCreativeMode) {
            dropInventory();
            setDead();
            return true;
        }
        if (source.getEntity() instanceof EntityPlayer && getPassengers().isEmpty()
            && source.getSourceOfDamage() == source.getEntity()) amount = Math.max(5, amount);
        setDamageWobbleSide(-getDamageWobbleSide());
        setDamageWobbleTicks(10);
        setDamageWobbleStrength(
            getDamageWobbleStrength() + (float) Math.sqrt(amount) * 5 / (1 + getDamageWobbleStrength() * 0.05f));
        float health = getHealth()
            - amount / Math.max(0.001f, getDurability()) / Config.getInstance().damagePerHealthPoint;
        setHealth(health);
        if (getControllingPassenger() instanceof EntityPlayer) {
            EntityPlayer pilot = (EntityPlayer) getControllingPassenger();
            pilot.addStat(
                getHealth() <= 0 ? immersive_aircraft.AircraftStats.CRASHES
                    : immersive_aircraft.AircraftStats.DAMAGE_RECEIVED,
                getHealth() <= 0 ? 1
                    : Math
                        .max(0, Math.round(amount / getDurability() / Config.getInstance().damagePerHealthPoint * 20)));
        }
        if (getHealth() <= 0) {
            setDead();
            Config config = Config.getInstance();
            if (!(source.getSourceOfDamage() instanceof EntityPlayer) && canExplodeOnCrash()
                && config.enableCrashExplosion) {
                worldObj.newExplosion(
                    this,
                    posX,
                    posY,
                    posZ,
                    config.crashExplosionRadius,
                    config.enableCrashFire,
                    config.enableCrashBlockDestruction);
            }
            if ((!worldObj.getGameRules()
                .hasRule("doEntityDrops") || worldObj.getGameRules()
                    .getGameRuleBooleanValue("doEntityDrops"))
                && config.enableDropsForNonPlayer) {
                dropInventory();
                drop();
            }
        }
        return true;
    }

    public float getHealth() {
        return dataManager.get(HEALTH);
    }

    public void setHealth(float health) {
        if (Float.isFinite(health)) dataManager.set(HEALTH, MathHelper.clamp(health, 0, 1));
    }

    protected float getFireResistance() {
        return 0;
    }

    protected boolean canExplodeOnCrash() {
        return true;
    }

    @Override
    public boolean isBurning() {
        return false;
    }

    @Override
    public void setFire(int seconds) { /* Aircraft take direct fire damage without lingering ignition, as upstream. */ }

    @Override
    protected void setOnFireFromLava() {
        if (ticksExisted % 10 == 0) attackEntityFrom(DamageSource.lava, 4);
    }

    protected void dropInventory() { /* Vehicles without an inventory have nothing to drop. */ }

    public String getCustomName() {
        return dataManager.get(CUSTOM_NAME);
    }

    public void setCustomName(String name) {
        dataManager.set(CUSTOM_NAME, name == null ? "" : name.substring(0, Math.min(256, name.length())));
    }

    @Override
    public String getCommandSenderName() {
        return getCustomName().isEmpty() ? super.getCommandSenderName() : getCustomName();
    }

    public void addItemTag(net.minecraft.item.ItemStack stack) {
        if (!getCustomName().isEmpty()) stack.setStackDisplayName(getCustomName());
    }

    public void readItemTag(net.minecraft.item.ItemStack stack) {
        if (stack.hasDisplayName()) setCustomName(stack.getDisplayName());
    }

    protected float getDurability() {
        return 1.0f;
    }

    protected void drop() {
        if (Config.getInstance().dropAircraft) entityDropItem(createDropStack(), 0.0f);
    }

    protected net.minecraft.item.ItemStack createDropStack() {
        net.minecraft.item.ItemStack stack = new net.minecraft.item.ItemStack(asItem());
        addItemTag(stack);
        return stack;
    }

    @Override
    public void applyEntityCollision(Entity entity) {
        if (isDead || entity.isDead) return;
        // The rider's own collision scan calls us too. Vanilla only excludes direct mounts,
        // but here the player rides a SeatEntity behind the aircraft's centre.
        if (this instanceof BiplaneEntity && rootVehicle(entity) == this) return;
        if (entity instanceof AircraftEntity) {
            if (entity.boundingBox.minY < boundingBox.maxY) {
                super.applyEntityCollision(entity);
            }
        } else if (entity.boundingBox.minY <= boundingBox.minY) {
            super.applyEntityCollision(entity);
        }
    }

    public Item asItem() {
        return Items.boat;
    }

    @Override
    public void performHurtAnimation() {
        setDamageWobbleSide(-getDamageWobbleSide());
        setDamageWobbleTicks(10);
        setDamageWobbleStrength(getDamageWobbleStrength() * 11.0f);
    }

    @Override
    public void setPositionAndRotation2(double x, double y, double z, float yaw, float pitch,
        int posRotationIncrements) {
        if (isLocalBiplanePilot()) return;
        this.x = x;
        this.y = y;
        this.z = z;
        // Leave two ticks of headroom for uneven delivery of the normal three-tick updates.
        this.interpolationSteps = this instanceof BiplaneEntity ? Math.max(5, Math.min(10, posRotationIncrements)) : 10;
        if (this instanceof BiplaneEntity) {
            // 1.7 sends the current render angles back into this method on position-only
            // packets. Do not let those echoes cancel or restart an unfinished turn.
            if (biplaneRotationSteps > 0 && yaw == getYaw() && pitch == getPitch()) return;
            biplaneRotationSteps = interpolationSteps;
        }
        clientYaw = yaw;
        clientPitch = pitch;
    }

    private static float getMovementMultiplier(boolean positive, boolean negative) {
        if (positive == negative) {
            return 0.0f;
        }
        return positive ? 1.0f : -1.0f;
    }

    public boolean useAirplaneControls() {
        return false;
    }

    private double visualLastX, visualLastY, visualLastZ, visualPrevX, visualPrevY, visualPrevZ;
    private boolean visualInitialized;

    public Vec3d getSpeedVector() {
        return new Vec3d(
            (visualLastX - visualPrevX) / 10,
            (visualLastY - visualPrevY) / 10,
            (visualLastZ - visualPrevZ) / 10);
    }

    @Override
    public void onUpdate() {
        if (ticksExisted % 10 == 0) {
            visualPrevX = visualLastX;
            visualPrevY = visualLastY;
            visualPrevZ = visualLastZ;
            visualLastX = posX;
            visualLastY = posY;
            visualLastZ = posZ;
            if (!visualInitialized) {
                visualPrevX = posX;
                visualPrevY = posY;
                visualPrevZ = posZ;
                visualInitialized = true;
            }
        }
        if (!worldObj.isRemote) {
            if (inFireDamageCooldown > 0) --inFireDamageCooldown;
            int interval = Config.getInstance().regenerateHealthEveryNTicks;
            if (interval > 0 && worldObj.getTotalWorldTime() % interval == 0)
                setHealth(getHealth() + 0.05f / Math.max(0.001f, getDurability()));
        } else if (rand.nextFloat() > getHealth()) {
            if (getHealth() < 0.5f) worldObj.spawnParticle(
                "flame",
                posX + (rand.nextDouble() - 0.5) * width,
                posY + height * 0.5,
                posZ + (rand.nextDouble() - 0.5) * width,
                0,
                0.02,
                0);
            worldObj.spawnParticle(
                getHealth() < 0.5f ? "largesmoke" : "smoke",
                posX + (rand.nextDouble() - 0.5) * width,
                posY + height * 0.5,
                posZ + (rand.nextDouble() - 0.5) * width,
                0,
                0.02,
                0);
        }
        boolean localPilot = isLocalBiplanePilot();
        if (worldObj.isRemote && !localPilot) {
            onGround = dataManager.get(GROUNDED);
            movementX = dataManager.get(INPUT_X);
            movementY = dataManager.get(INPUT_Y);
            movementZ = dataManager.get(INPUT_Z);
            roll += MathHelper.wrapDegrees(dataManager.get(ROLL) - roll) * 0.35f;
        } else if (!localPilot && !hasPilotControl()) {
            resetPilotControls();
        }
        if (!(this instanceof BiplaneEntity)) updateAxes();

        // wobble
        if (getDamageWobbleTicks() > 0) {
            setDamageWobbleTicks(getDamageWobbleTicks() - 1);
        }
        if (getDamageWobbleStrength() > 0.0f) {
            setDamageWobbleStrength(getDamageWobbleStrength() - 1.0f);
        }

        super.onUpdate();

        // interpolate
        handleClientSync();

        int boost = getBoost();
        if ((!worldObj.isRemote || localPilot) && boost > 0) {
            dataManager.set(BOOST, boost - 1);
        }

        // if it's the right side, update the velocity
        if (isLogicalSideForUpdatingMovement()) {
            advanceFlight(localPilot, boost);
            if (!localPilot) {
                dataManager.set(GROUNDED, onGround);
                dataManager.set(ROLL, roll);
                dataManager.set(INPUT_X, movementX);
                dataManager.set(INPUT_Y, movementY);
                dataManager.set(INPUT_Z, movementZ);
            }
        }
        if (this instanceof BiplaneEntity && !localPilot && worldObj.isRemote) updateAxes();

        // auto enter
        List<Entity> list = worldObj.getEntitiesWithinAABBExcludingEntity(this, boundingBox.expand(0.2f, -0.01f, 0.2f));
        if (!list.isEmpty()) {
            boolean bl = !worldObj.isRemote && !(getControllingPassenger() instanceof EntityPlayer);
            for (Entity entity : list) {
                if (entity instanceof SeatEntity || rootVehicle(entity) == this) continue;
                if (bl && getPassengers().size() < getPassengerSpace()
                    && !entity.isRiding()
                    && entity.width < width
                    && entity instanceof EntityLivingBase
                    && immersive_aircraft.config.ContentConfig.canAutoEnter(entity)) {
                    board(entity);
                    continue;
                }
                applyEntityCollision(entity);
            }
        }

        if (!worldObj.isRemote && getControllingPassenger() instanceof EntityPlayer) {
            EntityPlayer pilot = (EntityPlayer) getControllingPassenger();
            pilot.addStat(immersive_aircraft.AircraftStats.TIME_IN_AIRCRAFT, 1);
            pilot.addStat(
                immersive_aircraft.AircraftStats.DISTANCE_TOTAL,
                (int) Math.round(getVelocity().length() * 100));
        }
        for (SeatEntity seat : new java.util.ArrayList<>(seats)) {
            if (seat.isDead || seat.getVehicle() != this) seats.remove(seat);
            else seat.updateRiderPosition();
        }
    }

    void advanceFlight(boolean localPilot, int boost) {
        updateVelocity();
        if (boost > 0) applyBoost();
        if (localPilot || hasPilotControl()) updateController();
        if (localPilot) ((BiplaneEntity) this).flight.move();
        else moveEntity(motionX, motionY, motionZ);
        if (this instanceof BiplaneEntity) updateAxes();
    }

    private void handleClientSync() {
        if (isLogicalSideForUpdatingMovement()) {
            interpolationSteps = 0;
        }
        if (interpolationSteps <= 0) {
            return;
        }
        double interpolatedX = posX + (x - posX) / (double) interpolationSteps;
        double interpolatedY = posY + (y - posY) / (double) interpolationSteps;
        double interpolatedZ = posZ + (z - posZ) / (double) interpolationSteps;
        int rotationSteps = this instanceof BiplaneEntity ? biplaneRotationSteps : interpolationSteps;
        if (rotationSteps > 0) {
            double interpolatedYaw = MathHelper.wrapDegrees(clientYaw - getYaw());
            setYaw(getYaw() + (float) interpolatedYaw / rotationSteps);
            float pitchDelta = (float) (clientPitch - getPitch());
            if (this instanceof BiplaneEntity) {
                float rate = MathHelper.wrapDegrees(pitchDelta) / rotationSteps;
                // Soften small changes from byte-quantized pitch packets. Never extrapolate
                // beyond the target, delay a reversal, or leave a residual when updates stop.
                if (rotationSteps > 1 && rate * biplanePitchRate > 0) {
                    float correction = MathHelper.clamp((biplanePitchRate - rate) * 0.75f, -0.35f, 0.35f);
                    rate += MathHelper.clamp(correction, -Math.abs(rate), Math.abs(rate));
                }
                setPitch(getPitch() + rate);
                biplanePitchRate = --biplaneRotationSteps == 0 ? 0 : rate;
            } else {
                setPitch(getPitch() + pitchDelta / rotationSteps);
            }
        }

        setPosition(interpolatedX, interpolatedY, interpolatedZ);
        setRotation(getYaw(), getPitch());
        if (this instanceof BiplaneEntity) {
            prevRotationYaw = getYaw() - MathHelper.wrapDegrees(getYaw() - prevRotationYaw);
            prevRotationPitch = getPitch() - MathHelper.wrapDegrees(getPitch() - prevRotationPitch);
        }

        --interpolationSteps;
    }

    public final boolean isLocalBiplanePilot() {
        return worldObj.isRemote && this instanceof BiplaneEntity && ((BiplaneEntity) this).flight.local();
    }

    void beginLocalFlight() {
        if (interpolationSteps > 0) {
            setPosition(x, y, z);
            if (biplaneRotationSteps > 0) {
                setYaw((float) clientYaw);
                setPitch((float) clientPitch);
            }
        }
        interpolationSteps = biplaneRotationSteps = 0;
        biplanePitchRate = 0;
        onGround = dataManager.get(GROUNDED);
        resetFlightAxes();
    }

    void resetFlightAxes() {
        setInputs(0, 0, 0);
        pressingInterpolatedX.reset();
        pressingInterpolatedY.reset();
        pressingInterpolatedZ.reset();
        chill();
    }

    private void updateAxes() {
        pressingInterpolatedX.update(movementX);
        pressingInterpolatedY.update(movementY);
        pressingInterpolatedZ.update(movementZ);
    }

    /** The pilot simulates locally, observers interpolate, the server independently resolves collisions. */
    public boolean isLogicalSideForUpdatingMovement() {
        return !worldObj.isRemote || isLocalBiplanePilot();
    }

    protected abstract void updateVelocity();

    protected float getGravity() {
        return -0.04f;
    }

    protected abstract void updateController();

    public static Entity rootVehicle(Entity entity) {
        if (entity == null) return null;
        Entity root = entity;
        for (int i = 0; root.ridingEntity != null && i < 32; i++) root = root.ridingEntity;
        if (root instanceof SeatEntity) {
            VehicleEntity vehicle = ((SeatEntity) root).getVehicle();
            if (vehicle != null) return vehicle;
        }
        return root;
    }

    public void attachSeat(SeatEntity seat) {
        if (!seats.contains(seat)) {
            seats.add(seat);
            seats.sort(java.util.Comparator.comparingInt(SeatEntity::getSeatOrder));
        }
    }

    public List<Entity> getPassengers() {
        List<Entity> result = new java.util.ArrayList<>();
        for (SeatEntity seat : seats) {
            Entity rider = seat.getRider(this);
            if (rider != null) result.add(rider);
        }
        return result;
    }

    public int getPassengerSeat(Entity entity) {
        if (entity == null || !(entity.ridingEntity instanceof SeatEntity)) return -1;
        SeatEntity seat = (SeatEntity) entity.ridingEntity;
        return seat.getVehicle() == this && seat.getRider(this) == entity ? seat.getSeatOrder() : -1;
    }

    @Nullable
    public Entity getPassengerInSeat(int index) {
        for (SeatEntity seat : seats) {
            if (seat.getSeatOrder() != index) continue;
            Entity rider = seat.getRider(this);
            if (rider != null) return rider;
        }
        return null;
    }

    public boolean isPassenger(Entity entity) {
        return entity != null && !entity.isDead && getPassengerSeat(entity) >= 0;
    }

    public boolean isBeingRidden() {
        return !getPassengers().isEmpty();
    }

    public boolean board(Entity passenger) {
        int order = passenger instanceof EntityPlayer ? 0 : 1;
        while (order < getPassengerSpace() && getPassengerInSeat(order) != null) order++;
        return boardAtSeat(passenger, order);
    }

    public int getSeatCount() {
        return getPassengerSpace();
    }

    /** Adapt official changeSeat: move to a free slot or exchange assignments with its occupant. */
    public boolean changeSeat(EntityPlayer player, int targetSeat) {
        if (worldObj.isRemote || isDead
            || player == null
            || !player.isEntityAlive()
            || player.worldObj != worldObj
            || !isPassenger(player)
            || targetSeat < 0
            || targetSeat >= getPassengerSpace()) return false;
        int currentSeat = getPassengerSeat(player);
        if (currentSeat < 0 || currentSeat >= getPassengerSpace() || currentSeat == targetSeat) return false;
        SeatEntity source = (SeatEntity) player.ridingEntity;
        if (source.isDead) return false;
        Entity occupant = getPassengerInSeat(targetSeat);
        SeatEntity destination = occupant == null ? null : (SeatEntity) occupant.ridingEntity;
        if (destination == null) removeVacantSeats(targetSeat);
        // Exchange the synced logical indices, not the mounts: no temporary dismount,
        // new entity spawn, client attach ordering or collision escape is needed.
        if (destination != null) destination.setSeatOrder(currentSeat);
        source.setSeatOrder(targetSeat);
        seats.sort(java.util.Comparator.comparingInt(SeatEntity::getSeatOrder));
        if (currentSeat == 0 || targetSeat == 0) resetPilotControls();
        source.updateRiderPosition();
        if (destination != null) destination.updateRiderPosition();
        player.addChatMessage(
            new net.minecraft.util.ChatComponentTranslation("immersive_aircraft.seat_selected", targetSeat + 1));
        if (occupant instanceof EntityPlayer) ((EntityPlayer) occupant).addChatMessage(
            new net.minecraft.util.ChatComponentTranslation("immersive_aircraft.seat_selected", currentSeat + 1));
        return true;
    }

    private void removeVacantSeats(int order) {
        for (SeatEntity old : new java.util.ArrayList<>(seats)) {
            if (old.getSeatOrder() != order || old.getRider(this) != null) continue;
            if (!old.isDead && old.getVehicle() == this) old.setDead();
            seats.remove(old);
        }
    }

    public boolean boardAtSeat(Entity passenger, int order) {
        if (worldObj.isRemote || isDead
            || passenger == null
            || !passenger.isEntityAlive()
            || passenger.worldObj != worldObj
            || passenger.ridingEntity != null
            || !canFitPassenger(passenger)
            || !immersive_aircraft.config.ContentConfig.validDimension(worldObj)
            || order < 0
            || order >= getPassengerSpace()
            || getPassengerInSeat(order) != null) return false;
        removeVacantSeats(order);
        SeatEntity seat = new SeatEntity(worldObj, this, order);
        if (!worldObj.spawnEntityInWorld(seat)) return false;
        attachSeat(seat);
        passenger.mountEntity(seat);
        if (seat.getRider(this) != passenger) {
            seat.setDead();
            seats.remove(seat);
            return false;
        }
        if (order == 0) resetPilotControls();
        seat.updateRiderPosition();
        return true;
    }

    private boolean clearExit(Entity passenger, double x, double y, double z) {
        double half = passenger.width / 2;
        AxisAlignedBB bounds = AxisAlignedBB
            .getBoundingBox(x - half, y, z - half, x + half, y + passenger.height, z + half);
        return worldObj.getCollidingBoundingBoxes(passenger, bounds)
            .isEmpty();
    }

    @Nullable
    private Vec3d findExit(Entity passenger) {
        double heading = getYaw() + (this instanceof BambooHopperEntity ? 0 : 90);
        double offset = (width + passenger.width) * Math.sqrt(2) / 2 + 0.001;
        int baseY = (int) Math.floor(posY);
        Vec3d airborne = null;
        for (int turn : new int[] { 0, 180, 90, -90 }) {
            double angle = Math.toRadians(heading + turn);
            double dx = -Math.sin(angle), dz = Math.cos(angle), n = Math.max(Math.abs(dx), Math.abs(dz));
            double x = posX + dx * offset / n, z = posZ + dz * offset / n;
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            for (int by = baseY; by >= baseY - 1; by--) {
                net.minecraft.block.Block block = worldObj.getBlock(bx, by, bz);
                AxisAlignedBB floor = block.getCollisionBoundingBoxFromPool(worldObj, bx, by, bz);
                if (floor != null && clearExit(passenger, x, floor.maxY, z)) return new Vec3d(x, floor.maxY, z);
            }
            if (airborne == null && clearExit(passenger, x, posY + height, z))
                airborne = new Vec3d(x, posY + height, z);
        }
        return airborne;
    }

    public void dismountPassenger(Entity passenger) {
        if (worldObj.isRemote || !isPassenger(passenger)) return;
        if (getControllingPassenger() == passenger) resetPilotControls();
        Vec3d exit = findExit(passenger);
        passenger.mountEntity(null);
        // Keep vanilla's dismount position if all aircraft exits are obstructed.
        if (exit != null) {
            if (passenger instanceof net.minecraft.entity.player.EntityPlayerMP)
                ((net.minecraft.entity.player.EntityPlayerMP) passenger).setPositionAndUpdate(exit.x, exit.y, exit.z);
            else passenger.setPosition(exit.x, exit.y, exit.z);
        }
        passenger.motionX = motionX;
        passenger.motionY = motionY;
        passenger.motionZ = motionZ;
        passenger.fallDistance = 0;
    }

    @Override
    public void travelToDimension(int dimension) {
        if (worldObj.isRemote || isDead) return;
        int target = this.dimension == 1 && dimension == 1 ? 0 : dimension;
        net.minecraft.world.WorldServer destination = net.minecraft.server.MinecraftServer.getServer()
            .worldServerForDimension(target);
        if (destination == null || !immersive_aircraft.config.ContentConfig.validDimension(destination)) return;
        java.util.Map<Integer, Entity> passengers = new java.util.TreeMap<>();
        for (Entity passenger : getPassengers()) passengers.put(getPassengerSeat(passenger), passenger);
        for (Entity passenger : passengers.values()) passenger.mountEntity(null);
        for (SeatEntity seat : new java.util.ArrayList<>(seats)) seat.setDead();
        seats.clear();
        java.util.UUID id = getUniqueID();
        super.travelToDimension(target);
        VehicleEntity arrived = null;
        for (Object entity : destination.loadedEntityList)
            if (entity instanceof VehicleEntity && id.equals(((Entity) entity).getUniqueID())
                && !((Entity) entity).isDead) {
                    arrived = (VehicleEntity) entity;
                    break;
                }
        if (arrived == null) {
            immersive_aircraft.Main.LOGGER
                .error("Aircraft dimension transfer did not produce a destination entity: " + id);
            return;
        }
        for (java.util.Map.Entry<Integer, Entity> entry : passengers.entrySet()) {
            Entity passenger = entry.getValue();
            java.util.UUID riderId = passenger.getUniqueID();
            if (passenger instanceof net.minecraft.entity.player.EntityPlayerMP) {
                net.minecraft.entity.player.EntityPlayerMP player = (net.minecraft.entity.player.EntityPlayerMP) passenger;
                net.minecraft.server.MinecraftServer.getServer()
                    .getConfigurationManager()
                    .transferPlayerToDimension(player, target);
                player.setPositionAndUpdate(arrived.posX, arrived.posY, arrived.posZ);
            } else {
                passenger.travelToDimension(target);
                passenger = null;
                for (Object entity : destination.loadedEntityList)
                    if (riderId.equals(((Entity) entity).getUniqueID()) && !((Entity) entity).isDead) {
                        passenger = (Entity) entity;
                        break;
                    }
            }
            if (passenger != null) {
                passenger.setPosition(arrived.posX, arrived.posY, arrived.posZ);
                arrived.boardAtSeat(passenger, entry.getKey());
            }
        }
    }

    @Override
    public void setDead() {
        for (SeatEntity seat : new java.util.ArrayList<>(seats)) seat.setDead();
        super.setDead();
    }

    public void updatePassenger(Entity passenger) {
        if (!isPassenger(passenger)) {
            return;
        }

        int size = seats.stream()
            .filter(seat -> seat.getRider(this) != null)
            .mapToInt(SeatEntity::getSeatOrder)
            .max()
            .orElse(0);
        List<List<Vec3d>> positions = getPassengerPositions();
        if (size < positions.size()) {
            int i = getPassengerSeat(passenger);
            if (i >= 0 && i < positions.get(size)
                .size()) {
                Vec3d position = positions.get(size)
                    .get(i);

                // animals are thicc
                if (passenger instanceof EntityAnimal) {
                    position = position.add(0.0f, 0.0f, 0.2f);
                }

                if (this instanceof BiplaneEntity) {
                    BiplaneSeat.place(this, passenger, position, worldObj.isRemote);
                } else {
                    position = position.add(0, passenger.getYOffset(), 0);
                    Vector4f worldPosition = transformPosition(
                        getVehicleTransform(),
                        (float) position.x,
                        (float) position.y,
                        (float) position.z);
                    passenger.setPosition(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ());
                }

                float turn = ((SeatEntity) passenger.ridingEntity).consumeYawDelta(getYaw());
                if (!adaptsPassengerRotation()
                    || worldObj.isRemote && immersive_aircraft.Main.proxy.isMouseFlightEnabled(this)
                        && getControllingPassenger() == passenger) {
                    copyEntityData(passenger);
                    return;
                }
                passenger.rotationYaw += turn;
                setHeadYaw(passenger, passenger.getRotationYawHead() + turn);

                copyEntityData(passenger);
                if (passenger instanceof EntityAnimal && getPassengers().size() > 2) {
                    int angle = passenger.getEntityId() % 2 == 0 ? 90 : 270;
                    EntityLivingBase living = (EntityLivingBase) passenger;
                    living.renderYawOffset += (float) angle;
                    setHeadYaw(passenger, passenger.getRotationYawHead() + (float) angle);
                }
            }
        }
    }

    protected static void setHeadYaw(Entity entity, float yaw) {
        // Entity.setRotationYawHead is stripped from 1.7 dedicated servers.
        if (entity instanceof EntityLivingBase) ((EntityLivingBase) entity).rotationYawHead = yaw;
    }

    protected boolean adaptsPassengerRotation() {
        return true;
    }

    protected void copyEntityData(Entity entity) {
        if (entity instanceof EntityLivingBase) {
            ((EntityLivingBase) entity).renderYawOffset = getYaw();
        }
        if (this instanceof BiplaneEntity && entity instanceof EntityPlayer && getControllingPassenger() == entity) {
            // Limit the head model only. The player can look all the way back over the tail.
            setHeadYaw(
                entity,
                getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(entity.rotationYaw - getYaw()), -85, 85));
            if (worldObj.isRemote && entity == immersive_aircraft.Main.proxy.getClientPlayer()
                && !immersive_aircraft.Main.proxy.isMouseFlightEnabled(this)) {
                // Vanilla may snapshot the rider after the seat turned. Rebuild the same yaw
                // interval as the aircraft, preserving the player's mouse offset on both ends.
                entity.prevRotationYaw = entity.rotationYaw - MathHelper.wrapDegrees(getYaw() - prevRotationYaw);
            }
            return;
        }
        if (worldObj.isRemote && immersive_aircraft.Main.proxy.isMouseFlightEnabled(this)
            && getControllingPassenger() == entity) {
            setHeadYaw(
                entity,
                getYaw() + MathHelper.clamp(MathHelper.wrapDegrees(entity.rotationYaw - getYaw()), -85, 85));
            return;
        }
        float f = MathHelper.wrapDegrees(entity.rotationYaw - getYaw());
        float g = MathHelper.clamp(f, -105.0f, 105.0f);
        entity.prevRotationYaw += g - f;
        entity.rotationYaw = entity.rotationYaw + g - f;
        setHeadYaw(entity, entity.rotationYaw);
    }

    public void applyOrientationToEntity(Entity entityToUpdate) {
        copyEntityData(entityToUpdate);
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {
        nbt.setString("AircraftName", getCustomName());
        nbt.setFloat("VehicleHealth", getHealth());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) {
        setCustomName(nbt.getString("AircraftName"));
        if (nbt.hasKey("VehicleHealth")) setHealth(nbt.getFloat("VehicleHealth"));
    }

    public boolean hasNoGravity() {
        return true;
    }

    @Override
    public boolean interactFirst(EntityPlayer player) {
        if (!isDead && getHealth() < 1
            && !isPassenger(player)
            && (player.isSneaking() || !Config.getInstance().requireShiftForRepair)) {
            if (!worldObj.isRemote) {
                player.addExhaustion(Config.getInstance().repairExhaustion);
                setHealth(getHealth() + Config.getInstance().repairSpeed);
                net.minecraft.util.ChatComponentTranslation message = new net.minecraft.util.ChatComponentTranslation(
                    "immersive_aircraft.repair",
                    (int) (getHealth() * 100));
                message.getChatStyle()
                    .setColor(
                        getHealth() < 0.33f ? net.minecraft.util.EnumChatFormatting.RED
                            : getHealth() < 0.66f ? net.minecraft.util.EnumChatFormatting.GOLD
                                : net.minecraft.util.EnumChatFormatting.GREEN);
                player.addChatMessage(message);
                worldObj
                    .playSoundEffect(posX, posY, posZ, "immersive_aircraft:repair", 1, 0.7f + rand.nextFloat() * 0.2f);
            } else {
                for (int i = 0; i < 5; i++) worldObj.spawnParticle(
                    "happyVillager",
                    posX + (rand.nextDouble() - 0.5) * width,
                    posY + rand.nextDouble() * height,
                    posZ + (rand.nextDouble() - 0.5) * width,
                    0,
                    0,
                    0);
            }
            return true;
        }
        if (!immersive_aircraft.config.ContentConfig.validDimension(worldObj)) {
            if (!worldObj.isRemote) player.addChatMessage(
                new net.minecraft.util.ChatComponentTranslation("immersive_aircraft.invalid_dimension"));
            return false;
        }
        if (player.isSneaking()) {
            return false;
        }
        if (isPassenger(player)) {
            return false;
        }
        if (!worldObj.isRemote && !player.isRiding()) {
            return board(player);
        }
        return true;
    }

    @Override
    public void moveEntity(double mx, double my, double mz) {
        Vec3d prediction = getPositionVector().add(mx, my, mz);
        super.moveEntity(mx, my, mz);

        // Collision damage
        if (!worldObj.isRemote && Config.getInstance().collisionDamage) {
            if (isCollidedVertically || isCollidedHorizontally) {
                double maxPossibleError = Math.sqrt(mx * mx + my * my + mz * mz);
                double error = prediction.distanceTo(getPositionVector());
                if (error <= maxPossibleError) {
                    float collision = (float) (error - (isCollidedVertically ? Math.abs(getGravity()) : 0.0));
                    if (collision > 0.01f) {
                        float repeat = 1.0f - (getDamageWobbleTicks() + 1) / 10.0f;
                        if (repeat > 0.0001f) {
                            float damage = collision * Config.getInstance().collisionDamageMultiplier * repeat * repeat;
                            List<Entity> passengers = getPassengers();
                            attackEntityFrom(DamageSource.fall, damage);
                            if (isDead) for (Entity passenger : passengers) {
                                float crash = damage * Config.getInstance().crashDamage;
                                if (Config.getInstance().preventKillThroughCrash
                                    && passenger instanceof EntityLivingBase)
                                    crash = Math
                                        .max(0, Math.min(crash, ((EntityLivingBase) passenger).getHealth() - 1));
                                passenger.attackEntityFrom(DamageSource.fall, crash);
                            }
                            // predict the server's wobble reset, which only arrives after a round
                            // trip; until then every colliding tick would send the full damage again
                            setDamageWobbleTicks(10);
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void fall(float distance) {

    }

    public void setDamageWobbleStrength(float wobbleStrength) {
        dataManager.set(DAMAGE_WOBBLE_STRENGTH, wobbleStrength);
    }

    public float getDamageWobbleStrength() {
        return dataManager.get(DAMAGE_WOBBLE_STRENGTH);
    }

    public void setDamageWobbleTicks(int wobbleTicks) {
        dataManager.set(DAMAGE_WOBBLE_TICKS, wobbleTicks);
    }

    public int getDamageWobbleTicks() {
        return dataManager.get(DAMAGE_WOBBLE_TICKS);
    }

    public void setDamageWobbleSide(int side) {
        dataManager.set(DAMAGE_WOBBLE_SIDE, side);
    }

    public int getDamageWobbleSide() {
        return dataManager.get(DAMAGE_WOBBLE_SIDE);
    }

    protected boolean canFitPassenger(Entity passenger) {
        return getPassengers().size() < getPassengerSpace()
            && !isInsideOfMaterial(net.minecraft.block.material.Material.water);
    }

    @Nullable
    public Entity getControllingPassenger() {
        return getPassengerInSeat(0);
    }

    @Nullable
    public Entity getGunner(int offset) {
        Entity gunner = getPassengerInSeat(Math.max(0, getPassengerSpace() - 1 - offset));
        return gunner != null ? gunner : getControllingPassenger();
    }

    public boolean isPilotCreative() {
        return getControllingPassenger() instanceof EntityPlayer
            && ((EntityPlayer) getControllingPassenger()).capabilities.isCreativeMode;
    }

    private void resetPilotControls() {
        inputPilot = null;
        setInputs(0, 0, 0);
        pressingInterpolatedX.reset();
        pressingInterpolatedY.reset();
        pressingInterpolatedZ.reset();
        if (this instanceof EngineAircraft) ((EngineAircraft) this).setEngineTarget(0);
    }

    private boolean hasPilotControl() {
        return inputPilot instanceof EntityPlayer && inputPilot == getControllingPassenger()
            && (!(this instanceof BiplaneEntity) || inputPilot.isEntityAlive())
            && ticksExisted - lastInputTick < (this instanceof BiplaneEntity ? 30 : 21);
    }

    public boolean isOnGroundForControls() {
        return worldObj.isRemote && !isLocalBiplanePilot() ? dataManager.get(GROUNDED) : onGround;
    }

    public void acceptInputs(EntityPlayer player, float x, float y, float z) {
        if (worldObj.isRemote || getControllingPassenger() != player
            || !Float.isFinite(x)
            || !Float.isFinite(y)
            || !Float.isFinite(z)) return;
        if (inputPilot != player) immersive_aircraft.Main.LOGGER
            .info("[IA control] Server accepted pilot for {} id={}", getClass().getSimpleName(), getEntityId());
        inputPilot = player;
        lastInputTick = ticksExisted;
        setInputs(MathHelper.clamp(x, -1, 1), MathHelper.clamp(y, -1, 1), MathHelper.clamp(z, -1, 1));
    }

    public net.minecraft.util.AxisAlignedBB getAircraftRenderBounds() {
        net.minecraft.util.AxisAlignedBB result = boundingBox.copy();
        for (net.minecraft.util.AxisAlignedBB box : getAdditionalShapes()) result = result.func_111270_a(box);
        return result;
    }

    public java.util.List<net.minecraft.util.AxisAlignedBB> getAdditionalShapes() {
        java.util.List<net.minecraft.util.AxisAlignedBB> boxes = new java.util.ArrayList<>();
        com.google.gson.JsonArray definitions = immersive_aircraft.resources.AircraftData.of(this).json
            .getAsJsonArray("boundingBoxes");
        if (definitions == null) return boxes;
        for (com.google.gson.JsonElement value : definitions) {
            com.google.gson.JsonObject box = value.getAsJsonObject();
            Vec3f center = transformVector(
                immersive_aircraft.resources.AircraftData.number(box, "x", 0),
                immersive_aircraft.resources.AircraftData.number(box, "y", 0),
                immersive_aircraft.resources.AircraftData.number(box, "z", 0));
            double width = immersive_aircraft.resources.AircraftData.number(box, "width", 1) / 2,
                height = immersive_aircraft.resources.AircraftData.number(box, "height", 1) / 2;
            boxes.add(
                net.minecraft.util.AxisAlignedBB.getBoundingBox(
                    posX + center.getX() - width,
                    posY + center.getY() - height,
                    posZ + center.getZ() - width,
                    posX + center.getX() + width,
                    posY + center.getY() + height,
                    posZ + center.getZ() + width));
        }
        return boxes;
    }

    public double distanceToShapesSquared(double x, double y, double z) {
        double best = Double.MAX_VALUE;
        java.util.List<net.minecraft.util.AxisAlignedBB> boxes = getAdditionalShapes();
        boxes.add(boundingBox);
        for (net.minecraft.util.AxisAlignedBB box : boxes) {
            double dx = Math.max(box.minX - x, Math.max(0, x - box.maxX)),
                dy = Math.max(box.minY - y, Math.max(0, y - box.maxY)),
                dz = Math.max(box.minZ - z, Math.max(0, z - box.maxZ));
            best = Math.min(best, dx * dx + dy * dy + dz * dz);
        }
        return best;
    }

    public Vec3d getPositionVector() {
        return new Vec3d(posX, posY, posZ);
    }

    public void setInputs(float x, float y, float z) {
        this.movementX = x;
        this.movementY = y;
        this.movementZ = z;
    }

    public boolean isWithinParticleRange() {
        return immersive_aircraft.Main.proxy.isWithinParticleRange(this);
    }

    protected Vector4f transformPosition(Matrix4f transform, float x, float y, float z) {
        Vector4f p0 = new Vector4f(x, y, z, 1);
        p0.transform(transform);
        return p0;
    }

    protected Vec3f transformVector(float x, float y, float z) {
        return transformVector(getVehicleNormalTransform(), x, y, z);
    }

    protected Vec3f transformVector(Matrix3f transform, float x, float y, float z) {
        Vec3f p0 = new Vec3f(x, y, z);
        p0.transform(transform);
        return p0;
    }

    public Matrix4f getVehicleTransform() {
        Matrix4f transform = Matrix4f.translate((float) posX, (float) posY, (float) posZ);
        transform.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-getYaw()));
        transform.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(getPitch()));
        transform.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(getRoll()));
        return transform;
    }

    public Matrix3f getVehicleNormalTransform() {
        Matrix3f transform = Matrix3f.scale(1.0f, 1.0f, 1.0f);
        transform.multiply(Vec3f.POSITIVE_Y.getDegreesQuaternion(-getYaw()));
        transform.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(getPitch()));
        transform.multiply(Vec3f.POSITIVE_Z.getDegreesQuaternion(getRoll()));
        return transform;
    }

    public Vec3d getDirection() {
        Vec3f f = transformVector(0.0f, 0.0f, 1.0f);
        return new Vec3d(f.getX(), f.getY(), f.getZ());
    }

    public Vec3d getTopDirection() {
        Vec3f f = transformVector(0.0f, 1.0f, 0.0f);
        return new Vec3d(f.getX(), f.getY(), f.getZ());
    }

    protected final static Vector4f ZERO_VEC4 = new Vector4f();

    @Override
    public boolean isInRangeToRenderDist(double distance) {
        double d = Config.getInstance().renderDistance;
        return distance < d * d;
    }

    public void chill() {

    }

    public double getZoom() {
        return 0.0;
    }

    // Start of compat

    public float getYaw() {
        return rotationYaw;
    }

    public void setYaw(float yaw) {
        this.rotationYaw = yaw;
    }

    public float getPitch() {
        return rotationPitch;
    }

    public float getPitch(float tickDelta) {
        return prevRotationPitch + (rotationPitch - prevRotationPitch) * tickDelta;
    }

    public float getYaw(float tickDelta) {
        return prevRotationYaw + (rotationYaw - prevRotationYaw) * tickDelta;
    }

    @Nullable
    public Entity getFirstPassenger() {
        List<Entity> list = this.getPassengers();
        return list.isEmpty() ? null : list.get(0);
    }

    public Vec3d getVelocity() {
        return new Vec3d(motionX, motionY, motionZ);
    }

    public void setVelocity(Vec3d velocity) {
        setMotion(velocity.x, velocity.y, velocity.z);
    }

    /**
     * Side-safe replacement for {@link Entity#setVelocity(double, double, double)}, which is
     * {@code @SideOnly(CLIENT)} in 1.12.2 and stripped from the dedicated server.
     */
    public void setMotion(double x, double y, double z) {
        motionX = x;
        motionY = y;
        motionZ = z;
    }

    public double getX() {
        return posX;
    }

    public double getY() {
        return posY;
    }

    public double getZ() {
        return posZ;
    }
}
