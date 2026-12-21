package immersive_aircraft.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.entity.Entity;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.VehicleEntity;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    @Inject(method = "getMouseOver", at = @At("RETURN"))
    private void immersiveAircraft$traceModel(float delta, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.renderViewEntity == null) return;
        double reach = mc.playerController.extendedReach() ? 6 : 3;
        net.minecraft.util.Vec3 start = mc.renderViewEntity.getPosition(delta),
            look = mc.renderViewEntity.getLook(delta);
        net.minecraft.util.Vec3 end = start.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        double best = reach * reach;
        if (mc.objectMouseOver != null && mc.objectMouseOver.hitVec != null)
            best = start.squareDistanceTo(mc.objectMouseOver.hitVec);
        net.minecraft.util.AxisAlignedBB region = mc.renderViewEntity.boundingBox
            .addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
            .expand(16, 16, 16);
        for (Object candidate : mc.theWorld.getEntitiesWithinAABB(VehicleEntity.class, region)) {
            VehicleEntity aircraft = (VehicleEntity) candidate;
            if (aircraft.isDead || aircraft.isPassenger(mc.thePlayer)) continue;
            for (net.minecraft.util.AxisAlignedBB box : aircraft.getAdditionalShapes()) {
                net.minecraft.util.MovingObjectPosition hit = box.calculateIntercept(start, end);
                if (hit != null && start.squareDistanceTo(hit.hitVec) < best) {
                    best = start.squareDistanceTo(hit.hitVec);
                    mc.objectMouseOver = new net.minecraft.util.MovingObjectPosition(aircraft, hit.hitVec);
                    mc.pointedEntity = aircraft;
                }
            }
        }
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
        method = "orientCamera",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;rotationPitch:F", opcode = 180))
    private float immersiveAircraft$mousePitch(net.minecraft.entity.EntityLivingBase entity, float delta) {
        Entity root = VehicleEntity.rootVehicle(entity);
        return entity.rotationPitch
            + (root instanceof VehicleEntity && immersive_aircraft.client.MouseFlight.isEnabled((VehicleEntity) root)
                ? immersive_aircraft.client.MouseFlight.cameraPitchOffset(delta)
                : 0);
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
        method = "orientCamera",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/EntityLivingBase;prevRotationPitch:F", opcode = 180))
    private float immersiveAircraft$mousePreviousPitch(net.minecraft.entity.EntityLivingBase entity, float delta) {
        Entity root = VehicleEntity.rootVehicle(entity);
        return entity.prevRotationPitch
            + (root instanceof VehicleEntity && immersive_aircraft.client.MouseFlight.isEnabled((VehicleEntity) root)
                ? immersive_aircraft.client.MouseFlight.cameraPitchOffset(delta)
                : 0);
    }

    @org.spongepowered.asm.mixin.Shadow
    private float thirdPersonDistance;

    @org.spongepowered.asm.mixin.Shadow
    private float thirdPersonDistanceTemp;

    private float immersiveAircraft$cameraDistance(float original) {
        Entity root = VehicleEntity.rootVehicle(Minecraft.getMinecraft().renderViewEntity);
        return original + (root instanceof VehicleEntity ? (float) ((VehicleEntity) root).getZoom() : 0);
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
        method = "orientCamera",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/renderer/EntityRenderer;thirdPersonDistance:F",
            opcode = 180))
    private float immersiveAircraft$distance(EntityRenderer renderer) {
        return immersiveAircraft$cameraDistance(thirdPersonDistance);
    }

    @org.spongepowered.asm.mixin.injection.Redirect(
        method = "orientCamera",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/renderer/EntityRenderer;thirdPersonDistanceTemp:F",
            opcode = 180))
    private float immersiveAircraft$previousDistance(EntityRenderer renderer) {
        return immersiveAircraft$cameraDistance(thirdPersonDistanceTemp);
    }

    @Inject(method = "orientCamera", at = @At("TAIL"))
    private void immersiveAircraft$eyePosition(float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity root = VehicleEntity.rootVehicle(mc.renderViewEntity);
        if (mc.gameSettings.thirdPersonView != 0 || !(root instanceof VehicleEntity)) return;
        VehicleEntity vehicle = (VehicleEntity) root;
        // orientCamera places the vanilla camera 1.62 blocks above the player's model origin.
        // Pitch that height once, independently of the unrotated 1.7 player yOffset.
        float eye = vehicle instanceof immersive_aircraft.entity.BiplaneEntity && mc.renderViewEntity == mc.thePlayer
            ? 1.62f
            : mc.renderViewEntity.getEyeHeight();
        immersive_aircraft.compat.Matrix3f rotation = immersive_aircraft.compat.Matrix3f.scale(1, 1, 1);
        rotation
            .multiply(immersive_aircraft.compat.Vec3f.POSITIVE_Y.getDegreesQuaternion(-vehicle.getYaw(partialTicks)));
        rotation
            .multiply(immersive_aircraft.compat.Vec3f.POSITIVE_X.getDegreesQuaternion(vehicle.getPitch(partialTicks)));
        rotation
            .multiply(immersive_aircraft.compat.Vec3f.POSITIVE_Z.getDegreesQuaternion(vehicle.getRoll(partialTicks)));
        immersive_aircraft.compat.Vec3f offset = new immersive_aircraft.compat.Vec3f(0, eye, 0);
        offset.transform(rotation);
        GL11.glTranslatef(-offset.getX(), eye - offset.getY(), -offset.getZ());
    }

    @Inject(method = "orientCamera", at = @At("HEAD"))
    private void immersiveAircraft$bankCamera(float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity root = VehicleEntity.rootVehicle(mc.renderViewEntity);
        if (mc.gameSettings.thirdPersonView == 0 && root instanceof AircraftEntity) {
            AircraftEntity aircraft = (AircraftEntity) root;
            if (immersive_aircraft.client.MouseFlight.isEnabled(aircraft)) return;
            GL11.glRotatef(aircraft.getRoll(partialTicks), 0, 0, 1);
            GL11.glRotatef(aircraft.getPitch(partialTicks), 1, 0, 0);
        }
    }
}
