package immersive_aircraft.mixin;

import net.minecraft.client.gui.inventory.GuiContainer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import immersive_aircraft.client.gui.VehicleScreen;

/** Include cargo panels outside the vanilla 176-pixel rectangle in click/drop hit testing. */
@Mixin(GuiContainer.class)
public abstract class GuiContainerMixin {

    @Shadow
    protected int guiLeft;
    @Shadow
    protected int guiTop;

    @ModifyVariable(method = "mouseClicked", at = @At("STORE"), ordinal = 1)
    private boolean immersiveAircraft$panelClick(boolean outside, int x, int y, int button) {
        if ((Object) this instanceof VehicleScreen)
            return ((VehicleScreen) (Object) this).hasClickedOutside(x, y, guiLeft, guiTop);
        return outside;
    }

    @ModifyVariable(method = "mouseMovedOrUp", at = @At("STORE"), ordinal = 0)
    private boolean immersiveAircraft$panelRelease(boolean outside, int x, int y, int button) {
        if ((Object) this instanceof VehicleScreen)
            return ((VehicleScreen) (Object) this).hasClickedOutside(x, y, guiLeft, guiTop);
        return outside;
    }
}
