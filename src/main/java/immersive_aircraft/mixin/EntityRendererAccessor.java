package immersive_aircraft.mixin;

import net.minecraft.client.renderer.EntityRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(EntityRenderer.class)
public interface EntityRendererAccessor {

    @Invoker("getFOVModifier")
    float immersiveAircraft$getFov(float delta, boolean useFovSetting);
}
