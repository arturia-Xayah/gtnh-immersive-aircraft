package immersive_aircraft.client.render.entity.renderer;

import java.util.Map;

import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

import immersive_aircraft.Main;
import immersive_aircraft.compat.Vec3f;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.GyrodyneEntity;
import immersive_aircraft.entity.QuadrocopterEntity;
import immersive_aircraft.entity.WarshipEntity;
import immersive_aircraft.resources.BBModelLoader;
import immersive_aircraft.resources.bbmodel.BBPose;
import immersive_aircraft.util.Utils;

/** Seven aircraft use the official BBModels and their own animation expressions. */
public final class ModernAircraftRenderer<T extends AircraftEntity> extends AircraftEntityRenderer<T> {

    private final ResourceLocation modelId;
    private final Model renderModel = new Model();

    public ModernAircraftRenderer(RenderManager manager, String name) {
        super(manager);
        modelId = Main.locate("objects/" + name + ".bbmodel");
        shadowSize = name.equals("warship") ? 2.5f : name.equals("bamboo_hopper") ? 2 : 0.8f;
        renderModel.add(new Object(modelId, "official").setRenderConsumer((entity, delta) -> {
            Map<String, Float> vars = BBPose.variables();
            float time = (entity.worldObj.getTotalWorldTime() % 24000 + delta) / 20;
            vars.put("time", time);
            vars.put("pressing_interpolated_x", entity.pressingInterpolatedX.getSmooth(delta));
            vars.put("pressing_interpolated_y", entity.pressingInterpolatedY.getSmooth(delta));
            vars.put("pressing_interpolated_z", entity.pressingInterpolatedZ.getSmooth(delta));
            vars.put("velocity_x", (float) entity.getSpeedVector().x);
            vars.put("velocity_y", (float) entity.getSpeedVector().y);
            vars.put("velocity_z", (float) entity.getSpeedVector().z);
            if (entity instanceof EngineAircraft)
                vars.put("engine_rotation", ((EngineAircraft) entity).engineRotation.getSmooth(delta));
            if (entity instanceof QuadrocopterEntity) {
                float power = ((EngineAircraft) entity).enginePower.getSmooth() / 128;
                vars.put("engine_jitter_x", (entity.worldObj.rand.nextFloat() - 0.5f) * power);
                vars.put("engine_jitter_y", (entity.worldObj.rand.nextFloat() - 0.5f) * power);
                vars.put("engine_jitter_z", (entity.worldObj.rand.nextFloat() - 0.5f) * power);
            }
            if (entity instanceof GyrodyneEntity && !entity.onGround) {
                vars.put("wing_noise_x", (float) Utils.cosNoise(time / 4));
                vars.put("wing_noise_z", (float) Utils.cosNoise(time / 3));
            }
            if (entity instanceof WarshipEntity) {
                WarshipEntity ship = (WarshipEntity) entity;
                vars.put("turret_yaw", -ship.turretYaw.getSmooth(delta));
                vars.put("turret_pitch", -ship.turretPitch.getSmooth(delta));
                vars.put(
                    "turret_cooldown",
                    ship.getTurret()
                        .getCooldown());
                vars.put("chest", (float) Math.max(0, ship.getSpeedVector().y));
                if (ship.getWeapons()
                    .isEmpty()) {
                    vars.put(
                        "balloon_roll",
                        (float) Utils.cosNoise((ship.ticksExisted + delta) * 0.01) * 0.2f + ship.getRoll(delta) * 0.5f);
                    vars.put("balloon_pitch", (float) Utils.cosNoise(77 + (ship.ticksExisted + delta) * 0.02) * 0.2f);
                }
            }
            ModernModelRenderer.render(BBModelLoader.getModel(modelId), vars, entity, delta);
        }));
    }

    @Override
    protected Model getModel(AircraftEntity entity) {
        return renderModel;
    }

    @Override
    protected Vec3f getPivot(AircraftEntity entity) {
        return new Vec3f();
    }

    @Override
    protected ResourceLocation getTexture(T entity) {
        return modelId;
    }
}
