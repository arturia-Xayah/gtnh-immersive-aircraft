package immersive_aircraft.entity;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;

import immersive_aircraft.GuiHandler;
import immersive_aircraft.Main;
import immersive_aircraft.WeaponRegistry;
import immersive_aircraft.backport.Particles;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.misc.SparseSimpleInventory;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.entity.weapon.Weapon;
import immersive_aircraft.item.UpgradeItem;
import immersive_aircraft.item.WeaponItem;
import immersive_aircraft.item.upgrade.AircraftStat;

public abstract class InventoryVehicleEntity extends VehicleEntity {

    protected SparseSimpleInventory inventory;
    protected final Map<Integer, List<Weapon>> weapons = new HashMap<>();
    private static final VehicleInventoryDescription inventoryDescription = new VehicleInventoryDescription()
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 8 + 9, 8 + 10)
        .build();

    public VehicleInventoryDescription getInventoryDescription() {
        return immersive_aircraft.resources.AircraftData.of(this).inventory;
    }

    public List<ItemStack> getSlots(VehicleInventoryDescription.SlotType slotType) {
        List<VehicleInventoryDescription.Slot> slots = getInventoryDescription().getSlots(slotType);
        List<ItemStack> list = new ArrayList<>(slots.size());
        for (VehicleInventoryDescription.Slot slot : slots) {
            list.add(getInventory().getStack(slot.index));
        }
        return list;
    }

    /**
     * Upgrades are queried several times per tick by the physics, so the totals are computed once
     * per worldObj tick; a change of the upgrade slots shows up on the next tick.
     */
    private final float[] upgradeCache = new float[AircraftStat.values().length];
    private long upgradeCacheTime = Long.MIN_VALUE;

    public float getTotalUpgrade(AircraftStat stat) {
        long time = worldObj.getTotalWorldTime();
        if (time != upgradeCacheTime) {
            upgradeCacheTime = time;
            Arrays.fill(upgradeCache, Float.NaN);
        }
        float value = upgradeCache[stat.ordinal()];
        if (Float.isNaN(value)) {
            value = computeTotalUpgrade(stat);
            upgradeCache[stat.ordinal()] = value;
        }
        return value;
    }

    private float computeTotalUpgrade(AircraftStat stat) {
        float value = 1.0f;
        List<ItemStack> upgrades = getSlots(VehicleInventoryDescription.SlotType.UPGRADE);
        for (int step = 0; step < 2; step++) {
            for (ItemStack stack : upgrades) {
                if (stack != null && stack.getItem() instanceof UpgradeItem) {
                    float u = ((UpgradeItem) stack.getItem()).getUpgrade(worldObj.isRemote)
                        .get(stat);
                    if (u > 0 && step == 1) {
                        value += u;
                    } else if (u < 0 && step == 0) {
                        value *= (u + 1);
                    }
                }
            }
        }
        return Math.max(0.0f, value);
    }

    public InventoryVehicleEntity(World worldObj) {
        super(worldObj);
        this.initInventory();
    }

    protected void initInventory() {
        this.inventory = new SparseSimpleInventory(getInventoryDescription().getInventorySize());
    }

    @Override
    public void addItemTag(ItemStack stack) {
        super.addItemTag(stack);
        if (stack.getTagCompound() == null) stack.setTagCompound(new NBTTagCompound());
        stack.getTagCompound()
            .setTag("AircraftInventory", inventory.writeNbt(new NBTTagList()));
    }

    @Override
    public void readItemTag(ItemStack stack) {
        super.readItemTag(stack);
        if (stack.hasTagCompound() && stack.getTagCompound()
            .hasKey("AircraftInventory"))
            inventory.readNbt(
                stack.getTagCompound()
                    .getTagList("AircraftInventory", 10));
    }

    @Override
    protected void dropInventory() {
        for (VehicleInventoryDescription.Slot slot : getInventoryDescription().getSlots()) {
            boolean cargo = slot.type == VehicleInventoryDescription.SlotType.INVENTORY;
            if (cargo ? Config.getInstance().dropInventory : Config.getInstance().dropUpgrades) {
                ItemStack stack = inventory.getStack(slot.index);
                if (!immersive_aircraft.backport.Stacks.empty(stack)) {
                    inventory.setStack(slot.index, null);
                    entityDropItem(stack, 0);
                }
            }
        }
    }

    /**
     * Lets {@code /replaceitem entity <vehicle> slot.container.<n> ...} fill the vehicle inventory.
     */
    public boolean replaceItemInInventory(int inventorySlot, ItemStack itemStack) {
        if (inventorySlot >= 0 && inventorySlot < inventory.getSizeInventory()) {
            inventory.setStack(inventorySlot, itemStack);
            return true;
        }
        return false;
    }

    public void openInventory(EntityPlayerMP player) {
        if (!canOpenInventory(player)) return;
        player.openGui(Main.instance, GuiHandler.GUI_VEHICLE, player.worldObj, getEntityId(), 0, 0);
    }

    public boolean canOpenInventory(EntityPlayer player) {
        return isEntityAlive() && player.isEntityAlive()
            && worldObj == player.worldObj
            && worldObj.getEntityByID(getEntityId()) == this
            && getDistanceSqToEntity(player) < 64.0
            && getInventory().isUseableByPlayer(player);
    }

    @Override
    public boolean interactFirst(EntityPlayer player) {
        if (!isDead && getHealth() >= 1 && !isPassenger(player) && player.isSneaking()) {
            // Consume the click on both sides so the client does not also use the held item.
            if (worldObj.isRemote) return true;
            if (!(player instanceof EntityPlayerMP) || !canOpenInventory(player)) return false;
            Entity primaryPassenger = getPassengerInSeat(0);
            if (primaryPassenger != null) {
                // Kick out the first passenger
                dismountPassenger(primaryPassenger);
            } else {
                // Open inventory instead
                openInventory((EntityPlayerMP) player);
            }
            return true;
        }
        return super.interactFirst(player);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);

        NBTTagList nbtList = nbt.getTagList("Inventory", 10);
        this.inventory.readNbt(nbtList);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);

        nbt.setTag("Inventory", this.inventory.writeNbt(new NBTTagList()));
    }

    public SparseSimpleInventory getInventory() {
        return inventory;
    }

    @Override
    public void boost() {
        if (worldObj.isRemote || !canBoost()) return;
        int duration = 0;
        for (ItemStack stack : getSlots(VehicleInventoryDescription.SlotType.BOOSTER)) {
            if (stack == null || stack.stackSize <= 0) continue;
            NBTTagCompound fireworks = immersive_aircraft.backport.Stacks.sub(stack, "Fireworks");
            duration += fireworks == null ? 1 : Math.max(0, fireworks.getByte("Flight"));
            immersive_aircraft.backport.Stacks.shrink(stack, 1);
        }
        super.boost(duration * 50);
    }

    @Override
    protected void applyBoost() {
        super.applyBoost();

        // boost
        Vec3d direction = getDirection();
        float thrust = 0.05f * getBoost() / 100.0f;
        setVelocity(getVelocity().add(direction.scale(thrust)));

        // particles
        if (ticksExisted % 2 == 0) {
            Vec3d p = getPositionVector();
            Vec3d velocity = getVelocity().subtract(direction);
            worldObj.spawnParticle(Particles.FIREWORKS_SPARK, p.x, p.y, p.z, velocity.x, velocity.y, velocity.z);
        }
    }

    @Override
    public boolean canBoost() {
        return getSlots(VehicleInventoryDescription.SlotType.BOOSTER).stream()
            .anyMatch(v -> !immersive_aircraft.backport.Stacks.empty(v)) && getBoost() <= 0;
    }

    @Override
    public void onUpdate() {
        inventory.tick(this);

        // Check and recreate weapon slots
        for (VehicleInventoryDescription.Slot slot : getInventoryDescription()
            .getSlots(VehicleInventoryDescription.SlotType.WEAPON)) {
            ItemStack weaponItemStack = getInventory().getStack(slot.index);
            List<Weapon> weapon = weapons.get(slot.index);

            if (immersive_aircraft.backport.Stacks.empty(weaponItemStack) && weapon != null) {
                weapons.remove(slot.index);
            } else if (!immersive_aircraft.backport.Stacks.empty(weaponItemStack) && (weapon == null || weapon.isEmpty()
                || weapon.get(0)
                    .getStack() != weaponItemStack)) {
                        WeaponRegistry.WeaponConstructor constructor = WeaponRegistry.get(weaponItemStack);
                        List<WeaponMount> weaponMounts = constructor == null ? EMPTY_WEAPONS
                            : getWeaponMounts(slot.index);
                        if (weaponMounts.isEmpty()) {
                            // no mount for this weapon type in this slot: the weapon stays inert
                            this.weapons.remove(slot.index);
                        } else {
                            ArrayList<Weapon> weapons = new ArrayList<>(weaponMounts.size());
                            for (WeaponMount weaponMount : weaponMounts) {
                                weapons.add(constructor.create(this, weaponItemStack, weaponMount, slot.index));
                            }
                            this.weapons.put(slot.index, weapons);
                        }
                    }
        }

        // Update gunner offsets
        // The first weapon is assigned to the last passenger, the second to the second last, etc.
        // If more weapons than passengers are available, the remaining weapons are assigned to the driver
        int gunnerOffset = 0;
        for (VehicleInventoryDescription.Slot slot : getInventoryDescription()
            .getSlots(VehicleInventoryDescription.SlotType.WEAPON)) {
            List<Weapon> mounted = weapons.get(slot.index);
            if (mounted != null) for (Weapon weapon : mounted) weapon.setGunnerOffset(gunnerOffset);
            gunnerOffset++;
        }

        // Update weapons
        for (List<Weapon> weapons : weapons.values()) {
            for (Weapon w : weapons) {
                w.tick();
            }
        }

        super.onUpdate();
    }

    private static final List<WeaponMount> EMPTY_WEAPONS = Collections.emptyList();

    /**
     * Weapon mount definitions per weapon-slot ordinal (baked from the 1.20.1 aircraft jsons).
     */
    protected List<Map<WeaponMount.Type, List<WeaponMount>>> getWeaponMountDefinitions() {
        return immersive_aircraft.resources.AircraftData.of(this).mounts;
    }

    public List<WeaponMount> getWeaponMounts(int slotIndex) {
        ItemStack stack = getInventory().getStack(slotIndex);
        if (stack != null && stack.getItem() instanceof WeaponItem) {
            List<VehicleInventoryDescription.Slot> weaponSlots = getInventoryDescription()
                .getSlots(VehicleInventoryDescription.SlotType.WEAPON);
            int ordinal = -1;
            for (int i = 0; i < weaponSlots.size(); i++) {
                if (weaponSlots.get(i).index == slotIndex) {
                    ordinal = i;
                    break;
                }
            }
            List<Map<WeaponMount.Type, List<WeaponMount>>> definitions = getWeaponMountDefinitions();
            if (ordinal >= 0 && ordinal < definitions.size()) {
                List<WeaponMount> mounts = definitions.get(ordinal)
                    .get(((WeaponItem) stack.getItem()).getMountType());
                return mounts == null ? EMPTY_WEAPONS : mounts;
            }
        }
        return EMPTY_WEAPONS;
    }

    public Map<Integer, List<Weapon>> getWeapons() {
        return weapons;
    }

    public boolean isScoping() {
        return isScoping(null);
    }

    public boolean isScoping(Entity passenger) {
        for (List<Weapon> weapons : getWeapons().values()) {
            for (Weapon weapon : weapons) {
                if (weapon instanceof immersive_aircraft.entity.weapon.Telescope
                    && ((immersive_aircraft.entity.weapon.Telescope) weapon).isScoping()
                    && (passenger == null || weapon.getOperator() == passenger)) {
                    return true;
                }
            }
        }
        return false;
    }

    public void clientFireWeapons(Entity entity) {
        for (List<Weapon> weapons : getWeapons().values()) {
            int index = 0;
            for (Weapon weapon : weapons) {
                if (getGunner(weapon.getGunnerOffset()) == entity) {
                    weapon.clientFire(index);
                }
                index++;
            }
        }
    }

    public void fireWeapon(EntityPlayer player, int slot, int index, immersive_aircraft.backport.Vec3d direction) {
        List<Weapon> weaponList = getWeapons().get(slot);
        if (!worldObj.isRemote && weaponList != null
            && index >= 0
            && index < weaponList.size()
            && getGunner(
                weaponList.get(index)
                    .getGunnerOffset())
                == player) {
            weaponList.get(index)
                .serverFire(direction);
        }
    }

    @Override
    protected float getDurability() {
        return immersive_aircraft.resources.AircraftData.of(this).properties.get("durability")
            * getTotalUpgrade(immersive_aircraft.item.upgrade.AircraftStat.DURABILITY);
    }
}
