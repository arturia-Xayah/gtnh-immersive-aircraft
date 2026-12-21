package ia.independent.server;

import com.mojang.authlib.GameProfile;
import io.netty.channel.*;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.network.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

/** Explicit FakePlayer with a real local Netty channel, never a connected game client. */
final class TestPlayer extends FakePlayer {
    final List<String> outgoingPackets=new ArrayList<String>();
    private final EmbeddedChannel localChannel;
    TestPlayer(WorldServer world,String name) {
        super(world,new GameProfile(UUID.randomUUID(),name));
        // FoodStats.setFoodLevel is CLIENT-only in native 1.7.10 and is stripped
        // on a dedicated server. Its NBT persistence methods exist on both sides.
        NBTTagCompound food=new NBTTagCompound();
        getFoodStats().writeNBT(food);
        food.setInteger("foodLevel",20);
        food.setInteger("foodTickTimer",0);
        food.setFloat("foodSaturationLevel",5.0F);
        food.setFloat("foodExhaustionLevel",0.0F);
        getFoodStats().readNBT(food);
        if(getFoodStats().getFoodLevel()!=20)throw new IllegalStateException("FakePlayer food fixture was not initialized");
        NetworkManager manager=new NetworkManager(false);
        localChannel=new EmbeddedChannel(new ChannelOutboundHandlerAdapter() {
            @Override public void write(ChannelHandlerContext ctx,Object message,ChannelPromise promise) {
                outgoingPackets.add("embedded-outbound:"+message.getClass().getName());
                ReferenceCountUtil.release(message);promise.setSuccess();
            }
        },manager);
        // NetworkManager.channelActive initializes its real channel and state attrs.
        // FML's PLAYER route may safely read this channel's FML_DISPATCHER attr.
        // There is deliberately no FML dispatcher/handshake/client: FML's native
        // selector returns an empty target list instead of dereferencing null channel.
        new PacketSink(MinecraftServer.getServer(),manager,this);
        capabilities.isCreativeMode=false;
        capabilities.disableDamage=true;
        inventory.currentItem=0;
    }
    void closeNetwork() {
        localChannel.finish();
        Object pending;
        while((pending=localChannel.readOutbound())!=null)ReferenceCountUtil.release(pending);
        while((pending=localChannel.readInbound())!=null)ReferenceCountUtil.release(pending);
    }
    private static final class PacketSink extends NetHandlerPlayServer {
        private final TestPlayer player;
        PacketSink(MinecraftServer server,NetworkManager manager,TestPlayer player) {
            super(server,manager,player);this.player=player;
        }
        @Override public void sendPacket(Packet packet) {
            // Native mounting invokes this handler. Capture the attempted packet
            // class and discard it; no client screen or transport claim follows.
            player.outgoingPackets.add("native-send:"+packet.getClass().getName());
        }
    }
}
