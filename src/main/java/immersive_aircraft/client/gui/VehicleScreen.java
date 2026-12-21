package immersive_aircraft.client.gui;

import static immersive_aircraft.backport.client.GuiTextures.drawModalRectWithCustomSizedTexture;
import static immersive_aircraft.backport.client.GuiTextures.drawScaledCustomSizeModalRect;

import java.util.Collections;
import java.util.Locale;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ResourceLocation;

import immersive_aircraft.Main;
import immersive_aircraft.backport.client.GlStateManager;
import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.screen.VehicleScreenHandler;

/**
 * 1.12.2 port of the 1.16 VehicleScreen: MatrixStack drawing replaced by
 * drawModalRectWithCustomSizedTexture against the 512x256 gui texture.
 */
public class VehicleScreen extends GuiContainer {

    private static final ResourceLocation TEXTURE = Main.locate("textures/gui/container/inventory.png");

    public static int titleHeight = 10;
    public static int baseHeight = 86;
    private final int containerSize;

    private final VehicleScreenHandler handler;
    private final int[] originalX;
    private VehicleLayout layout;

    public VehicleScreen(VehicleScreenHandler handler) {
        super(handler);

        this.handler = handler;
        originalX = new int[handler.inventorySlots.size()];
        for (int i = 0; i < originalX.length; i++)
            originalX[i] = ((Slot) handler.inventorySlots.get(i)).xDisplayPosition;

        containerSize = handler.getVehicle()
            .getInventoryDescription()
            .getHeight();

        ySize = baseHeight + containerSize + titleHeight * 2;
    }

    @Override
    public void initGui() {
        layout = new VehicleLayout(
            handler.getVehicle()
                .getInventoryDescription(),
            width);
        xSize = layout.width;
        for (int i = 0; i < originalX.length; i++)
            ((Slot) handler.inventorySlots.get(i)).xDisplayPosition = layout.slotX(originalX[i]);
        super.initGui();
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mouseX, int mouseY) {
        drawVehicleBackground();
    }

    protected void drawRectangle(int x, int y, int w, int h) {
        // corners
        drawModalRectWithCustomSizedTexture(x, y, 176, 0, 16, 16, 512, 256);
        drawModalRectWithCustomSizedTexture(x + w - 16, y, 176 + 32, 0, 16, 16, 512, 256);
        drawModalRectWithCustomSizedTexture(x + w - 16, y + h - 16, 176 + 32, 32, 16, 16, 512, 256);
        drawModalRectWithCustomSizedTexture(x, y + h - 16, 176, 32, 16, 16, 512, 256);

        // edges
        drawScaledCustomSizeModalRect(x + 16, y, 176 + 16, 0, 16, 16, w - 32, 16, 512, 256);
        drawScaledCustomSizeModalRect(x + 16, y + h - 16, 176 + 16, 32, 16, 16, w - 32, 16, 512, 256);
        drawScaledCustomSizeModalRect(x, y + 16, 176, 16, 16, 16, 16, h - 32, 512, 256);
        drawScaledCustomSizeModalRect(x + w - 16, y + 16, 176 + 32, 16, 16, 16, 16, h - 32, 512, 256);

        // center
        drawScaledCustomSizeModalRect(x + 16, y + 16, 176 + 16, 16, 16, 16, w - 32, h - 32, 512, 256);
    }

    protected void drawCustomBackground() {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        mc.getTextureManager()
            .bindTexture(TEXTURE);

        drawModalRectWithCustomSizedTexture(
            guiLeft + layout.margin,
            guiTop,
            0,
            0,
            VehicleLayout.CENTER,
            containerSize + titleHeight * 2,
            512,
            256);
        drawModalRectWithCustomSizedTexture(
            guiLeft + layout.margin,
            guiTop + containerSize + titleHeight * 2 - 4,
            0,
            222 - baseHeight,
            VehicleLayout.CENTER,
            baseHeight,
            512,
            256);

        for (VehicleInventoryDescription.Rectangle rectangle : handler.getVehicle()
            .getInventoryDescription()
            .getRectangles()) {
            drawRectangle(
                guiLeft + layout.boxX(rectangle),
                guiTop + rectangle.y(),
                layout.boxWidth(rectangle),
                rectangle.h());
        }
    }

    private void drawImage(int x, int y, int u, int v, int w, int h) {
        drawModalRectWithCustomSizedTexture(x, y, u, v, w, h, 512, 256);
    }

