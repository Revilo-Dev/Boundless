package net.revilodev.boundless.client.editor;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.revilodev.boundless.client.QuestPanelSlider;

public final class QuestEditorSuggestionRenderer {
   private static final int ID_SUGGESTION_ROW_H = 10;
   private static final int ID_SUGGESTION_VISIBLE_ROWS = 6;
   private static final int ID_SUGGESTION_TEXT_TOP_PADDING = 2;
   private static final float ID_SUGGESTION_TEXT_SCALE = 0.5F;
   private static final int ID_SUGGESTION_BG_COLOR = -16777216;
   private static final int ID_SUGGESTION_TEXT_COLOR = -256;
   private static final int ID_SUGGESTION_BORDER_COLOR = -1;
   private static final int ID_SUGGESTION_SCROLL_TRACK_COLOR = -13882324;
   private static final int ID_SUGGESTION_SCROLL_THUMB_COLOR = -1;
   private static final int ID_SUGGESTION_SCROLL_W = 3;

   private QuestEditorSuggestionRenderer() {
   }

   public static void render(QuestEditorSuggestionRenderer.RenderRequest request) {
      if (request != null && request.suggestions != null && !request.suggestions.isEmpty()) {
         QuestEditorModels.SuggestionBounds bounds = request.bounds;
         if (bounds != null && bounds.w > 0 && bounds.h > 0) {
            GuiGraphicsExtractor gg = request.gg;
            Font font = request.font;
            gg.pose().pushMatrix();
            gg.nextStratum();
            gg.enableScissor(request.scissorLeft, request.scissorTop, request.scissorRight, request.scissorBottom);
            int scrollArea = request.suggestions.size() > 6 ? 6 : 0;
            int textRightPadding = 6 + scrollArea;
            int end = Math.min(request.suggestions.size(), request.scroll + 6);

            for (int i = request.scroll; i < end; i++) {
               int row = i - request.scroll;
               int top = bounds.y + row * 10;
               int bottom = top + 10;
               gg.fill(bounds.x, top, bounds.x + bounds.w, bottom, -16777216);
               float inv = 2.0F;
               int maxWidth = Math.max(4, (int)((bounds.w - textRightPadding) * inv));
               String text = font.plainSubstrByWidth(request.suggestions.get(i), maxWidth);
               gg.pose().pushMatrix();
               gg.pose().scale(0.5F, 0.5F);
               gg.text(font, text, (int)((bounds.x + 4) * inv), (int)((top + 2) * inv), -256, false);
               gg.pose().popMatrix();
            }

            if (request.suggestions.size() > 6) {
               renderScrollThumb(gg, bounds, request.suggestions.size(), request.scroll);
            }

            drawBorder(gg, bounds);
            gg.disableScissor();
            gg.pose().popMatrix();
         }
      }
   }

   private static void renderScrollThumb(GuiGraphicsExtractor gg, QuestEditorModels.SuggestionBounds bounds, int total, int scroll) {
      int trackX0 = bounds.x + bounds.w - 3 - 2;
      int trackX1 = bounds.x + bounds.w - 2;
      int trackY0 = bounds.y + 1;
      int trackY1 = bounds.y + bounds.h - 1;
      gg.fill(trackX0, trackY0, trackX1, trackY1, -13882324);
      int max = Math.max(1, total - 6);
      float ratio = 6.0F / total;
      int thumbH = Math.max(8, Math.round((trackY1 - trackY0) * ratio));
      float scrollRatio = (float)scroll / max;
      int thumbTop = trackY0 + Math.round((trackY1 - trackY0 - thumbH) * scrollRatio);
      QuestPanelSlider.renderThumb(gg, trackX0, thumbTop, thumbH);
   }

   private static void drawBorder(GuiGraphicsExtractor gg, QuestEditorModels.SuggestionBounds bounds) {
      if (bounds != null && bounds.w > 1 && bounds.h > 1) {
         int left = bounds.x;
         int top = bounds.y;
         int right = bounds.x + bounds.w;
         int bottom = bounds.y + bounds.h;
         gg.fill(left, top, right, top + 1, -1);
         gg.fill(left, bottom - 1, right, bottom, -1);
         gg.fill(left, top, left + 1, bottom, -1);
         gg.fill(right - 1, top, right, bottom, -1);
      }
   }

   public static final class RenderRequest {
      public final GuiGraphicsExtractor gg;
      public final Font font;
      public final List<String> suggestions;
      public final int scroll;
      public final QuestEditorModels.SuggestionBounds bounds;
      public final int scissorLeft;
      public final int scissorTop;
      public final int scissorRight;
      public final int scissorBottom;

      public RenderRequest(
         GuiGraphicsExtractor gg,
         Font font,
         List<String> suggestions,
         int scroll,
         QuestEditorModels.SuggestionBounds bounds,
         int scissorLeft,
         int scissorTop,
         int scissorRight,
         int scissorBottom
      ) {
         this.gg = gg;
         this.font = font;
         this.suggestions = suggestions;
         this.scroll = scroll;
         this.bounds = bounds;
         this.scissorLeft = scissorLeft;
         this.scissorTop = scissorTop;
         this.scissorRight = scissorRight;
         this.scissorBottom = scissorBottom;
      }
   }
}
