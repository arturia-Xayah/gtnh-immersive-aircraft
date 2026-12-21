package immersive_aircraft.backport.client;

import net.minecraft.client.renderer.Tessellator;

public final class GuiTextures {

    public static void drawModalRectWithCustomSizedTexture(int x, int y, float u, float v, int w, int h, float tw,
        float th) {
        drawScaledCustomSizeModalRect(x, y, u, v, w, h, w, h, tw, th);
    }

    public static void drawScaledCustomSizeModalRect(int x, int y, float u, float v, int uw, int vh, int w, int h,
        float tw, float th) {
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.addVertexWithUV(x, y + h, 0, u / tw, (v + vh) / th);
        t.addVertexWithUV(x + w, y + h, 0, (u + uw) / tw, (v + vh) / th);
        t.addVertexWithUV(x + w, y, 0, (u + uw) / tw, v / th);
        t.addVertexWithUV(x, y, 0, u / tw, v / th);
        t.draw();
    }
}
