package immersive_aircraft.item;

import java.text.DecimalFormat;
import java.util.List;
import java.util.Map;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import immersive_aircraft.item.upgrade.AircraftStat;
import immersive_aircraft.item.upgrade.AircraftUpgrade;

public class UpgradeItem extends Item {

    static final DecimalFormat fmt = new DecimalFormat("+#;-#");

    private final AircraftUpgrade upgrade;

    public UpgradeItem(AircraftUpgrade upgrade) {
        this.upgrade = upgrade;
        setMaxStackSize(8);
    }

    public AircraftUpgrade getUpgrade() {
        return upgrade;
    }

    public AircraftUpgrade getUpgrade(boolean client) {
        return client ? upgrade.clientDefinition() : upgrade;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, net.minecraft.entity.player.EntityPlayer player, List tooltip,
        boolean flag) {
        super.addInformation(stack, player, tooltip, flag);

        tooltip.add(
            EnumChatFormatting.GRAY + ""
                + EnumChatFormatting.ITALIC
                + I18n.format("item.immersive_aircraft.item.upgrade"));

        for (Map.Entry<AircraftStat, Float> entry : getUpgrade(true).getAll()
            .entrySet()) {
            tooltip.add(
                (entry.getValue() * (entry.getKey()
                    .isPositive() ? 1 : -1) > 0 ? EnumChatFormatting.GREEN : EnumChatFormatting.RED)
                    + I18n.format(
                        "immersive_aircraft.upgrade." + entry.getKey().key,
                        fmt.format(entry.getValue() * 100)));
        }
    }
}
