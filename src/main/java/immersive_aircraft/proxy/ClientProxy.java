package immersive_aircraft.proxy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.player.EntityPlayer;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import immersive_aircraft.ItemsClient;
import immersive_aircraft.Main;
import immersive_aircraft.Renderer;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.network.ClientNetworkManager;
import immersive_aircraft.resources.ObjectLoader;

public class ClientProxy extends CommonProxy {

    @Override
    public boolean isMouseFlightEnabled(immersive_aircraft.entity.VehicleEntity vehicle) {
        return immersive_aircraft.client.MouseFlight.isEnabled(vehicle);
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);

        Main.networkManager = new ClientNetworkManager();
        KeyBindings.bootstrap();
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(new immersive_aircraft.config.ConfigEventHandler());
        Renderer.bootstrap();
        immersive_aircraft.client.ClientEvents events = new immersive_aircraft.client.ClientEvents();
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(events);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(events);

        // drop the cached OBJ meshes on resource reload
        ((IReloadableResourceManager) Minecraft.getMinecraft()
            .getResourceManager()).registerReloadListener(ObjectLoader.INSTANCE);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);

        ItemsClient.postLoad();

    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }

    @Override
    public void addScheduledTaskClient(Runnable task) {
        immersive_aircraft.network.MainThreadTasks.client(task);
    }

    @Override
    public Object createVehicleScreen(immersive_aircraft.screen.VehicleScreenHandler handler) {
        return new immersive_aircraft.client.gui.VehicleScreen(handler);
    }

    @Override
    public boolean isFirstPerson() {
        return Minecraft.getMinecraft().gameSettings.thirdPersonView == 0;
    }

    @Override
    public boolean isWithinParticleRange(net.minecraft.entity.Entity entity) {
        net.minecraft.entity.Entity view = Minecraft.getMinecraft().renderViewEntity;
        return view != null && view.getDistanceSqToEntity(entity) < 1024;
    }

    private final immersive_aircraft.backport.DismountGesture dismountGesture = new immersive_aircraft.backport.DismountGesture();
    private immersive_aircraft.entity.VehicleEntity controlVehicle;
    private int controlSeat = -1;
    private final immersive_aircraft.backport.ControlLatch controlLatch = new immersive_aircraft.backport.ControlLatch();

    private static float axis(boolean positive, boolean negative) {
        return positive == negative ? 0 : positive ? 1 : -1;
    }

    @Override
    public void pollVehicleControls(immersive_aircraft.entity.VehicleEntity vehicle) {
        Minecraft client = Minecraft.getMinecraft();
        EntityPlayer player = client.thePlayer;
        if (client.isGamePaused()) {
            controlLatch.update(vehicle, false, 0, 0, 0);
            dismountGesture.reset();
            return;
        }
        if (player == null || vehicle == null || !vehicle.isPassenger(player)) {
            controlLatch.update(null, false, 0, 0, 0);
            dismountGesture.reset();
            controlVehicle = null;
            controlSeat = -1;
            if (player != null && player.ridingEntity instanceof immersive_aircraft.entity.SeatEntity
                && KeyBindings.dismount.wasPressed())
                immersive_aircraft.cobalt.network.NetworkHandler.sendToServer(
                    new immersive_aircraft.network.c2s.CommandMessage(
                        immersive_aircraft.network.c2s.CommandMessage.Key.DISMOUNT,
                        immersive_aircraft.backport.Vec3d.ZERO));
            return;
        }
        int seat = vehicle.getPassengerSeat(player);
        if (controlVehicle != vehicle || controlSeat != seat) {
            controlVehicle = vehicle;
            controlSeat = seat;
            controlLatch.update(null, false, 0, 0, 0);
            dismountGesture.reset();
            KeyBindings.boost.wasPressed();
            immersive_aircraft.Main.LOGGER.info(
                "[IA control] Client attached to {} id={} seat={}",
                vehicle.getClass()
                    .getSimpleName(),
                vehicle.getEntityId(),
                vehicle.getPassengerSeat(player));
        }
        if (!KeyBindings.flightInputFocused()) {
            controlLatch.update(vehicle, false, 0, 0, 0);
            dismountGesture.reset();
            KeyBindings.dismount.wasPressed();
            KeyBindings.boost.wasPressed();
            if (player == vehicle.getControllingPassenger()) immersive_aircraft.cobalt.network.NetworkHandler
                .sendToServer(new immersive_aircraft.network.c2s.ControlMessage(0, 0, 0));
            return;
        }
        if (KeyBindings.dismount.wasPressed()) {
            if (dismountGesture.press(vehicle, vehicle.isOnGroundForControls(), player.ticksExisted)) {
                immersive_aircraft.cobalt.network.NetworkHandler.sendToServer(
                    new immersive_aircraft.network.c2s.CommandMessage(
                        immersive_aircraft.network.c2s.CommandMessage.Key.DISMOUNT,
                        vehicle.getVelocity()));
            } else {
                player.addChatMessage(
                    new net.minecraft.util.ChatComponentTranslation("immersive_aircraft.tried_dismount"));
            }
        }
        if (player != vehicle.getControllingPassenger()) return;
        if (KeyBindings.boost.wasPressed()) immersive_aircraft.cobalt.network.NetworkHandler.sendToServer(
            new immersive_aircraft.network.c2s.CommandMessage(
                immersive_aircraft.network.c2s.CommandMessage.Key.BOOST,
                vehicle.getVelocity()));
        float x = 0, y = 0, z = 0;
        boolean left = KeyBindings.left.isPressed(), right = KeyBindings.right.isPressed();
        boolean up = KeyBindings.up.isPressed(), down = KeyBindings.down.isPressed();
        boolean airplane = vehicle.useAirplaneControls();
        boolean forward = (airplane ? KeyBindings.push : KeyBindings.forward).isPressed();
        boolean backward = (airplane ? KeyBindings.pull : KeyBindings.backward).isPressed();
        // Opposing held keys cancel numerically but do not count as released.
        boolean released = !(left || right || up || down || forward || backward);
        if (controlLatch.update(vehicle, true, released)) {
            x = immersive_aircraft.client.MouseFlight.yawInput(vehicle, axis(left, right));
            y = axis(up, down);
            z = immersive_aircraft.client.MouseFlight.pitchInput(vehicle, axis(forward, backward));
        }
        immersive_aircraft.cobalt.network.NetworkHandler
            .sendToServer(new immersive_aircraft.network.c2s.ControlMessage(x, y, z));
    }

    @Override
    public EntityPlayer getClientPlayer() {
        return Minecraft.getMinecraft().thePlayer;
    }
}
