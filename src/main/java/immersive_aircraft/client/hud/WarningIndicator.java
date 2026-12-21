package immersive_aircraft.client.hud;

import static immersive_aircraft.client.hud.Colors.colorBG;
import static immersive_aircraft.client.hud.Colors.colorFG;
import static immersive_aircraft.client.hud.Colors.colorLt0;
import static immersive_aircraft.client.hud.Colors.colorLt1;
import static immersive_aircraft.client.hud.Colors.colorLt2;
import static immersive_aircraft.client.hud.Colors.colorLt3;

import java.util.EnumMap;

import net.minecraft.client.Minecraft;

import immersive_aircraft.backport.client.GuiGraphics;
import immersive_aircraft.client.OfficialHud;
import immersive_aircraft.entity.EngineAircraft;

public class WarningIndicator implements Indicator {

    public static final WarningIndicator INSTANCE = new WarningIndicator();

    private static float notePitch(int note) {
        return (float) Math.pow(2, (note - 12) / 12.0);
    }

    private boolean miniHUD = false;
    private boolean cWarning = false;
    private boolean cMsl = false;

    public EnumMap<EngineAircraft.Cautions, Boolean> cMap = new EnumMap<>(EngineAircraft.Cautions.class);

    public WarningIndicator() {
        for (EngineAircraft.Cautions c : EngineAircraft.Cautions.values()) {
            cMap.compute(c, (cautions, v) -> false);
        }
    }

    @Override
    public void update(Minecraft client, EngineAircraft aircraft) {
        if (!aircraft.worldObj.isRemote || client.isGamePaused()) {
            return;
        }

        if (aircraft.mslWarning > 0) {
            if (OfficialHud.INSTANCE.tick % 10 == 0) {
                cMsl = !cMsl;
            }
            if (OfficialHud.INSTANCE.tick % 5 == 0) {
                aircraft.worldObj.playSound(
                    aircraft.getX(),
                    aircraft.getY() + aircraft.height * 0.5,
                    aircraft.getZ(),
                    "note.pling",
                    1.0f,
                    notePitch(24),
                    false);
                aircraft.worldObj.playSound(
                    aircraft.getX(),
                    aircraft.getY() + aircraft.height * 0.5,
                    aircraft.getZ(),
                    "note.pling",
                    1.0f,
                    notePitch(22),
                    false);
            }
        } else {
            cMsl = false;
        }

        if (aircraft.mainWarning > 0) {
            if (OfficialHud.INSTANCE.tick % 10 == 0) {
                cWarning = !cWarning;
                if (!cMsl) {
                    aircraft.worldObj.playSound(
                        aircraft.getX(),
                        aircraft.getY() + aircraft.height * 0.5,
                        aircraft.getZ(),
                        "note.harp",
                        1.0f,
                        notePitch(cWarning ? 16 : 24),
                        false);
                }
            }
        } else {
            cWarning = false;
        }

        for (EngineAircraft.Cautions c : EngineAircraft.Cautions.values()) {
            if (aircraft.cautions.get(c) > 0) {
                if (OfficialHud.INSTANCE.tick % 15 == 0) {
                    cMap.compute(c, (cautions, v) -> Boolean.FALSE.equals(v));
                }
                if (aircraft.mainWarning == 0 && aircraft.mslWarning == 0 && OfficialHud.INSTANCE.tick % 60 == 0) {
                    aircraft.worldObj.playSound(
                        aircraft.getX(),
                        aircraft.getY() + aircraft.height * 0.5,
                        aircraft.getZ(),
                        "note.harp",
                        1.0f,
                        notePitch(5),
                        false);
                }
            } else {
                cMap.put(c, false);
            }
        }
    }

    public void drawDashboard(GuiGraphics context, Minecraft client, int baseX, int baseY, EngineAircraft aircraft,
        int color) {
        miniHUD = true;
        drawHUD(context, client, baseX, baseY - 18, 100, aircraft, color, null);
        miniHUD = false;
    }

