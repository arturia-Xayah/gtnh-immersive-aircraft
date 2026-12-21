package immersive_aircraft.client;

/**
 * Plain key binding adapting the 1.12 semantics to the Yarn call shape.
 */
public class SimpleKeyBinding extends AircraftKeyBinding {

    private boolean pressedThisTick;

    public SimpleKeyBinding(String translationKey, int code, String category) {
        super(translationKey, code, category);
    }

    @Override
    public boolean isPressed() {
        return superIsKeyDown();
    }

    public void tick(boolean focused) {
        pressedThisTick = false;
        while (superIsPressed()) pressedThisTick = focused;
    }

    @Override
    public boolean wasPressed() {
        boolean result = pressedThisTick;
        pressedThisTick = false;
        return result;
    }
}
