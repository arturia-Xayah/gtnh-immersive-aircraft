package immersive_aircraft.item;

import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.util.FlowingText;

public class WeaponItem extends Item {

    private final WeaponMount.Type mountType;

    public WeaponItem(WeaponMount.Type mountType) {
        this.mountType = mountType;
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, net.minecraft.entity.player.EntityPlayer player, List tooltip,
        boolean flag) {
        tooltip.add(EnumChatFormatting.GRAY + I18n.format("item.immersive_aircraft.item.weapon"));

        tooltip.addAll(
            FlowingText.wrap(
                EnumChatFormatting.ITALIC + ""
                    + EnumChatFormatting.GRAY
                    + I18n.format(getUnlocalizedName(stack) + ".description"),
                180));
    }

    public WeaponMount.Type getMountType() {
        return mountType;
    }
}
