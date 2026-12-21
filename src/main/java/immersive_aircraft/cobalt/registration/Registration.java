package immersive_aircraft.cobalt.registration;

import java.util.LinkedList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.item.Item;

import immersive_aircraft.ItemGroups;
import immersive_aircraft.Main;
import immersive_aircraft.backport.SoundEvent;

/**
 * 1.12.2 port of the cobalt registration helper. Instead of deferred registry repos,
 * objects are created eagerly during static init, collected here and handed to the
 * game in {@link immersive_aircraft.RegistryHandler} during the registry events.
 */
public class Registration {

    public static final List<Item> ITEMS = new LinkedList<>();
    public static final List<SoundEvent> SOUNDS = new LinkedList<>();

    public static <T extends Item> Supplier<T> register(String name, Supplier<T> obj) {
        final T item = obj.get();
        cpw.mods.fml.common.registry.GameRegistry.registerItem(item, name);
        item.setTextureName(Main.MOD_ID + ":" + name);
        item.setUnlocalizedName(Main.MOD_ID + "." + name);
        item.setCreativeTab(ItemGroups.GROUP);
        ITEMS.add(item);
        return new Supplier<T>() {

            @Override
            public T get() {
                return item;
            }
        };
    }

    public static Supplier<SoundEvent> registerSound(String name) {
        final SoundEvent sound = new SoundEvent(Main.locate(name));

        SOUNDS.add(sound);
        return new Supplier<SoundEvent>() {

            @Override
            public SoundEvent get() {
                return sound;
            }
        };
    }
}
