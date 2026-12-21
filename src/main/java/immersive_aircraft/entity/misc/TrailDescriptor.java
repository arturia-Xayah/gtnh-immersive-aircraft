package immersive_aircraft.entity.misc;

import com.google.gson.JsonObject;

import immersive_aircraft.resources.AircraftData;

/** Official trail data, expressed without Java records for Minecraft 1.7.10. */
public final class TrailDescriptor {

    public final float x, y, z, size, rotate, gray;
    public final int length;

    public TrailDescriptor(JsonObject json) {
        x = AircraftData.number(json, "x", 0);
        y = AircraftData.number(json, "y", 0);
        z = AircraftData.number(json, "z", 0);
        size = AircraftData.number(json, "size", 0);
        rotate = AircraftData.number(json, "rotate", 0);
        gray = AircraftData.number(json, "gray", 0);
        length = (int) AircraftData.number(json, "length", 0);
        if (length < 2 || length > 4096) throw new IllegalArgumentException("Invalid aircraft trail length: " + length);
    }
}
