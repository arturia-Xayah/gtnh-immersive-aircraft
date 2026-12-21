package immersive_aircraft.network;

import java.util.concurrent.ConcurrentLinkedQueue;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** 1.7 has no WorldServer.addScheduledTask; network threads enqueue tick work here. */
public final class MainThreadTasks {

    private static final ConcurrentLinkedQueue<Runnable> SERVER = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<Runnable> CLIENT = new ConcurrentLinkedQueue<>();

    public static void server(Runnable task) {
        SERVER.add(task);
    }

    public static void client(Runnable task) {
        CLIENT.add(task);
    }

    public static void clear() {
        SERVER.clear();
        CLIENT.clear();
    }

    private static void drain(ConcurrentLinkedQueue<Runnable> queue) {
        // Bound per-tick work; new arrivals remain queued for the following tick.
        int count = Math.min(queue.size(), 4096);
        for (int i = 0; i < count; i++) {
            Runnable task = queue.poll();
            if (task == null) break;
            task.run();
        }
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) drain(SERVER);
    }

    @SubscribeEvent
    public void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) drain(CLIENT);
    }
}
