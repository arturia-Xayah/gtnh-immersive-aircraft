package immersive_aircraft.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.server.S1BPacketEntityAttach;
import net.minecraft.world.World;

import immersive_aircraft.entity.SeatEntity;

/** Repair the vanilla attach-before-spawn race for aircraft seats only. Detach cancels retries. */
public final class PendingSeatMounts {

    private static final Map<Integer, int[]> pending = new HashMap<>();
    private static World world;

    public static void clear() {
        pending.clear();
        world = null;
    }

    public static void received(S1BPacketEntityAttach packet) {
        Minecraft client = Minecraft.getMinecraft();
        if (world != client.theWorld) {
            clear();
            world = client.theWorld;
        }
        if (packet.func_149404_c() != 0 || world == null) return;
        int rider = packet.func_149403_d(), mount = packet.func_149402_e();
        pending.remove(rider);
        if (mount < 0) return;
        // A newer assignment supersedes an earlier retry for the same single-rider mount.
        pending.values()
            .removeIf(request -> request[0] == mount);
        if (world.getEntityByID(rider) == null || world.getEntityByID(mount) == null) {
            if (pending.size() < 128) pending.put(rider, new int[] { mount, 100 });
        }
    }

    public static void tick() {
        if (world != Minecraft.getMinecraft().theWorld) {
            clear();
            return;
        }
        if (world == null) return;
        Iterator<Map.Entry<Integer, int[]>> iterator = pending.entrySet()
            .iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, int[]> entry = iterator.next();
            Entity rider = world.getEntityByID(entry.getKey()), mount = world.getEntityByID(entry.getValue()[0]);
            if (rider != null && mount != null) {
                if (mount instanceof SeatEntity && !mount.isDead
                    && !rider.isDead
                    && rider.ridingEntity == null
                    && mount.riddenByEntity == null) rider.mountEntity(mount);
                iterator.remove();
            } else if (--entry.getValue()[1] <= 0) iterator.remove();
        }
    }
}
