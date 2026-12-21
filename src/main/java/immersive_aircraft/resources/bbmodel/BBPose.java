package immersive_aircraft.resources.bbmodel;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

import immersive_aircraft.compat.Matrix3f;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Quaternion;
import immersive_aircraft.compat.Vec3f;

/** Shared CPU pose traversal used by rendering and offline animation validation. */
public final class BBPose {

    public interface Visitor {

        void face(BBObject object, BBFaceContainer faces, Matrix4f position, Matrix3f normal, String path);
    }

    public static Map<String, Float> variables() {
        Map<String, Float> vars = new HashMap<>();
        for (String name : ("time engine_rotation pressing_interpolated_x pressing_interpolated_y pressing_interpolated_z yaw pitch roll velocity_x velocity_y velocity_z turret_yaw turret_pitch turret_cooldown balloon_pitch balloon_roll chest wing_noise_x wing_noise_z engine_jitter_x engine_jitter_y engine_jitter_z")
            .split(" ")) vars.put(name, 0f);
        return vars;
    }

    /** Blockbench leaf visibility is editor state. Upstream only gates bones and explicit variants. */
    public static Predicate<BBObject> aircraftParts(BBModel model, boolean near, boolean dyed, int engineFrame) {
        // Cargo uses lod2 for the detailed sails, while the regular airship uses lod0.
        String detail = model.objectsByName.containsKey("lod0") ? "lod0" : "lod2";
        return object -> {
            String name = object.name;
            if (name.equals(detail)) return near;
            if (name.equals("lod1")) return !near;
            if (name.equals("engine_0")) return engineFrame == 0;
            if (name.equals("engine_1")) return engineFrame == 1;
            if (name.endsWith("_uncolored") || name.equals("uncolored")) return !dyed;
            if (name.endsWith("_colored") || name.equals("colored")) return dyed;
            return !(object instanceof BBBone) || object.visibility;
        };
    }

    public static void walk(BBModel model, Map<String, Float> vars, Predicate<BBObject> visible, Visitor visitor) {
        for (BBObject object : model.root)
            visit(model, object, vars, Matrix4f.scale(1, 1, 1), Matrix3f.scale(1, 1, 1), "", visible, visitor);
    }

    private static void visit(BBModel model, BBObject object, Map<String, Float> vars, Matrix4f parent, Matrix3f normal,
        String path, Predicate<BBObject> visible, Visitor visitor) {
        if (!visible.test(object)) return;
        Matrix4f p = parent.copy();
        Matrix3f n = normal.copy();
        p.multiplyByTranslation(object.origin[0], object.origin[1], object.origin[2]);
        if (!model.animations.isEmpty()) {
            BBAnimation animation = model.animations.get(0);
            float time = vars.get("time");
            float[] t = animation.sample(object.uuid, BBAnimation.Channel.POSITION, time, vars);
            p.multiplyByTranslation(t[0] / 16, t[1] / 16, t[2] / 16);
            rotate(p, n, animation.sample(object.uuid, BBAnimation.Channel.ROTATION, time, vars), 1);
            float[] scale = animation.sample(object.uuid, BBAnimation.Channel.SCALE, time, vars);
            p.multiply(Matrix4f.scale(scale[0], scale[1], scale[2]));
            n.multiply(
                Matrix3f.scale(
                    scale[0] == 0 ? 0 : 1 / scale[0],
                    scale[1] == 0 ? 0 : 1 / scale[1],
                    scale[2] == 0 ? 0 : 1 / scale[2]));
        }
        rotate(p, n, object.rotation, (float) (180 / Math.PI));
        if (object.name.equals("wings"))
            rotate(p, n, new float[] { vars.get("wing_noise_x"), 0, vars.get("wing_noise_z") }, 1);
        if (object.name.equals("engine")) p.multiplyByTranslation(
            vars.get("engine_jitter_x"),
            vars.get("engine_jitter_y"),
            vars.get("engine_jitter_z"));
        path += "/" + object.name;
        if (object instanceof BBBone) {
            p.multiplyByTranslation(-object.origin[0], -object.origin[1], -object.origin[2]);
            for (BBObject child : ((BBBone) object).children) visit(model, child, vars, p, n, path, visible, visitor);
        } else if (object instanceof BBFaceContainer) visitor.face(object, (BBFaceContainer) object, p, n, path);
    }

    private static void rotate(Matrix4f p, Matrix3f n, float[] r, float factor) {
        Quaternion z = Vec3f.POSITIVE_Z.getDegreesQuaternion(r[2] * factor);
        Quaternion y = Vec3f.POSITIVE_Y.getDegreesQuaternion(r[1] * factor);
        Quaternion x = Vec3f.POSITIVE_X.getDegreesQuaternion(r[0] * factor);
        p.multiply(z);
        p.multiply(y);
        p.multiply(x);
        n.multiply(z);
        n.multiply(y);
        n.multiply(x);
    }
}
