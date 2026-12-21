package immersive_aircraft.screen.slot;

import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;

public class UpgradeSlot extends TypedSlot {

    private final InventoryVehicleEntity vehicle;

    public UpgradeSlot(InventoryVehicleEntity vehicle, Class<? extends Item> clazz, int stackSize, IInventory inventory,
        int index, int x, int y) {
        super(clazz, stackSize, inventory, index, x, y);

        this.vehicle = vehicle;
    }

    @Override
    public boolean isItemValid(ItemStack stack) {
        return super.isItemValid(stack) && vehicle.getSlots(VehicleInventoryDescription.SlotType.UPGRADE)
            .stream()
            .noneMatch(s -> s != null && s != getStack() && s.getItem() == stack.getItem());
    }
}
