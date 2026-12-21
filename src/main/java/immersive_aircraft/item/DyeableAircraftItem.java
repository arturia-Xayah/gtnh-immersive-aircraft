package immersive_aircraft.item;

/**
 * 1.20.1 parity: marks an aircraft item whose entity can be dyed.
 * The color is transferred from the stack's display.color NBT to the spawned entity
 * (handled in {@link AircraftItem}).
 */
public class DyeableAircraftItem extends AircraftItem {

    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    private net.minecraft.util.IIcon colorLayer;

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public void registerIcons(net.minecraft.client.renderer.texture.IIconRegister register) {
        super.registerIcons(register);
        colorLayer = register.registerIcon(getIconString() + "_color");
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public boolean requiresMultipleRenderPasses() {
        return true;
    }

    @Override
    public int getRenderPasses(int metadata) {
        return 2;
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public net.minecraft.util.IIcon getIconFromDamageForRenderPass(int damage, int pass) {
        return pass == 0 ? colorLayer : itemIcon;
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public int getColorFromItemStack(net.minecraft.item.ItemStack stack, int pass) {
        if (pass != 0) return 0xFFFFFF;
        net.minecraft.nbt.NBTTagCompound display = immersive_aircraft.backport.Stacks.sub(stack, "display");
        return display != null && display.hasKey("color") ? display.getInteger("color") : 0xECC88C;
    }

    public DyeableAircraftItem(AircraftConstructor constructor) {
        super(constructor);
    }
}
