package immersive_aircraft.client;

import java.util.function.Supplier;

import net.minecraft.client.settings.KeyBinding;

public class FallbackKeyBinding extends AircraftKeyBinding {

    public Supplier<KeyBinding> fallbackKey;

    public FallbackKeyBinding(String translationKey, Supplier<KeyBinding> fallbackKey, String category) {
        super(translationKey, 0, category);

        this.fallbackKey = fallbackKey;
    }

    @Override
    public boolean isPressed() {
        if (getKeyCode() == 0) {
            return fallbackKey.get()
                .getIsKeyPressed();
        } else {
            return superIsKeyDown();
        }
    }

    @Override
    public boolean wasPressed() {
        if (getKeyCode() == 0) {
            return fallbackKey.get()
                .isPressed();
        } else {
            return superIsPressed();
        }
    }
}
