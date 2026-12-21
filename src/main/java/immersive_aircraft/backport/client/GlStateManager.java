package immersive_aircraft.backport.client;

import net.minecraft.client.renderer.OpenGlHelper;

import org.lwjgl.opengl.GL11;

public final class GlStateManager {

    public static void pushMatrix() {
        GL11.glPushMatrix();
    }

    public static void popMatrix() {
        GL11.glPopMatrix();
    }

    public static void translate(double x, double y, double z) {
        GL11.glTranslated(x, y, z);
    }

    public static void rotate(float a, float x, float y, float z) {
        GL11.glRotatef(a, x, y, z);
    }

    public static void scale(double x, double y, double z) {
        GL11.glScaled(x, y, z);
    }

    public static void color(float r, float g, float b, float a) {
        GL11.glColor4f(r, g, b, a);
    }

    public static void color(float r, float g, float b) {
        GL11.glColor3f(r, g, b);
    }

    public static void depthMask(boolean b) {
        GL11.glDepthMask(b);
    }

    public static void callList(int id) {
        GL11.glCallList(id);
    }

    public static void glNewList(int id, int mode) {
        GL11.glNewList(id, mode);
    }

    public static void glEndList() {
        GL11.glEndList();
    }

    public static void multMatrix(java.nio.FloatBuffer m) {
        GL11.glMultMatrix(m);
    }

    public static void doPolygonOffset(float a, float b) {
        GL11.glPolygonOffset(a, b);
    }

    public enum SourceFactor {

        SRC_ALPHA(770),
        ONE(1);

        final int id;

        SourceFactor(int id) {
            this.id = id;
        }
    }

    public enum DestFactor {

        ONE_MINUS_SRC_ALPHA(771),
        DST_ALPHA(772),
        ONE(1),
        ZERO(0);

        final int id;

        DestFactor(int id) {
            this.id = id;
        }
    }

    public static void blendFunc(SourceFactor s, DestFactor d) {
        GL11.glBlendFunc(s.id, d.id);
    }

    public static void blendFunc(int s, int d) {
        GL11.glBlendFunc(s, d);
    }

    public static void tryBlendFuncSeparate(SourceFactor s, DestFactor d, SourceFactor sa, DestFactor da) {
        tryBlendFuncSeparate(s.id, d.id, sa.id, da.id);
    }

    public static void tryBlendFuncSeparate(int s, int d, int sa, int da) {
        OpenGlHelper.glBlendFunc(s, d, sa, da);
    }

    public static void enableBlend() {
        GL11.glEnable(GL11.GL_BLEND);
    }

    public static void disableBlend() {
        GL11.glDisable(GL11.GL_BLEND);
    }

    public static void enableCull() {
        GL11.glEnable(GL11.GL_CULL_FACE);
    }

    public static void disableCull() {
        GL11.glDisable(GL11.GL_CULL_FACE);
    }

    public static void enableLighting() {
        GL11.glEnable(GL11.GL_LIGHTING);
    }

    public static void disableLighting() {
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    public static void enableTexture2D() {
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    public static void disableTexture2D() {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
    }

    public static void enablePolygonOffset() {
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
    }

    public static void disablePolygonOffset() {
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
    }
}
