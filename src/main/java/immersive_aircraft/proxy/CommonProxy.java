package immersive_aircraft.proxy;

import net.minecraft.entity.player.EntityPlayer;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import immersive_aircraft.GuiHandler;
import immersive_aircraft.Main;

public class CommonProxy {

    public boolean isMouseFlightEnabled(immersive_aircraft.entity.VehicleEntity vehicle) {
        return false;
    }

    public Object createVehicleScreen(immersive_aircraft.screen.VehicleScreenHandler handler) {
        return null;
    }

    public boolean isFirstPerson() {
        return false;
    }

    public void pollVehicleControls(immersive_aircraft.entity.VehicleEntity vehicle) {}

    public boolean isWithinParticleRange(net.minecraft.entity.Entity entity) {
        return false;
    }

    public void preInit(FMLPreInitializationEvent event) {}

    public void init(FMLInitializationEvent event) {
        NetworkRegistry.INSTANCE.registerGuiHandler(Main.instance, new GuiHandler());
    }

    public void postInit(FMLPostInitializationEvent event) {}

    /**
     * Server side: no-op. Client side: runs the task on the client main thread.
     */
    public void addScheduledTaskClient(Runnable task) {}

    /**
     * Server side: null. Client side: the client player.
     */
    public EntityPlayer getClientPlayer() {
        return null;
    }
}
