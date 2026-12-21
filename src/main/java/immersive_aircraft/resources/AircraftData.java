package immersive_aircraft.resources;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.entity.misc.TrailDescriptor;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.WeaponMount;
import immersive_aircraft.item.upgrade.AircraftStat;

/** The seven pinned upstream aircraft definitions are the authoritative content data. */
public final class AircraftData {

    private static final Map<String, AircraftData> CACHE = new HashMap<>();
    private static final Map<String, AircraftData> CLIENT = new HashMap<>();
    private static java.nio.file.Path overrides;
    public static final String[] NAMES = { "airship", "cargo_airship", "biplane", "gyrodyne", "quadrocopter", "warship",
        "bamboo_hopper" };

    public static synchronized void loadServer(java.io.File config) {
        overrides = config.toPath()
            .resolve("immersive_aircraft");
        CACHE.clear();
        for (String name : NAMES) get(name);
    }

    public static JsonObject serverSnapshot() {
        JsonObject json = new JsonObject();
        for (String name : NAMES) json.add(name, get(name).json);
        return json;
    }

    public static synchronized void applyClient(JsonObject snapshot) {
        Map<String, AircraftData> next = new HashMap<>();
        for (String name : NAMES) next.put(name, new AircraftData(snapshot.getAsJsonObject(name)));
        CLIENT.clear();
        CLIENT.putAll(next);
    }

    public static void clearClient() {
        CLIENT.clear();
    }

    public final JsonObject json;
    public final List<TrailDescriptor> trails = new ArrayList<>();
    public final VehicleInventoryDescription inventory = new VehicleInventoryDescription();
    public final List<List<Vec3d>> passengers = new ArrayList<>();
    public final List<Map<WeaponMount.Type, List<WeaponMount>>> mounts = new ArrayList<>();
    public final Map<String, Float> properties = new HashMap<>();

    public static JsonObject resource(String name) {
        if (overrides != null && java.nio.file.Files.isRegularFile(overrides.resolve(name + ".json"))) {
            try (Reader reader = java.nio.file.Files
                .newBufferedReader(overrides.resolve(name + ".json"), StandardCharsets.UTF_8)) {
                return new JsonParser().parse(reader)
                    .getAsJsonObject();
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot load aircraft override " + name, ex);
            }
        }
        String path = "/data/immersive_aircraft/" + name + ".json";
        InputStream stream = AircraftData.class.getResourceAsStream(path);
        if (stream == null) throw new IllegalStateException("Missing aircraft definition " + path);
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return new JsonParser().parse(reader)
                .getAsJsonObject();
        } catch (IOException ex) {
            throw new IllegalStateException(path, ex);
        }
    }

    public static String id(Object entity) {
        Class<?> type = entity.getClass();
        while (type != null) {
            String simple = type.getSimpleName()
                .replace("Entity", "");
            String id = simple.replaceAll("([a-z])([A-Z])", "$1_$2")
                .toLowerCase(Locale.ROOT);
            if (Arrays
                .asList("airship", "cargo_airship", "biplane", "gyrodyne", "quadrocopter", "warship", "bamboo_hopper")
                .contains(id)) return id;
            type = type.getSuperclass();
        }
        throw new IllegalArgumentException("No aircraft data for " + entity.getClass());
    }

    public static AircraftData of(Object entity) {
        String name = id(entity);
        if (entity instanceof net.minecraft.entity.Entity && ((net.minecraft.entity.Entity) entity).worldObj.isRemote
            && CLIENT.containsKey(name)) return CLIENT.get(name);
        return get(name);
    }

    public static synchronized AircraftData get(String name) {
        return CACHE.computeIfAbsent(name, n -> new AircraftData(resource("aircraft/" + n)));
    }

    public AircraftData(JsonObject json) {
        this.json = json;
        if (json.has("trails"))
            for (JsonElement e : json.getAsJsonArray("trails")) trails.add(new TrailDescriptor(e.getAsJsonObject()));
        for (AircraftStat stat : AircraftStat.values()) properties.put(stat.key, stat.defaultValue);
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject("properties")
            .entrySet())
            properties.put(
                e.getKey(),
                e.getValue()
                    .getAsFloat());
        for (JsonElement e : json.getAsJsonArray("inventorySlots")) {
            JsonObject slot = e.getAsJsonObject();
            VehicleInventoryDescription.SlotType type = VehicleInventoryDescription.SlotType.valueOf(
                slot.get("type")
                    .getAsString()
                    .toUpperCase(Locale.ROOT));
            int x = (int) number(slot, "x", 0), y = (int) number(slot, "y", 0), cols = (int) number(slot, "cols", 1),
                rows = (int) number(slot, "rows", 1);
            if (slot.has("boxed") && slot.get("boxed")
                .getAsBoolean()) inventory.addBoxedSlots(type, x, y, cols, rows);
            else inventory.addSlots(type, x, y, cols, rows);
        }
        if (json.has("inventoryRectangles")) for (JsonElement e : json.getAsJsonArray("inventoryRectangles")) {
            JsonObject box = e.getAsJsonObject();
            inventory.addRectangle(
                (int) number(box, "x", 0),
                (int) number(box, "y", 0),
                (int) number(box, "width", 0),
                (int) number(box, "height", 0));
        }
        inventory.build();
        for (JsonElement e : json.getAsJsonArray("passengerPositions")) {
            List<Vec3d> row = new ArrayList<>();
            for (JsonElement value : e.getAsJsonArray()) {
                JsonObject p = value.getAsJsonObject();
                row.add(new Vec3d(number(p, "x", 0), number(p, "y", 0), number(p, "z", 0)));
            }
            passengers.add(row);
        }
        for (JsonElement e : json.getAsJsonArray("weaponMounts")) {
            Map<WeaponMount.Type, List<WeaponMount>> row = new EnumMap<>(WeaponMount.Type.class);
            for (Map.Entry<String, JsonElement> entry : e.getAsJsonObject()
                .entrySet()) {
                List<WeaponMount> list = new ArrayList<>();
                for (JsonElement value : entry.getValue()
                    .getAsJsonArray()) {
                    JsonObject p = value.getAsJsonObject();
                    list.add(
                        WeaponMount.of(
                            number(p, "x", 0),
                            number(p, "y", 0),
                            number(p, "z", 0),
                            number(p, "yaw", 0),
                            number(p, "pitch", 0),
                            number(p, "roll", 0),
                            p.has("blocking") && p.get("blocking")
                                .getAsBoolean()));
                }
                row.put(WeaponMount.Type.valueOf(entry.getKey()), list);
            }
            mounts.add(row);
        }
    }

    public static float number(JsonObject json, String key, float fallback) {
        return json.has(key) ? json.get(key)
            .getAsFloat() : fallback;
    }
}
