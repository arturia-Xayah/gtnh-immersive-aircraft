package immersive_aircraft.entity;

import net.minecraft.world.World;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.entity.misc.AircraftProperties;

/**
 * Implements airplane like physics properties and accelerated towards
 */
public abstract class AirplaneEntity extends EngineAircraft {

    private final AircraftProperties properties = new AircraftProperties(this);

    public AirplaneEntity(World worldObj) {
        super(worldObj);
    }

    @Override
    public boolean useAirplaneControls() {
        return true;
    }

    @Override
    public AircraftProperties getProperties() {
        return properties;
    }

    @Override
    protected float getGroundVelocityDecay() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.GROUND_FRICTION);
    }

    @Override
    protected float getGravity() {
        Vec3d direction = getDirection();
        return (float) (1 - getLiftEfficiency(direction, 1 - Math.abs(direction.y))) * super.getGravity();
    }

    private double getLiftEfficiency(Vec3d direction, double factor) {
        Vec3d velocity = getVelocity();
        double forward = Math.max(0, direction.dotProduct(velocity));
        double alignment = Math.max(0, Math.min(1, direction.dotProduct(velocity.normalize())));
        return Math.min(1, forward * getProperties().getLift() * 10 * factor) * alignment;
    }

    @Override
    protected float getLiftFactor(Vec3d direction) {
        return (float) (super.getLiftFactor(direction) * getLiftEfficiency(direction, 1));
    }

    @Override
    protected double getGlideAcceleration(Vec3d direction, double diff) {
        double limit = Math.max(0, -getGravity()) * Math.abs(direction.y);
        return Math.max(-limit, Math.min(limit, super.getGlideAcceleration(direction, diff)));
    }

    protected float getBrakeFactor() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.BRAKE_FACTOR);
    }

    @Override
    protected void updateController() {
        if (!isBeingRidden()) {
            return;
        }

        super.updateController();

        // engine control
        if (movementY != 0) {
            setEngineTarget(Math.max(0.0f, Math.min(1.0f, getEngineTarget() + 0.1f * movementY)));
            if (movementY < 0) {
                float brake = this instanceof BiplaneEntity ? -movementY : 1;
                setVelocity(getVelocity().scale(1 + brake * (getBrakeFactor() - 1)));
            }
        }

        // get direction
        Vec3d direction = getDirection();

        // speed
        float engineSpeed = properties.getEngineSpeed();
        float thrust = (float) (Math.pow(getEnginePower(), 2) * engineSpeed * 1.25f);
        float maxSpeed = engineSpeed * 500;
        if (maxSpeed > 0) {
            double forwardSpeed = Math.max(0, getVelocity().dotProduct(direction)) * 20;
            double limiter = Math.max(0, Math.min(1, (1 - forwardSpeed / maxSpeed) / 0.25));
            if (this instanceof BiplaneEntity) thrust *= (float) limiter;
            else thrust *= limiter;
        }
        if (onGround) thrust *= 0.75f;
        if (onGround && getEngineTarget() < 1)
            thrust = getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.PUSH_SPEED)
                / (1 + (float) getVelocity().length() * 5)
                * pressingInterpolatedZ.getSmooth()
                * (1 - getEnginePower());

        // accelerate
        // The modern direction vector is multiplied in float precision before conversion to a velocity.
        if (this instanceof BiplaneEntity) {
            setVelocity(
                getVelocity()
                    .add((float) direction.x * thrust, (float) direction.y * thrust, (float) direction.z * thrust));
        } else setVelocity(getVelocity().add(direction.scale(thrust)));
    }
}
