package immersive_aircraft.entity;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/** Invisible vanilla mount that gives each passenger their own 1.7 riding relationship. */
public class SeatEntity extends Entity {

    private VehicleEntity vehicle;
    private UUID vehicleUuid;
    private int unresolvedTicks;
    private boolean yawInitialized;
    private float passengerYaw;

    /** Multiple rider-position updates may occur in one tick; apply each turn only once. */
    public float consumeYawDelta(float yaw) {
        float delta = yawInitialized ? immersive_aircraft.backport.MathHelper.wrapDegrees(yaw - passengerYaw) : 0;
        yawInitialized = true;
        passengerYaw = yaw;
        return delta;
    }

    public SeatEntity(World world) {
        super(world);
        setSize(0.1f, 0.1f);
        noClip = true;
    }

    public SeatEntity(World world, VehicleEntity owner, int order) {
        this(world);
        vehicle = owner;
        vehicleUuid = owner.getUniqueID();
        dataWatcher.updateObject(10, owner.getEntityId());
        dataWatcher.updateObject(11, order);
        setPosition(owner.posX, owner.posY, owner.posZ);
    }

    @Override
    protected void entityInit() {
        dataWatcher.addObject(10, -1);
        dataWatcher.addObject(11, 0);
    }

    public int getSeatOrder() {
        return dataWatcher.getWatchableObjectInt(11);
    }

    /** Server-owned seat assignment; the native mount relationship stays intact. */
    void setSeatOrder(int order) {
        dataWatcher.updateObject(11, order);
    }

    /** Read without registering the seat again while the owner iterates its seat list. */
    Entity getRider(VehicleEntity owner) {
        Entity rider = riddenByEntity;
        if (isDead || vehicle != owner
            || owner.worldObj != worldObj
            || dataWatcher.getWatchableObjectInt(10) != owner.getEntityId()
            || rider == null
            || rider.isDead
            || rider.worldObj != worldObj
            || rider.ridingEntity != this) return null;
        return rider;
    }

    public VehicleEntity getVehicle() {
        if (isDead) return null;
        Entity entity = worldObj.getEntityByID(dataWatcher.getWatchableObjectInt(10));
        if (vehicle != null && vehicle == entity && !vehicle.isDead && vehicle.worldObj == worldObj) {
            vehicle.attachSeat(this);
            return vehicle;
        }
        vehicle = null;
        if (entity instanceof VehicleEntity && !entity.isDead
            && (vehicleUuid == null || vehicleUuid.equals(entity.getUniqueID()))) {
            vehicle = (VehicleEntity) entity;
        } else if (!worldObj.isRemote && vehicleUuid != null) {
            for (Object loaded : worldObj.loadedEntityList) {
                if (loaded instanceof VehicleEntity && !((Entity) loaded).isDead
                    && vehicleUuid.equals(((Entity) loaded).getUniqueID())) {
                    vehicle = (VehicleEntity) loaded;
                    dataWatcher.updateObject(10, vehicle.getEntityId());
                    break;
                }
            }
        }
        if (vehicle != null && !vehicle.isDead && vehicle.worldObj == worldObj) {
            vehicle.attachSeat(this);
            return vehicle;
        }
        return null;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        VehicleEntity owner = getVehicle();
        if (owner == null) {
            if (!worldObj.isRemote && ++unresolvedTicks > 100) setDead();
            return;
        }
        unresolvedTicks = 0;
        if (!worldObj.isRemote && ticksExisted > 20 && getRider(owner) == null) {
            setDead();
            return;
        }
        updateRiderPosition();
    }

    @Override
    public void updateRiderPosition() {
        VehicleEntity owner = getVehicle();
        if (owner == null) return;
        Entity rider = getRider(owner);
        if (rider != null) {
            owner.updatePassenger(rider);
            setPosition(rider.posX, rider.posY, rider.posZ);
            rider.fallDistance = 0;
        } else setPosition(owner.posX, owner.posY, owner.posZ);
    }

    @Override
    public void setDead() {
        Entity rider = riddenByEntity;
        if (rider != null && rider.ridingEntity == this) {
            VehicleEntity owner = worldObj.isRemote ? null : getVehicle();
            if (owner != null && getRider(owner) == rider) owner.dismountPassenger(rider);
            else rider.mountEntity(null);
        }
        riddenByEntity = null;
        super.setDead();
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    @Override
    public boolean shouldRiderSit() {
        return true;
    }

    @Override
    protected void writeEntityToNBT(NBTTagCompound nbt) {
        if (vehicleUuid != null) nbt.setString("Aircraft", vehicleUuid.toString());
        nbt.setInteger("Seat", getSeatOrder());
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound nbt) {
        try {
            vehicleUuid = UUID.fromString(nbt.getString("Aircraft"));
        } catch (IllegalArgumentException ex) {
            vehicleUuid = null;
        }
        dataWatcher.updateObject(11, Math.max(0, nbt.getInteger("Seat")));
    }
}
