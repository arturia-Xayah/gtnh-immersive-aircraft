package immersive_aircraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;

import org.lwjgl.opengl.GL11;

import immersive_aircraft.Main;
import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.AirplaneEntity;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.item.upgrade.AircraftStat;

/** Official target-angle/look-ahead controller adapted to the 1.7 player camera. */
public final class MouseFlight {

    public static final float CROSSHAIR_HEIGHT = 0.33f;

    public static float cameraPitchOffset(float delta) {
        Minecraft client = Minecraft.getMinecraft();
        float fov = ((immersive_aircraft.mixin.EntityRendererAccessor) client.entityRenderer)
            .immersiveAircraft$getFov(delta, true);
        return (float) Math.toDegrees(Math.atan((1 - 2 * CROSSHAIR_HEIGHT) * Math.tan(Math.toRadians(fov) * 0.5)));
    }

    public static boolean isEnabled() {
        return enabled && aircraft != null;
    }

    private static AircraftEntity aircraft;
    private static boolean enabled, freeLooking;
    private static float targetYaw, targetPitch;

    public static boolean isEnabled(VehicleEntity entity) {
        return enabled && aircraft == entity;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.thePlayer;
        net.minecraft.entity.Entity root = VehicleEntity.rootVehicle(player);
        AircraftEntity current = root instanceof AircraftEntity
            && ((AircraftEntity) root).getControllingPassenger() == player ? (AircraftEntity) root : null;
        if (current != aircraft) {
            enabled = false;
            freeLooking = false;
            aircraft = current;
            KeyBindings.mouseControl.wasPressed();
        }
        if (aircraft == null) return;
        if (!KeyBindings.flightInputFocused()) return;
        boolean toggle = aircraft instanceof BiplaneEntity ? BiplaneKeys.takeToggle(aircraft)
            : KeyBindings.mouseControl.wasPressed();
        if (toggle) {
            enabled = !enabled;
            freeLooking = false;
            player.rotationPitch = MathHelper.clamp(
                player.rotationPitch
                    + (enabled ? 1 : -1) * ((mc.gameSettings.thirdPersonView == 0 ? aircraft.getPitch() : 0)
                        - (mc.gameSettings.thirdPersonView == 2 ? -1 : 1) * cameraPitchOffset(1)),
                -90,
                90);
            player.prevRotationPitch = player.rotationPitch;
            targetYaw = player.rotationYaw;
            targetPitch = player.rotationPitch;
            player.addChatMessage(
                new ChatComponentTranslation(
                    enabled ? "immersive_aircraft.mouse_control_enabled" : "immersive_aircraft.mouse_control_disabled",
                    org.lwjgl.input.Keyboard.getKeyName(KeyBindings.freeLook.getKeyCode())));
        }
        if (!enabled) return;
        boolean looking = KeyBindings.freeLook.isPressed();
        if (freeLooking && !looking) {
            player.rotationYaw = player.prevRotationYaw = targetYaw;
            player.rotationPitch = player.prevRotationPitch = targetPitch;
        }
        freeLooking = looking;
        if (!looking) {
            targetYaw = player.rotationYaw;
            targetPitch = player.rotationPitch;
        }
    }

    public static float steering(float error, float speed, float input) {
        return MathHelper.clamp((error - input * speed * 8) / 20, -1, 1);
    }

    private static float biplaneSteering(float error, float turn, float speed) {
        // The replicated control input is several ticks old. Lead with the observed angular
        // velocity instead and settle within half a tracker angle step (360 / 256 degrees).
        float remaining = error - 4 * MathHelper.wrapDegrees(turn);
        if (Math.abs(error) < 0.8f && Math.abs(remaining) < 1.5f) return 0;
        return MathHelper.clamp(remaining / Math.max(1, 6 * speed), -1, 1);
    }

    public static float yawInput(VehicleEntity entity, float manual) {
        if (!isEnabled(entity) || manual != 0 || entity instanceof immersive_aircraft.entity.QuadrocopterEntity)
            return manual;
        float speed = aircraft.getProperties()
            .get(AircraftStat.YAW_SPEED);
        float error = -MathHelper.wrapDegrees(targetYaw - entity.getYaw());
        if (entity instanceof BiplaneEntity)
            return biplaneSteering(error, entity.prevRotationYaw - entity.getYaw(), speed);
        return steering(error, speed, entity.pressingInterpolatedX.getSmooth());
    }

    public static float pitchInput(VehicleEntity entity, float manual) {
        if (!isEnabled(entity) || manual != 0 || !(entity instanceof AirplaneEntity) || entity.onGround) return manual;
        float speed = aircraft.getProperties()
            .get(AircraftStat.PITCH_SPEED);
        float error = targetPitch - entity.getPitch();
        if (entity instanceof BiplaneEntity)
            return biplaneSteering(MathHelper.wrapDegrees(error), entity.getPitch() - entity.prevRotationPitch, speed);
        return steering(error, speed, entity.pressingInterpolatedZ.getSmooth());
    }

    public static void render(ScaledResolution resolution, float delta) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!enabled || aircraft == null || mc.currentScreen != null || mc.gameSettings.hideGUI) return;
        drawCrosshair(resolution);
        EntityPlayer player = mc.thePlayer;
        float viewPitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * delta
            + cameraPitchOffset(delta);
        float viewYaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * delta;
        if (mc.gameSettings.thirdPersonView == 2) {
            viewPitch = -viewPitch;
            viewYaw += 180;
        }
        Vec3d look = Vec3d.directionFromRotation(viewPitch, viewYaw);
        Vec3d nose = Vec3d.directionFromRotation(
            aircraft instanceof AirplaneEntity ? aircraft.getPitch(delta) : 0,
            aircraft.getYaw(delta));
        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0))
            .normalize(),
            up = right.crossProduct(look)
                .normalize();
        double depth = nose.dot(look);
        if (depth <= 0) return;
        float fov = ((immersive_aircraft.mixin.EntityRendererAccessor) mc.entityRenderer)
            .immersiveAircraft$getFov(delta, true);
        double focal = resolution.getScaledHeight() / (2 * Math.tan(Math.toRadians(fov) / 2));
        int x = (int) (resolution.getScaledWidth() * 0.5 + nose.dot(right) * focal / depth),
            y = (int) (resolution.getScaledHeight() * 0.5 - nose.dot(up) * focal / depth);
        if (x < 8 || y < 8 || x >= resolution.getScaledWidth() - 8 || y >= resolution.getScaledHeight() - 8) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR);
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(Main.locate("textures/gui/sprites/hud/flight_nose.png"));
        immersive_aircraft.backport.client.GuiTextures
            .drawModalRectWithCustomSizedTexture(x - 4, y - 4, 0, 0, 9, 9, 9, 9);
        GL11.glPopAttrib();
    }

    private static void drawCrosshair(ScaledResolution resolution) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_ONE_MINUS_DST_COLOR, GL11.GL_ONE_MINUS_SRC_COLOR);
        GL11.glColor4f(1, 1, 1, 1);
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(new net.minecraft.util.ResourceLocation("textures/gui/icons.png"));
        immersive_aircraft.backport.client.GuiTextures.drawModalRectWithCustomSizedTexture(
            resolution.getScaledWidth() / 2 - 7,
            (int) (resolution.getScaledHeight() * CROSSHAIR_HEIGHT) - 7,
            0,
            0,
            16,
            16,
            256,
            256);
        GL11.glPopAttrib();
    }
}
