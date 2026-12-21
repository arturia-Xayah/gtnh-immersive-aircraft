package immersive_aircraft.client;

import org.lwjgl.input.Keyboard;

/**
 * 1.12.2 port: 1.16 used mixins so that several MultiKeyBindings could share one
 * physical key. Without mixins, the pressed state is read directly from the raw
 * keyboard state each client tick ({@link KeyBindings#update()}), bypassing the
 * vanilla one-binding-per-key map.
 */
public class MultiKeyBinding extends AircraftKeyBinding {

    private boolean pressed;
    private boolean physicallyDown;
    private boolean wasPressed;
    private boolean queuedPress;

    public MultiKeyBinding(String translationKey, int code, String category) {
        super(translationKey, code, category);
    }

    /** Preserve a tap that starts and ends between two raw polls. */
    public void queuePress() {
        if (!physicallyDown) queuedPress = true;
    }

    public void tick(boolean focused) {
        boolean down;
        if (getKeyCode() < 0) {
            // mouse button (1.12 keyCode = button - 100)
            down = org.lwjgl.input.Mouse.isButtonDown(getKeyCode() + 100);
        } else {
            down = getKeyCode() > 0 && getKeyCode() < 256 && Keyboard.isKeyDown(getKeyCode());
        }
        // Returning from a GUI while holding a key must not synthesize a second press.
        pressed = focused && down;
        wasPressed = focused && (queuedPress || down && !physicallyDown);
        queuedPress = false;
        physicallyDown = down;
    }

    @Override
    public boolean isPressed() {
        return pressed;
    }

    @Override
    public boolean wasPressed() {
        boolean result = wasPressed;
        wasPressed = false;
        return result;
    }
}
