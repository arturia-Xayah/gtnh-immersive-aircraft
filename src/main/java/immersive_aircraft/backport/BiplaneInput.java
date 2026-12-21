package immersive_aircraft.backport;

/** Ignore only keys held on entry. Braking is always available, even while accelerating. */
public final class BiplaneInput {

    public static final int LEFT = 1, RIGHT = 2, UP = 4, PUSH = 8, PULL = 16;
    private int blocked;
    private boolean entering = true;

    /** Respond promptly to release/reversal while easing into sustained turns. */
    public static void steer(immersive_aircraft.util.InterpolatedFloat axis, float input) {
        axis.setSteps(input == 0 || input * axis.getSmooth() < 0 ? 1.75f : 3.5f);
        axis.update(input);
    }

    public void reset() {
        entering = true;
    }

    public int sample(boolean left, boolean right, boolean up, boolean push, boolean pull) {
        int held = (left ? LEFT : 0) | (right ? RIGHT : 0) | (up ? UP : 0) | (push ? PUSH : 0) | (pull ? PULL : 0);
        blocked = entering ? held : blocked & held;
        entering = false;
        return held & ~blocked;
    }
}
