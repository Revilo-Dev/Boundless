package net.revilodev.boundless.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.client.editor.QuestEditorControls;
import net.revilodev.boundless.client.editor.QuestEditorEmojis;
import net.revilodev.boundless.client.editor.ScaledMultiLineEditBox;

public final class StickerTextEditorScreen extends Screen {
   private static final Identifier EMOJI_GUI = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/emoji-gui.png");
   private static final Identifier PANEL_GUI = Identifier.fromNamespaceAndPath("boundless", "textures/gui/20x20-9-slice.png");
   private static final int PANEL_WIDTH = 280;
   private static final int PANEL_HEIGHT = 132;
   private static final int EMOJI_WIDTH = 81;
   private static final int EMOJI_HEIGHT = 112;
   private static final int EMOJI_COLUMNS = 4;
   private static final int EMOJI_ROWS = 5;
   private final Screen parent;
   private final String initialText;
   private final Consumer<String> onSave;
   private final List<QuestEditorControls.TextInsertButton> formatButtons = new ArrayList<>();
   private ScaledMultiLineEditBox textBox;
   private int panelX;
   private int panelY;
   private int emojiPage;

   public StickerTextEditorScreen(Screen parent, String initialText, Consumer<String> onSave) {
      super(Component.literal("Edit tree text"));
      this.parent = parent;
      this.initialText = initialText == null ? "" : initialText;
      this.onSave = onSave;
   }

   protected void init() {
      this.formatButtons.clear();
      this.panelX = (this.width - 280) / 2;
      this.panelY = (this.height - 132) / 2;
      int textX = this.panelX + 7;
      int textWidth = 181;
      this.textBox = new ScaledMultiLineEditBox(
         this.font, textX, this.panelY + 17, textWidth, 48, Component.literal("Sticker text"), Component.empty(), 0.85F, true
      );
      this.textBox.setCharacterLimit(1024);
      this.textBox.setValue(this.initialText);
      this.textBox.setFocused(true);
      this.addRenderableWidget(this.textBox);
      int x = textX;
      int y = this.panelY + 70;
      x = this.addFormatButton(x, y, 12, "<", "__undo__", -11908534, 0.75F);
      x = this.addFormatButton(x, y, 12, ">", "__redo__", -11908534, 0.75F);
      x = this.addFormatButton(x, y, 12, "X", "/x", -11908534, 0.75F);
      x = this.addFormatButton(x, y, 9, "", "/r", -43691, 1.0F);
      x = this.addFormatButton(x, y, 9, "", "/g", -11141291, 1.0F);
      x = this.addFormatButton(x, y, 9, "", "/b", -11184641, 1.0F);
      x = this.addFormatButton(x, y, 9, "", "/w", -11141121, 1.0F);
      x = this.addFormatButton(x, y, 9, "", "/y", -171, 1.0F);
      x = this.addFormatButton(x, y, 9, "", "/o", -22016, 1.0F);
      x = this.addFormatButton(x, y, 9, "", "/a", -5592406, 1.0F);
      x = this.addFormatButton(x, y, 9, "", "/p", -5614081, 1.0F);
      x = this.addFormatButton(x, y, 12, "B", "/l", -11184811, 0.75F);
      x = this.addFormatButton(x, y, 12, "I", "/i", -11184811, 0.75F);
      x = this.addFormatButton(x, y, 12, "E", "/e", -11184811, 0.75F);
      this.addFormatButton(x, y, 12, "H", "/h", -8947917, 0.75F);
      this.addRenderableWidget(Button.builder(Component.literal("Save"), button -> this.save()).bounds(textX, this.panelY + 99, 86, 20).build());
      this.addRenderableWidget(Button.builder(Component.literal("Cancel"), button -> this.onClose()).bounds(textX + 95, this.panelY + 99, 86, 20).build());
   }

   private int addFormatButton(int x, int y, int width, String label, String action, int color, float scale) {
      QuestEditorControls.TextInsertButton button = new QuestEditorControls.TextInsertButton(x, y, width, label, action, color, scale, this::applyFormat);
      this.formatButtons.add(button);
      this.addRenderableWidget(button);
      return x + width + 2;
   }

   private void applyFormat(String action) {
      if ("__undo__".equals(action)) {
         this.textBox.undo();
      } else if ("__redo__".equals(action)) {
         this.textBox.redo();
      } else {
         this.textBox.wrapSelection(action, "/x");
      }

      this.textBox.setFocused(true);
   }

