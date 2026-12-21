package immersive_aircraft.entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.world.World;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Vec3f;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.misc.AircraftProperties;
import immersive_aircraft.entity.misc.Trail;
import immersive_aircraft.entity.misc.TrailDescriptor;
import immersive_aircraft.item.upgrade.AircraftStat;
import immersive_aircraft.resources.AircraftData;
import immersive_aircraft.util.Utils;

/**
 * Abstract aircraft, which performs basic physics
 */
public abstract class AircraftEntity extends InventoryVehicleEntity {

    @Override
    protected float getFireResistance() {
        return getProperties().getAdditive(AircraftStat.FIRE_RESISTANCE);
    }

    private double lastY;
    public float inWaterLevel;

    public AircraftEntity(World worldObj) {
        super(worldObj);
    }

    private List<Trail> trails = Collections.emptyList();
    private AircraftData trailData;

    public List<Trail> getTrails() {
        AircraftData data = AircraftData.of(this);
        if (trailData != data) {
            trailData = data;
            trails = new ArrayList<>();
            for (TrailDescriptor descriptor : data.trails) trails.add(new Trail(descriptor.length, descriptor.gray));
        }
        return trails;
    }

    private void recordTrails() {
        List<Trail> active = getTrails();
        for (int i = 0; i < active.size(); i++) {
            TrailDescriptor trail = trailData.trails.get(i);
            Matrix4f transform = getVehicleTransform();
            transform.multiplyByTranslation(trail.x, trail.y, trail.z);
            if (this instanceof EngineAircraft && trail.rotate != 0) transform.multiply(
                Vec3f.POSITIVE_Z
                    .getDegreesQuaternion(((EngineAircraft) this).engineRotation.getSmooth() * trail.rotate));
            float width = 1;
            if (this instanceof BiplaneEntity) width = (float) (Math.sqrt(getVelocity().length())
                * (0.5f - pressingInterpolatedX.getSmooth() * trail.x * 0.025f) - 0.25f);
            else if (this instanceof BambooHopperEntity)
                width = (float) (((EngineAircraft) this).getEnginePower() * getVelocity().length());
            else if (this instanceof AirshipEntity) width = (float) (getVelocity().length() - 0.05f);
            active.get(i)
                .add(
                    transformPosition(transform, -trail.size, 0, 0),
                    transformPosition(transform, trail.size, 0, 0),
                    isWithinParticleRange() ? Math.max(0, Math.min(1, width)) : 0);
        }
    }

    public abstract AircraftProperties getProperties();

    final List<List<Vec3d>> PASSENGER_POSITIONS = Collections
        .singletonList(Collections.singletonList(new Vec3d(0.0f, 0.0f, 0.0f)));

    protected List<List<Vec3d>> getPassengerPositions() {
        return immersive_aircraft.resources.AircraftData.of(this).passengers;
    }

    @Override
    public void onUpdate() {
        inWaterLevel = Math.max(0, Math.min(1, inWaterLevel + (inWater ? 0.05f : -0.05f)));
        if (worldObj.isRemote) recordTrails();
        // rolling interpolation
        prevRoll = roll;
        if (isLogicalSideForUpdatingMovement() && onGround) {
            roll *= 0.9;
        } else if (isLogicalSideForUpdatingMovement()) {
            roll = -pressingInterpolatedX.getSmooth() * getProperties().getRollFactor() * (1 - inWaterLevel);
        }

        if (Double.isNaN(getVelocity().x) || Double.isNaN(getVelocity().y) || Double.isNaN(getVelocity().z)) {
            setMotion(0, 0, 0);
        }

        super.onUpdate();
    }

    protected float getLiftFactor(Vec3d direction) {
        return getProperties().getLift();
    }

    protected double getGlideAcceleration(Vec3d direction, double diff) {
        return diff * getProperties().getGlideFactor() * (1 - Math.abs(direction.y));
    }

    protected void convertPower(Vec3d direction) {
        Vec3d velocity = getVelocity();
        double drag = Math.abs(direction.dotProduct(velocity.normalize()));
        setVelocity(
            (velocity.normalize()
                .scale((1.0 - getLiftFactor(direction)))).add(direction.scale(getLiftFactor(direction)))
                    .scale(
                        velocity.length() * (drag * getProperties().get(AircraftStat.FRICTION)
                            + (1.0 - getProperties().get(AircraftStat.FRICTION)))));
    }

