package net.revilodev.boundless.client.editor;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.revilodev.boundless.client.QuestTextFormatting;

public final class QuestStickerTextRenderer {
   private QuestStickerTextRenderer() {
   }

   public static void render(GuiGraphicsExtractor graphics, Font font, String value, int x, int y) {
      walk(graphics, font, value, x, y, true);
   }

   public static int width(Font font, String value) {
      return measure(font, value).width;
   }

   public static int height(Font font, String value) {
      return measure(font, value).height;
   }

   public static QuestStickerTextRenderer.Metrics measure(Font font, String value) {
      return walk(null, font, value, 0, 0, false);
   }

   private static QuestStickerTextRenderer.Metrics walk(GuiGraphicsExtractor graphics, Font font, String raw, int startX, int startY, boolean draw) {
      String text = raw == null ? "" : raw;
      QuestStickerTextRenderer.FormatState state = new QuestStickerTextRenderer.FormatState();
      int x = startX;
      int y = startY;
      int maxWidth = 0;
      int lines = 1;

      for (int index = 0; index < text.length(); index++) {
         char current = text.charAt(index);
         if (current == '\n') {
            maxWidth = Math.max(maxWidth, x - startX);
            x = startX;
            y += 9;
            lines++;
         } else {
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, index);
            if (emojiEnd >= 0) {
               if (draw) {
                  String emoji = text.substring(index + 1, emojiEnd);
                  int size = QuestEditorEmojis.glyphSize();
                  QuestEditorEmojis.render(graphics, emoji, x, y, size);
               }

               x += QuestEditorEmojis.glyphSize();
               index = emojiEnd;
            } else if (index + 1 < text.length() && current == '/' && state.applyCustom(text.charAt(index + 1))) {
               index++;
            } else if (index + 1 < text.length() && (current == 167 || current == '&') && state.applyVanilla(text.charAt(index + 1))) {
               index++;
            } else {
               Component glyph = Component.literal(String.valueOf(current)).withStyle(state.style());
               if (draw) {
                  graphics.text(font, glyph, x, y, QuestTextFormatting.opaque(state.color), true);
               }

               x += font.width(glyph);
            }
         }
      }

      maxWidth = Math.max(maxWidth, x - startX);
      return new QuestStickerTextRenderer.Metrics(maxWidth, Math.max(9, lines * 9));
   }

   private static Integer customColor(char code) {
      return switch (code) {
         case 'a' -> 11184810;
         case 'b' -> 5592575;
         default -> null;
         case 'g' -> 5635925;
         case 'o' -> 16755200;
         case 'p' -> 11163135;
         case 'r' -> 16733525;
         case 'w' -> 5636095;
         case 'y' -> 16777045;
      };
   }

   private static Integer vanillaColor(char code) {
      return switch (code) {
         case '0' -> 0;
         case '1' -> 170;
         case '2' -> 43520;
         case '3' -> 43690;
         case '4' -> 11141120;
         case '5' -> 11141290;
         case '6' -> 16755200;
         case '7' -> 11184810;
         case '8' -> 5592405;
         case '9' -> 5592575;
         default -> null;
         case 'a' -> 5635925;
         case 'b' -> 5636095;
         case 'c' -> 16733525;
         case 'd' -> 16733695;
         case 'e' -> 16777045;
         case 'f' -> 16777215;
      };
   }

   private static final class FormatState {
      private int color = 16777215;
      private boolean bold;
      private boolean italic;
      private boolean obfuscated;
      private boolean underlined;
      private boolean strikethrough;

      private Style style() {
         return Style.EMPTY
            .withColor(this.color)
            .withBold(this.bold)
            .withItalic(this.italic)
            .withObfuscated(this.obfuscated)
            .withUnderlined(this.underlined)
            .withStrikethrough(this.strikethrough);
      }

      private boolean applyCustom(char raw) {
         char code = Character.toLowerCase(raw);
         Integer nextColor = QuestStickerTextRenderer.customColor(code);
         if (nextColor != null) {
            this.color = nextColor;
         } else if (code == 'l') {
            this.bold = !this.bold;
         } else if (code == 'i') {
            this.italic = !this.italic;
         } else if (code == 'e') {
            this.obfuscated = !this.obfuscated;
         } else if (code == 'h') {
            this.color = 16777045;
         } else {
            if (code != 'x') {
               return false;
            }

            this.reset();
         }

         return true;
      }

      private boolean applyVanilla(char raw) {
         char code = Character.toLowerCase(raw);
         Integer nextColor = QuestStickerTextRenderer.vanillaColor(code);
         if (nextColor != null) {
            this.resetStyles();
            this.color = nextColor;
         } else if (code == 'k') {
            this.obfuscated = true;
         } else if (code == 'l') {
            this.bold = true;
         } else if (code == 'm') {
            this.strikethrough = true;
         } else if (code == 'n') {
            this.underlined = true;
         } else if (code == 'o') {
            this.italic = true;
         } else {
            if (code != 'r') {
               return false;
            }

            this.reset();
         }

         return true;
      }

      private void reset() {
         this.color = 16777215;
         this.resetStyles();
      }

      private void resetStyles() {
         this.bold = false;
         this.italic = false;
         this.obfuscated = false;
         this.underlined = false;
         this.strikethrough = false;
      }
   }

   public record Metrics(int width, int height) {
   }
}
