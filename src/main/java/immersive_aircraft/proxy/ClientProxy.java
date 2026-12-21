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
import immersive_aircraft.backport.BiplaneInput;
import immersive_aircraft.client.BiplaneKeys;
import immersive_aircraft.client.KeyBindings;
import immersive_aircraft.entity.BiplaneEntity;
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
    private final BiplaneInput biplaneInput = new BiplaneInput();
    private final immersive_aircraft.backport.ControlLatch controlLatch = new immersive_aircraft.backport.ControlLatch();

    private static float axis(boolean positive, boolean negative) {
        return positive == negative ? 0 : positive ? 1 : -1;
    }

    @Override
    public void pollVehicleControls(immersive_aircraft.entity.VehicleEntity vehicle) {
        Minecraft client = Minecraft.getMinecraft();
        EntityPlayer player = client.thePlayer;
        boolean biplane = vehicle instanceof BiplaneEntity;
        if (!biplane || client.isGamePaused() || !KeyBindings.flightInputFocused() || !vehicle.isPassenger(player)) {
            biplaneInput.reset();
            BiplaneKeys.clear();
        }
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
            biplaneInput.reset();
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
            if (player == vehicle.getControllingPassenger()) {
                // Brake on the runway, but retain thrust when a screen opens in flight.
                float throttle = biplane && vehicle.isOnGroundForControls() ? -1 : 0;
                sendControls(vehicle, player, 0, throttle, 0);
            }
            return;
        }
        int exits = biplane ? BiplaneKeys.takeExits(vehicle) : (KeyBindings.dismount.wasPressed() ? 1 : 0);
        if (exits > 0) {
            boolean exit = dismountGesture.press(vehicle, vehicle.isOnGroundForControls(), player.ticksExisted);
            if (!exit && exits == 2) exit = dismountGesture.press(vehicle, false, player.ticksExisted);
            if (exit) {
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
        if (biplane ? BiplaneKeys.takeBoost(vehicle) : KeyBindings.boost.wasPressed())
            immersive_aircraft.cobalt.network.NetworkHandler.sendToServer(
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
        if (biplane) {
            // Retain short steering taps without synthesizing throttle or repeating held inputs.
            int keys = biplaneInput.sample(
                left || BiplaneKeys.tapped(KeyBindings.left),
                right || BiplaneKeys.tapped(KeyBindings.right),
                up,
                forward || BiplaneKeys.tapped(KeyBindings.push),
                backward || BiplaneKeys.tapped(KeyBindings.pull));
            x = immersive_aircraft.client.MouseFlight
                .yawInput(vehicle, axis((keys & BiplaneInput.LEFT) != 0, (keys & BiplaneInput.RIGHT) != 0));
            y = down ? -1 : (keys & BiplaneInput.UP) != 0 ? 1 : 0;
            z = immersive_aircraft.client.MouseFlight
                .pitchInput(vehicle, axis((keys & BiplaneInput.PUSH) != 0, (keys & BiplaneInput.PULL) != 0));
        } else if (controlLatch.update(vehicle, true, released)) {
            x = immersive_aircraft.client.MouseFlight.yawInput(vehicle, axis(left, right));
            y = axis(up, down);
            z = immersive_aircraft.client.MouseFlight.pitchInput(vehicle, axis(forward, backward));
        }
        sendControls(vehicle, player, x, y, z);
    }

    private static void sendControls(immersive_aircraft.entity.VehicleEntity vehicle, EntityPlayer pilot, float x,
        float y, float z) {
        if (vehicle instanceof BiplaneEntity) {
            ((BiplaneEntity) vehicle).flight.input(pilot, x, y, z);
        } else {
            immersive_aircraft.cobalt.network.NetworkHandler
                .sendToServer(new immersive_aircraft.network.c2s.ControlMessage(x, y, z));
        }
    }

    @Override
    public EntityPlayer getClientPlayer() {
        return Minecraft.getMinecraft().thePlayer;
    }
}
