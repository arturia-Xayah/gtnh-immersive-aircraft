package immersive_aircraft;

import net.minecraft.stats.StatBase;
import net.minecraft.util.ChatComponentTranslation;

/** Official counters exposed through the native 1.7 statistics system. */
public final class AircraftStats {

    public static StatBase DISTANCE_TOTAL, TIME_IN_AIRCRAFT, FUEL_BURNED, DAMAGE_RECEIVED, CRASHES;

    public static void bootstrap() {
        DISTANCE_TOTAL = make("distance_total", StatBase.distanceStatType);
        TIME_IN_AIRCRAFT = make("time_in_aircraft", StatBase.timeStatType);
        FUEL_BURNED = make("fuel_burned");
        DAMAGE_RECEIVED = make("damage_received");
        CRASHES = make("crashes");
    }

    private static StatBase make(String name, net.minecraft.stats.IStatType type) {
        return new StatBase(
            "immersive_aircraft." + name,
            new ChatComponentTranslation("stat.immersive_aircraft." + name),
            type).registerStat();
    }

    private static StatBase make(String name) {
        return new StatBase(
            "immersive_aircraft." + name,
            new ChatComponentTranslation("stat.immersive_aircraft." + name)).registerStat();
    }
}