   private void save() {
      if (this.onSave != null) {
         this.onSave.accept(this.textBox.getValue());
      }

      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      if (this.parent != null) {
         this.parent.extractRenderState(graphics, mouseX, mouseY, partialTick);
      }

      graphics.pose().pushMatrix();
      graphics.nextStratum();
      graphics.fill(0, 0, this.width, this.height, -1610612736);
      this.renderNineSlice(graphics, this.panelX, this.panelY, 280, 132);
      graphics.text(this.font, this.title, this.panelX + 7, this.panelY + 5, -16777216, false);
      this.renderEmojiPanel(graphics);

      for (QuestEditorControls.TextInsertButton button : this.formatButtons) {
         String action = button.insertText();
         button.active = !"__undo__".equals(action) || this.textBox.canUndo();
         if ("__redo__".equals(action)) {
            button.active = this.textBox.canRedo();
         }
      }

      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      graphics.pose().popMatrix();
   }

   private void renderNineSlice(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
      int slice = 5;
      int center = 10;
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x, y, 0.0F, 0.0F, slice, slice, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x + width - slice, y, 15.0F, 0.0F, slice, slice, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x, y + height - slice, 0.0F, 15.0F, slice, slice, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x + width - slice, y + height - slice, 15.0F, 15.0F, slice, slice, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x + slice, y, slice, 0.0F, width - slice * 2, slice, center, slice, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x + slice, y + height - slice, slice, 15.0F, width - slice * 2, slice, center, slice, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x, y + slice, 0.0F, slice, slice, height - slice * 2, slice, center, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x + width - slice, y + slice, 15.0F, slice, slice, height - slice * 2, slice, center, 20, 20);
      graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL_GUI, x + slice, y + slice, slice, slice, width - slice * 2, height - slice * 2, center, center, 20, 20);
   }

   private void renderEmojiPanel(GuiGraphicsExtractor graphics) {
      int x = this.panelX + 280 - 81 - 5;
      int y = this.panelY + 15;
      graphics.blit(RenderPipelines.GUI_TEXTURED, EMOJI_GUI, x, y, 0.0F, 0.0F, 81, 112, 81, 112);
      graphics.centeredText(this.font, Component.literal("Emojis"), x + 40, y + 1, -1);
      List<String> emojis = QuestEditorEmojis.names();
      int start = this.emojiPage * 4 * 5;

      for (int index = 0; index < 20 && start + index < emojis.size(); index++) {
         int drawX = x + 4 + index % 4 * 18;
         int drawY = y + 10 + index / 4 * 18;
         graphics.blit(RenderPipelines.GUI_TEXTURED, QuestEditorEmojis.texture(emojis.get(start + index)), drawX + 1, drawY + 1, 0.0F, 0.0F, 16, 16, 16, 16);
      }

      int maxPage = Math.max(0, (emojis.size() - 1) / 20);
      graphics.text(this.font, "<", x + 8, y + 101, this.emojiPage > 0 ? -16777216 : -12303292, false);
      graphics.text(this.font, ">", x + 81 - 12, y + 101, this.emojiPage < maxPage ? -16777216 : -12303292, false);
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      return event.button() == 1 && this.clickEmojiPanel(event.x(), event.y()) ? true : super.mouseClicked(event, doubleClick);
   }

   private boolean clickEmojiPanel(double mouseX, double mouseY) {
      int x = this.panelX + 280 - 81 - 5;
      int y = this.panelY + 15;
      if (!(mouseX < x) && !(mouseX >= x + 81) && !(mouseY < y) && !(mouseY >= y + 112)) {
         List<String> emojis = QuestEditorEmojis.names();
         int maxPage = Math.max(0, (emojis.size() - 1) / 20);
         if (mouseY >= y + 99) {
            if (mouseX < x + 24) {
               this.emojiPage = Math.max(0, this.emojiPage - 1);
            } else if (mouseX > x + 81 - 24) {
               this.emojiPage = Math.min(maxPage, this.emojiPage + 1);
            }

            return true;
         } else {
            if (mouseY < y + 10) {
               return true;
            }

            int column = (int)((mouseX - x - 4.0) / 18.0);
            int row = (int)((mouseY - y - 10.0) / 18.0);
            if (column >= 0 && column < 4 && row >= 0 && row < 5) {
               int index = this.emojiPage * 4 * 5 + row * 4 + column;
               if (index < emojis.size()) {
                  this.textBox.insertText(QuestEditorEmojis.text(emojis.get(index)));
                  this.textBox.setFocused(true);
               }

               return true;
            } else {
               return true;
            }
         }
      } else {
         return false;
      }
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }

   public boolean isPauseScreen() {
      return false;
   }
}
