package ia.independent.server;

import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.world.WorldServer;

/**
 * Frozen binding-only boundary, ABI 1. No expected results or assertions belong here.
 * The independent suite owns fixtures, natural tick scheduling and observations.
 * A binding must throw Unsupported when the production entry point cannot be driven.
 */
public interface BackendAdapter {
    int ABI = 1;

    enum Aircraft {
        AIRSHIP("airship", 2, 23, 16),
        BIPLANE("biplane", 1, 24, 16),
        CARGO_AIRSHIP("cargo_airship", 2, 87, 80),
        GYRODYNE("gyrodyne", 2, 22, 18),
        QUADROCOPTER("quadrocopter", 1, 9, 6),
        WARSHIP("warship", 4, 79, 66),
        BAMBOO_HOPPER("bamboo_hopper", 3, 24, 16);
        public final String id;
        public final int seats, totalSlots, cargoSlots;
        Aircraft(String id, int seats, int totalSlots, int cargoSlots) {
            this.id=id; this.seats=seats; this.totalSlots=totalSlots; this.cargoSlots=cargoSlots;
        }
        public boolean fixedWing() { return this==BIPLANE || this==BAMBOO_HOPPER; }
    }

    /** Logical official actions, not target keycodes or internal input field names. */
    enum Control { NONE, LEFT, RIGHT, FORWARD, BACKWARD, UP, DOWN }

    final class Unsupported extends Exception {
        public Unsupported(String reason) { super(reason); }
    }

    /** Informational build/adapter identity only; never used as an oracle. */
    Map<String,String> identity();

    /**
     * Establish deterministic, temporary test settings; return a restoring lease.
     * Disable wind/weather forcing, fuel consumption, automatic mob boarding,
     * collision explosions/damage and regeneration. Permit the isolated test dimension.
     * All changes must be restored by close(), including a failed test/session.
     * Do not change production physics coefficients or control ownership checks.
     */
    AutoCloseable beginSession(WorldServer isolatedWorld) throws Exception;

    /** Construct the production registered entity, NOT spawned, NOT a test substitute. */
    Entity createAircraft(WorldServer world, Aircraft model) throws Exception;

    /**
     * Setup seam, called once per new entity before its observation window.
     * Set full health, empty inventory, sufficient real fuel and stable engine power:
     * powered=true -> engine target and spin-up state at 1; false -> both 0.
     * Gyrodyne powered=true is an already-latched engine with pilot food 20.
     * No pose/position/velocity reset, no replacing tick/controller implementations.
     * A setup-only setter is allowed here and nowhere in submitControl().
     */
    void prepareFixture(Entity aircraft, boolean powered) throws Exception;

    /**
     * Return the actual native mounting entity for this logical seat (seat 0 may be
     * the aircraft). It must be a real world entity. Do not manufacture a seat here.
     * Used to inspect Entity.ridingEntity / riddenByEntity, not a boolean pass result.
     */
    Entity seatEntity(Entity aircraft, int zeroBasedSeat) throws Exception;

    /**
     * Submit to the same production SERVER input/command ingress as a real pilot.
     * Called at ServerTick START every tick while held, including NONE release.
     * Preserve actor identity and ownership validation. Never directly write the
     * aircraft's input fields, rotation, motion or position, or invoke its controller.
     * LEFT/RIGHT -> official x=+1/-1; FORWARD/BACKWARD -> z=+1/-1;
     * UP/DOWN -> y=+1/-1 (fixed-wing throttle actions). All other components zero.
     * If production has only client-driven physics, throw Unsupported; do not
     * transplant client code into this adapter or simulate movement to pass tests.
     */
    void submitControl(EntityPlayerMP actor, Entity aircraft, Control action) throws Exception;

    /** Production server dismount command ingress, no client double-press simulation. */
    void requestDismount(EntityPlayerMP actor, Entity aircraft) throws Exception;

    /** Production server seat-change ingress, retaining actor and range checks. */
    void requestSeat(EntityPlayerMP actor, Entity aircraft, int zeroBasedSeat) throws Exception;

    /** Actual production storage. No mirrored/copied/test-only inventory. */
    IInventory inventory(Entity aircraft) throws Exception;

    /**
     * Construct the production Container over the actual aircraft and player storage.
     * Suite labels this CONTAINER_LOGIC; it is NOT proof of openGui, window packets
     * or a real client window. Do not assign/fake a GUI or replace slot behavior.
     */
    Container createContainer(EntityPlayerMP player, Entity aircraft) throws Exception;
}
