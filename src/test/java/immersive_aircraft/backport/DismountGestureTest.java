package immersive_aircraft.backport;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DismountGestureTest {

    @Test
    public void groundAndAirApplyToEveryVehicleIdentity() {
        DismountGesture gesture = new DismountGesture();
        for (int i = 0; i < 7; i++) {
            Object vehicle = new Object();
            assertTrue(gesture.press(vehicle, true, 100));
            assertFalse(gesture.press(vehicle, false, 101));
            assertTrue(gesture.press(vehicle, false, 120));
            assertFalse(gesture.press(vehicle, false, 121));
            assertFalse(gesture.press(vehicle, false, 141));
            assertTrue(gesture.press(vehicle, false, 142));
        }
    }

    @Test
    public void switchingFocusAndTickResetCannotReuseOldPress() {
        DismountGesture gesture = new DismountGesture();
        Object a = new Object(), b = new Object();
        assertFalse(gesture.press(a, false, 50));
        assertFalse(gesture.press(b, false, 51));
        gesture.reset();
        assertFalse(gesture.press(b, false, 52));
        assertFalse(gesture.press(b, false, 0));
        assertTrue(gesture.press(b, false, 1));
    }
}