    protected float getHorizontalVelocityDelay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.HORIZONTAL_DECAY);
    }

    protected float getVerticalVelocityDelay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.VERTICAL_DECAY);
    }

    // Considers gravity and upgrades to modify decay
    protected float falloffGroundVelocityDecay(float original) {
        float gravity = Math.min(1.0f, Math.max(0.0f, getGravity() / (-0.04f)));
        float acceleration = this instanceof BiplaneEntity ? getProperties().get(AircraftStat.ACCELERATION)
            : getTotalUpgrade(AircraftStat.ACCELERATION);
        float upgrade = Math.min(1.0f, acceleration * 0.5f);
        return (original * gravity + (1.0f - gravity)) * (1.0f - upgrade) + upgrade;
    }

    protected float getGroundVelocityDecay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.GROUND_FRICTION);
    }

    protected float getRotationDecay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.ROTATION_DECAY);
    }

    private void applyLift(boolean biplane) {
        // get direction
        Vec3d direction = getDirection();

        // glide
        double diff = biplane ? (float) (lastY - getY()) : lastY - getY();
        if (lastY != 0.0 && getProperties().getGlideFactor() > 0) {
            setVelocity(getVelocity().add(direction.scale(getGlideAcceleration(direction, diff))));
        }
        lastY = biplane ? (float) getY() : getY();

        // convert power
        convertPower(direction);
    }

    @Override
    protected void updateVelocity() {
        // The biplane evaluates both gravity and ground friction using the velocity after lift.
        boolean biplane = this instanceof BiplaneEntity;
        if (biplane) applyLift(true);
        float decay = 1.0f - getProperties().get(AircraftStat.FRICTION);
        float gravity = getGravity();
        if (handleLavaMovement()) {
            gravity *= 0.125f;
            decay = getProperties().get(AircraftStat.LAVA_FRICTION);
        } else if (inWater) {
            gravity *= 0.25f;
            decay = getProperties().get(AircraftStat.WATER_FRICTION);
        } else if (onGround) {
            if (isBeingRidden()) {
                decay = falloffGroundVelocityDecay(getGroundVelocityDecay());
            } else {
                decay = 0.75f;
            }
        }

        if (!biplane) applyLift(false);

        Vec3d velocity = getVelocity();
        setMotion(
            velocity.x * decay * getHorizontalVelocityDelay(),
            velocity.y * decay * getVerticalVelocityDelay() + gravity,
            velocity.z * decay * getHorizontalVelocityDelay());
        pressingInterpolatedX.decay(0.0f, 1.0f - decay * getRotationDecay());
        pressingInterpolatedZ.decay(0.0f, 1.0f - decay * getRotationDecay());

        // wind
        if (onGround)
            setPitch((getPitch() + getProperties().getGroundPitch()) * 0.9f - getProperties().getGroundPitch());
        else if (!inWater) {
            Vec3f effect = getWindEffect();
            setPitch(getPitch() + effect.getX());
            setYaw(getYaw() + effect.getZ());

            float offsetStrength = 0.005f;
            setVelocity(getVelocity().add(effect.getX() * offsetStrength, 0.0f, effect.getZ() * offsetStrength));
        }
    }

    public void chill() {
        lastY = 0.0;
    }

    public float getWindStrength() {
        float sensitivity = getProperties().getWindSensitivity();
        float thundering = worldObj.getWeightedThunderStrength(0.0f);
        float raining = worldObj.getRainStrength(0.0f);
        // The 1.21.1 aircraft calculation weights the rain level with the thunder coefficient.
        if (this instanceof BiplaneEntity) {
            float level = thundering;
            thundering = raining;
            raining = level;
        }
        float weather = (float) ((Config.getInstance().windClearWeather + getVelocity().length())
            + thundering * Config.getInstance().windThunderWeather
            + raining * Config.getInstance().windRainWeather);
        return weather * sensitivity;
    }

    public Vec3f getWindEffect() {
        float wind = getWindStrength();
        int age = isLocalBiplanePilot() ? ((BiplaneEntity) this).flight.windAge() : ticksExisted;
        float nx = (float) (Utils.cosNoise(age / 20.0 / getProperties().getMass()) * wind);
        float nz = (float) (Utils.cosNoise(age / 21.0 / getProperties().getMass()) * wind);
        return new Vec3f(nx, 0.0f, nz);
    }
}