    private void drawVehicleBackground() {
        drawCustomBackground();

        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        mc.getTextureManager()
            .bindTexture(TEXTURE);

        int titleHeight = 10;

        for (VehicleInventoryDescription.Slot slot : handler.getVehicle()
            .getInventoryDescription()
            .getSlots()) {
            switch (slot.type) {
                case INVENTORY:
                    drawImage(guiLeft + layout.slotX(slot.x) - 1, guiTop + titleHeight + slot.y - 1, 284, 0, 18, 18);
                    break;
                case BOILER: {
                    drawImage(guiLeft + layout.slotX(slot.x) - 4, guiTop + titleHeight + slot.y - 18, 318, 0, 24, 39);
                    if (handler.getVehicle() instanceof EngineAircraft
                        && ((EngineAircraft) handler.getVehicle()).getFuelUtilization() > 0.0) {
                        drawImage(
                            guiLeft + layout.slotX(slot.x) - 4,
                            guiTop + titleHeight + slot.y - 18,
                            318 + 30,
                            0,
                            24,
                            39);
                    }
                    break;
                }
                default: {
                    if (immersive_aircraft.backport.Stacks.empty(
                        handler.getVehicle()
                            .getInventory()
                            .getStack(slot.index))) {
                        switch (slot.type) {
                            case WEAPON:
                                drawImage(
                                    guiLeft + layout.slotX(slot.x) - 3,
                                    guiTop + titleHeight + slot.y - 3,
                                    262,
                                    22,
                                    22,
                                    22);
                                break;
                            case UPGRADE:
                                drawImage(
                                    guiLeft + layout.slotX(slot.x) - 3,
                                    guiTop + titleHeight + slot.y - 3,
                                    262,
                                    22 * 2,
                                    22,
                                    22);
                                break;
                            case BANNER:
                                drawImage(
                                    guiLeft + layout.slotX(slot.x) - 3,
                                    guiTop + titleHeight + slot.y - 3,
                                    262,
                                    22 * 3,
                                    22,
                                    22);
                                break;
                            case DYE:
                                drawImage(
                                    guiLeft + layout.slotX(slot.x) - 3,
                                    guiTop + titleHeight + slot.y - 3,
                                    262,
                                    22 * 4,
                                    22,
                                    22);
                                break;
                            case BOOSTER:
                                drawImage(
                                    guiLeft + layout.slotX(slot.x) - 3,
                                    guiTop + titleHeight + slot.y - 3,
                                    262,
                                    22 * 5,
                                    22,
                                    22);
                                break;
                        }
                    } else {
                        drawImage(
                            guiLeft + layout.slotX(slot.x) - 3,
                            guiTop + titleHeight + slot.y - 3,
                            262,
                            0,
                            22,
                            22);
                    }
                }
            }
        }

    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        super.drawScreen(mouseX, mouseY, partialTicks);

        // Slot tooltip
        Slot focusedSlot = null;
        for (Object entry : inventorySlots.inventorySlots) {
            Slot candidate = (Slot) entry;
            if (func_146978_c(candidate.xDisplayPosition, candidate.yDisplayPosition, 16, 16, mouseX, mouseY)) {
                focusedSlot = candidate;
                break;
            }
        }
        if (focusedSlot != null && !focusedSlot.getHasStack()
            && focusedSlot.inventory == handler.getVehicle()
                .getInventory()) {
            VehicleInventoryDescription.Slot slot = handler.getVehicle()
                .getInventoryDescription()
                .getSlots()
                .get(focusedSlot.getSlotIndex());
            if (slot.type == VehicleInventoryDescription.SlotType.DYE
                || slot.type == VehicleInventoryDescription.SlotType.BOOSTER
                || slot.type == VehicleInventoryDescription.SlotType.BOILER
                || slot.type == VehicleInventoryDescription.SlotType.UPGRADE
                || slot.type == VehicleInventoryDescription.SlotType.BANNER
                || slot.type == VehicleInventoryDescription.SlotType.WEAPON) {
                drawHoveringText(
                    Collections.singletonList(
                        new ChatComponentTranslation(
                            "immersive_aircraft.slot." + slot.type.name()
                                .toLowerCase(Locale.ROOT)).getFormattedText()),
                    mouseX,
                    mouseY,
                    fontRendererObj);
            }
        }
    }

    @Override
    protected void drawGuiContainerForegroundLayer(int mouseX, int mouseY) {
        String title = handler.getVehicle()
            .getCommandSenderName();
        fontRendererObj.drawString(title, (xSize - fontRendererObj.getStringWidth(title)) / 2, 6, 4210752);
        fontRendererObj.drawString(
            net.minecraft.client.resources.I18n.format("container.inventory"),
            layout.margin + 8,
            ySize - 96 + 2,
            4210752);
    }

}
