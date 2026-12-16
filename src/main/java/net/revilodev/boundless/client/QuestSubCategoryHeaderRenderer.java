package net.revilodev.boundless.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public final class QuestSubCategoryHeaderRenderer {
   private static final int BACKGROUND_COLOR = -13158601;
   private QuestSubCategoryHeaderRenderer() {
   }

   public static void renderBackground(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
      graphics.fill(x, y, x + width, y + height, -13158601);
   }

   public static void drawOutlinedText(GuiGraphicsExtractor graphics, Font font, String text, float scale, int x, int y, int color) {
      if (text != null && !text.isEmpty() && !(scale <= 0.0F)) {
         float inverseScale = 1.0F / scale;
         graphics.pose().pushMatrix();
         graphics.pose().scale(scale, scale);
         int drawX = Math.round(x * inverseScale);
         int drawY = Math.round(y * inverseScale);
         graphics.text(font, text, drawX, drawY, QuestTextFormatting.opaque(color), false);
         graphics.pose().popMatrix();
      }
   }

   public static void drawOutlinedText(GuiGraphicsExtractor graphics, Font font, Component text, float scale, int x, int y, int color) {
      if (text != null && !text.getString().isEmpty() && !(scale <= 0.0F)) {
         float inverseScale = 1.0F / scale;
         graphics.pose().pushMatrix();
         graphics.pose().scale(scale, scale);
         int drawX = Math.round(x * inverseScale);
         int drawY = Math.round(y * inverseScale);
         graphics.text(font, text.getVisualOrderText(), drawX, drawY, QuestTextFormatting.opaque(color), false);
         graphics.pose().popMatrix();
      }
   }
}
