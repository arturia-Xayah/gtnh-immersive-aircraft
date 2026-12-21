package immersive_aircraft.backport;

/** Version-neutral arithmetic used by the original flight equations. */
public final class MathHelper {

    public static float sin(float x) {
        return net.minecraft.util.MathHelper.sin(x);
    }

    public static float cos(float x) {
        return net.minecraft.util.MathHelper.cos(x);
    }

    public static float sqrt(double x) {
        return (float) Math.sqrt(x);
    }

    public static double atan2(double y, double x) {
        return Math.atan2(y, x);
    }

    public static float clamp(float x, float min, float max) {
        return Math.max(min, Math.min(max, x));
    }

    public static double clamp(double x, double min, double max) {
        return Math.max(min, Math.min(max, x));
    }

    public static int clamp(int x, int min, int max) {
        return Math.max(min, Math.min(max, x));
    }

    public static float wrapDegrees(float x) {
        return net.minecraft.util.MathHelper.wrapAngleTo180_float(x);
    }

    public static double wrapDegrees(double x) {
        return net.minecraft.util.MathHelper.wrapAngleTo180_double(x);
    }
}
