package immersive_aircraft.client.hud;

import net.minecraft.client.Minecraft;

import immersive_aircraft.backport.client.GuiGraphics;
import immersive_aircraft.entity.EngineAircraft;

public interface Indicator {

    void update(Minecraft client, EngineAircraft aircraft);

    void drawDashboard(GuiGraphics context, Minecraft client, int baseX, int baseY, EngineAircraft aircraft, int color);

    void drawHUD(GuiGraphics context, Minecraft client, int baseX, int baseY, int width, EngineAircraft aircraft,
        int color, int[] edge);

    void drawDials(GuiGraphics context, Minecraft client, int baseX, int baseY, int scale, EngineAircraft aircraft);

    default boolean edgeCheck(int[] edge, int r, int x, int y) {
        return edgeCheck(edge, r, r, x, y);
    }

    default boolean edgeCheck(int[] edge, int rx, int ry, int x, int y) {
        return edge == null || y - ry > edge[0] && y + ry < edge[1] && x - rx > edge[2] && x + rx < edge[3];
    }
}
