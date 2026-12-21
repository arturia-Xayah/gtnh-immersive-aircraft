package immersive_aircraft.backport;

/** Ignore only keys held on entry. Braking is always available, even while accelerating. */
public final class AircraftInput {

    public static final int LEFT = 1, RIGHT = 2, UP = 4, PUSH = 8, PULL = 16, DOWN = 32;
    private int blocked;
    private boolean entering = true;

    public void reset() {
        entering = true;
    }

    public int sample(boolean left, boolean right, boolean up, boolean push, boolean pull, boolean down) {
        int held = (left ? LEFT : 0) | (right ? RIGHT : 0)
            | (up ? UP : 0)
            | (push ? PUSH : 0)
            | (pull ? PULL : 0)
            | (down ? DOWN : 0);
        blocked = entering ? held : blocked & held;
        entering = false;
        return held & ~blocked;
    }
}
