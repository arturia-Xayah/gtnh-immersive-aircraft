package immersive_aircraft.client.render.entity.renderer.bullet;

import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import immersive_aircraft.Main;
import immersive_aircraft.backport.client.BufferBuilder;
import immersive_aircraft.backport.client.DefaultVertexFormats;
import immersive_aircraft.backport.client.GlStateManager;
import immersive_aircraft.backport.client.Render;
import immersive_aircraft.entity.bullet.BulletEntity;

/**
 * Camera-facing textured quad, like vanilla RenderFireball.
 */
public class BulletEntityRenderer<T extends BulletEntity> extends Render<T> {

    private static final ResourceLocation TEXTURE = Main.locate("textures/entity/bullet.png");

    public BulletEntityRenderer(RenderManager renderManager) {
        super(renderManager);
    }

    @Override
    public void render(T entity, double x, double y, double z, float entityYaw, float partialTicks) {
        GlStateManager.pushMatrix();
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GlStateManager.disableCull();
            GlStateManager.color(1, 1, 1, 1);
            bindEntityTexture(entity);
            GlStateManager.translate((float) x, (float) y, (float) z);
            GlStateManager.disableLighting();

            float scale = entity.getScale();
            GlStateManager.scale(scale, scale, scale);
            GlStateManager.translate(0.0, 0.5, 0.0);
            GlStateManager.rotate(-this.renderManager.playerViewY, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(
                (float) (this.renderManager.options.thirdPersonView == 2 ? -1 : 1) * this.renderManager.playerViewX,
                1.0F,
                0.0F,
                0.0F);
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);

            Tessellator tessellator = Tessellator.instance;
            BufferBuilder buffer = new immersive_aircraft.backport.client.BufferBuilder(tessellator);
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
            buffer.pos(-0.5, -0.5, 0.0)
                .tex(0.0, 1.0)
                .normal(0.0f, 1.0f, 0.0f)
                .endVertex();
            buffer.pos(0.5, -0.5, 0.0)
                .tex(1.0, 1.0)
                .normal(0.0f, 1.0f, 0.0f)
                .endVertex();
            buffer.pos(0.5, 0.5, 0.0)
                .tex(1.0, 0.0)
                .normal(0.0f, 1.0f, 0.0f)
                .endVertex();
            buffer.pos(-0.5, 0.5, 0.0)
                .tex(0.0, 0.0)
                .normal(0.0f, 1.0f, 0.0f)
                .endVertex();
            tessellator.draw();

        } finally {
            GL11.glPopAttrib();
            GlStateManager.popMatrix();
        }
    }

    @Override
    protected ResourceLocation texture(T entity) {
        return TEXTURE;
    }
}
