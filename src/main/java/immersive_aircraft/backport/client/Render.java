package immersive_aircraft.backport.client;

import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

/** Type-safe facade for the pre-generics renderer API. */
public abstract class Render<T extends Entity> extends net.minecraft.client.renderer.entity.Render {

    protected Render(RenderManager manager) {
        setRenderManager(manager);
    }

    protected abstract ResourceLocation texture(T entity);

    public abstract void render(T entity, double x, double y, double z, float yaw, float dt);

    @SuppressWarnings("unchecked")
    protected final ResourceLocation getEntityTexture(Entity entity) {
        return texture((T) entity);
    }

    @SuppressWarnings("unchecked")
    public final void doRender(Entity e, double x, double y, double z, float yaw, float dt) {
        render((T) e, x, y, z, yaw, dt);
    }

    public boolean shouldRender(T e, ICamera camera, double x, double y, double z) {
        return e.isInRangeToRender3d(x, y, z) && camera.isBoundingBoxInFrustum(e.boundingBox);
    }
}
