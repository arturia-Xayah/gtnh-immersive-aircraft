package immersive_aircraft.cobalt.network;

import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import immersive_aircraft.Main;

/**
 * 1.12.2 port: SimpleNetworkWrapper instead of the 1.16 forge SimpleChannel.
 * Registration requires an explicit receiving {@link Side}.
 */
public class NetworkHandler {

    private static final SimpleNetworkWrapper INSTANCE = NetworkRegistry.INSTANCE.newSimpleChannel(Main.SHORT_MOD_ID);

    private static int id = 0;

    public static <T extends Message> void registerMessage(Class<T> msg, Side side) {
        INSTANCE.registerMessage(new Handler<T>(), msg, id++, side);
    }

    public static void sendToServer(Message m) {
        INSTANCE.sendToServer(m);
    }

    public static void sendToPlayer(Message m, EntityPlayerMP e) {
        INSTANCE.sendTo(m, e);
    }

    /**
     * The players that have the entity loaded, i.e. those its tracker sends it to, plus its player
     * passengers in case the tracker has not picked them up yet. Server side only.
     */
    public static Set<EntityPlayerMP> getTrackingPlayers(Entity entity) {
        Set<EntityPlayerMP> players = new LinkedHashSet<>();
        if (entity.worldObj instanceof WorldServer) {
            for (EntityPlayer player : ((WorldServer) entity.worldObj).getEntityTracker()
                .getTrackingPlayers(entity)) {
                if (player instanceof EntityPlayerMP) {
                    players.add((EntityPlayerMP) player);
                }
            }
        }
        for (Entity passenger : (entity instanceof immersive_aircraft.entity.VehicleEntity
            ? ((immersive_aircraft.entity.VehicleEntity) entity).getPassengers()
            : java.util.Collections.<Entity>emptyList())) {
            if (passenger instanceof EntityPlayerMP
                && !(passenger instanceof net.minecraftforge.common.util.FakePlayer)) {
                players.add((EntityPlayerMP) passenger);
            }
        }
        return players;
    }

    public static void sendToTracking(Message m, Entity entity) {
        for (EntityPlayerMP player : getTrackingPlayers(entity)) {
            INSTANCE.sendTo(m, player);
        }
    }

    private static class Handler<T extends Message> implements IMessageHandler<T, IMessage> {

        @Override
        public IMessage onMessage(final T message, MessageContext ctx) {
            if (ctx.side.isServer()) {
                final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
                immersive_aircraft.network.MainThreadTasks.server(new Runnable() {

                    @Override
                    public void run() {
                        if (!player.isDead && player.worldObj.getEntityByID(player.getEntityId()) == player)
                            message.receive(player);
                    }
                });
            } else {
                Main.proxy.addScheduledTaskClient(new Runnable() {

                    @Override
                    public void run() {
                        EntityPlayer player = Main.proxy.getClientPlayer();
                        if (player != null || message instanceof immersive_aircraft.network.s2c.ServerSettingsMessage) {
                            message.receive(player);
                        }
                    }
                });
            }
            return null;
        }
    }
}
