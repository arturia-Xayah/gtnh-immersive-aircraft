package immersive_aircraft.backport.client;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;

/** Immediate-mode equivalents of the official HUD's drawing operations. */
public class GuiGraphics {

    public void fill(int x1, int y1, int x2, int y2, int color) {
        Gui.drawRect(x1, y1, x2, y2, color);
    }

    public void drawString(FontRenderer font, String text, int x, int y, int color, boolean shadow) {
        if (text != null) font.drawString(text, x, y, color, shadow);
    }

    public void renderOutline(int x, int y, int width, int height, int color) {
        fill(x, y, x + width, y + 1, color);
        fill(x, y + height - 1, x + width, y + height, color);
        fill(x, y, x + 1, y + height, color);
        fill(x + width - 1, y, x + width, y + height, color);
    }
}
