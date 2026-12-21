package immersive_aircraft.backport;

/** Boarding/focus changes require neutral controls before held flight keys can take effect. */
public final class ControlLatch {

    private Object vehicle;
    private boolean armed;

    public boolean update(Object current, boolean focused, float x, float y, float z) {
        return update(current, focused, x == 0 && y == 0 && z == 0);
    }

    public boolean update(Object current, boolean focused, boolean released) {
        if (vehicle != current || !focused || current == null) armed = false;
        vehicle = current;
        if (current != null && focused && released) armed = true;
        return armed;
    }
}
