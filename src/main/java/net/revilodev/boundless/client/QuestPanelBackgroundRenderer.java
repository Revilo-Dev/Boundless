package net.revilodev.boundless.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class QuestPanelBackgroundRenderer {
   private static final int TEXTURE_WIDTH = 147;
   private static final int TEXTURE_HEIGHT = 166;
   private static final int SLICE = 10;

   private QuestPanelBackgroundRenderer() {
   }

   public static void render(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, int width, int height) {
      int centerWidth = Math.max(0, width - 20);
      int centerHeight = Math.max(0, height - 20);
      int sourceCenterWidth = 127;
      int sourceCenterHeight = 146;
      graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, 10, 10, 147, 166);
      graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + width - 10, y, 137.0F, 0.0F, 10, 10, 147, 166);
      graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y + height - 10, 0.0F, 156.0F, 10, 10, 147, 166);
      graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + width - 10, y + height - 10, 137.0F, 156.0F, 10, 10, 147, 166);
      if (centerWidth > 0) {
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + 10, y, 10.0F, 0.0F, centerWidth, 10, sourceCenterWidth, 10, 147, 166);
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + 10, y + height - 10, 10.0F, 156.0F, centerWidth, 10, sourceCenterWidth, 10, 147, 166);
      }

      if (centerHeight > 0) {
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y + 10, 0.0F, 10.0F, 10, centerHeight, 10, sourceCenterHeight, 147, 166);
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x + width - 10, y + 10, 137.0F, 10.0F, 10, centerHeight, 10, sourceCenterHeight, 147, 166);
      }

      if (centerWidth > 0 && centerHeight > 0) {
         graphics.blit(
            RenderPipelines.GUI_TEXTURED, texture, x + 10, y + 10, 10.0F, 10.0F, centerWidth, centerHeight, sourceCenterWidth, sourceCenterHeight, 147, 166
         );
      }
   }
}
