package net.revilodev.boundless.client.editor;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class QuestTreeConnectorRenderer {
   public static final int NORMAL_COLOR = -9934744;
   public static final int INCOMPATIBLE_COLOR = -53200;
   public static final int COMPLETED_COLOR = -11367321;
   public static final int HIGHLIGHTED_COLOR = -1;
   private static final int OUTER_WIDTH = 5;
   private static final int INNER_WIDTH = 3;

   private QuestTreeConnectorRenderer() {
   }

   public static void drawSegment(GuiGraphicsExtractor graphics, int startX, int startY, int endX, int endY, int color) {
      drawSegment(graphics, startX, startY, endX, endY, 5, -16777216);
      drawSegment(graphics, startX, startY, endX, endY, 3, color);
   }

   private static void drawSegment(GuiGraphicsExtractor graphics, int startX, int startY, int endX, int endY, int thickness, int color) {
      int dx = endX - startX;
      int dy = endY - startY;
      int length = Math.max(1, (int)Math.ceil(Math.hypot(dx, dy)));
      float angle = (float)Math.toDegrees(Math.atan2(dy, dx));
      int half = thickness / 2;
      graphics.pose().pushMatrix();
      graphics.pose().translate(startX, startY);
      graphics.pose().rotate((float)Math.toRadians(angle));
      graphics.fill(0, -half, length + 1, thickness - half, color);
      graphics.pose().popMatrix();
   }
}
