package immersive_aircraft.backport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class VectorTest {

    @Test
    public void hudVectorsCompareByValue() {
        Vec3d a = new Vec3d(1, 2, 3), b = new Vec3d(1, 2, 3);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, a.add(0, 0, 0.01));
        assertEquals(Vec3d.ZERO, a.add(a.reverse()));
        assertEquals(
            1,
            a.normalize()
                .length(),
            1e-10);
    }
}
