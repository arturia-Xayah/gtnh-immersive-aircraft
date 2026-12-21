package immersive_aircraft.item.upgrade;

/** Official property keys/defaults, with a Legacy strength alias. */
public enum AircraftStat {

    ENGINE_SPEED("engineSpeed", true, 0f),
    VERTICAL_SPEED("verticalSpeed", true, 0f),
    YAW_SPEED("yawSpeed", true, 0f),
    PITCH_SPEED("pitchSpeed", true, 0f),
    PUSH_SPEED("pushSpeed", true, 0f),
    BRAKE_FACTOR("brakeFactor", true, 0.95f),
    ACCELERATION("acceleration", true, 1.0f),
    DURABILITY("durability", true, 1.0f),
    FIRE_RESISTANCE("fireResistance", true, 0.0f),
    FUEL("fuel", false, 1.0f),
    FRICTION("friction", false, 0.015f),
    GLIDE_FACTOR("glideFactor", true, 0f),
    LIFT("lift", true, 0f),
    ROLL_FACTOR("rollFactor", true, 0f),
    GROUND_PITCH("groundPitch", true, 0f),
    STABILIZER("stabilizer", true, 0.0f),
    WIND("wind", false, 0f),
    MASS("mass", false, 1.0f),
    HUD("hud", false, -1.0f),
    DIALS("dials", false, -1.0f),
    GROUND_FRICTION("groundFriction", false, 0.95f),
    WATER_FRICTION("waterFriction", false, 0.9f),
    LAVA_FRICTION("lavaFriction", false, 0.7f),
    ROTATION_DECAY("rotationDecay", false, 0.97f),
    HORIZONTAL_DECAY("horizontalDecay", false, 0.97f),
    VERTICAL_DECAY("verticalDecay", false, 0.97f),
    STRENGTH("engineSpeed", true, 0f);

    public final String key;
    public final float defaultValue;
    private final boolean positive;

    AircraftStat(String key, boolean positive, float value) {
        this.key = key;
        this.positive = positive;
        this.defaultValue = value;
    }

    public boolean isPositive() {
        return positive;
    }

    public static AircraftStat fromKey(String key) {
        for (AircraftStat stat : values()) if (stat.key.equals(key)) return stat;
        throw new IllegalArgumentException("Unknown aircraft stat: " + key);
    }
}
