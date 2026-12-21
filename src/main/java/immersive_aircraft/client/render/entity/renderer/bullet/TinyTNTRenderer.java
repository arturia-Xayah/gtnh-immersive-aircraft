package immersive_aircraft.client.render.entity.renderer.bullet;

import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import net.minecraft.util.ResourceLocation;

import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.backport.client.GlStateManager;
import immersive_aircraft.backport.client.Render;
import immersive_aircraft.entity.bullet.TinyTNT;

/**
 * TinyTNT renderer, following vanilla RenderTNTPrimed with an extra 0.375 scale.
 */
public class TinyTNTRenderer extends Render<TinyTNT> {

    public TinyTNTRenderer(RenderManager renderManager) {
        super(renderManager);
        this.shadowSize = 0.2f;
    }

    @Override
    public void render(TinyTNT entity, double x, double y, double z, float entityYaw, float partialTicks) {
        RenderBlocks blockRenderer = new RenderBlocks();
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) x, (float) y + 0.5f, (float) z);
        int i = entity.getFuse();
        if ((float) i - partialTicks + 1.0f < 10.0f) {
            float f = 1.0f - ((float) i - partialTicks + 1.0f) / 10.0f;
            f = MathHelper.clamp(f, 0.0f, 1.0f);
            f *= f;
            f *= f;
            float g = 1.0f + f * 0.3f;
            GlStateManager.scale(g, g, g);
        }
        float f2 = (1.0f - ((float) i - partialTicks + 1.0f) / 100.0f) * 0.8f;
        GlStateManager.scale(0.375f, 0.375f, 0.375f);
        // Native inventory block rendering is already centered; modern block rendering is not.
        this.bindTexture(TextureMap.locationBlocksTexture);
        blockRenderer.renderBlockAsItem(Blocks.tnt, 0, entity.getBrightness(partialTicks));
        if (i / 5 % 2 == 0) {
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.DST_ALPHA);
            GlStateManager.color(1.0f, 1.0f, 1.0f, f2);
            GlStateManager.doPolygonOffset(-3.0f, -3.0f);
            GlStateManager.enablePolygonOffset();
            blockRenderer.renderBlockAsItem(Blocks.tnt, 0, 1.0f);
            GlStateManager.doPolygonOffset(0.0f, 0.0f);
            GlStateManager.disablePolygonOffset();
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            GlStateManager.disableBlend();
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();

        }
        GlStateManager.popMatrix();
    }

    @Override
    protected ResourceLocation texture(TinyTNT entity) {
        return TextureMap.locationBlocksTexture;
    }
}
