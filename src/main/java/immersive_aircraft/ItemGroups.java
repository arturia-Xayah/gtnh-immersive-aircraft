package immersive_aircraft;

import net.minecraft.creativetab.CreativeTabs;

public class ItemGroups {

    public static final CreativeTabs GROUP = new CreativeTabs(Main.MOD_ID + "." + Main.MOD_ID + "_tab") {

        @Override
        public net.minecraft.item.Item getTabIconItem() {
            return Items.BIPLANE.get();
        }
    };
}
