package immersive_aircraft.client.render.entity.weaponRenderer;

import java.util.Map;

import net.minecraft.util.ResourceLocation;

import immersive_aircraft.client.render.entity.renderer.ModernModelRenderer;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.weapon.RotaryCannon;
import immersive_aircraft.entity.weapon.RotationalManager;
import immersive_aircraft.entity.weapon.Telescope;
import immersive_aircraft.entity.weapon.Weapon;
import immersive_aircraft.resources.BBModelLoader;
import immersive_aircraft.resources.bbmodel.BBPose;

/** The same hierarchical animation evaluator renders aircraft and mounted weapons. */
public class SimpleWeaponRenderer extends WeaponRenderer<Weapon> {

    private final ResourceLocation id;

    public SimpleWeaponRenderer(ResourceLocation id) {
        this.id = id;
    }

    @Override
    protected void renderModel(VehicleEntity entity, Weapon weapon, float delta) {
        Map<String, Float> vars = BBPose.variables();
        vars.put("time", (entity.worldObj.getTotalWorldTime() % 24000 + delta) / 20);
        RotationalManager manager = weapon instanceof RotaryCannon ? ((RotaryCannon) weapon).getRotationalManager()
            : weapon instanceof Telescope ? ((Telescope) weapon).getRotationalManager() : null;
        if (manager != null) {
            vars.put("yaw", (float) Math.toDegrees(manager.getYaw(delta)));
            vars.put("pitch", (float) Math.toDegrees(manager.getPitch(delta)));
            vars.put("roll", (float) Math.toDegrees(manager.getRoll(delta)));
        }
        ModernModelRenderer.render(BBModelLoader.getModel(id), vars, null, delta);
    }
}
