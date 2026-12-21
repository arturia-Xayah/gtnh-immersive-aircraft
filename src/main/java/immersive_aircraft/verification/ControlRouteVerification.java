package immersive_aircraft.verification;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;

import com.mojang.authlib.GameProfile;

import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLEmbeddedChannel;
import cpw.mods.fml.common.network.FMLOutboundHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import cpw.mods.fml.relauncher.Side;
import immersive_aircraft.Main;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.AirplaneEntity;
import immersive_aircraft.entity.AirshipEntity;
import immersive_aircraft.entity.BambooHopperEntity;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.CargoAirshipEntity;
import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.GyrodyneEntity;
import immersive_aircraft.entity.QuadrocopterEntity;
import immersive_aircraft.entity.SeatEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.WarshipEntity;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.network.MainThreadTasks;
import immersive_aircraft.network.c2s.CommandMessage;
import immersive_aircraft.network.c2s.ControlMessage;
import immersive_aircraft.resources.AircraftData;
import immersive_aircraft.screen.VehicleScreenHandler;

/** Real registered FML codec/handler/queue with world-registered fake players; no network client. */
final class ControlRouteVerification {

    static void run(WorldServer world, List<Entity> cleanup, List<String> passed) {
        io.netty.channel.embedded.EmbeddedChannel connection = new io.netty.channel.embedded.EmbeddedChannel(
            new io.netty.channel.ChannelInboundHandlerAdapter());
        FakePlayer pilot = player(world, connection, "IA_WirePilot");
        FakePlayer passenger = player(world, connection, "IA_WireRider");
        world.theChunkProviderServer.loadChunk(0, 0);
        for (FakePlayer player : Arrays.asList(pilot, passenger)) {
            player.setPosition(8, 220, 8);
            cleanup.add(player);
            world.spawnEntityInWorld(player);
        }
        FMLEmbeddedChannel outbound = NetworkRegistry.INSTANCE.getChannel(Main.SHORT_MOD_ID, Side.CLIENT);
        FMLEmbeddedChannel inbound = NetworkRegistry.INSTANCE.getChannel(Main.SHORT_MOD_ID, Side.SERVER);
        net.minecraft.network.INetHandler oldHandler = inbound.attr(NetworkRegistry.NET_HANDLER)
            .get();
        FMLOutboundHandler.OutboundTarget oldTarget = outbound.attr(FMLOutboundHandler.FML_MESSAGETARGET)
            .get();
        try {
            outbound.attr(FMLOutboundHandler.FML_MESSAGETARGET)
                .set(FMLOutboundHandler.OutboundTarget.NOWHERE);
            for (boolean creative : new boolean[] { true, false }) {
                pilot.capabilities.isCreativeMode = creative;
                for (EngineAircraft plane : Arrays.asList(
                    new AirshipEntity(world),
                    new CargoAirshipEntity(world),
                    new BiplaneEntity(world),
                    new GyrodyneEntity(world),
                    new QuadrocopterEntity(world),
                    new WarshipEntity(world),
                    new BambooHopperEntity(world))) {
                    String label = plane.getClass()
                        .getSimpleName() + (creative ? " creative: " : " survival: ");
                    cleanup.add(plane);
                    plane.setPosition(8, 220, 8);
                    check(world.spawnEntityInWorld(plane), label + "spawn", passed);
                    Float wind = AircraftData.of(plane).properties.put("wind", 0.0f);
                    try {
                        passenger.setPosition(8, 240, 8);
                        BiplaneEntity removed = new BiplaneEntity(world);
                        removed.setPosition(8.5, 220, 8);
                        removed.setDead();
                        plane.applyEntityCollision(removed);
                        check(
                            plane.motionX == 0 && plane.motionZ == 0,
                            label + "destroyed aircraft cannot push live aircraft",
                            passed);
                        // Early attachment must work even before the seat has received its first tick.
                        SeatEntity earlySeat = new SeatEntity(world);
                        cleanup.add(earlySeat);
                        earlySeat.getDataWatcher()
                            .updateObject(10, plane.getEntityId());
                        earlySeat.getDataWatcher()
                            .updateObject(11, 0);
                        pilot.mountEntity(earlySeat);
                        check(
                            VehicleEntity.rootVehicle(pilot) == plane && plane.isPassenger(pilot)
                                && plane.getControllingPassenger() == pilot,
                            label + "pilot before first seat tick",
                            passed);
                        earlySeat.setDead();
                        check(plane.board(pilot), label + "board", passed);
                        pilot.getFoodStats()
                            .addStats(20, 1);
                        for (VehicleInventoryDescription.Slot slot : plane.getInventoryDescription()
                            .getSlots(VehicleInventoryDescription.SlotType.BOILER))
                            plane.getInventory()
                                .setStack(slot.index, new ItemStack(net.minecraft.init.Items.coal, 64));
                        for (int i = 0; i < 20; i++) tick(plane);
                        check(
                            plane.getEngineTarget() == 0 && plane.getEnginePower() == 0,
                            label + "no input stream leaves engine off",
                            passed);
                        for (int i = 0; i < 20; i++) {
                            send(outbound, inbound, pilot, new ControlMessage(0, 0, 0));
                            tick(plane);
                        }
                        boolean manualThrottle = plane instanceof AirplaneEntity || plane instanceof GyrodyneEntity;
                        check(
                            Math.abs(plane.motionX) + Math.abs(plane.motionZ) < .000001
                                && plane.getEngineTarget() == (manualThrottle ? 0 : 1),
                            label + "neutral stream never causes forward acceleration; expected idle or hover engine"
                                + " (vx="
                                + plane.motionX
                                + ", vz="
                                + plane.motionZ
                                + ", target="
                                + plane.getEngineTarget()
                                + ")",
                            passed);

                        pilot.rotationYaw = pilot.rotationYawHead = plane.getYaw();
                        plane.updatePassenger(pilot);
                        float startYaw = pilot.rotationYaw;
                        plane.setYaw(plane.getYaw() + 12);
                        plane.updatePassenger(pilot);
                        plane.updatePassenger(pilot);
                        plane.updatePassenger(pilot);
                        check(
                            Math.abs(pilot.rotationYaw - startYaw - (plane instanceof QuadrocopterEntity ? 0 : 12))
                                < .001,
                            label + "repeated seat updates apply turn once",
                            passed);

                        send(outbound, inbound, pilot, new ControlMessage(1, 1, 1));
                        tick(plane);
                        check(
                            axes(plane, 1, 1, 1) && plane.getEngineTarget() > 0,
                            label + "positive axes and engine start through FML",
                            passed);
                        send(outbound, inbound, pilot, new ControlMessage(-1, -1, -1));
                        tick(plane);
                        check(axes(plane, -1, -1, -1), label + "reverse axes through FML", passed);
                        if (plane instanceof AirplaneEntity || plane instanceof GyrodyneEntity)
                            check(plane.getEngineTarget() == 0, label + "decrease throttle or rotor spin-up", passed);
                        pilot.setSneaking(true);
                        pilot.updateRidden();
                        check(plane.isPassenger(pilot), label + "Shift does not eject pilot", passed);

                        for (int i = 0; i < 80; i++) {
                            send(outbound, inbound, pilot, new ControlMessage(0, 1, 1));
                            // Keep the fixture in its isolated loaded chunk while exercising actual flight forces.
                            plane.setPosition(8, 220, 8);
                            tick(plane);
                        }
                        check(
                            plane.getEngineTarget() > .99f && plane.getEnginePower() > .1f
                                && Double.isFinite(plane.motionX)
                                && Double.isFinite(plane.motionY)
                                && Double.isFinite(plane.motionZ),
                            label + "sustained powered control",
                            passed);
                        inventory(outbound, inbound, pilot, plane, label + "in flight ", passed);
                        if (plane instanceof QuadrocopterEntity) {
                            plane.setYaw(0);
                            pilot.rotationYaw = pilot.rotationYawHead = 0;
                            plane.pressingInterpolatedZ.update(0);
                            for (int i = 0; i < 30; i++) {
                                plane.setPosition(8, 220, 8);
                                plane.setVelocity(Vec3d.ZERO);
                                send(outbound, inbound, pilot, new ControlMessage(1, 0, 0));
                                tick(plane);
                            }
                            check(
                                Math.abs(plane.getYaw()) < .001 && plane.motionX > .005,
                                label + "A/D strafe without yaw (yaw=" + plane.getYaw() + ", vx=" + plane.motionX + ")",
                                passed);
                            pilot.rotationYaw = pilot.rotationYawHead = 60;
                            send(outbound, inbound, pilot, new ControlMessage(0, 0, 0));
                            tick(plane);
                            check(
                                plane.getYaw() > 0 && Math.abs(pilot.rotationYaw - 60) < .001,
                                label + "view steers quad without rotating pilot",
                                passed);
                        }

                        for (int i = 0; i < 21; i++) tick(plane);
                        check(plane.getEngineTarget() == 0, label + "lost stream closes throttle", passed);
                        inventory(outbound, inbound, pilot, plane, label + "pilot ", passed);
                        int seats = AircraftData.of(plane).passengers.size();
                        for (int seat = 1; seat < seats; seat++) {
                            check(plane.boardAtSeat(passenger, seat), label + "passenger seat " + seat, passed);
                            send(outbound, inbound, pilot, new ControlMessage(1, 0, 0));
                            send(outbound, inbound, passenger, new ControlMessage(-1, -1, -1));
                            tick(plane);
                            check(axes(plane, 1, 0, 0), label + "seat " + seat + " cannot steer", passed);
                            inventory(outbound, inbound, passenger, plane, label + "seat " + seat + " ", passed);
                            send(
                                outbound,
                                inbound,
                                passenger,
                                new CommandMessage(CommandMessage.Key.DISMOUNT, Vec3d.ZERO));
                            check(
                                passenger.ridingEntity == null && plane.getControllingPassenger() == pilot,
                                label + "seat " + seat + " exits without ejecting pilot",
                                passed);
                        }
                        send(outbound, inbound, pilot, new CommandMessage(CommandMessage.Key.DISMOUNT, Vec3d.ZERO));
                        check(
                            pilot.ridingEntity == null && !plane.isPassenger(pilot)
                                && Double.isFinite(pilot.posX)
                                && Double.isFinite(pilot.posY),
                            label + "pilot exits",
                            passed);
                        tick(plane);
                        check(plane.getEngineTarget() == 0, label + "vacant pilot seat shuts engine down", passed);
                        check(plane.board(pilot), label + "reboard after exit", passed);
                        inventory(outbound, inbound, pilot, plane, label + "reboarded ", passed);
                        plane.setDead();
                        check(
                            pilot.ridingEntity == null
                                && !new VehicleScreenHandler(pilot.inventory, plane).canInteractWith(pilot),
                            label + "destroyed aircraft ejects and invalidates GUI",
                            passed);
                    } finally {
                        if (wind == null) AircraftData.of(plane).properties.remove("wind");
                        else AircraftData.of(plane).properties.put("wind", wind);
                        pilot.mountEntity(null);
                        passenger.mountEntity(null);
                        plane.setDead();
                        // The command does not run world cleanup between cases. Remove only our fixture now.
                        world.removePlayerEntityDangerously(plane);
                    }
                }
            }
        } finally {
            inbound.attr(NetworkRegistry.NET_HANDLER)
                .set(oldHandler);
            outbound.attr(FMLOutboundHandler.FML_MESSAGETARGET)
                .set(oldTarget);
            world.removePlayerEntityDangerously(pilot);
            world.removePlayerEntityDangerously(passenger);
            connection.finish();
        }
    }

