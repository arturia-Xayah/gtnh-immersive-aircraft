package immersive_aircraft.backport;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;

import immersive_aircraft.config.Config;
import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.misc.SparseSimpleInventory;

/** Forge 1.7 container bridge: commit a copied container only after an exact 1000 mB drain. */
public final class FluidFuel {

    public static int fuelTime(ItemStack stack) {
        return drain(stack, null, -1);
    }

    public static int refuel(SparseSimpleInventory inventory, int slot) {
        return drain(inventory.getStack(slot), inventory, slot);
    }

    private static int drain(ItemStack original, SparseSimpleInventory inventory, int slot) {
        if (Stacks.empty(original) || original.stackSize != 1) return 0;
        ItemStack copy = original.copy();
        FluidStack fluid;
        ItemStack remaining;
        if (copy.getItem() instanceof IFluidContainerItem) {
            IFluidContainerItem container = (IFluidContainerItem) copy.getItem();
            fluid = container.drain(copy, 1000, false);
            if (fluid == null || fluid.amount != 1000) return 0;
            int time = time(fluid);
            if (time <= 0) return 0;
            if (inventory == null) return time;
            FluidStack drained = container.drain(copy, 1000, true);
            if (drained == null || !drained.isFluidEqual(fluid) || drained.amount != 1000) return 0;
            inventory.setStack(slot, copy);
            return time;
        }
        fluid = FluidContainerRegistry.getFluidForFilledItem(copy);
        if (fluid == null || fluid.amount != 1000) return 0;
        int time = time(fluid);
        if (time <= 0) return 0;
        remaining = FluidContainerRegistry.drainFluidContainer(copy);
        if (remaining == null) return 0;
        if (inventory != null) inventory.setStack(slot, remaining);
        return time;
    }

    private static int time(FluidStack fluid) {
        String name = fluid.getFluid()
            .getName();
        Integer custom = Config.getInstance().fluidFuelList.get(name);
        if (custom == null) custom = Config.getInstance().fluidFuelList.get("minecraft:" + name);
        if (custom != null) return Math.max(0, custom);
        ItemStack bucket = FluidContainerRegistry
            .fillFluidContainer(fluid, new ItemStack(net.minecraft.init.Items.bucket));
        return EngineAircraft.getItemFuelTime(bucket);
    }
}
