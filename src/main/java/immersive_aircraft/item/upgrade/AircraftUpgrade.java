package immersive_aircraft.item.upgrade;

import java.util.HashMap;
import java.util.Map;

public class AircraftUpgrade {

    private String name;
    private static final Map<String, AircraftUpgrade> SERVER = new HashMap<>(), CLIENT = new HashMap<>();

    public AircraftUpgrade clientDefinition() {
        return CLIENT.getOrDefault(name, this);
    }

    public static com.google.gson.JsonObject serverSnapshot() {
        com.google.gson.JsonObject json = new com.google.gson.JsonObject();
        for (Map.Entry<String, AircraftUpgrade> entry : SERVER.entrySet()) {
            com.google.gson.JsonObject values = new com.google.gson.JsonObject();
            entry.getValue().stats.forEach((stat, value) -> values.addProperty(stat.key, value));
            json.add(entry.getKey(), values);
        }
        return json;
    }

    public static void applyClient(com.google.gson.JsonObject json) {
        Map<String, AircraftUpgrade> next = new HashMap<>();
        for (Map.Entry<String, com.google.gson.JsonElement> entry : json.entrySet()) next.put(
            entry.getKey(),
            parse(
                entry.getValue()
                    .getAsJsonObject()));
        CLIENT.clear();
        CLIENT.putAll(next);
    }

    public static void clearClient() {
        CLIENT.clear();
    }

    private static AircraftUpgrade parse(com.google.gson.JsonObject json) {
        AircraftUpgrade upgrade = new AircraftUpgrade();
        for (Map.Entry<String, com.google.gson.JsonElement> value : json.entrySet()) upgrade.set(
            AircraftStat.fromKey(value.getKey()),
            value.getValue()
                .getAsFloat());
        return upgrade;
    }

    private final Map<AircraftStat, Float> stats = new HashMap<>();

    public static AircraftUpgrade load(String name) {
        AircraftUpgrade upgrade = parse(
            immersive_aircraft.resources.AircraftData.resource("aircraft_upgrades/" + name));
        upgrade.name = name;
        SERVER.put(name, upgrade);
        return upgrade;
    }

    public AircraftUpgrade set(AircraftStat stat, float value) {
        stats.put(stat, value);
        return this;
    }

    public float get(AircraftStat stat) {
        return stats.getOrDefault(stat, 0.0f);
    }

    public Map<AircraftStat, Float> getAll() {
        return stats;
    }
}
