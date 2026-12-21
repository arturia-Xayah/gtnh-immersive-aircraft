package immersive_aircraft.backport;

/** Grounded single-press or two airborne presses on the same vehicle within one second. */
public final class DismountGesture {

    private Object vehicle;
    private int tick;

    public boolean press(Object current, boolean grounded, int now) {
        if (current == null) {
            reset();
            return false;
        }
        int elapsed = now - tick;
        if (grounded || vehicle == current && elapsed >= 0 && elapsed < 20) {
            reset();
            return true;
        }
        vehicle = current;
        tick = now;
        return false;
    }

    public void reset() {
        vehicle = null;
    }
}
