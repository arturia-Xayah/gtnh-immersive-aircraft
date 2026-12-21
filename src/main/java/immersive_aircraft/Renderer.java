package immersive_aircraft;

import cpw.mods.fml.client.registry.RenderingRegistry;
import immersive_aircraft.client.render.entity.renderer.ModernAircraftRenderer;
import immersive_aircraft.entity.AirshipEntity;
import immersive_aircraft.entity.BambooHopperEntity;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.CargoAirshipEntity;
import immersive_aircraft.entity.GyrodyneEntity;
import immersive_aircraft.entity.QuadrocopterEntity;
import immersive_aircraft.entity.SeatEntity;
import immersive_aircraft.entity.WarshipEntity;

public class Renderer {

    public static void bootstrap() {
        RenderingRegistry
            .registerEntityRenderingHandler(SeatEntity.class, new net.minecraft.client.renderer.entity.Render() {

                @Override
                public void doRender(net.minecraft.entity.Entity entity, double x, double y, double z, float yaw,
                    float delta) {}

                @Override
                protected net.minecraft.util.ResourceLocation getEntityTexture(net.minecraft.entity.Entity entity) {
                    return null;
                }
            });
        RenderingRegistry.registerEntityRenderingHandler(
            GyrodyneEntity.class,
            new ModernAircraftRenderer<>(net.minecraft.client.renderer.entity.RenderManager.instance, "gyrodyne"));
        RenderingRegistry.registerEntityRenderingHandler(
            BiplaneEntity.class,
            new ModernAircraftRenderer<>(net.minecraft.client.renderer.entity.RenderManager.instance, "biplane"));
        RenderingRegistry.registerEntityRenderingHandler(
            AirshipEntity.class,
            new ModernAircraftRenderer<>(net.minecraft.client.renderer.entity.RenderManager.instance, "airship"));
        RenderingRegistry.registerEntityRenderingHandler(
            CargoAirshipEntity.class,
            new ModernAircraftRenderer<>(net.minecraft.client.renderer.entity.RenderManager.instance, "cargo_airship"));
        RenderingRegistry.registerEntityRenderingHandler(
            QuadrocopterEntity.class,
            new ModernAircraftRenderer<>(net.minecraft.client.renderer.entity.RenderManager.instance, "quadrocopter"));
        RenderingRegistry.registerEntityRenderingHandler(
            WarshipEntity.class,
            new ModernAircraftRenderer<>(net.minecraft.client.renderer.entity.RenderManager.instance, "warship"));
        RenderingRegistry.registerEntityRenderingHandler(
            BambooHopperEntity.class,
            new ModernAircraftRenderer<>(net.minecraft.client.renderer.entity.RenderManager.instance, "bamboo_hopper"));
        RenderingRegistry.registerEntityRenderingHandler(
            immersive_aircraft.entity.bullet.BulletEntity.class,
            new immersive_aircraft.client.render.entity.renderer.bullet.BulletEntityRenderer(
                net.minecraft.client.renderer.entity.RenderManager.instance));
        RenderingRegistry.registerEntityRenderingHandler(
            immersive_aircraft.entity.bullet.TinyTNT.class,
            new immersive_aircraft.client.render.entity.renderer.bullet.TinyTNTRenderer(
                net.minecraft.client.renderer.entity.RenderManager.instance));
    }
}
