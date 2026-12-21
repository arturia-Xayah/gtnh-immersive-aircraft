package immersive_aircraft;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import cpw.mods.fml.common.network.IGuiHandler;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.screen.VehicleScreenHandler;

/**
 * Single GUI id; the vehicle entity id is passed in the x parameter of openGui.
 */
public class GuiHandler implements IGuiHandler {

    public static final int GUI_VEHICLE = 0;

    @Nullable
    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World worldObj, int x, int y, int z) {
        if (id == GUI_VEHICLE) {
            Entity entity = worldObj.getEntityByID(x);
            if (entity instanceof InventoryVehicleEntity
                && ((InventoryVehicleEntity) entity).canOpenInventory(player)) {
                return new VehicleScreenHandler(player.inventory, (InventoryVehicleEntity) entity);
            }
        }
        return null;
    }

    @Nullable
    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World worldObj, int x, int y, int z) {
        if (id == GUI_VEHICLE) {
            Entity entity = worldObj.getEntityByID(x);
            if (entity instanceof InventoryVehicleEntity) {
                return Main.proxy
                    .createVehicleScreen(new VehicleScreenHandler(player.inventory, (InventoryVehicleEntity) entity));
            }
        }
        return null;
    }
}
