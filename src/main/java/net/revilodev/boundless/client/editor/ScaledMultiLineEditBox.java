package net.revilodev.boundless.client.editor;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractScrollArea;
import net.minecraft.client.gui.components.AbstractTextAreaWidget;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.revilodev.boundless.client.QuestTextFormatting;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.GuiTextColors;
import net.revilodev.boundless.client.QuestPanelSlider;

public final class ScaledMultiLineEditBox extends AbstractTextAreaWidget {
   private static final int CURSOR_INSERT_COLOR = -1;
   private static final int TEXT_COLOR = -2039584;
   private static final int PLACEHOLDER_TEXT_COLOR = -857677600;
   private static final int CURSOR_BLINK_INTERVAL_MS = 300;
   private final Font font;
   private Component placeholder;
   private final ScaledTextField textField;
   private final float textScale;
   private final double lineHeight;
   private final boolean allowColorFormatting;
   private boolean singleLine;
   private long focusedTime = Util.getMillis();
   private int textColor = -2039584;

   public ScaledMultiLineEditBox(
      Font font, int x, int y, int width, int height, Component placeholder, Component message, float textScale, boolean allowColorFormatting
   ) {
      super(x, y, width, height, message, AbstractScrollArea.defaultSettings(4));
      this.font = font;
      this.placeholder = placeholder;
      this.textScale = textScale <= 0.0F ? 1.0F : textScale;
      this.lineHeight = 9.0 * this.textScale;
      this.allowColorFormatting = allowColorFormatting;
      int fieldWidth = Math.max(20, Math.round((width - this.totalInnerPadding()) / this.textScale));
      this.textField = new ScaledTextField(font, fieldWidth, allowColorFormatting);
      this.textField.setCursorListener(this::scrollToCursor);
   }

   public void setCharacterLimit(int characterLimit) {
      this.textField.setCharacterLimit(characterLimit);
   }

   public void setSingleLine(boolean singleLine) {
      this.singleLine = singleLine;
      if (singleLine && this.textField.value().indexOf('\n') >= 0) {
         this.setValue(this.textField.value().replace('\n', ' '));
      }
   }

   public void setWidth(int width) {
      super.setWidth(width);
      float safeScale = this.textScale <= 0.0F ? 1.0F : this.textScale;
      this.textField.setWidth(Math.max(20, Math.round((width - this.totalInnerPadding()) / safeScale)));
      this.setScrollAmount(Mth.clamp(this.scrollAmount(), 0.0, Math.max(0.0, this.getInnerHeight() - (this.height - this.totalInnerPadding()))));
   }

   public void setValueListener(Consumer<String> valueListener) {
      this.textField.setValueListener(valueListener);
   }

   public void setValue(String fullText) {
      this.textField.setValue(fullText);
   }

   public void setPlaceholder(Component placeholder) {
      this.placeholder = (Component)(placeholder == null ? Component.empty() : placeholder);
   }

   public void insertText(String text) {
      this.textField.insertText(text);
   }

   public void wrapSelection(String prefix, String suffix) {
      this.textField.wrapSelection(prefix, suffix);
   }

   public boolean canUndo() {
      return this.textField.canUndo();
   }

   public boolean canRedo() {
      return this.textField.canRedo();
   }

   public void undo() {
      this.textField.undo();
   }

   public void redo() {
      this.textField.redo();
   }

   public void clearHistory() {
      this.textField.clearHistory();
   }

   public void setTextColor(int color) {
      this.textColor = color;
   }

   public String getValue() {
      return this.textField.value();
   }

   public int getCursorPosition() {
      return this.textField.cursor();
   }

   public void setCursorPosition(int cursor) {
      this.textField.seekCursor(Whence.ABSOLUTE, Mth.clamp(cursor, 0, this.textField.value().length()));
   }

   public int getLineCount() {
      return this.textField.getLineCount();
   }

   public double getLineHeight() {
      return this.lineHeight;
   }

