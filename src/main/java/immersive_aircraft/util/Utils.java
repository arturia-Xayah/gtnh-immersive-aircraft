package immersive_aircraft.util;

import java.util.List;

import net.minecraft.item.ItemStack;

import immersive_aircraft.backport.BannerData;

public class Utils {

    public static double cosNoise(double time) {
        return cosNoise(time, 5);
    }

    // 1.12.2 MathHelper has no lerp
    public static float lerp(float delta, float start, float end) {
        return start + delta * (end - start);
    }

    public static double cosNoise(double time, int layers) {
        double value = 0.0f;
        for (int i = 0; i < layers; i++) {
            value += Math.cos(time);
            time *= 1.3;
        }
        return value;
    }

    public static List<BannerData.Layer> parseBannerItem(ItemStack banner) {
        return BannerData.parse(banner);
    }
}
