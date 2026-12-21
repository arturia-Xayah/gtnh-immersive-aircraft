package immersive_aircraft.item;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;

import immersive_aircraft.backport.DyeColor;
import immersive_aircraft.backport.Stacks;

/** Modern dyeable-item crafting, retaining the aircraft's complete name/equipment NBT. */
public final class AircraftDyeRecipe implements IRecipe {

    @Override
    public boolean matches(InventoryCrafting grid, World world) {
        return getCraftingResult(grid) != null;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting grid) {
        ItemStack aircraft = null;
        int red = 0, green = 0, blue = 0, brightness = 0, samples = 0, dyes = 0;
        for (int i = 0; i < grid.getSizeInventory(); i++) {
            ItemStack stack = grid.getStackInSlot(i);
            if (Stacks.empty(stack)) continue;
            if (stack.getItem() instanceof DyeableAircraftItem) {
                if (aircraft != null) return null;
                aircraft = stack;
                net.minecraft.nbt.NBTTagCompound display = Stacks.sub(stack, "display");
                if (display != null && display.hasKey("color")) {
                    int color = display.getInteger("color"), r = (color >> 16) & 255, g = (color >> 8) & 255,
                        b = color & 255;
                    red += r;
                    green += g;
                    blue += b;
                    brightness += Math.max(r, Math.max(g, b));
                    samples++;
                }
            } else if (stack.getItem() instanceof ItemDye) {
                float[] c = DyeColor.byDyeDamage(stack.getItemDamage())
                    .getColorComponentValues();
                int r = Math.round(c[0] * 255), g = Math.round(c[1] * 255), b = Math.round(c[2] * 255);
                red += r;
                green += g;
                blue += b;
                brightness += Math.max(r, Math.max(g, b));
                samples++;
                dyes++;
            } else return null;
        }
        if (aircraft == null || dyes == 0) return null;
        float r = red / (float) samples, g = green / (float) samples, b = blue / (float) samples;
        float max = Math.max(r, Math.max(g, b)), scale = max == 0 ? 0 : brightness / (float) samples / max;
        int color = (Math.min(255, (int) (r * scale)) << 16) | (Math.min(255, (int) (g * scale)) << 8)
            | Math.min(255, (int) (b * scale));
        ItemStack result = aircraft.copy();
        result.stackSize = 1;
        Stacks.subOrCreate(result, "display")
            .setInteger("color", color);
        return result;
    }

    @Override
    public int getRecipeSize() {
        return 10;
    }

    @Override
    public ItemStack getRecipeOutput() {
        return null;
    }
}
