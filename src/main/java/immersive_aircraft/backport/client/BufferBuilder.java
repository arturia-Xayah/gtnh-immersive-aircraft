package immersive_aircraft.backport.client;

import net.minecraft.client.renderer.Tessellator;

/** Bridges the upstream mesh writer to the native 1.7 tessellator (including Angelica). */
public final class BufferBuilder {

    private final Tessellator out;
    private double x, y, z;

    public BufferBuilder(Tessellator out) {
        this.out = out;
    }

    public void begin(int mode, int format) {
        out.startDrawing(mode);
    }

    public BufferBuilder pos(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
        return this;
    }

    public BufferBuilder tex(double u, double v) {
        out.setTextureUV(u, v);
        return this;
    }

    public BufferBuilder color(float r, float g, float b, float a) {
        out.setColorRGBA_F(r, g, b, a);
        return this;
    }

    public BufferBuilder color(int r, int g, int b, int a) {
        out.setColorRGBA(r, g, b, a);
        return this;
    }

    public BufferBuilder normal(float x, float y, float z) {
        out.setNormal(x, y, z);
        return this;
    }

    public void endVertex() {
        out.addVertex(x, y, z);
    }
}
