package immersive_aircraft.backport;

import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

public final class ArrowFactory {

    private static java.lang.reflect.Constructor<?> tippedConstructor;
    private static java.lang.reflect.Method setArrow;

    public static EntityArrow create(World world, ItemStack ammo) {
        if (!Stacks.empty(ammo) && "etfuturum:tipped_arrow"
            .equals(String.valueOf(net.minecraft.item.Item.itemRegistry.getNameForObject(ammo.getItem())))) {
            try {
                if (tippedConstructor == null) {
                    Class<?> type = Class.forName("ganymedes01.etfuturum.entities.EntityTippedArrow");
                    tippedConstructor = type.getConstructor(World.class);
                    setArrow = type.getMethod("setArrow", ItemStack.class);
                }
                EntityArrow arrow = (EntityArrow) tippedConstructor.newInstance(world);
                setArrow.invoke(arrow, ammo.copy());
                return arrow;
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Et Futurum tipped-arrow API mismatch", ex);
            }
        }
        return new EntityArrow(world);
    }
}
