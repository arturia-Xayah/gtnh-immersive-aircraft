package immersive_aircraft.backport;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ControlLatchTest {

    @Test
    public void boardingDoesNotInheritHeldThrottle() {
        ControlLatch latch = new ControlLatch();
        Object plane = new Object();
        assertFalse(latch.update(plane, true, 0, 1, 0));
        assertFalse(latch.update(plane, true, 0, 1, 0));
        assertTrue(latch.update(plane, true, 0, 0, 0));
        assertTrue(latch.update(plane, true, 0, 1, 0));
        assertFalse(latch.update(new Object(), true, 0, 1, 0));
    }

    @Test
    public void focusLossAndDismountRequireNeutralAgain() {
        ControlLatch latch = new ControlLatch();
        Object plane = new Object();
        assertTrue(latch.update(plane, true, 0, 0, 0));
        assertFalse(latch.update(plane, false, 0, 0, 0));
        assertFalse(latch.update(plane, true, 1, 0, 0));
        assertTrue(latch.update(plane, true, 0, 0, 0));
        assertFalse(latch.update(null, true, 0, 0, 0));
        assertFalse(latch.update(plane, true, 0, 0, 1));
    }
}
