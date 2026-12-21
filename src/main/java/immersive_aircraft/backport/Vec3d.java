package immersive_aircraft.backport;

import net.minecraft.util.Vec3;

/** Immutable-operation vector adapter; inherited coordinates allow native ray traces. */
public final class Vec3d extends Vec3 {

    public final double x, y, z;
    public static final Vec3d ZERO = new Vec3d(0, 0, 0);

    public Vec3d(double x, double y, double z) {
        super(x, y, z);
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vec3d(Vec3 v) {
        this(v.xCoord, v.yCoord, v.zCoord);
    }

    public Vec3d add(double x, double y, double z) {
        return new Vec3d(this.x + x, this.y + y, this.z + z);
    }

    public Vec3d add(Vec3 v) {
        return add(v.xCoord, v.yCoord, v.zCoord);
    }

    public Vec3d subtract(Vec3 v) {
        return add(-v.xCoord, -v.yCoord, -v.zCoord);
    }

    public Vec3d scale(double f) {
        return new Vec3d(x * f, y * f, z * f);
    }

    public Vec3d normalize() {
        double len = length();
        return len < 1e-8 ? ZERO : scale(1 / len);
    }

    public double length() {
        return Math.sqrt(lengthSquared());
    }

    public double lengthSquared() {
        return x * x + y * y + z * z;
    }

    public double squareDistanceTo(Vec3 v) {
        double a = x - v.xCoord, b = y - v.yCoord, c = z - v.zCoord;
        return a * a + b * b + c * c;
    }

    public Vec3d crossProduct(Vec3 v) {
        return new Vec3d(y * v.zCoord - z * v.yCoord, z * v.xCoord - x * v.zCoord, x * v.yCoord - y * v.xCoord);
    }

    public Vec3d rotateYaw(float a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3d(x * c + z * s, y, z * c - x * s);
    }

    public Vec3d rotatePitch(float a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new Vec3d(x, y * c + z * s, z * c - y * s);
    }

    public Vec3d reverse() {
        return scale(-1);
    }

    public double dot(Vec3d other) {
        return dotProduct(other);
    }

    public Vec3d zRot(float angle) {
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3d(x * c + y * s, y * c - x * s, z);
    }

    public static Vec3d directionFromRotation(float pitch, float yaw) {
        double p = Math.toRadians(pitch), y = Math.toRadians(yaw);
        return new Vec3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof Vec3d)) return false;
        Vec3d v = (Vec3d) other;
        return Double.compare(x, v.x) == 0 && Double.compare(y, v.y) == 0 && Double.compare(z, v.z) == 0;
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(x, y, z);
    }
}
