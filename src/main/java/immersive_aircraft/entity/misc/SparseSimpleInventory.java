package immersive_aircraft.entity.misc;

import java.util.Arrays;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import immersive_aircraft.backport.Stacks;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.network.c2s.RequestInventory;
import immersive_aircraft.network.s2c.InventoryUpdateMessage;
import immersive_aircraft.screen.VehicleScreenHandler;

/**
 * Fixed-size 1.7 inventory. Empty slots are null; tracked copies detect in-place stack changes.
 */
public class SparseSimpleInventory implements IInventory {

    private final ItemStack[] stacks;
    private final ItemStack[] tracked;
    private boolean inventoryRequested = false;

    public SparseSimpleInventory(int size) {
        stacks = new ItemStack[size];
        tracked = new ItemStack[size];
    }

    public int size() {
        return stacks.length;
    }

    public ItemStack getStack(int index) {
        return getStackInSlot(index);
    }

    public void setStack(int index, ItemStack stack) {
        setInventorySlotContents(index, stack);
    }

    public NBTTagList writeNbt(NBTTagList nbtList) {
        for (int i = 0; i < this.size(); ++i) {
            if (Stacks.empty(this.getStack(i))) continue;
            NBTTagCompound nbtCompound = new NBTTagCompound();
            nbtCompound.setByte("Slot", (byte) i);
            this.getStack(i)
                .writeToNBT(nbtCompound);
            nbtList.appendTag(nbtCompound);
        }
        return nbtList;
    }

    public void readNbt(NBTTagList nbtList) {
        this.clear();
        for (int i = 0; i < nbtList.tagCount(); ++i) {
            NBTTagCompound nbtCompound = nbtList.getCompoundTagAt(i);
            int slot = nbtCompound.getByte("Slot") & 0xFF;
            ItemStack itemStack = ItemStack.loadItemStackFromNBT(nbtCompound);
            if (Stacks.empty(itemStack)) continue;
            if (slot < size()) this.setStack(slot, itemStack);
        }
    }

    private static boolean stacksEqual(ItemStack a, ItemStack b) {
        return ItemStack.areItemStacksEqual(Stacks.empty(a) ? null : a, Stacks.empty(b) ? null : b);
    }

    public void tick(InventoryVehicleEntity entity) {
        if (entity.worldObj.isRemote) {
            // Sync initial inventory
            if (!inventoryRequested) {
                NetworkHandler.sendToServer(new RequestInventory(entity.getEntityId()));
                inventoryRequested = true;
            }
        } else {
            // Sync changed slots
            int count = Math.min(
                size(),
                entity.getInventoryDescription()
                    .getLastSyncIndex());
            if (count <= 0) return;
            int index = entity.ticksExisted % count;
            ItemStack stack = getStack(index);
            ItemStack trackedStack = tracked[index];
            if (!stacksEqual(stack, trackedStack)) {
                tracked[index] = Stacks.copy(stack);
                InventoryUpdateMessage message = new InventoryUpdateMessage(entity.getEntityId(), index, stack);
                for (EntityPlayerMP p : NetworkHandler.getTrackingPlayers(entity)) {
                    // Players looking at the vehicle GUI get live updates through the container
                    if (!(p.openContainer instanceof VehicleScreenHandler
                        && ((VehicleScreenHandler) p.openContainer).getVehicle() == entity)) {
                        NetworkHandler.sendToPlayer(message, p);
                    }
                }
            }
        }
    }

    // IInventory

    @Override
    public int getSizeInventory() {
        return stacks.length;
    }

    public boolean isEmpty() {
        for (ItemStack stack : stacks) {
            if (!Stacks.empty(stack)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int index) {
        return index >= 0 && index < size() ? stacks[index] : null;
    }

    @Override
    public ItemStack decrStackSize(int index, int count) {
        ItemStack stack = getStackInSlot(index);
        if (Stacks.empty(stack) || count <= 0) {
            return null;
        }
        ItemStack result;
        if (stack.stackSize <= count) {
            result = stack;
            stacks[index] = null;
        } else {
            result = stack.splitStack(count);
        }
        markDirty();
        return result;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int index) {
        ItemStack stack = getStackInSlot(index);
        if (index >= 0 && index < size()) stacks[index] = null;
        markDirty();
        return stack;
    }

    @Override
    public void setInventorySlotContents(int index, ItemStack stack) {
        if (index < 0 || index >= size()) return;
        stacks[index] = Stacks.empty(stack) ? null : stack;
        if (!Stacks.empty(stack) && stack.stackSize > getInventoryStackLimit()) {
            stack.stackSize = getInventoryStackLimit();
        }
        markDirty();
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public void markDirty() {}

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return true;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int index, ItemStack stack) {
        return true;
    }

    public void clear() {
        Arrays.fill(stacks, null);
        markDirty();
    }

    @Override
    public String getInventoryName() {
        return "container.immersive_aircraft.vehicle";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }
}