    private static FakePlayer player(WorldServer world, final io.netty.channel.Channel connection, String name) {
        FakePlayer player = new FakePlayer(
            world,
            new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name)) {

            @Override
            public void openGui(Object mod, int gui, World level, int x, int y, int z) {
                Object container = new immersive_aircraft.GuiHandler().getServerGuiElement(gui, this, level, x, y, z);
                openContainer = container instanceof net.minecraft.inventory.Container
                    ? (net.minecraft.inventory.Container) container
                    : inventoryContainer;
            }
        };
        player.playerNetServerHandler = new net.minecraft.network.NetHandlerPlayServer(
            net.minecraft.server.MinecraftServer.getServer(),
            new net.minecraft.network.NetworkManager(false) {

                @Override
                public io.netty.channel.Channel channel() {
                    return connection;
                }
            },
            player) {

            @Override
            public void sendPacket(net.minecraft.network.Packet packet) {}
        };
        return player;
    }

    private static void inventory(FMLEmbeddedChannel out, FMLEmbeddedChannel in, EntityPlayerMP player,
        EngineAircraft plane, String label, List<String> passed) {
        player.openContainer = player.inventoryContainer;
        send(out, in, player, new CommandMessage(CommandMessage.Key.INVENTORY, Vec3d.ZERO));
        check(
            player.openContainer instanceof VehicleScreenHandler
                && ((VehicleScreenHandler) player.openContainer).getVehicle() == plane
                && player.openContainer.canInteractWith(player)
                && player.openContainer.inventorySlots.size() == plane.getInventory()
                    .getSizeInventory() + 36,
            label + "GUI callback binds correct aircraft and all slots",
            passed);
        VehicleScreenHandler handler = (VehicleScreenHandler) player.openContainer;
        int before = player.inventory.getSizeInventory();
        for (int i = 0; i < before; i++) player.inventory.setInventorySlotContents(i, null);
        int expected = 0;
        for (VehicleInventoryDescription.Slot slot : plane.getInventoryDescription()
            .getSlots(VehicleInventoryDescription.SlotType.INVENTORY)) {
            plane.getInventory()
                .setStack(slot.index, new ItemStack(net.minecraft.init.Items.diamond, 3));
            if (handler.transferStackInSlot(player, slot.index) == null || plane.getInventory()
                .getStack(slot.index) != null)
                throw new AssertionError(label + "cargo transfer failed at " + slot.index);
            expected += 3;
        }
        int received = 0;
        for (int i = 0; i < before; i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == net.minecraft.init.Items.diamond) received += stack.stackSize;
        }
        check(received == expected, label + "GUI shift-transfer every cargo slot without loss", passed);
        handler.onContainerClosed(player);
        player.openContainer = player.inventoryContainer;
    }

    private static boolean axes(EngineAircraft plane, float x, float y, float z) {
        return plane.pressingInterpolatedX.getValue() == x && plane.pressingInterpolatedY.getValue() == y
            && plane.pressingInterpolatedZ.getValue() == z;
    }

    private static void tick(EngineAircraft plane) {
        // Force/controls fixture, not chunk-streaming: no world/player chunk tick runs
        // between these manual updates, so keep new seat spawns inside the loaded chunk.
        plane.setPosition(8, 220, 8);
        ++plane.ticksExisted;
        plane.onUpdate();
    }

    private static void send(FMLEmbeddedChannel outbound, FMLEmbeddedChannel inbound, EntityPlayerMP player,
        Message message) {
        inbound.attr(NetworkRegistry.NET_HANDLER)
            .set(player.playerNetServerHandler);
        outbound.writeOutbound(message);
        FMLProxyPacket packet = (FMLProxyPacket) outbound.readOutbound();
        if (packet == null) throw new AssertionError(
            "FML did not encode " + message.getClass()
                .getSimpleName());
        inbound.writeInbound(packet);
        new MainThreadTasks().serverTick(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
    }

    private static void check(boolean condition, String name, List<String> passed) {
        if (!condition) throw new AssertionError(name);
        passed.add(name);
    }
}
