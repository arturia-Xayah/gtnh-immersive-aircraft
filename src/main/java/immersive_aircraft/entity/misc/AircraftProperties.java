package immersive_aircraft.entity.misc;

import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.item.upgrade.AircraftStat;

public class AircraftProperties {

    private final InventoryVehicleEntity vehicle;

    public AircraftProperties(InventoryVehicleEntity vehicle) {
        this.vehicle = vehicle;
    }

    public float get(AircraftStat stat) {
        return immersive_aircraft.resources.AircraftData.of(vehicle).properties
            .getOrDefault(stat.key, stat.defaultValue) * vehicle.getTotalUpgrade(stat);
    }

    public float getAdditive(AircraftStat stat) {
        return immersive_aircraft.resources.AircraftData.of(vehicle).properties
            .getOrDefault(stat.key, stat.defaultValue) + vehicle.getTotalUpgrade(stat) - 1;
    }

    public float getYawSpeed() {
        return get(AircraftStat.YAW_SPEED);
    }

    // Speed of rotation

    public float getPitchSpeed() {
        return get(AircraftStat.PITCH_SPEED);
    }

    // Speed of up and down movement

    public float getEngineSpeed() {
        return get(AircraftStat.ENGINE_SPEED);
    }

    public float getGlideFactor() {
        return get(AircraftStat.GLIDE_FACTOR);
    }

    public float getDriftDrag() {
        return immersive_aircraft.resources.AircraftData.of(vehicle).properties.getOrDefault("driftDrag", 0.01f);
    }

    // How much energy is lost by drift drag

    public float getLift() {
        return get(AircraftStat.LIFT);
    }

    // How strong the existing velocity can be transformed into the new direction

    public float getVerticalSpeed() {
        return get(AircraftStat.VERTICAL_SPEED);
    }

    public float getWindSensitivity() {
        return get(AircraftStat.WIND);
    }

    public float getRollFactor() {
        return get(AircraftStat.ROLL_FACTOR);
    }

    public float getGroundPitch() {
        return get(AircraftStat.GROUND_PITCH);
    }

    public float getMass() {
        return get(AircraftStat.MASS);
    }

}
