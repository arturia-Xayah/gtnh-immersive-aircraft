package immersive_aircraft.item;

import java.util.List;

import net.minecraft.client.resources.I18n;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatList;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.util.FlowingText;

public class AircraftItem extends Item {

    public interface AircraftConstructor {

        AircraftEntity create(World worldObj);
    }

    private final AircraftConstructor constructor;

    public AircraftItem(AircraftConstructor constructor) {
        this.constructor = constructor;
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, net.minecraft.entity.player.EntityPlayer player, List tooltip,
        boolean flag) {
        super.addInformation(stack, player, tooltip, flag);

        tooltip.addAll(
            FlowingText.wrap(
                EnumChatFormatting.ITALIC + ""
                    + EnumChatFormatting.GRAY
                    + I18n.format(getUnlocalizedName(stack) + ".description"),
                180));
        if (stack.hasTagCompound() && stack.getTagCompound()
            .hasKey("AircraftInventory", 9))
            tooltip.add(
                I18n.format(
                    "immersive_aircraft.tooltip.inventory",
                    stack.getTagCompound()
                        .getTagList("AircraftInventory", 10)
                        .tagCount()));
    }

    private static void placementError(World world, EntityPlayer player, String key) {
        if (!world.isRemote) {
            net.minecraft.util.ChatComponentTranslation message = new net.minecraft.util.ChatComponentTranslation(key);
            message.getChatStyle()
                .setColor(EnumChatFormatting.RED);
            player.addChatMessage(message);
        }
    }

    @Override
    public ItemStack onItemRightClick(ItemStack itemStack, World worldObj, EntityPlayer user) {
        MovingObjectPosition hitResult = getMovingObjectPositionFromPlayer(worldObj, user, true);
        if (hitResult == null || hitResult.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            placementError(worldObj, user, "immersive_aircraft.tooltip.no_target");
            return itemStack;
        }

        // Anti collision or something
        Vec3d vec3d = new Vec3d(user.getLook(1.0f));
        List<Entity> list = worldObj.getEntitiesWithinAABBExcludingEntity(
            user,
            user.boundingBox.addCoord(vec3d.x * 5.0, vec3d.y * 5.0, vec3d.z * 5.0)
                .expand(1, 1, 1));
        if (!list.isEmpty()) {
            Vec3d vec3d2 = new Vec3d(user.posX, user.posY + user.getEyeHeight() - user.yOffset, user.posZ);
            for (Entity entity : list) {
                if (!entity.canBeCollidedWith()) continue;
                float border = entity.getCollisionBorderSize();
                AxisAlignedBB box = entity.boundingBox.expand(border, border, border);
                if (!box.isVecInside(vec3d2)) continue;
                return itemStack;
            }
        }

        // Place the aircraft
        if (hitResult.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            AircraftEntity entity = constructor.create(worldObj);

            entity.setPosition(hitResult.hitVec.xCoord, hitResult.hitVec.yCoord, hitResult.hitVec.zCoord);
            entity.rotationYaw = user.rotationYaw;
            entity.readItemTag(itemStack);

            // transfer a dye color from the item to dyeable vehicles
            if (entity instanceof immersive_aircraft.entity.AirshipEntity) {
                net.minecraft.nbt.NBTTagCompound display = immersive_aircraft.backport.Stacks.sub(itemStack, "display");
                if (display != null && display.hasKey("color")) {
                    ((immersive_aircraft.entity.AirshipEntity) entity).setDyeColor(display.getInteger("color"));
                }
            }

            if (!worldObj.getCollidingBoundingBoxes(entity, entity.boundingBox)
                .isEmpty()) {
                placementError(worldObj, user, "immersive_aircraft.tooltip.no_space");
                return itemStack;
            }

            if (!worldObj.isRemote) {
                if (!worldObj.spawnEntityInWorld(entity)) return itemStack;
                if (!user.capabilities.isCreativeMode) {
                    immersive_aircraft.backport.Stacks.shrink(itemStack, 1);
                }
            }

            user.addStat(StatList.objectUseStats[Item.getIdFromItem(this)], 1);

            return itemStack;
        }

        return itemStack;
    }
}
