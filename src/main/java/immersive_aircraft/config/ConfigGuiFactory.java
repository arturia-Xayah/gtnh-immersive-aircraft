package immersive_aircraft.config;

import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;

import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.client.config.GuiConfig;

public final class ConfigGuiFactory implements IModGuiFactory {

    public void initialize(Minecraft mc) {}

    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return Screen.class;
    }

    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement e) {
        return null;
    }

    public static final class Screen extends GuiConfig {

        public Screen(GuiScreen parent) {
            super(
                parent,
                new ConfigElement(ForgeConfig.file.getCategory("general")).getChildElements(),
                immersive_aircraft.Main.MOD_ID,
                false,
                false,
                "Immersive Aircraft");
        }
    }
}
