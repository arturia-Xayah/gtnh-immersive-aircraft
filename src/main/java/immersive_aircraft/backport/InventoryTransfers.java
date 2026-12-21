package immersive_aircraft.backport;

import java.util.List;

import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** Shared transfer implementation: both merge phases respect direction, filters and capacity. */
public final class InventoryTransfers {

    private InventoryTransfers() {}

    public static boolean merge(ItemStack source, List slots, int start, int end, boolean reverse) {
        if (Stacks.empty(source) || start < 0 || end > slots.size() || start >= end) return false;
        boolean changed = false;
        for (int phase = 0; phase < 2; phase++) {
            for (int i = reverse ? end - 1 : start; i >= start && i < end
                && !Stacks.empty(source); i += reverse ? -1 : 1) {
                Slot slot = (Slot) slots.get(i);
                ItemStack target = slot.getStack();
                if (!slot.isItemValid(source)) continue;
                int limit = Math.min(slot.getSlotStackLimit(), source.getMaxStackSize());
                if (phase == 0) {
                    if (Stacks.empty(target) || !source.isStackable()
                        || !source.isItemEqual(target)
                        || !ItemStack.areItemStackTagsEqual(source, target)) continue;
                    int moved = Math.min(source.stackSize, Math.max(0, limit - target.stackSize));
                    if (moved == 0) continue;
                    target.stackSize += moved;
                    source.stackSize -= moved;
                } else {
                    if (!Stacks.empty(target) || limit <= 0) continue;
                    slot.putStack(source.splitStack(Math.min(source.stackSize, limit)));
                }
                slot.onSlotChanged();
                changed = true;
            }
        }
        return changed;
    }
}
