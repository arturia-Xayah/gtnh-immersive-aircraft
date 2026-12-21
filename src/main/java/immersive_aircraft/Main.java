package immersive_aircraft;

import net.minecraft.util.ResourceLocation;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import immersive_aircraft.network.NetworkManager;
import immersive_aircraft.proxy.CommonProxy;

@Mod(
    modid = Main.MOD_ID,
    name = Main.NAME,
    version = Main.VERSION,
    guiFactory = "immersive_aircraft.config.ConfigGuiFactory")
public class Main {

    public static final String SHORT_MOD_ID = "ic_air";
    public static final String MOD_ID = "immersive_aircraft";
    public static final String NAME = "Immersive Aircraft";
    public static final String VERSION = Tags.VERSION;
    public static final Logger LOGGER = LogManager.getLogger();
    public static NetworkManager networkManager;

    public static ResourceLocation locate(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    @Mod.Instance(MOD_ID)
    public static Main instance;

    @SidedProxy(
        clientSide = "immersive_aircraft.proxy.ClientProxy",
        serverSide = "immersive_aircraft.proxy.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        immersive_aircraft.config.ForgeConfig.load(event.getSuggestedConfigurationFile());
        immersive_aircraft.config.Config.sync();
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(new immersive_aircraft.network.MainThreadTasks());
        immersive_aircraft.resources.AircraftData.loadServer(event.getModConfigurationDirectory());
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(new immersive_aircraft.network.s2c.ServerSettingsMessage.LoginHandler());
        RegistryHandler.bootstrap();
        AircraftStats.bootstrap();
        Messages.loadMessages();
        Entities.bootstrap();
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void serverStarting(cpw.mods.fml.common.event.FMLServerStartingEvent event) {
        if (Boolean.getBoolean("immersive_aircraft.verify"))
            event.registerServerCommand(new immersive_aircraft.verification.AircraftVerification());
    }

    @Mod.EventHandler
    public void serverStopped(cpw.mods.fml.common.event.FMLServerStoppedEvent event) {
        immersive_aircraft.network.MainThreadTasks.clear();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Recipes.bootstrap();
        proxy.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }
}
