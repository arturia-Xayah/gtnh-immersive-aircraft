package immersive_aircraft.mixin;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S1BPacketEntityAttach;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(NetHandlerPlayClient.class)
public class SeatAttachMixin {

    @Inject(method = "handleEntityAttach", at = @At("HEAD"))
    private void immersiveAircraft$rememberMount(S1BPacketEntityAttach packet, CallbackInfo ci) {
        immersive_aircraft.client.PendingSeatMounts.received(packet);
    }
}
