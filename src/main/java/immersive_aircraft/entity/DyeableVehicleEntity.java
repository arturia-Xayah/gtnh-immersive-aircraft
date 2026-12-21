package immersive_aircraft.entity;

import net.minecraft.world.World;

/** Retained Legacy type name; all airships now share the official dye behavior. */
public abstract class DyeableVehicleEntity extends AirshipEntity {

    public DyeableVehicleEntity(World world) {
        super(world);
    }
}
