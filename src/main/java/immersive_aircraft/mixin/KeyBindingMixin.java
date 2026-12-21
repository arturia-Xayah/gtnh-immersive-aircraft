package immersive_aircraft.mixin;

import java.util.List;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.IntHashMap;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import immersive_aircraft.client.MultiKeyBinding;

/** Raw aircraft bindings may share WASD, but must not steal vanilla walking/mouse input. */
@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {

    @Inject(method = "onTick", at = @At("HEAD"), cancellable = true)
    private static void immersiveAircraft$seatShortcut(int key, CallbackInfo ci) {
        if (immersive_aircraft.client.SeatSelection.press(key)) {
            ci.cancel();
            return;
        }
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getMinecraft();
        if (client != null && client.thePlayer != null
            && client.thePlayer.ridingEntity instanceof immersive_aircraft.entity.SeatEntity) {
            if (immersive_aircraft.client.AircraftKeys.press(key)) ci.cancel();
            else immersive_aircraft.client.KeyBindings.recordTap(key);
        }
    }

    @Inject(method = "setKeyBindState", at = @At("HEAD"))
    private static void immersiveAircraft$releaseSeatShortcut(int key, boolean down, CallbackInfo ci) {
        if (!down) immersive_aircraft.client.SeatSelection.release(key);
    }

    @Shadow
    @Final
    private static List keybindArray;
    @Shadow
    @Final
    private static IntHashMap hash;

    @Inject(method = "resetKeyBindingArrayAndHash", at = @At("RETURN"))
    private static void immersiveAircraft$restoreNativeBindings(CallbackInfo ci) {
        for (Object value : keybindArray) {
            KeyBinding binding = (KeyBinding) value;
            if (!(binding instanceof MultiKeyBinding)) hash.addKey(binding.getKeyCode(), binding);
        }
    }
}
