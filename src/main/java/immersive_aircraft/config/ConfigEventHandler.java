package immersive_aircraft.config;

import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import immersive_aircraft.Main;

/**
 * Re-syncs the runtime mirror whenever the config changes (file edit or GUI).
 */
public class ConfigEventHandler {

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (event.modID.equals(Main.MOD_ID)) {
            ForgeConfig.sync();
            Config.sync();
        }
    }
}
