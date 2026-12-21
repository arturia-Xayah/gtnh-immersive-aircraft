package immersive_aircraft;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.ShapedOreRecipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import cpw.mods.fml.common.registry.GameRegistry;
import immersive_aircraft.cobalt.registration.Registration;

/** Explicitly loads the pinned official recipes, which vanilla 1.7 does not discover. */
public final class Recipes {

    public static int registeredCount;
    public static final Map<String, String> ingredientMappings = new TreeMap<>();

    public static void bootstrap() {
        GameRegistry.addRecipe(new immersive_aircraft.item.AircraftDyeRecipe());
        for (Item item : Registration.ITEMS) {
            String name = String.valueOf(Item.itemRegistry.getNameForObject(item))
                .split(":", 2)[1];
            String path = "/data/immersive_aircraft/recipe/" + name + ".json";
            try (InputStream stream = Recipes.class.getResourceAsStream(path)) {
                if (stream == null) throw new IllegalStateException("Missing aircraft recipe " + path);
                JsonObject recipe = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8))
                    .getAsJsonObject();
                if (!"minecraft:crafting_shaped".equals(
                    recipe.get("type")
                        .getAsString()))
                    throw new IllegalStateException("Unsupported recipe " + path);
                List<Object> args = new ArrayList<>();
                for (JsonElement row : recipe.getAsJsonArray("pattern")) args.add(row.getAsString());
                for (Map.Entry<String, JsonElement> entry : recipe.getAsJsonObject("key")
                    .entrySet()) {
                    args.add(
                        entry.getKey()
                            .charAt(0));
                    args.add(ingredient(entry.getValue()));
                }
                JsonObject result = recipe.getAsJsonObject("result");
                ItemStack output = stack(result);
                output.stackSize = result.has("count") ? result.get("count")
                    .getAsInt() : 1;
                GameRegistry.addRecipe(new ShapedOreRecipe(output, args.toArray()));
                registeredCount++;
            } catch (IOException | RuntimeException ex) {
                throw new IllegalStateException("Could not load aircraft recipe " + path, ex);
            }
        }
    }

    private static Object ingredient(JsonElement value) {
        if (value.isJsonArray()) {
            if (value.getAsJsonArray()
                .size() != 1) throw new IllegalArgumentException("Recipe alternatives need explicit 1.7 mapping");
            return ingredient(
                value.getAsJsonArray()
                    .get(0));
        }
        JsonObject object = value.getAsJsonObject();
        if (object.has("tag")) {
            String tag = object.get("tag")
                .getAsString();
            if (!tag.equals("minecraft:logs")) throw new IllegalArgumentException("Unmapped tag " + tag);
            ingredientMappings.put(tag, "ore:logWood");
            return "logWood";
        }
        if (object.has("item")) {
            String name = object.get("item")
                .getAsString();
            if (name.equals("minecraft:copper_ingot")) {
                ingredientMappings.put(name, "ore:ingotCopper");
                return "ingotCopper";
            }
            if (name.equals("minecraft:netherite_ingot")
                && Item.itemRegistry.getObject("etfuturum:netherite_ingot") == null) {
                ingredientMappings.put(name, "ore:ingotTungstenSteel (netherite unavailable)");
                return "ingotTungstenSteel";
            }
        }
        return object.has("ore") ? object.get("ore")
            .getAsString() : stack(object);
    }

    private static ItemStack stack(JsonObject value) {
        String name = value.get(value.has("item") ? "item" : "id")
            .getAsString();
        String original = name;
        int metadata = value.has("data") ? value.get("data")
            .getAsInt() : 0;
        switch (name) {
            case "minecraft:note_block":
                name = "minecraft:noteblock";
                break;
            case "minecraft:nether_brick":
                name = "minecraft:netherbrick";
                break;
            case "minecraft:white_carpet":
                name = "minecraft:carpet";
                break;
            case "minecraft:bamboo":
                name = Item.itemRegistry.getObject("etfuturum:bamboo") != null ? "etfuturum:bamboo"
                    : "BiomesOPlenty:bamboo";
                break;
            case "minecraft:bamboo_block":
                if (Item.itemRegistry.getObject("etfuturum:bamboo_block") != null) name = "etfuturum:bamboo_block";
                else {
                    name = "BiomesOPlenty:planks";
                    metadata = 10;
                }
                break;
            case "minecraft:blast_furnace":
                name = "etfuturum:blast_furnace";
                break;
            case "minecraft:netherite_ingot":
                name = "etfuturum:netherite_ingot";
                break;
            // These two modern vanilla items are absent from the pinned GTNH installation.
            case "minecraft:crossbow":
                name = "minecraft:bow";
                break;
            case "minecraft:spyglass":
                name = "minecraft:glass";
                break;
        }
        if (!name.equals(original)) ingredientMappings.put(original, name + "@" + metadata);
        Item item = (Item) Item.itemRegistry.getObject(name);
        if (item == null) throw new IllegalArgumentException("Unmapped recipe ingredient " + name);
        return new ItemStack(item, 1, metadata);
    }
}
