package immersive_aircraft.client.gui;

import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.entity.misc.VehicleInventoryDescription.Rectangle;

/** Keep the entire container inside the bounds shared by vanilla and inventory overlays. */
public final class VehicleLayout {

    public static final int CENTER = 176;
    public final int margin;
    public final int width;
    private final VehicleInventoryDescription description;

    public VehicleLayout(VehicleInventoryDescription description, int screenWidth) {
        this.description = description;
        int preferred = 0, minimum = 0;
        for (Rectangle box : description.getRectangles()) {
            preferred = Math.max(preferred, Math.max(-box.x(), box.x() + box.w() - CENTER));
            minimum = Math.max(minimum, box.w() - 14);
        }
        // A 320px scaled screen fits four columns on each side when we trim panel padding.
        margin = Math.min(preferred, Math.max(minimum, (screenWidth - CENTER) / 2));
        width = CENTER + 2 * margin;
    }

    public int boxX(Rectangle box) {
        return box.x() < 0 ? 0 : width - boxWidth(box);
    }

    public int boxWidth(Rectangle box) {
        return Math.min(margin, box.w());
    }

    public int slotX(int x) {
        if (x < 0 || x >= CENTER) {
            for (Rectangle box : description.getRectangles()) {
                if (x >= box.x() && x < box.x() + box.w())
                    return boxX(box) + x - box.x() - (box.w() - boxWidth(box)) / 2;
            }
        }
        return margin + x;
    }
}
