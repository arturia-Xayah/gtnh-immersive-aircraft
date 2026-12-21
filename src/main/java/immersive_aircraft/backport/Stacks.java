package immersive_aircraft.backport;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

public final class Stacks {

    public static boolean empty(ItemStack s) {
        return s == null || s.stackSize <= 0 || s.getItem() == null;
    }

    public static int count(ItemStack s) {
        return empty(s) ? 0 : s.stackSize;
    }

    public static ItemStack copy(ItemStack s) {
        return empty(s) ? null : s.copy();
    }

    public static void shrink(ItemStack s, int n) {
        if (s != null) s.stackSize = Math.max(0, s.stackSize - n);
    }

    public static void grow(ItemStack s, int n) {
        if (s != null) s.stackSize += n;
    }

    public static NBTTagCompound sub(ItemStack s, String name) {
        return s != null && s.hasTagCompound()
            && s.getTagCompound()
                .hasKey(name, 10) ? s.getTagCompound()
                    .getCompoundTag(name) : null;
    }

    public static NBTTagCompound subOrCreate(ItemStack s, String name) {
        if (!s.hasTagCompound()) s.setTagCompound(new NBTTagCompound());
        if (!s.getTagCompound()
            .hasKey(name, 10))
            s.getTagCompound()
                .setTag(name, new NBTTagCompound());
        return s.getTagCompound()
            .getCompoundTag(name);
    }
}
