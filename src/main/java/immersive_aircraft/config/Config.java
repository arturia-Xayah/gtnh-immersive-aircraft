package immersive_aircraft.config;

import java.util.HashMap;
import java.util.Map;

import immersive_aircraft.Main;

/**
 * Runtime mirror of the Forge annotation config ({@link ForgeConfig}). Call sites keep
 * using {@link #getInstance()}; {@link #sync()} copies the @Config statics over and is
 * called once during preInit and on every config change (see {@link ConfigEventHandler}).
 */
public final class Config {

    private static final Config INSTANCE = new Config();
    private static com.google.gson.JsonObject serverValues;

    public static void clearServer() {
        serverValues = null;
    }

    public static void applyServer(com.google.gson.JsonObject json) {
        serverValues = json;
        java.util.Set<String> local = new java.util.HashSet<>(
            java.util.Arrays.asList(
                "separateCamera",
                "useThirdPersonByDefault",
                "enableTrails",
                "enableAnimatedSails",
                "renderDistance",
                "useCustomKeybindSystem",
                "healthBarRow",
                "showHotbarEngineGauge"));
        for (java.lang.reflect.Field field : Config.class.getFields()) {
            if (local.contains(field.getName()) || !json.has(field.getName())) continue;
            try {
                com.google.gson.JsonElement value = json.get(field.getName());
                if (field.getType() == boolean.class) field.setBoolean(INSTANCE, value.getAsBoolean());
                else if (field.getType() == int.class) field.setInt(INSTANCE, value.getAsInt());
                else if (field.getType() == float.class) field.setFloat(INSTANCE, value.getAsFloat());
                else if (field.getType() == Map.class)
                    field.set(INSTANCE, new com.google.gson.Gson().fromJson(value, field.getGenericType()));
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
        if (json.has("fuelList")) {
            INSTANCE.fuelList.clear();
            for (Map.Entry<String, com.google.gson.JsonElement> value : json.getAsJsonObject("fuelList")
                .entrySet())
                INSTANCE.fuelList.put(
                    value.getKey(),
                    value.getValue()
                        .getAsInt());
        }
    }

    public static Config getInstance() {
        return INSTANCE;
    }

    public boolean showHotbarEngineGauge = true;
    public boolean weaponsAreDestructive = false;
    public boolean defaultCanEnter = true;
    public float rotaryCannonDamage = 5.0f;
    public float heavyCrossBowVelocity = 3.0f;
    public float collisionDamageMultiplier = 40.0f;

    public boolean separateCamera = true;

    public boolean useThirdPersonByDefault = true;

    public boolean enableTrails = true;

    public boolean enableAnimatedSails = true;

    public float renderDistance = 192.0f;

    public float fuelConsumption = 1.0f;

    public float windClearWeather = 1.0f;

    public float windRainWeather = 3.0f;

    public float windThunderWeather = 3.0f;

    public boolean collisionDamage = true;

    public int damagePerHealthPoint = 30;
    public float repairSpeed = 0.025f;
    public float repairExhaustion = 0.5f;
    public boolean requireShiftForRepair = false;
    public int regenerateHealthEveryNTicks = 0;
    public int healthBarRow = 0;
    public boolean enableCrashExplosion = true;
    public boolean enableCrashBlockDestruction = false;
    public boolean enableCrashFire = false;
    public float crashExplosionRadius = 2.0f;
    public boolean enableDropsForNonPlayer = true;
    public boolean dropAircraft = true;
    public boolean dropInventory = true;
    public boolean dropUpgrades = false;

    public boolean burnFuelInCreative = false;

    public boolean acceptVanillaFuel = true;

    public boolean useCustomKeybindSystem = true;

    public float crashDamage = 2.0f;

    public boolean preventKillThroughCrash = true;

    public Map<String, Integer> fluidFuelList = new HashMap<>();
    public Map<String, Integer> gunpowderAmmunition = new HashMap<>(
        java.util.Collections.singletonMap("minecraft:gunpowder", 100));
    public Map<String, Integer> arrowAmmunition = new HashMap<>();
    public Map<String, Integer> bombBayAmmunition = new HashMap<>(
        java.util.Collections.singletonMap("minecraft:tnt", 100));
    public Map<String, String> bombBayEntity = new HashMap<>(
        java.util.Collections.singletonMap("minecraft:egg", "Chicken"));
    public Map<String, Boolean> validDimensions = new HashMap<>();
    public Map<String, Boolean> canEnter = new HashMap<>();
    {
        arrowAmmunition.put("minecraft:arrow", 100);
        arrowAmmunition.put("etfuturum:tipped_arrow", 100);
        canEnter.put("minecraft:player", false);
        canEnter.put("#immersive_aircraft:water_animals", false);
    }
    public Map<String, Integer> fuelList = new HashMap<>();

    /**
     * Copy the Forge @Config statics into this singleton and parse the fuel list.
     */
    public static void sync() {
        Config c = INSTANCE;
        c.showHotbarEngineGauge = ForgeConfig.showHotbarEngineGauge;
        c.weaponsAreDestructive = ForgeConfig.weaponsAreDestructive;
        c.defaultCanEnter = ForgeConfig.defaultCanEnter;
        c.rotaryCannonDamage = ForgeConfig.rotaryCannonDamage;
        c.heavyCrossBowVelocity = ForgeConfig.heavyCrossBowVelocity;
        c.collisionDamageMultiplier = ForgeConfig.collisionDamageMultiplier;

        c.separateCamera = ForgeConfig.separateCamera;
        c.useThirdPersonByDefault = ForgeConfig.useThirdPersonByDefault;
        c.enableTrails = ForgeConfig.enableTrails;
        c.enableAnimatedSails = ForgeConfig.enableAnimatedSails;
        c.renderDistance = ForgeConfig.renderDistance;
        c.fuelConsumption = ForgeConfig.fuelConsumption;
        c.windClearWeather = ForgeConfig.windClearWeather;
        c.windRainWeather = ForgeConfig.windRainWeather;
        c.windThunderWeather = ForgeConfig.windThunderWeather;
        c.collisionDamage = ForgeConfig.collisionDamage;
        c.damagePerHealthPoint = ForgeConfig.damagePerHealthPoint;
        c.repairSpeed = ForgeConfig.repairSpeed;
        c.repairExhaustion = ForgeConfig.repairExhaustion;
        c.requireShiftForRepair = ForgeConfig.requireShiftForRepair;
        c.regenerateHealthEveryNTicks = ForgeConfig.regenerateHealthEveryNTicks;
        c.healthBarRow = ForgeConfig.healthBarRow;
        c.enableCrashExplosion = ForgeConfig.enableCrashExplosion;
        c.enableCrashBlockDestruction = ForgeConfig.enableCrashBlockDestruction;
        c.enableCrashFire = ForgeConfig.enableCrashFire;
        c.crashExplosionRadius = ForgeConfig.crashExplosionRadius;
        c.enableDropsForNonPlayer = ForgeConfig.enableDropsForNonPlayer;
        c.dropAircraft = ForgeConfig.dropAircraft;
        c.dropInventory = ForgeConfig.dropInventory;
        c.dropUpgrades = ForgeConfig.dropUpgrades;
        c.burnFuelInCreative = ForgeConfig.burnFuelInCreative;
        c.acceptVanillaFuel = ForgeConfig.acceptVanillaFuel;
        c.useCustomKeybindSystem = ForgeConfig.useCustomKeybindSystem;
        c.crashDamage = ForgeConfig.crashDamage;
        c.preventKillThroughCrash = ForgeConfig.preventKillThroughCrash;

        c.damagePerHealthPoint = Math.max(1, c.damagePerHealthPoint);
        c.repairSpeed = Float.isFinite(c.repairSpeed) ? Math.max(0, Math.min(1, c.repairSpeed)) : 0.025f;
        c.repairExhaustion = Float.isFinite(c.repairExhaustion) ? Math.max(0, c.repairExhaustion) : 0.5f;
        c.crashExplosionRadius = Float.isFinite(c.crashExplosionRadius) ? Math.max(0, c.crashExplosionRadius) : 2;
        c.fuelList.clear();
        for (String entry : ForgeConfig.fuel.fuelList) {
            int sep = entry.lastIndexOf('=');
            if (sep <= 0 || sep == entry.length() - 1) {
                Main.LOGGER.warn("Malformed fuel list entry (expected modid:itemid=ticks): {}", entry);
                continue;
            }
            try {
                c.fuelList.put(entry.substring(0, sep), Integer.parseInt(entry.substring(sep + 1)));
            } catch (NumberFormatException e) {
                Main.LOGGER.warn("Malformed fuel list entry (invalid burn time): {}", entry);
            }
        }
        if (ForgeConfig.file != null) ContentConfig.load(
            ForgeConfig.file.getConfigFile()
                .getParentFile());
        if (serverValues != null) applyServer(serverValues);

    }
}