    public void drawHUD(GuiGraphics context, Minecraft client, int baseX, int baseY, int width, EngineAircraft aircraft,
        int color, int[] edge) {
        if (cMsl) {
            if (edgeCheck(
                edge,
                client.fontRenderer.getStringWidth("[MISSILE]") / 4,
                client.fontRenderer.FONT_HEIGHT / 2,
                baseX + 1,
                baseY)) {
                StringDrawer.drawString8(context, client, "[MISSILE]", baseX + 1, baseY, color, miniHUD);
            }
        } else if (cWarning) {
            if (edgeCheck(
                edge,
                client.fontRenderer.getStringWidth("[WARNING]") / 4,
                client.fontRenderer.FONT_HEIGHT / 2,
                baseX + 1,
                baseY)) {
                StringDrawer.drawString8(context, client, "[WARNING]", baseX + 1, baseY, color, miniHUD);
            }
        }
        if (!cMap.containsValue(true)) {
            return;
        }
        StringBuilder builder = new StringBuilder();
        cMap.forEach((caution, v) -> {
            if (v) {
                builder.append('[')
                    .append(
                        caution.name()
                            .toUpperCase()
                            .replace('_', ' '))
                    .append(']');
            }
        });
        String s = builder.toString();
        if (edgeCheck(
            edge,
            client.fontRenderer.getStringWidth(s) / 4,
            client.fontRenderer.FONT_HEIGHT / 2,
            baseX + 1,
            baseY)) {
            StringDrawer.drawString2(context, client, s, baseX + 1, baseY, color, miniHUD);
        }
    }

    @Override
    public void drawDials(GuiGraphics context, Minecraft client, int baseX, int baseY, int scale,
        EngineAircraft aircraft) {
        // dial 29x75
        context.fill(baseX - 14, baseY - 37, baseX + 14 + 1, baseY + 37 + 1, colorBG);

        // border
        context.fill(baseX - 14, baseY - 37, baseX + 14 + 1, baseY - 35, colorFG);
        context.fill(baseX - 14, baseY - 37, baseX - 12, baseY + 37 + 1, colorFG);
        context.fill(baseX - 14, baseY + 35 + 1, baseX + 14 + 1, baseY + 37 + 1, colorFG);
        context.fill(baseX + 12 + 1, baseY - 37, baseX + 14 + 1, baseY + 37 + 1, colorFG);
        OfficialHud.drawScrew(context, baseX, baseY - 32, 1, true, colorFG);
        OfficialHud.drawScrew(context, baseX, baseY + 32, 1, false, colorFG);

        // caution lamp
        context.fill(baseX - 11, baseY - 26, baseX + 11 + 1, baseY - 6 + 1, colorFG);
        context.fill(baseX - 10, baseY - 25, baseX + 10 + 1, baseY - 7 + 1, cWarning ? colorLt1 : colorLt0);
        StringDrawer.drawString5(context, client, "MAIN", baseX + 2, baseY - 16, colorLt3, false);
        context.fill(baseX - 11, baseY - 2, baseX + 11 + 1, baseY + 10 + 1, colorFG);
        context.fill(
            baseX - 10,
            baseY - 1,
            baseX + 10 + 1,
            baseY + 9 + 1,
            cMap.get(EngineAircraft.Cautions.VOID) ? colorLt2 : colorLt0);
        StringDrawer.drawString5(context, client, "VOID", baseX + 2, baseY + 4, colorLt3, false);
        context.fill(baseX - 11, baseY + 14, baseX + 11 + 1, baseY + 26 + 1, colorFG);
        context.fill(
            baseX - 10,
            baseY + 15,
            baseX + 10 + 1,
            baseY + 25 + 1,
            cMap.get(EngineAircraft.Cautions.DAMAGED) ? colorLt2 : colorLt0);
        StringDrawer.drawString5(context, client, "DMG", baseX + 2, baseY + 20, colorLt3, false);
    }
}
