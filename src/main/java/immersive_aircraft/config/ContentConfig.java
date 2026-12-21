package immersive_aircraft.config;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Native replacement for modern map-valued configuration. Scalars remain in the Forge GUI. */
public final class ContentConfig {

    public static void load(File configDir) {
        Path path = configDir.toPath()
            .resolve("immersive_aircraft/content.json");
        Gson gson = new GsonBuilder().setPrettyPrinting()
            .create();
        try {
            if (Files.exists(path)) {
                JsonObject json;
                try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                    json = new JsonParser().parse(reader)
                        .getAsJsonObject();
                }
                for (Field field : Config.class.getFields()) if (field.getType() == Map.class
                    && json.has(field.getName()))
                    field.set(Config.getInstance(), gson.fromJson(json.get(field.getName()), field.getGenericType()));
            } else {
                JsonObject json = new JsonObject();
                for (Field field : Config.class.getFields()) if (field.getType() == Map.class)
                    json.add(field.getName(), gson.toJsonTree(field.get(Config.getInstance())));
                Files.createDirectories(path.getParent());
                try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                    gson.toJson(json, writer);
                }
            }
        } catch (IOException | ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot load aircraft content configuration", ex);
        }
    }

    public static boolean canAutoEnter(net.minecraft.entity.Entity entity) {
        Config config = Config.getInstance();
        String id = net.minecraft.entity.EntityList.getEntityString(entity);
        if (entity instanceof net.minecraft.entity.player.EntityPlayer) id = "minecraft:player";
        if (id != null && config.canEnter.containsKey(id)) return config.canEnter.get(id);
        if (entity instanceof net.minecraft.entity.passive.EntityWaterMob
            && config.canEnter.containsKey("#immersive_aircraft:water_animals"))
            return config.canEnter.get("#immersive_aircraft:water_animals");
        return config.defaultCanEnter;
    }

    public static boolean validDimension(net.minecraft.world.World world) {
        int id = world.provider.dimensionId;
        String name = id == 0 ? "minecraft:overworld"
            : id == -1 ? "minecraft:the_nether" : id == 1 ? "minecraft:the_end" : Integer.toString(id);
        return Config.getInstance().validDimensions.getOrDefault(name, true);
    }
}
