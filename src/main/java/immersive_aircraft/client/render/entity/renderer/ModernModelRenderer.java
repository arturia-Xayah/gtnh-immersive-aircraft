package immersive_aircraft.client.render.entity.renderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import immersive_aircraft.backport.BannerData;
import immersive_aircraft.compat.Matrix3f;
import immersive_aircraft.compat.Matrix4f;
import immersive_aircraft.compat.Vec3f;
import immersive_aircraft.compat.Vector4f;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.AirshipEntity;
import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.resources.bbmodel.BBFace;
import immersive_aircraft.resources.bbmodel.BBFaceContainer;
import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.resources.bbmodel.BBPose;

/** Native 1.7 tessellation of the official model tree, including animated nested pivots. */
public final class ModernModelRenderer {

    public static void render(BBModel model, Map<String, Float> vars, AircraftEntity entity, float delta) {
        if (model == null) return;
        GL11.glPushAttrib(
            GL11.GL_LIGHTING_BIT | GL11.GL_ENABLE_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_POLYGON_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_COLOR_MATERIAL);
            GL11.glColorMaterial(GL11.GL_FRONT_AND_BACK, GL11.GL_AMBIENT_AND_DIFFUSE);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
            BBPose.walk(model, vars, object -> {
                String name = object.name;
                if (entity != null) {
                    if (name.equals("lod0")) return entity.isWithinParticleRange();
                    if (name.equals("lod1")) return !entity.isWithinParticleRange();
                    if (name.equals("engine_0") || name.equals("engine_1")) {
                        int frame = entity instanceof EngineAircraft
                            && ((EngineAircraft) entity).enginePower.getSmooth() > 0.01 ? entity.ticksExisted % 2 : 0;
                        return name.equals("engine_" + frame);
                    }
                    if (name.endsWith("_uncolored") || name.equals("uncolored"))
                        return !(entity instanceof AirshipEntity) || ((AirshipEntity) entity).getDyeColor() < 0;
                    if (name.endsWith("_colored") || name.equals("colored"))
                        return entity instanceof AirshipEntity && ((AirshipEntity) entity).getDyeColor() >= 0;
                }
                return object.visibility;
            }, (object, faces, position, normal, path) -> {
                float health = entity == null ? 1 : entity.getHealth();
                float[] color = { health * 0.6f + 0.4f, health * 0.4f + 0.6f, health * 0.4f + 0.6f };
                if (entity != null && path.contains("/banners/")) {
                    int index = Integer.parseInt(object.name.substring(object.name.lastIndexOf('_') + 1));
                    List<ItemStack> banners = entity.getSlots(VehicleInventoryDescription.SlotType.BANNER);
                    List<ItemStack> installed = new ArrayList<>();
                    for (ItemStack s : banners) if (BannerData.isBanner(s)) installed.add(s);
                    if (index < installed.size()) {
                        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
                        GL11.glEnable(GL11.GL_BLEND);
                        GL11.glBlendFunc(770, 771);
                        int layerIndex = 0;
                        for (BannerData.Layer layer : BannerData.parse(installed.get(index))) {
                            GL11.glPolygonOffset(-1, -1 - layerIndex++);
                            draw(
                                faces,
                                position,
                                normal,
                                layer.color.getColorComponentValues(),
                                new ResourceLocation("minecraft", "textures/entity/banner/" + layer.texture + ".png"),
                                vars.get("time"),
                                0,
                                0);
                        }
                        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
                        GL11.glDisable(GL11.GL_BLEND);
                    }
                    return;
                }
                if (entity instanceof AirshipEntity && (path.contains("_colored") || path.contains("/colored")))
                    color = AirshipEntity.hexToDecimalRGB(((AirshipEntity) entity).getBodyColor());
                boolean sail = object.name.equals("flag") || object.name.startsWith("flag_")
                    || object.name.endsWith("_flag");
                float distanceScale = 0, baseScale = 0;
                if (sail && entity != null) {
                    List<ItemStack> dyes = entity.getSlots(VehicleInventoryDescription.SlotType.DYE);
                    if (!dyes.isEmpty() && dyes.get(0) != null
                        && dyes.get(0)
                            .getItem() instanceof ItemDye)
                        color = immersive_aircraft.backport.DyeColor.byDyeDamage(
                            dyes.get(0)
                                .getItemDamage())
                            .getColorComponentValues();
                    else color = new float[] { 1, 1, 1 };
                    if (Config.getInstance().enableAnimatedSails) distanceScale = 0.025f;
                }
                if (object.name.equals("net") && entity != null && Config.getInstance().enableAnimatedSails)
                    baseScale = (float) (0.005 + entity.getVelocity()
                        .length() * 0.05);
                draw(faces, position, normal, color, null, vars.get("time"), distanceScale, baseScale);
            });
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void draw(BBFaceContainer faces, Matrix4f p, Matrix3f n, float[] color, ResourceLocation texture,
        float time, float distanceScale, float baseScale) {
        if (faces.enableCulling() && texture == null && distanceScale == 0 && baseScale == 0)
            GL11.glEnable(GL11.GL_CULL_FACE);
        else GL11.glDisable(GL11.GL_CULL_FACE);
        // A container can use several textures; batching adjacent faces keeps each texture correct.
        ResourceLocation bound = null;
        Tessellator t = Tessellator.instance;
        boolean drawing = false;
        for (BBFace face : faces.getFaces()) {
            ResourceLocation next = texture != null ? texture : face.texture.location;
            if (!next.equals(bound)) {
                if (drawing) t.draw();
                Minecraft.getMinecraft()
                    .getTextureManager()
                    .bindTexture(next);
                bound = next;
                t.startDrawingQuads();
                t.setColorOpaque_F(color[0], color[1], color[2]);
                drawing = true;
            }
            for (BBFace.BBVertex v : face.vertices) {
                float distance = Math.max(Math.abs(v.x), Math.max(Math.abs(v.y), Math.abs(v.z)));
                double angle = (v.x + v.z + v.y * 0.25) * 4 + time * 4, scale = distanceScale * distance + baseScale;
                Vector4f vertex = new Vector4f(
                    (float) (v.x + (Math.cos(angle) + Math.cos(angle * 1.7)) * scale),
                    v.y,
                    (float) (v.z + (Math.sin(angle) + Math.sin(angle * 1.7)) * scale),
                    1);
                vertex.transform(p);
                Vec3f normal = new Vec3f(v.nx, v.ny, v.nz);
                normal.transform(n);
                normal.normalize();
                t.setNormal(normal.getX(), normal.getY(), normal.getZ());
                t.addVertexWithUV(vertex.getX(), vertex.getY(), vertex.getZ(), v.u, v.v);
            }
        }
        if (drawing) t.draw();
    }
}
