package immersive_aircraft.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import immersive_aircraft.entity.InventoryVehicleEntity;

/**
 * Client-side event subscribers replacing the 1.16 mixins and fabric callbacks:
 * - ClientTickEvent drives the raw-state key bindings (KeyBindingMixin)
 * - RenderGameOverlayEvent draws the aircraft HUD (InGameHudMixin)
 * - EntityViewRenderEvent.CameraSetup rotates the camera (GameRendererMixin)
 */
public class ClientEvents {

    @SubscribeEvent
    public void disconnected(cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        immersive_aircraft.network.MainThreadTasks.client(() -> {
            PendingSeatMounts.clear();
            immersive_aircraft.resources.AircraftData.clearClient();
            immersive_aircraft.item.upgrade.AircraftUpgrade.clearClient();
            immersive_aircraft.config.Config.clearServer();
            immersive_aircraft.config.Config.sync();
        });
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            KeyBindings.update();
            PendingSeatMounts.tick();
            MouseFlight.tick();
            Minecraft viewClient = Minecraft.getMinecraft();
            net.minecraft.entity.Entity root = immersive_aircraft.entity.VehicleEntity
                .rootVehicle(viewClient.thePlayer);
            immersive_aircraft.Main.proxy.pollVehicleControls(
                root instanceof immersive_aircraft.entity.VehicleEntity ? (immersive_aircraft.entity.VehicleEntity) root
                    : null);
            boolean riding = root instanceof immersive_aircraft.entity.VehicleEntity;
            // Restore the normal cockpit view before swapping it for the on-foot perspective.
            if (!riding) restorePerspective(viewClient);
            if (immersive_aircraft.config.Config.getInstance().separateCamera && riding != wasRiding) {
                int current = viewClient.gameSettings.thirdPersonView;
                viewClient.gameSettings.thirdPersonView = lastPerspective < 0
                    ? (immersive_aircraft.config.Config.getInstance().useThirdPersonByDefault ? 1 : 0)
                    : lastPerspective;
                lastPerspective = current;
            }
            wasRiding = riding;

        } else {
            Minecraft client = Minecraft.getMinecraft();
            if (client.thePlayer != null && immersive_aircraft.entity.VehicleEntity
                .rootVehicle(client.thePlayer) instanceof InventoryVehicleEntity) {
                InventoryVehicleEntity vehicle = (InventoryVehicleEntity) immersive_aircraft.entity.VehicleEntity
                    .rootVehicle(client.thePlayer);

                // Switch to first person when scoping (1.20.1 ClientMain logic)
                if (vehicle.isScoping(client.thePlayer) != isZooming) {
                    isZooming = vehicle.isScoping(client.thePlayer);
                    if (isZooming) {
                        perspectiveBeforeZoom = client.gameSettings.thirdPersonView;
                        client.gameSettings.thirdPersonView = 0;
                    } else {
                        client.gameSettings.thirdPersonView = perspectiveBeforeZoom;
                    }
                }

                // Fire weapons when in a vehicle
                activeTicks++;
                if (activeTicks > 20 && KeyBindings.use.isPressed()
                    && immersive_aircraft.backport.Stacks.empty(client.thePlayer.getHeldItem())) {
                    vehicle.clientFireWeapons(client.thePlayer);
                }
            } else {
                activeTicks = 0;
                restorePerspective(client);
            }
        }
    }

    private static void restorePerspective(Minecraft client) {
        if (!isZooming) return;
        isZooming = false;
        client.gameSettings.thirdPersonView = perspectiveBeforeZoom;
    }

    private boolean wasRiding;
    private int lastPerspective = -1;
    private static int activeTicks = 0;
    private static boolean isZooming = false;
    private static int perspectiveBeforeZoom = 0;

    @SubscribeEvent
    public void onFovModifier(net.minecraftforge.client.event.FOVUpdateEvent event) {
        Minecraft client = Minecraft.getMinecraft();
        if (client.thePlayer != null && immersive_aircraft.entity.VehicleEntity
            .rootVehicle(client.thePlayer) instanceof InventoryVehicleEntity) {
            InventoryVehicleEntity vehicle = (InventoryVehicleEntity) immersive_aircraft.entity.VehicleEntity
                .rootVehicle(client.thePlayer);
            if (vehicle.isScoping(client.thePlayer)) {
                event.newfov = 0.05f;
            }
        }
    }

    @SubscribeEvent
    public void crosshair(RenderGameOverlayEvent.Pre event) {
        if (event.type == RenderGameOverlayEvent.ElementType.CROSSHAIRS && MouseFlight.isEnabled())
            event.setCanceled(true);
    }

    @SubscribeEvent
    public void renderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type == RenderGameOverlayEvent.ElementType.ALL) {
            OverlayRenderer.renderOverlay(event.resolution, event.partialTicks);
        }
    }

}
