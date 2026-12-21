package immersive_aircraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import org.lwjgl.input.Keyboard;

import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.VehicleEntity;

/** Capture discrete presses before vanilla dispatches the key to a competing binding. */
public final class AircraftKeys {

    private static Entity owner;
    private static int exits;
    private static boolean boost;
    private static boolean toggle;

    private AircraftKeys() {}

    public static boolean press(int code) {
        if (code == 0 || !KeyBindings.flightInputFocused()) return false;
        EntityPlayer player = Minecraft.getMinecraft().thePlayer;
        Entity root = VehicleEntity.rootVehicle(player);
        if (!(root instanceof EngineAircraft) || !((EngineAircraft) root).isPassenger(player)) return false;
        boolean exitKey = code == KeyBindings.dismount.getKeyCode();
        if (!exitKey && ((EngineAircraft) root).getControllingPassenger() != player) return false;
        boolean boostKey = code == KeyBindings.boost.getKeyCode();
        if (!exitKey && !boostKey && code != KeyBindings.mouseControl.getKeyCode()) {
            if (code < 0 || !Keyboard.isRepeatEvent()) {
                queueDirection(KeyBindings.left, code);
                queueDirection(KeyBindings.right, code);
                boolean airplane = ((EngineAircraft) root).useAirplaneControls();
                queueDirection(airplane ? KeyBindings.push : KeyBindings.forward, code);
                queueDirection(airplane ? KeyBindings.pull : KeyBindings.backward, code);
            }
            return false;
        }
        if (code > 0 && Keyboard.isRepeatEvent()) return true;
        if (owner != root) clear();
        owner = root;
        // Two edges can fall within one poll. Holding a key never supplies the second edge.
        if (exitKey) exits = Math.min(2, exits + 1);
        else if (boostKey) boost = true;
        else toggle = true;
        return true;
    }

    private static void queueDirection(AircraftKeyBinding key, int code) {
        if (key instanceof MultiKeyBinding && key.getKeyCode() == code) ((MultiKeyBinding) key).queuePress();
    }

    public static boolean tapped(AircraftKeyBinding key) {
        return key instanceof MultiKeyBinding && key.wasPressed();
    }

    public static void clear() {
        owner = null;
        exits = 0;
        boost = false;
        toggle = false;
    }

    static boolean takeToggle(Entity current) {
        boolean result = current == owner && toggle;
        toggle = false;
        return result;
    }

    public static int takeExits(Entity current) {
        int result = current == owner ? exits : 0;
        exits = 0;
        return result;
    }

    public static boolean takeBoost(Entity current) {
        boolean result = current == owner && boost;
        clear();
        return result;
    }
}
