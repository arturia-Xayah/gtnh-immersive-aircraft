package immersive_aircraft.backport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/** NBT bridge for GTNH's Et Futurum banners; no Minecraft or EFR resources are copied. */
public final class BannerData {

    private static final Map<String, String> PATTERNS = new LinkedHashMap<>();
    static {
        String[] ids = { "b", "bl", "br", "tl", "tr", "bs", "ts", "ls", "rs", "cs", "ms", "drs", "dls", "ss", "cr",
            "sc", "bt", "tt", "bts", "tts", "ld", "rd", "lud", "rud", "mc", "mr", "vh", "hh", "vhr", "hhb", "bo", "cbo",
            "cre", "gra", "gru", "bri", "sku", "flo", "moj" };
        String[] names = { "base", "square_bottom_left", "square_bottom_right", "square_top_left", "square_top_right",
            "stripe_bottom", "stripe_top", "stripe_left", "stripe_right", "stripe_center", "stripe_middle",
            "stripe_downright", "stripe_downleft", "small_stripes", "cross", "straight_cross", "triangle_bottom",
            "triangle_top", "triangles_bottom", "triangles_top", "diagonal_left", "diagonal_right", "diagonal_up_left",
            "diagonal_up_right", "circle", "rhombus", "half_vertical", "half_horizontal", "half_vertical_right",
            "half_horizontal_bottom", "border", "curly_border", "creeper", "gradient", "gradient_up", "bricks", "skull",
            "flower", "mojang" };
        for (int i = 0; i < ids.length; i++) PATTERNS.put(ids[i], names[i]);
    }

    public static final class Layer {

        public final String texture;
        public final DyeColor color;

        Layer(String texture, int color) {
            this.texture = texture;
            this.color = DyeColor.byDyeDamage(color);
        }
    }

    public static boolean isBanner(ItemStack stack) {
        if (Stacks.empty(stack)) return false;
        String name = String.valueOf(Item.itemRegistry.getNameForObject(stack.getItem()));
        return "etfuturum:banner".equals(name) || "minecraft:banner".equals(name);
    }

    public static List<Layer> parse(ItemStack stack) {
        if (!isBanner(stack)) return Collections.emptyList();
        List<Layer> layers = new ArrayList<>();
        NBTTagCompound nbt = Stacks.sub(stack, "BlockEntityTag");
        layers
            .add(new Layer("base", nbt != null && nbt.hasKey("Base") ? nbt.getInteger("Base") : stack.getItemDamage()));
        if (nbt != null) {
            NBTTagList patterns = nbt.getTagList("Patterns", 10);
            for (int i = 0; i < Math.min(64, patterns.tagCount()); i++) {
                NBTTagCompound pattern = patterns.getCompoundTagAt(i);
                String texture = PATTERNS.get(pattern.getString("Pattern"));
                if (texture != null) layers.add(new Layer(texture, pattern.getInteger("Color")));
            }
        }
        return layers;
    }
}
