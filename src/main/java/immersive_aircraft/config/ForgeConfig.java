package immersive_aircraft.config;

/**
 * Forge annotation-driven config (run/config/immersive_aircraft.cfg), editable from the
 * in-game mod list via {@link ConfigGuiFactory}. Values are mirrored into the
 * {@link Config#getInstance()} singleton used by the rest of the mod — see {@link Config#sync()}.
 */

public class ForgeConfig {

    public static net.minecraftforge.common.config.Configuration file;

    public static void load(java.io.File path) {
        file = new net.minecraftforge.common.config.Configuration(path);
        file.load();
        sync();
    }

    public static void sync() {
        try {
            for (java.lang.reflect.Field f : ForgeConfig.class.getFields()) {
                if (f.getType() == boolean.class) f.setBoolean(
                    null,
                    file.get("general", f.getName(), f.getBoolean(null))
                        .getBoolean(f.getBoolean(null)));
                else if (f.getType() == int.class) f.setInt(
                    null,
                    file.get("general", f.getName(), f.getInt(null))
                        .getInt(f.getInt(null)));
                else if (f.getType() == float.class) f.setFloat(
                    null,
                    (float) file.get("general", f.getName(), f.getFloat(null))
                        .getDouble(f.getFloat(null)));
            }
            fuel.fuelList = file.get("fuel", "fuelList", fuel.fuelList)
                .getStringList();
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        if (file.hasChanged()) file.save();
    }

    public static boolean showHotbarEngineGauge = true;
    public static boolean weaponsAreDestructive = false;
    public static boolean defaultCanEnter = true;
    public static float rotaryCannonDamage = 5.0f;
    public static float heavyCrossBowVelocity = 3.0f;
    public static float collisionDamageMultiplier = 40.0f;

    public static boolean separateCamera = true;

    public static boolean useThirdPersonByDefault = true;

    public static boolean enableTrails = true;

    public static boolean enableAnimatedSails = true;

    public static float renderDistance = 192.0f;

    public static float fuelConsumption = 1.0f;

    public static float windClearWeather = 1.0f;

    public static float windRainWeather = 3.0f;

    public static float windThunderWeather = 3.0f;

    public static boolean collisionDamage = true;

    public static int damagePerHealthPoint = 30;
    public static float repairSpeed = 0.025f;
    public static float repairExhaustion = 0.5f;
    public static boolean requireShiftForRepair = false;
    public static int regenerateHealthEveryNTicks = 0;
    public static int healthBarRow = 0;
    public static boolean enableCrashExplosion = true;
    public static boolean enableCrashBlockDestruction = false;
    public static boolean enableCrashFire = false;
    public static float crashExplosionRadius = 2.0f;
    public static boolean enableDropsForNonPlayer = true;
    public static boolean dropAircraft = true;
    public static boolean dropInventory = true;
    public static boolean dropUpgrades = false;

    public static boolean burnFuelInCreative = false;

    public static boolean acceptVanillaFuel = true;

    public static boolean useCustomKeybindSystem = true;

    public static float crashDamage = 2.0f;

    public static boolean preventKillThroughCrash = true;

    public static Fuel fuel = new Fuel();

    public static class Fuel {

        public String[] fuelList = { "minecraft:blaze_powder=1200" };
    }
}
