package immersive_aircraft;

import cpw.mods.fml.relauncher.Side;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.network.c2s.CommandMessage;
import immersive_aircraft.network.c2s.EnginePowerMessage;
import immersive_aircraft.network.c2s.RequestInventory;
import immersive_aircraft.network.s2c.InventoryUpdateMessage;

public class Messages {

    public static void loadMessages() {
        NetworkHandler.registerMessage(EnginePowerMessage.class, Side.SERVER);
        NetworkHandler.registerMessage(CommandMessage.class, Side.SERVER);
        NetworkHandler.registerMessage(RequestInventory.class, Side.SERVER);
        NetworkHandler.registerMessage(immersive_aircraft.network.c2s.ControlMessage.class, Side.SERVER);
        NetworkHandler.registerMessage(immersive_aircraft.network.c2s.FireMessage.class, Side.SERVER);
        NetworkHandler.registerMessage(InventoryUpdateMessage.class, Side.CLIENT);
        NetworkHandler.registerMessage(immersive_aircraft.network.s2c.ServerSettingsMessage.class, Side.CLIENT);
        NetworkHandler.registerMessage(immersive_aircraft.network.s2c.FireResponse.class, Side.CLIENT);
        NetworkHandler.registerMessage(immersive_aircraft.network.c2s.SeatChangeMessage.class, Side.SERVER);
        NetworkHandler.registerMessage(immersive_aircraft.entity.AircraftFlight.State.class, Side.CLIENT);
    }
}
