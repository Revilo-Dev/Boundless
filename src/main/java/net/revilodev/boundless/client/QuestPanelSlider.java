package net.revilodev.boundless.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class QuestPanelSlider {
   public static final int WIDTH = 3;
   public static final int TRACK_HEIGHT = 152;
   public static final int THUMB_HEIGHT = 20;
   private static final Identifier TRACK_TEXTURE = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/slider/quest_panel-slider-bg.png"
   );
   private static final Identifier THUMB_TEXTURE = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/slider/quest_panel-slider-fg.png"
   );

   private QuestPanelSlider() {
   }

   public static void render(GuiGraphicsExtractor graphics, int x, int y, int thumbY, int thumbHeight) {
      graphics.blit(RenderPipelines.GUI_TEXTURED, TRACK_TEXTURE, x, y, 0.0F, 0.0F, WIDTH, TRACK_HEIGHT, WIDTH, TRACK_HEIGHT);
      renderThumb(graphics, x, thumbY, thumbHeight);
   }

   public static void renderClassic(GuiGraphicsExtractor graphics, int x, int y, int thumbY, int thumbHeight) {
      int height = Math.max(0, thumbHeight);
      if (height > 0) {
         graphics.fill(x, thumbY, x + WIDTH, thumbY + height, 0x4D000000);
      }
   }

   public static void renderThumb(GuiGraphicsExtractor graphics, int x, int thumbY, int thumbHeight) {
      int height = Math.max(0, thumbHeight);
      if (height <= 0) {
         return;
      }
      int remaining = height;
      int drawY = thumbY;
      while (remaining > 0) {
         int drawHeight = Math.min(THUMB_HEIGHT, remaining);
         graphics.blit(RenderPipelines.GUI_TEXTURED, THUMB_TEXTURE, x, drawY, 0.0F, 0.0F, WIDTH, drawHeight, WIDTH, THUMB_HEIGHT);
         drawY += drawHeight;
         remaining -= drawHeight;
      }
   }
}
