package immersive_aircraft.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.Main;
import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.cobalt.network.NetworkHandler;
import immersive_aircraft.network.c2s.ControlMessage;

/**
 * Local vehicle authority for the 1.7 seat adapter. Only controls travel upstream.
 * The server runs the same step and acknowledges the pilot frame it actually simulated.
 */
public final class AircraftFlight {

    private final EngineAircraft plane;
    private static final int HEARTBEAT = 10;
    private static final int ACK_TIMEOUT = 40;
    private static final int HISTORY = 64;
    private final State[] frames = new State[HISTORY];
    private Entity seat, driver;
    private int lastReply, correctedThrough, windOffset, simulated;
    private State pending;
    private int frame, lastSent, accepted, acknowledged, correctionTicks;
    private float sentX, sentY, sentZ, lookYaw;
    private double dx, dy, dz;
    private float yawError, pitchError;
    float throttle;

    AircraftFlight(EngineAircraft plane) {
        this.plane = plane;
    }

    private void bind(Entity next) {
        seat = next;
        driver = next == null ? null : next.riddenByEntity;
        lastReply = correctedThrough = frame;
        pending = null;
        simulated = windOffset = 0;
        lastSent = accepted = acknowledged = correctionTicks = 0;
        java.util.Arrays.fill(frames, null);
    }

    private boolean mounted() {
        if (!plane.worldObj.isRemote || seat == null || seat.isDead) return false;
        EntityPlayer player = Main.proxy.getClientPlayer();
        return player != null && player == driver
            && player.ridingEntity == seat
            && plane.getControllingPassenger() == player;
    }

    public boolean local() {
        // Fall back to the tracker if the server stops confirming inputs.
        return mounted() && frame - lastReply <= ACK_TIMEOUT;
    }

    // The quadrotor follows the view, independent of the clamped head model.
    float viewYaw(Entity pilot) {
        return pilot == driver ? lookYaw : pilot.rotationYaw;
    }

    public void input(EntityPlayer player, float x, float y, float z) {
        if (player.ridingEntity == null || player != plane.getControllingPassenger()) return;
        if (seat != player.ridingEntity || player != driver) {
            bind(player.ridingEntity);
            plane.beginLocalFlight();
            throttle = plane.syncedThrottle();
        }
        plane.setInputs(x, y, z);
        ++frame;
        boolean followsView = plane instanceof QuadrocopterEntity;
        float yaw = followsView ? MathHelper.wrapDegrees(player.rotationYaw) : 0;
        if (lastSent == 0 || yaw != lookYaw
            || x != sentX
            || y != sentY
            || z != sentZ
            || frame - lastSent >= HEARTBEAT) {
            ControlMessage message = new ControlMessage(x, y, z, plane.getEntityId(), seat.getEntityId(), frame);
            lookYaw = yaw;
            if (followsView) message.withViewYaw(yaw);
            NetworkHandler.sendToServer(message);
            lastSent = frame;
            sentX = x;
            sentY = y;
            sentZ = z;
        }
    }

    public void accept(EntityPlayer player, int seatId, int sequence, float x, float y, float z, float yaw) {
        if (plane.worldObj.isRemote || player.ridingEntity == null
            || player.ridingEntity.getEntityId() != seatId
            || player != plane.getControllingPassenger()
            || !player.isEntityAlive()
            || sequence <= 0
            || !Float.isFinite(x)
            || !Float.isFinite(y)
            || !Float.isFinite(z)
            || !Float.isFinite(yaw)) return;
        if (seat != player.ridingEntity || player != driver) {
            bind(player.ridingEntity);
            plane.resetFlightAxes();
        }
        if (sequence <= accepted) return;
        accepted = sequence;
        lookYaw = MathHelper.wrapDegrees(yaw);
        plane.acceptInputs(player, x, y, z);
    }

    int windAge() {
        return plane.ticksExisted + windOffset;
    }

    void finishTick() {
        if (seat == null) return;
        Entity pilot = plane.getControllingPassenger();
        if (pilot == null || pilot != driver || pilot.ridingEntity != seat || seat.isDead) {
            bind(null);
            return;
        }
        if (plane.worldObj.isRemote) {
            if (local()) frames[frame & (HISTORY - 1)] = new State(plane, seat, frame);
            if (pending != null && pending.sequence <= frame) {
                State ready = pending;
                pending = null;
                reconcile(ready);
            }
        } else if (pilot instanceof EntityPlayerMP) {
            // A heartbeat can be early or late. Count actual physics steps from the first control
            // so varying packet latency alone cannot move the aircraft a full tick back and forth.
            if (simulated == 0 || (accepted > acknowledged && Math.abs((long) accepted - simulated - 1) > 4))
                simulated = accepted;
            else simulated++;
            if (accepted > acknowledged) {
                acknowledged = accepted;
                NetworkHandler.sendToPlayer(new State(plane, seat, simulated), (EntityPlayerMP) pilot);
            }
        }
    }

