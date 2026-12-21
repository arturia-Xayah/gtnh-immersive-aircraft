package immersive_aircraft.network.s2c;

import java.nio.charset.StandardCharsets;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.config.Config;
import immersive_aircraft.resources.AircraftData;

/** Login snapshot: authoritative aircraft definitions and common gameplay configuration. */
public final class ServerSettingsMessage extends Message {

    private JsonObject snapshot;

    public ServerSettingsMessage() {}

    public static ServerSettingsMessage capture() {
        ServerSettingsMessage message = new ServerSettingsMessage();
        message.snapshot = new JsonObject();
        message.snapshot.add("aircraft", AircraftData.serverSnapshot());
        message.snapshot.add("upgrades", immersive_aircraft.item.upgrade.AircraftUpgrade.serverSnapshot());
        message.snapshot.add("config", new Gson().toJsonTree(Config.getInstance()));
        return message;
    }

    @Override
    public void encode(PacketBuffer buffer) {
        byte[] bytes = snapshot.toString()
            .getBytes(StandardCharsets.UTF_8);
        buffer.writeInt(bytes.length);
        buffer.writeBytes(bytes);
    }

    @Override
    protected void decode(PacketBuffer buffer) {
        int length = buffer.readInt();
        if (length < 0 || length > 1024 * 1024 || length > buffer.readableBytes())
            throw new IllegalArgumentException("Invalid aircraft settings size");
        byte[] bytes = new byte[length];
        buffer.readBytes(bytes);
        snapshot = new JsonParser().parse(new String(bytes, StandardCharsets.UTF_8))
            .getAsJsonObject();
    }

    @Override
    public void receive(EntityPlayer ignored) {
        AircraftData.applyClient(snapshot.getAsJsonObject("aircraft"));
        immersive_aircraft.item.upgrade.AircraftUpgrade.applyClient(snapshot.getAsJsonObject("upgrades"));
        Config.applyServer(snapshot.getAsJsonObject("config"));
    }

    public static class LoginHandler {

        @cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void login(cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent event) {
            if (event.player instanceof net.minecraft.entity.player.EntityPlayerMP)
                immersive_aircraft.cobalt.network.NetworkHandler
                    .sendToPlayer(capture(), (net.minecraft.entity.player.EntityPlayerMP) event.player);
        }
    }
}
