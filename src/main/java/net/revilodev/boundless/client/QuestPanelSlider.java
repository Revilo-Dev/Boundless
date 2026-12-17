package net.revilodev.boundless.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.revilodev.boundless.Config;

public final class QuestPanelSlider {
    public static final int WIDTH = 3;
    public static final int TRACK_HEIGHT = 152;
    private static final int THUMB_HEIGHT = 20;
    private static final ResourceLocation TRACK = ResourceLocation.fromNamespaceAndPath(
            "boundless", "textures/gui/slider/quest_panel-slider-bg.png");
    private static final ResourceLocation THUMB = ResourceLocation.fromNamespaceAndPath(
            "boundless", "textures/gui/slider/quest_panel-slider-fg.png");

    private QuestPanelSlider() {}

    public static void render(GuiGraphics graphics, int x, int top, int height, int thumbY, int thumbHeight) {
        if (!Config.classicSlider()) {
            for (int offset = 0; offset < height; offset += TRACK_HEIGHT) {
                graphics.blit(TRACK, x, top + offset, 0, 0, WIDTH,
                        Math.min(TRACK_HEIGHT, height - offset), WIDTH, TRACK_HEIGHT);
            }
        }
        renderThumb(graphics, x, thumbY, thumbHeight);
    }

    public static void renderThumb(GuiGraphics graphics, int x, int y, int height) {
        if (Config.classicSlider()) {
            graphics.fill(x, y, x + WIDTH, y + height, 0x4D000000);
        } else {
            for (int offset = 0; offset < height; offset += THUMB_HEIGHT) {
                graphics.blit(THUMB, x, y + offset, 0, 0, WIDTH,
                        Math.min(THUMB_HEIGHT, height - offset), WIDTH, THUMB_HEIGHT);
            }
        }
    }
}