   public void scrollToTop() {
      this.setScrollAmount(0.0);
   }

   public void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
      narrationElementOutput.add(NarratedElementType.TITLE, Component.translatable("gui.narrate.editBox", new Object[]{this.getMessage(), this.getValue()}));
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (!this.visible || !this.active) {
         return false;
      } else if (this.withinContentAreaPoint(mouseX, mouseY) && button == 1) {
         this.setFocused(true);
         this.textField.setSelecting(event.hasShiftDown());
         this.seekCursorScreen(mouseX, mouseY);
         return true;
      } else {
         return this.getHeight() <= 32 ? false : super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (this.visible && this.active) {
         if (this.getHeight() <= 32) {
            if (this.withinContentAreaPoint(mouseX, mouseY) && button == 1) {
               this.textField.setSelecting(true);
               this.seekCursorScreen(mouseX, mouseY);
               this.textField.setSelecting(event.hasShiftDown());
               return true;
            } else {
               return false;
            }
         } else if (super.mouseDragged(event, dragX, dragY)) {
            return true;
         } else if (this.withinContentAreaPoint(mouseX, mouseY) && button == 1) {
            this.textField.setSelecting(true);
            this.seekCursorScreen(mouseX, mouseY);
            this.textField.setSelecting(event.hasShiftDown());
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (this.singleLine && (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN
         || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER)) {
         return true;
      }

      return this.textField.keyPressed(event);
   }

   public boolean charTyped(CharacterEvent event) {
      if (this.visible && this.isFocused() && event.isAllowedChatCharacter()) {
         this.textField.insertText(event.codepointAsString());
         return true;
      } else {
         return false;
      }
   }

   @Override
   public boolean capturesInput() {
      return this.visible && this.active && this.isFocused();
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
      if (this.visible && this.active && this.isMouseOver(mouseX, mouseY)) {
         double maxScroll = Math.max(0.0, this.getInnerHeight() - (this.height - this.totalInnerPadding()));
         if (maxScroll <= 0.0) {
            return false;
         }

         this.setScrollAmount(Mth.clamp(this.scrollAmount() - deltaY * this.lineHeight, 0.0, maxScroll));
         return true;
      } else {
         return false;
      }
   }

   public void extractWidgetRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
      if (this.visible) {
         this.extractBackground(guiGraphics);
         guiGraphics.enableScissor(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1);
         guiGraphics.pose().pushMatrix();
         guiGraphics.pose().translate(0.0F, (float)(-this.scrollAmount()));
         guiGraphics.pose().scale(this.textScale, this.textScale);
         this.extractContents(guiGraphics, mouseX, mouseY, partialTick);
         guiGraphics.pose().popMatrix();
         guiGraphics.disableScissor();
         this.extractDecorations(guiGraphics);
      }
   }

   protected void extractBackground(GuiGraphicsExtractor guiGraphics) {
      int border = this.isFocused() ? -1 : -7697782;
      guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, -16777216);
      guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, border);
      guiGraphics.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, border);
      guiGraphics.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, border);
      guiGraphics.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, border);
   }

   protected void extractContents(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
      String text = this.textField.value();
      float safeScale = this.textScale <= 0.0F ? 1.0F : this.textScale;
      float invScale = 1.0F / safeScale;
      int baseX = Math.round((this.getX() + this.innerPadding()) * invScale);
      int baseY = Math.round((this.getY() + this.innerPadding()) * invScale);
      int wrapWidth = Math.max(1, Math.round((this.width - this.totalInnerPadding()) * invScale));
      if (text.isEmpty() && !this.isFocused()) {
         guiGraphics.textWithWordWrap(this.font, this.placeholder, baseX, baseY, wrapWidth, QuestTextFormatting.opaque(-857677600));
      } else {
         int cursor = this.textField.cursor();
         boolean showCursor = this.isFocused() && (Util.getMillis() - this.focusedTime) / 300L % 2L == 0L;
         boolean cursorInText = cursor < text.length();
         int drawX = baseX;
         int activeColor = this.textColor;
         double lineScreenY = this.getY() + this.innerPadding();
         double lastLineScreenY = lineScreenY;
         int cursorRenderX = -1;
         int cursorRenderY = -1;

         for (ScaledTextField.StringView line : this.textField.iterateLines()) {
            boolean visible = this.withinContentAreaTopBottom((int)lineScreenY, (int)(lineScreenY + this.lineHeight));
            String lineText = text.substring(line.beginIndex(), line.endIndex());
            int lineInitialColor = activeColor;
            if (visible) {
               int drawY = Math.round((float)(lineScreenY * invScale));
               long lineRender = this.drawFormattedString(guiGraphics, lineText, baseX, drawY, activeColor);
               drawX = this.unpackEndX(lineRender);
               activeColor = this.unpackFinalColor(lineRender);
               if (cursor >= line.beginIndex() && cursor <= line.endIndex()) {
                  cursorRenderX = this.cursorXForLine(text, line, cursor, baseX, lineInitialColor);
                  cursorRenderY = drawY;
               }
            } else {
               activeColor = this.unpackFinalColor(this.drawFormattedString(null, lineText, baseX, 0, activeColor));
            }

            lastLineScreenY = lineScreenY;
            lineScreenY += this.lineHeight;
         }

         if (showCursor && !cursorInText && this.withinContentAreaTopBottom((int)lastLineScreenY, (int)(lastLineScreenY + this.lineHeight))) {
            int drawY = Math.round((float)(lastLineScreenY * invScale));
            cursorRenderX = drawX;
            cursorRenderY = drawY;
         }

         if (this.textField.hasSelection()) {
            ScaledTextField.StringView selected = this.textField.getSelected();
            int startX = baseX;
            int maxLineWidth = Math.max(1, Math.round((this.width - this.innerPadding()) * invScale));
            double selScreenY = this.getY() + this.innerPadding();

            for (ScaledTextField.StringView line : this.textField.iterateLines()) {
               if (selected.beginIndex() > line.endIndex()) {
                  selScreenY += this.lineHeight;
               } else {
                  if (line.beginIndex() > selected.endIndex()) {
                     break;
                  }

                  if (this.withinContentAreaTopBottom((int)selScreenY, (int)(selScreenY + this.lineHeight))) {
                     int offset = this.textField.visualWidth(text.substring(line.beginIndex(), Math.max(selected.beginIndex(), line.beginIndex())));
                     int endWidth;
                     if (selected.endIndex() > line.endIndex()) {
                        endWidth = maxLineWidth;
                     } else {
                        endWidth = this.textField.visualWidth(text.substring(line.beginIndex(), selected.endIndex()));
                     }

                     int drawY = Math.round((float)(selScreenY * invScale));
                     this.renderHighlight(guiGraphics, startX + offset, drawY, startX + endWidth, drawY + 9);
                  }

                  selScreenY += this.lineHeight;
               }
            }
         }

         if (showCursor && cursorRenderX >= 0 && cursorRenderY >= 0) {
            this.renderCursor(guiGraphics, cursorRenderX, cursorRenderY);
         }
      }
   }

   protected void extractDecorations(GuiGraphicsExtractor guiGraphics) {
      double maxScroll = Math.max(0.0, this.getInnerHeight() - (this.height - this.totalInnerPadding()));
      if (maxScroll > 0.0) {
         int trackTop = this.getY() + 2;
         int trackBottom = this.getY() + this.height - 2;
         int trackHeight = Math.max(1, trackBottom - trackTop);
         int barHeight = Math.max(10, (int)(trackHeight * (this.height - this.totalInnerPadding()) / (double)this.getInnerHeight()));
         int barY = trackTop + (int)((trackHeight - barHeight) * (this.scrollAmount() / maxScroll));
         guiGraphics.fill(this.getX() + this.width - 4, trackTop, this.getX() + this.width - 2, trackBottom, -12566464);
         QuestPanelSlider.renderThumb(guiGraphics, this.getX() + this.width - 4, barY, barHeight);
      }
   }

   public int getInnerHeight() {
      return Math.max(1, (int)Math.ceil(this.lineHeight * this.textField.getLineCount()));
   }

   protected boolean scrollable() {
      return this.textField.getLineCount() > this.getDisplayableLineCount() && this.maxScrollAmount() > 0;
   }

   protected double scrollRate() {
      return this.lineHeight / 2.0;
   }

   private boolean withinContentAreaPoint(double mouseX, double mouseY) {
      return mouseX >= this.getX() + this.innerPadding()
         && mouseX < this.getX() + this.width - this.innerPadding()
         && mouseY >= this.getY() + this.innerPadding()
         && mouseY < this.getY() + this.height - this.innerPadding();
   }

   private void renderHighlight(GuiGraphicsExtractor guiGraphics, int minX, int minY, int maxX, int maxY) {
      guiGraphics.fill(RenderPipelines.GUI_TEXT_HIGHLIGHT, minX, minY, maxX, maxY, -16776961);
   }

   private void renderCursor(GuiGraphicsExtractor guiGraphics, int x, int y) {
      guiGraphics.fill(x, y - 1, x + 1, y + 1 + 9, -1);
   }

   private int cursorXForLine(String fullText, ScaledTextField.StringView line, int cursor, int baseX, int initialColor) {
      int boundedCursor = Mth.clamp(cursor, line.beginIndex(), line.endIndex());
      String beforeCursor = fullText.substring(line.beginIndex(), boundedCursor);
      return this.unpackEndX(this.drawFormattedString(null, beforeCursor, baseX, 0, initialColor));
   }

   private void scrollToCursor() {
      if (!(this.lineHeight <= 0.0)) {
         if (this.textField.getLineCount() <= 0) {
            this.setScrollAmount(0.0);
         } else {
            double scroll = this.scrollAmount();
            ScaledTextField.StringView line = this.textField.getLineView((int)(scroll / this.lineHeight));
            int cursorLine = this.textField.getLineAtCursor();
            if (cursorLine < 0) {
               this.setScrollAmount(0.0);
            } else {
               if (this.textField.cursor() <= line.beginIndex()) {
                  scroll = cursorLine * this.lineHeight;
               } else {
                  ScaledTextField.StringView lastVisible = this.textField.getLineView((int)((scroll + this.height) / this.lineHeight) - 1);
                  if (this.textField.cursor() > lastVisible.endIndex()) {
                     scroll = cursorLine * this.lineHeight - this.height + this.lineHeight + this.totalInnerPadding();
                  }
               }

               this.setScrollAmount(scroll);
            }
         }
      }
   }

   private double getDisplayableLineCount() {
      return this.lineHeight <= 0.0 ? 0.0 : (this.height - this.totalInnerPadding()) / this.lineHeight;
   }

   private long drawFormattedString(GuiGraphicsExtractor guiGraphics, String text, int x, int y, int initialColor) {
      if (!this.allowColorFormatting) {
         return this.packRenderResult(this.drawTextWithEmojis(guiGraphics, text, x, y, initialColor), initialColor);
      }

      int drawX = x;
      int color = initialColor;
      boolean bold = false;
      boolean italic = false;
      boolean encrypted = false;
      boolean highlight = false;
      StringBuilder segment = new StringBuilder();

      for (int i = 0; i < text.length(); i++) {
         if (i + 1 < text.length() && ((text.charAt(i) == '\\' && text.charAt(i + 1) == '/') || (text.charAt(i) == '/' && text.charAt(i + 1) == '/'))) {
            segment.append('/');
            i++;
            continue;
         }

         if (this.startsWithColorToken(text, i)) {
            if (!segment.isEmpty()) {
               if (guiGraphics != null) {
                  drawX = this.drawStyledSegment(guiGraphics, segment.toString(), drawX, y, color, bold, italic, encrypted, highlight);
               } else {
                  drawX += this.font.width(segment.toString());
               }

               segment.setLength(0);
            }

            char code = Character.toLowerCase(text.charAt(i + 1));
            if (code == 'l') {
               bold = !bold;
            } else if (code == 'i') {
               italic = !italic;
            } else if (code == 'e') {
               encrypted = !encrypted;
            } else if (code == 'h') {
               highlight = !highlight;
            } else if (code == 'x') {
               color = this.textColor & 16777215;
               bold = false;
               italic = false;
               encrypted = false;
               highlight = false;
            } else {
               color = this.formatColor(code, this.textColor);
            }

            i++;
         } else {
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
            if (emojiEnd >= 0) {
               if (!segment.isEmpty()) {
                  if (guiGraphics != null) {
                     drawX = this.drawStyledSegment(guiGraphics, segment.toString(), drawX, y, color, bold, italic, encrypted, highlight);
                  } else {
                     drawX += this.font.width(segment.toString());
                  }

                  segment.setLength(0);
               }

               drawX = this.drawEmoji(guiGraphics, text.substring(i + 1, emojiEnd), drawX, y);
               i = emojiEnd;
            } else {
               segment.append(text.charAt(i));
            }
         }
      }

      if (!segment.isEmpty()) {
         if (guiGraphics != null) {
            drawX = this.drawStyledSegment(guiGraphics, segment.toString(), drawX, y, color, bold, italic, encrypted, highlight);
         } else {
            drawX += this.font.width(segment.toString());
         }
      }

      return this.packRenderResult(drawX, color);
   }

   private int drawTextWithEmojis(GuiGraphicsExtractor guiGraphics, String text, int x, int y, int color) {
      int drawX = x;
      int segmentStart = 0;

      for (int i = 0; i < text.length(); i++) {
         if (i + 1 < text.length() && ((text.charAt(i) == '\\' && text.charAt(i + 1) == '/') || (text.charAt(i) == '/' && text.charAt(i + 1) == '/'))) {
            if (i > segmentStart) {
               String segment = text.substring(segmentStart, i);
               if (guiGraphics != null) {
                  guiGraphics.text(this.font, segment, drawX, y, QuestTextFormatting.opaque(color), false);
               }

               drawX += this.font.width(segment);
            }

            drawX += this.font.width("/");
            i++;
            segmentStart = i + 1;
            continue;
         }

         int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
         if (emojiEnd >= 0) {
            if (i > segmentStart) {
               String segment = text.substring(segmentStart, i);
               if (guiGraphics != null) {
                  guiGraphics.text(this.font, segment, drawX, y, QuestTextFormatting.opaque(color), false);
               }

               drawX += this.font.width(segment);
            }

            drawX = this.drawEmoji(guiGraphics, text.substring(i + 1, emojiEnd), drawX, y);
            i = emojiEnd;
            segmentStart = i + 1;
         }
      }

      if (segmentStart < text.length()) {
         String segment = text.substring(segmentStart);
         if (guiGraphics != null) {
            guiGraphics.text(this.font, segment, drawX, y, QuestTextFormatting.opaque(color), false);
         }

         drawX += this.font.width(segment);
      }

      return drawX;
   }

   private int drawEmoji(GuiGraphicsExtractor guiGraphics, String name, int x, int y) {
      int size = QuestEditorEmojis.glyphSize();
      QuestEditorEmojis.render(guiGraphics, name, x, y, size);
      return x + size;
   }

   private int drawStyledSegment(
      GuiGraphicsExtractor guiGraphics, String text, int x, int y, int color, boolean bold, boolean italic, boolean encrypted, boolean highlight
   ) {
      if (highlight && text != null && !text.isEmpty()) {
         int drawX = x;
         int length = Math.max(1, text.length());
         float phase = (float)(Util.getMillis() % 1800L) / 1800.0F;

         for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            float position = (float)i / length;
            float distance = Math.abs(position - phase);
            distance = Math.min(distance, 1.0F - distance);
            float shine = Mth.clamp(1.0F - distance / 0.22F, 0.0F, 1.0F);
            int shineColor = this.lightenColor(color, 44 + Math.round(110.0F * shine));
            Component component = Component.literal(ch)
               .withStyle(Style.EMPTY.withColor(shineColor).withBold(bold).withItalic(italic).withObfuscated(encrypted));
            guiGraphics.text(this.font, component, drawX, y, QuestTextFormatting.opaque(shineColor), false);
            drawX += this.font.width(component);
         }

         return drawX;
      } else {
         Component component = Component.literal(text).withStyle(Style.EMPTY.withColor(color).withBold(bold).withItalic(italic).withObfuscated(encrypted));
         guiGraphics.text(this.font, component, x, y, QuestTextFormatting.opaque(color), false);
         return x + this.font.width(component);
      }
   }

   private int lightenColor(int color, int amount) {
      int r = Math.min(255, (color >>> 16 & 0xFF) + amount);
      int g = Math.min(255, (color >>> 8 & 0xFF) + amount);
      int b = Math.min(255, (color & 0xFF) + amount);
      return r << 16 | g << 8 | b;
   }

   private boolean startsWithColorToken(String text, int index) {
      return index + 1 < text.length() && text.charAt(index) == '/' && this.isColorTokenCode(text.charAt(index + 1));
   }

   private int formatColor(char code, int fallback) {
      return switch (Character.toLowerCase(code)) {
         case 'a' -> GuiTextColors.color("colorCodeA", Config.colorCode('a', fallback));
         case 'b' -> GuiTextColors.color("colorCodeB", Config.colorCode('b', fallback));
         default -> fallback;
         case 'g' -> GuiTextColors.color("colorCodeG", Config.colorCode('g', fallback));
         case 'o' -> GuiTextColors.color("colorCodeO", Config.colorCode('o', fallback));
         case 'p' -> GuiTextColors.color("colorCodeP", Config.colorCode('p', fallback));
         case 'r' -> GuiTextColors.color("colorCodeR", Config.colorCode('r', fallback));
         case 'w' -> GuiTextColors.color("colorCodeW", Config.colorCode('w', fallback));
         case 'x' -> this.textColor & 16777215;
         case 'y' -> GuiTextColors.color("colorCodeY", Config.colorCode('y', fallback));
      };
   }

   private boolean isColorTokenCode(char code) {
      return switch (Character.toLowerCase(code)) {
         case 'a', 'b', 'e', 'g', 'h', 'i', 'l', 'o', 'p', 'r', 'w', 'x', 'y' -> true;
         default -> false;
      };
   }

   private long packRenderResult(int endX, int finalColor) {
      return (long)endX << 32 | finalColor & 4294967295L;
   }

   private int unpackEndX(long packed) {
      return (int)(packed >> 32);
   }

   private int unpackFinalColor(long packed) {
      return (int)packed;
   }

   private void seekCursorScreen(double mouseX, double mouseY) {
      double safeScale = this.textScale <= 0.0F ? 1.0 : this.textScale;
      double d0 = (mouseX - this.getX() - this.innerPadding()) / safeScale;
      double d1 = (mouseY - this.getY() - this.innerPadding() + this.scrollAmount()) / safeScale;
      this.textField.seekCursorToPoint(d0, d1);
   }

   @Override
   public void setFocused(boolean focused) {
      super.setFocused(focused);
      if (focused) {
         this.focusedTime = Util.getMillis();
      }

      Minecraft client = Minecraft.getInstance();
      if (client != null) {
         client.onTextInputFocusChange(this, focused);
      }
   }
}
