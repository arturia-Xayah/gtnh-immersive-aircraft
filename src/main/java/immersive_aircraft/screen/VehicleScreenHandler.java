package immersive_aircraft.screen;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemFirework;
import net.minecraft.item.ItemStack;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.item.UpgradeItem;
import immersive_aircraft.item.WeaponItem;
import immersive_aircraft.screen.slot.FuelSlot;
import immersive_aircraft.screen.slot.TypedSlot;
import immersive_aircraft.screen.slot.UpgradeSlot;

public class VehicleScreenHandler extends Container {

    private final InventoryVehicleEntity vehicle;

    public VehicleScreenHandler(InventoryPlayer playerInventory, InventoryVehicleEntity vehicle) {
        this.vehicle = vehicle;

        vehicle.getInventory()
            .openInventory();

        int titleHeight = 10;

        // Vehicle inventory
        for (VehicleInventoryDescription.Slot slot : this.vehicle.getInventoryDescription()
            .getSlots()) {
            if (slot.type == VehicleInventoryDescription.SlotType.BOILER) {
                this.addSlotToContainer(new FuelSlot(vehicle.getInventory(), slot.index, slot.x, slot.y + titleHeight));
            } else if (slot.type == VehicleInventoryDescription.SlotType.WEAPON) {
                this.addSlotToContainer(
                    new TypedSlot(
                        WeaponItem.class,
                        1,
                        vehicle.getInventory(),
                        slot.index,
                        slot.x,
                        slot.y + titleHeight));
            } else if (slot.type == VehicleInventoryDescription.SlotType.UPGRADE) {
                this.addSlotToContainer(
                    new UpgradeSlot(
                        vehicle,
                        UpgradeItem.class,
                        1,
                        vehicle.getInventory(),
                        slot.index,
                        slot.x,
                        slot.y + titleHeight));
            } else if (slot.type == VehicleInventoryDescription.SlotType.BOOSTER) {
                this.addSlotToContainer(
                    new TypedSlot(
                        ItemFirework.class,
                        64,
                        vehicle.getInventory(),
                        slot.index,
                        slot.x,
                        slot.y + titleHeight));
            } else if (slot.type == VehicleInventoryDescription.SlotType.BANNER) {
                this.addSlotToContainer(new Slot(vehicle.getInventory(), slot.index, slot.x, slot.y + titleHeight) {

                    @Override
                    public boolean isItemValid(ItemStack stack) {
                        return immersive_aircraft.backport.BannerData.isBanner(stack);
                    }

                    @Override
                    public int getSlotStackLimit() {
                        return 1;
                    }
                });
            } else if (slot.type == VehicleInventoryDescription.SlotType.DYE) {
                this.addSlotToContainer(
                    new TypedSlot(ItemDye.class, 1, vehicle.getInventory(), slot.index, slot.x, slot.y + titleHeight));
            } else {
                this.addSlotToContainer(new Slot(vehicle.getInventory(), slot.index, slot.x, slot.y + titleHeight));
            }
        }

        int h = this.vehicle.getInventoryDescription()
            .getHeight() + titleHeight * 2;

        // The player inventory
        for (int y = 0; y < 3; ++y) {
            for (int x = 0; x < 9; ++x) {
                this.addSlotToContainer(new Slot(playerInventory, x + y * 9 + 9, 8 + x * 18, h + y * 18));
            }
        }

        // The player Hotbar
        for (int x = 0; x < 9; ++x) {
            this.addSlotToContainer(new Slot(playerInventory, x, 8 + x * 18, h + 58));
        }
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return vehicle.canOpenInventory(player);
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        ItemStack newStack = null;
        if (index < 0 || index >= inventorySlots.size()) return null;
        Slot slot = (Slot) this.inventorySlots.get(index);
        int inventorySize = vehicle.getInventory()
            .getSizeInventory();
        if (slot != null && slot.getHasStack()) {
            ItemStack originalStack = slot.getStack();
            newStack = originalStack.copy();
            if (index < inventorySize) {
                if (!this.mergeItemStack(originalStack, inventorySize, this.inventorySlots.size(), true)) {
                    return null;
                }
            } else if (!this.mergeItemStack(originalStack, 0, inventorySize, false)) {
                return null;
            }

            if (immersive_aircraft.backport.Stacks.empty(originalStack)) {
                slot.putStack(null);
            } else {
                slot.onSlotChanged();
            }
        }

        return newStack;
    }

    @Override
    protected boolean mergeItemStack(ItemStack stack, int start, int end, boolean reverse) {
        return immersive_aircraft.backport.InventoryTransfers.merge(stack, inventorySlots, start, end, reverse);
    }

    @Override
    public void onContainerClosed(EntityPlayer player) {
        super.onContainerClosed(player);
        this.vehicle.getInventory()
            .closeInventory();
    }

    public InventoryVehicleEntity getVehicle() {
        return vehicle;
    }
}
