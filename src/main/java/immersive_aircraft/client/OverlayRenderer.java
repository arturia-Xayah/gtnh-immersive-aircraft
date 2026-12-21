package immersive_aircraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;

import immersive_aircraft.Main;
import immersive_aircraft.backport.client.GlStateManager;
import immersive_aircraft.entity.EngineAircraft;

/**
 * 1.12.2 port: MatrixStack/DrawableHelper replaced by Gui.drawModalRectWithCustomSizedTexture
 * and GlStateManager.color. Invoked from {@link ClientEvents} on RenderGameOverlayEvent.Post.
 */
public class OverlayRenderer {

    private static final ResourceLocation TEXTURE = Main.locate("textures/gui/engine.png");
    private static final ResourceLocation TEXTURE2 = Main.locate("textures/gui/power.png");

    private static final ResourceLocation HEALTH_TEXTURE = Main.locate("textures/gui/icons.png");

    private static float bootUp = 0.0f;
    private static float lastTime = 0;

    public static void renderOverlay(ScaledResolution resolution, float tickDelta) {
        MouseFlight.render(resolution, tickDelta);
        Minecraft client = Minecraft.getMinecraft();
        if (!client.gameSettings.hideGUI && client.playerController != null) {
            if (client.thePlayer != null && immersive_aircraft.entity.VehicleEntity
                .rootVehicle(client.thePlayer) instanceof immersive_aircraft.entity.VehicleEntity) {
                renderHealth(
                    client,
                    resolution,
                    (immersive_aircraft.entity.VehicleEntity) immersive_aircraft.entity.VehicleEntity
                        .rootVehicle(client.thePlayer));
            }
            if (client.thePlayer != null
                && immersive_aircraft.entity.VehicleEntity.rootVehicle(client.thePlayer) instanceof EngineAircraft) {
                EngineAircraft aircraft = (EngineAircraft) immersive_aircraft.entity.VehicleEntity
                    .rootVehicle(client.thePlayer);
                renderAircraftGui(client, resolution, tickDelta, aircraft);
                OfficialHud.render(aircraft, tickDelta);
            }
        }
    }

    private static void renderHealth(Minecraft client, ScaledResolution resolution,
        immersive_aircraft.entity.VehicleEntity vehicle) {
        client.getTextureManager()
            .bindTexture(HEALTH_TEXTURE);
        GlStateManager.color(1, 1, 1, 1);
        int health = (int) Math.ceil(vehicle.getHealth() * 20);
        int y = resolution.getScaledHeight() - net.minecraftforge.client.GuiIngameForge.right_height
            - immersive_aircraft.config.Config.getInstance().healthBarRow * 10;
        for (int i = 0; i < 10; i++) {
            int x = resolution.getScaledWidth() / 2 + 82 - i * 8;
            immersive_aircraft.backport.client.GuiTextures
                .drawModalRectWithCustomSizedTexture(x, y, 52, 9, 9, 9, 64, 64);
            if (i * 2 < health) immersive_aircraft.backport.client.GuiTextures
                .drawModalRectWithCustomSizedTexture(x, y, i * 2 + 1 < health ? 0 : 10, 0, 9, 9, 64, 64);
        }
    }

    private static void renderAircraftGui(Minecraft client, ScaledResolution resolution, float tickDelta,
        EngineAircraft aircraft) {
        if (client.theWorld == null || !immersive_aircraft.config.Config.getInstance().showHotbarEngineGauge) {
            return;
        }

        if (aircraft.getGuiStyle() == EngineAircraft.GUI_STYLE.ENGINE) {
            // total time keeps running with doDaylightCycle off and is not moved by /time set
            float time = client.theWorld.getTotalWorldTime() % 65536 + tickDelta;
            float delta = Math.max(0.0f, time - lastTime);
            lastTime = time;

            // boot-up animation
            int frame;
            if (aircraft.getEngineTarget() > 0 && aircraft.getEnginePower() > 0.001) {
                if (bootUp < 1.0f) {
                    bootUp = Math.min(1.0f, bootUp + delta * 0.2f);
                    frame = (int) (bootUp * 5);
                } else {
                    int FPS = 30;
                    int animation = (int) (aircraft.engineRotation.getSmooth(tickDelta) / 20.0f * FPS);
                    frame = 5 + animation % 6;
                }
            } else {
                if (bootUp > 0.0f) {
                    bootUp = Math.max(0.0f, bootUp - delta * 0.1f);
                    frame = 10 + (int) ((1.0 - bootUp) * 10);
                } else {
                    frame = 20;
                }
            }

            int powerFrame = (int) ((1.0f - aircraft.getEnginePower()) * 10 + 10.5);
            int powerFrameTarget = (int) ((1.0f - aircraft.getEngineTarget()) * 10 + 10.5);

            int x = resolution.getScaledWidth() / 2;
            int y = resolution.getScaledHeight() - 37;

            if (client.playerController != null && !client.playerController.gameIsSurvivalOrAdventure()) {
                y += 7;
            }

            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            client.getTextureManager()
                .bindTexture(TEXTURE);
            immersive_aircraft.backport.client.GuiTextures.drawModalRectWithCustomSizedTexture(
                x - 9,
                y - 9,
                (frame % 5) * 18,
                Math.floorDiv(frame, 5) * 18,
                18,
                18,
                90,
                90);

            client.getTextureManager()
                .bindTexture(TEXTURE2);
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            immersive_aircraft.backport.client.GuiTextures.drawModalRectWithCustomSizedTexture(
                x - 9,
                y - 9,
                (powerFrame % 5) * 18,
                Math.floorDiv(powerFrame, 5) * 18,
                18,
                18,
                90,
                90);
            GlStateManager.color(1.0f, 1.0f, 1.0f, 0.5f);
            immersive_aircraft.backport.client.GuiTextures.drawModalRectWithCustomSizedTexture(
                x - 9,
                y - 9,
                (powerFrameTarget % 5) * 18,
                Math.floorDiv(powerFrameTarget, 5) * 18,
                18,
                18,
                90,
                90);
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        }
    }
}
