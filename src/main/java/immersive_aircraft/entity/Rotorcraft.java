package immersive_aircraft.entity;

import net.minecraft.world.World;

import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.backport.Vec3d;

abstract public class Rotorcraft extends EngineAircraft {

    public Rotorcraft(World worldObj) {
        super(worldObj);
    }

    @Override
    public Vec3d getDirection() {
        return new Vec3d(
            MathHelper.sin(-getYaw() * ((float) Math.PI / 180)),
            0.0,
            MathHelper.cos(getYaw() * ((float) Math.PI / 180))).normalize();
    }

    @Override
    protected void convertPower(Vec3d direction) {
        Vec3d velocity = new Vec3d(getVelocity().x, 0.0f, getVelocity().z);
        double drag = Math.abs(direction.dotProduct(velocity.normalize()));
        Vec3d newVelocity = (velocity.normalize()
            .scale((1.0 - getProperties().getLift()))).add(direction.scale(getProperties().getLift()))
                .scale(
                    velocity.length()
                        * (drag * getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FRICTION)
                            + (1.0 - getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FRICTION))));
        setMotion(newVelocity.x, getVelocity().y, newVelocity.z);
    }
}