    private void reconcile(State actual) {
        if (!mounted() || actual.seatId != seat.getEntityId()
            || actual.sequence <= acknowledged
            || actual.sequence > frame + 5
            || frame - actual.sequence > ACK_TIMEOUT) return;
        State prior = frames[actual.sequence & (HISTORY - 1)];
        if (actual.sequence > frame
            || (actual.sequence == frame && local() && (prior == null || prior.sequence != frame))) {
            pending = actual;
            return;
        }
        boolean resume = !local();
        lastReply = frame;
        if (resume) {
            plane.beginLocalFlight();
            throttle = plane.syncedThrottle();
        }
        if (actual.sequence <= correctedThrough) return;
        if (!resume && (prior == null || prior.sequence != actual.sequence)) return;
        acknowledged = actual.sequence;
        if (resume) prior = new State(plane, seat, frame);
        // A client may load the aircraft long after the server spawned it.
        windOffset = actual.age - prior.age;
        dx = actual.x - prior.x;
        dy = actual.y - prior.y;
        dz = actual.z - prior.z;
        yawError = MathHelper.wrapDegrees(actual.yaw - prior.yaw);
        pitchError = MathHelper.wrapDegrees(actual.pitch - prior.pitch);
        // A delayed burst can contain multiple samples from before a correction.
        // Never apply the same error again to those samples.
        if (dx * dx + dy * dy + dz * dz < 1.0e-10 && Math.abs(pitchError) < 0.0001
            && Math.abs(yawError) < 0.0001
            && actual.throttle == prior.throttle
            && actual.vx == prior.vx
            && actual.vy == prior.vy
            && actual.vz == prior.vz) {
            correctionTicks = 0;
            return;
        }
        correctedThrough = frame;
        // Compare with the matching historical pose, never with the pilot's newer position.
        if (dx * dx + dy * dy + dz * dz > 16 || Math.abs(pitchError) > 60 || Math.abs(yawError) > 60) {
            plane.setPosition(actual.x, actual.y, actual.z);
            plane.setMotion(actual.vx, actual.vy, actual.vz);
            plane.setYaw(actual.yaw);
            plane.setPitch(actual.pitch);
            plane.roll = actual.roll;
            plane.onGround = actual.ground;
            throttle = actual.throttle;
            plane.chill();
            correctionTicks = 0;
            java.util.Arrays.fill(frames, null);
            return;
        }
        if (Math.abs(actual.throttle - prior.throttle) > 0.001f)
            throttle = MathHelper.clamp(throttle + actual.throttle - prior.throttle, 0, 1);
        plane.setMotion(
            plane.motionX + actual.vx - prior.vx,
            plane.motionY + actual.vy - prior.vy,
            plane.motionZ + actual.vz - prior.vz);
        correctionTicks = 5;
    }

    void move() {
        if (correctionTicks > 0) {
            double x = dx / correctionTicks, y = dy / correctionTicks, z = dz / correctionTicks;
            float yaw = yawError / correctionTicks, pitch = pitchError / correctionTicks;
            dx -= x;
            dy -= y;
            dz -= z;
            yawError -= yaw;
            pitchError -= pitch;
            --correctionTicks;
            plane.setYaw(plane.getYaw() + yaw);
            plane.setPitch(plane.getPitch() + pitch);
            plane.moveEntity(plane.motionX + x, plane.motionY + y, plane.motionZ + z);
        } else plane.moveEntity(plane.motionX, plane.motionY, plane.motionZ);
    }

    /** Sent to the pilot only. Observers use the normal entity tracker. */
    public static final class State extends Message {

        private int planeId, seatId, sequence, age;
        private double x, y, z, vx, vy, vz;
        private float yaw, pitch, roll, throttle;
        private boolean ground;

        public State() {}

        State(EngineAircraft p, Entity mount, int number) {
            planeId = p.getEntityId();
            seatId = mount.getEntityId();
            sequence = number;
            age = p.ticksExisted;
            x = p.posX;
            y = p.posY;
            z = p.posZ;
            vx = p.motionX;
            vy = p.motionY;
            vz = p.motionZ;
            yaw = p.getYaw();
            pitch = p.getPitch();
            roll = p.roll;
            throttle = p.getEngineTarget();
            ground = p.onGround;
        }

        @Override
        public void encode(PacketBuffer b) {
            b.writeInt(planeId);
            b.writeInt(seatId);
            b.writeInt(sequence);
            b.writeInt(age);
            b.writeDouble(x);
            b.writeDouble(y);
            b.writeDouble(z);
            b.writeDouble(vx);
            b.writeDouble(vy);
            b.writeDouble(vz);
            b.writeFloat(yaw);
            b.writeFloat(pitch);
            b.writeFloat(roll);
            b.writeFloat(throttle);
            b.writeBoolean(ground);
        }

        @Override
        protected void decode(PacketBuffer b) {
            planeId = b.readInt();
            seatId = b.readInt();
            sequence = b.readInt();
            age = b.readInt();
            x = b.readDouble();
            y = b.readDouble();
            z = b.readDouble();
            vx = b.readDouble();
            vy = b.readDouble();
            vz = b.readDouble();
            yaw = b.readFloat();
            pitch = b.readFloat();
            roll = b.readFloat();
            throttle = b.readFloat();
            ground = b.readBoolean();
        }

        @Override
        public void receive(EntityPlayer player) {
            Entity root = VehicleEntity.rootVehicle(player);
            if (root instanceof EngineAircraft && root.getEntityId() == planeId && root.worldObj.isRemote)
                ((EngineAircraft) root).flight.reconcile(this);
        }
    }
}
