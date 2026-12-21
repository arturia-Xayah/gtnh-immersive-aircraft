package immersive_aircraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.Display;

import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.network.c2s.SeatChangeMessage;

/** Official Ctrl+1..9 gesture, handled before vanilla hotbar press counts are queued. */
public final class SeatSelection {

    private static int consumedKeys;

    private SeatSelection() {}

    public static void release(int key) {
        if (key >= Keyboard.KEY_1 && key <= Keyboard.KEY_9) consumedKeys &= ~(1 << (key - Keyboard.KEY_1));
    }

    public static boolean press(int key) {
        if (key < Keyboard.KEY_1 || key > Keyboard.KEY_9) return false;
        int seat = key - Keyboard.KEY_1;
        int mask = 1 << seat;
        if (Keyboard.isRepeatEvent()) return (consumedKeys & mask) != 0;
        consumedKeys &= ~mask;
        Minecraft client = Minecraft.getMinecraft();
        if (!(Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL))
            || !Display.isActive()
            || !client.inGameHasFocus
            || client.currentScreen != null
            || client.thePlayer == null) return false;
        Entity root = VehicleEntity.rootVehicle(client.thePlayer);
        if (!(root instanceof VehicleEntity) || !((VehicleEntity) root).isPassenger(client.thePlayer)) return false;
        consumedKeys |= mask;
        VehicleEntity vehicle = (VehicleEntity) root;
        if (seat < vehicle.getSeatCount()) NetworkHandler
            .sendToServer(new SeatChangeMessage(vehicle.getEntityId(), seat).from(vehicle, client.thePlayer));
        return true;
    }
}
