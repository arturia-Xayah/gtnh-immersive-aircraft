package immersive_aircraft.backport;

import static org.junit.Assert.*;

import org.junit.Test;

import immersive_aircraft.entity.bullet.BulletEntity;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class BulletTest {

    @Test
    public void spawnKeepsFullVelocityAndOfficialRenderRange() {
        BulletEntity server = new BulletEntity(null), client = new BulletEntity(null);
        server.motionX = 4.75;
        server.motionY = 0.1875;
        server.motionZ = -0.375;
        ByteBuf buffer = Unpooled.buffer();
        try {
            server.writeSpawnData(buffer);
            client.readSpawnData(buffer);
            assertEquals(0, buffer.readableBytes());
            assertEquals(server.motionX, client.motionX, 0);
            assertEquals(server.motionY, client.motionY, 0);
            assertEquals(server.motionZ, client.motionZ, 0);
            assertTrue(client.isInRangeToRenderDist(79 * 79));
            assertFalse(client.isInRangeToRenderDist(80 * 80));
        } finally {
            buffer.release();
        }
    }
}
