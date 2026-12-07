package net.revilodev.boundless.client.editor;

import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

public final class QuestEditorRowControls {
   private static final Identifier TAB_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab.png");
   private static final Identifier TAB_SELECTED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab_selected.png");
   private static final int TAB_W = 35;
   private static final int TAB_H = 27;
   private static final int ENTRY_ROW_H = 14;
   private static final int ENTRY_REMOVE_BTN_W = 10;
   private static final int ENTRY_TYPE_BTN_W = 24;
   private static final int ENTRY_ITEM_PICK_BTN_W = 12;
   private static final int ENTRY_COUNT_BTN_W = 12;
   private static final float ENTRY_COUNT_TEXT_SCALE = 0.55F;
   private static final float ENTRY_TYPE_TEXT_SCALE = 0.45F;
   private static final float ENTRY_TYPE_MIN_TEXT_SCALE = 0.3F;

   private QuestEditorRowControls() {
   }

   public static final class EditorTabButton extends AbstractButton {
      private final String tooltip;
      private final String iconId;
      private final Identifier iconTexture;
      private final QuestEditorModels.Mode targetMode;
      private final BooleanSupplier canSelect;
      private final Supplier<QuestEditorModels.Mode> currentMode;
      private final Consumer<QuestEditorModels.Mode> onSelect;

      public EditorTabButton(
         String tooltip,
         String iconId,
         QuestEditorModels.Mode targetMode,
         BooleanSupplier canSelect,
         Supplier<QuestEditorModels.Mode> currentMode,
         Consumer<QuestEditorModels.Mode> onSelect
      ) {
         this(tooltip, iconId, null, targetMode, canSelect, currentMode, onSelect);
      }

      public EditorTabButton(
         String tooltip,
         Identifier iconTexture,
         QuestEditorModels.Mode targetMode,
         BooleanSupplier canSelect,
         Supplier<QuestEditorModels.Mode> currentMode,
         Consumer<QuestEditorModels.Mode> onSelect
      ) {
         this(tooltip, "", iconTexture, targetMode, canSelect, currentMode, onSelect);
      }

      private EditorTabButton(
         String tooltip,
         String iconId,
         Identifier iconTexture,
         QuestEditorModels.Mode targetMode,
         BooleanSupplier canSelect,
         Supplier<QuestEditorModels.Mode> currentMode,
         Consumer<QuestEditorModels.Mode> onSelect
      ) {
         super(0, 0, 35, 27, Component.empty());
         this.tooltip = tooltip == null ? "" : tooltip;
         this.iconId = iconId == null ? "" : iconId;
         this.iconTexture = iconTexture;
         this.targetMode = targetMode;
         this.canSelect = canSelect;
         this.currentMode = currentMode;
         this.onSelect = onSelect;
      }

      public String tooltip() {
         return this.tooltip;
      }

      public void onPress(InputWithModifiers input) {
         if ((this.canSelect == null || this.canSelect.getAsBoolean()) && (this.currentMode == null || this.currentMode.get() != this.targetMode)) {
            if (this.onSelect != null) {
               this.onSelect.accept(this.targetMode);
            }
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean selected = this.currentMode != null && this.currentMode.get() == this.targetMode;
         int renderX = this.getX() + 1 - (selected ? 1 : 0);
         gg.blit(
            RenderPipelines.GUI_TEXTURED,
            selected ? QuestEditorRowControls.TAB_SELECTED_TEX : QuestEditorRowControls.TAB_TEX,
            renderX,
            this.getY(),
            0.0F,
            0.0F,
            35,
            27,
            35,
            27
         );
         int iconX = renderX + 9;
         int iconY = this.getY() + 5;
         if (this.iconTexture != null) {
            gg.blit(RenderPipelines.GUI_TEXTURED, this.iconTexture, iconX, iconY, 0.0F, 0.0F, 16, 16, 16, 16);
         } else {
            ItemStack icon = QuestEditorItemIcons.iconStackFromId(this.iconId);
            if (!icon.isEmpty()) {
               gg.item(icon, iconX, iconY);
            }
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class EntryCountBox extends EditBox {
      private final QuestEditorModels.EntryRowKind kind;
      private final QuestEditorRowControls.EntryCountHandler countHandler;
      private int row;
      private boolean settingValue;

      public EntryCountBox(Font font, QuestEditorModels.EntryRowKind kind, int row, QuestEditorRowControls.EntryCountHandler countHandler) {
         super(font, 0, 0, 12, 14, Component.literal("count"));
         this.kind = kind;
         this.row = row;
         this.countHandler = countHandler;
         this.setMaxLength(3);
         this.setBordered(true);
         this.setTooltip(Tooltip.create(Component.literal("count")));
         this.setValue("1");
         this.setResponder(this::handleValueChanged);
      }

      public void setRow(int row) {
         this.row = row;
      }

      public void setValueSilently(String value) {
         this.settingValue = true;

         try {
            this.setValue(value);
         } finally {
            this.settingValue = false;
         }
      }

      public void selectAllText() {
         this.setCursorPosition(0);
         this.setHighlightPos(this.getValue().length());
      }

      private void handleValueChanged(String value) {
         if (!this.settingValue) {
            String digits = this.safe(value).replaceAll("[^0-9]", "");
            if (!digits.equals(value)) {
               int cursor = Math.min(digits.length(), this.getCursorPosition());
               this.setValueSilently(digits);
               this.setCursorPosition(cursor);
            }

            if (digits.isBlank()) {
               this.updateRowCount(1);
            } else {
               int count;
               try {
                  count = Math.max(1, Integer.parseInt(digits));
               } catch (NumberFormatException ignored) {
                  count = 1;
               }

               String normalized = Integer.toString(count);
               if (!normalized.equals(value)) {
                  int cursor = Math.min(normalized.length(), this.getCursorPosition());
                  this.setValueSilently(normalized);
                  this.setCursorPosition(cursor);
               }

               this.updateRowCount(count);
            }
         }
      }

      private void updateRowCount(int count) {
         if (this.countHandler != null) {
            this.countHandler.update(this.kind, this.row, count);
         }
      }

      public void setFocused(boolean focused) {
         boolean wasFocused = this.isFocused();
         super.setFocused(focused);
         if (wasFocused && !focused && this.safe(this.getValue()).trim().isBlank()) {
            this.setValueSilently("1");
            this.updateRowCount(1);
         }
      }

      public void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         boolean focused = this.isFocused();
         int bg = -16777216;
         int border = focused ? -1 : (hovered ? -2039584 : -7697782);
         gg.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), bg);
         gg.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + 1, border);
         gg.fill(this.getX(), this.getY() + this.getHeight() - 1, this.getX() + this.getWidth(), this.getY() + this.getHeight(), border);
         gg.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.getHeight(), border);
         gg.fill(this.getX() + this.getWidth() - 1, this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), border);
         if (focused) {
            gg.fill(this.getX() + 2, this.getY() + 2, this.getX() + this.getWidth() - 2, this.getY() + this.getHeight() - 2, -15724528);
         }

         String text = this.getValue();
         Font font = Minecraft.getInstance().font;
         int textW = Math.round(font.width(text) * 0.55F);
         int textH = Math.round(9.0F * 0.55F);
         int textX = this.getX() + (this.getWidth() - textW) / 2;
         int textY = this.getY() + (this.getHeight() - textH) / 2;
         gg.pose().pushMatrix();
         gg.pose().translate(textX, textY);
         gg.pose().scale(0.55F, 0.55F);
         gg.text(font, text, 0, 0, -1, false);
         gg.pose().popMatrix();
         if (focused && Util.getMillis() / 300L % 2L == 0L) {
            int cursorPos = Math.max(0, Math.min(this.getCursorPosition(), text.length()));
            int cursorOffset = Math.round(font.width(text.substring(0, cursorPos)) * 0.55F);
            int cursorX = textX + cursorOffset;
            gg.fill(cursorX, this.getY() + 2, cursorX + 1, this.getY() + this.getHeight() - 2, -1);
         }
      }

      private String safe(String value) {
         return value == null ? "" : value;
      }
   }

   @FunctionalInterface
   public interface EntryCountHandler {
      void update(QuestEditorModels.EntryRowKind var1, int var2, int var3);
   }

   public static final class EntryItemPickerButton extends AbstractButton {
      private final QuestEditorModels.EntryRowKind kind;
      private final BiFunction<QuestEditorModels.EntryRowKind, Integer, ItemStack> selectedStackProvider;
      private final BiFunction<QuestEditorModels.EntryRowKind, Integer, String> typeProvider;
      private final BiFunction<QuestEditorModels.EntryRowKind, Integer, Boolean> openPicker;
      private int row;

      public EntryItemPickerButton(
         QuestEditorModels.EntryRowKind kind,
         int row,
         BiFunction<QuestEditorModels.EntryRowKind, Integer, Boolean> openPicker,
         BiFunction<QuestEditorModels.EntryRowKind, Integer, ItemStack> selectedStackProvider,
         BiFunction<QuestEditorModels.EntryRowKind, Integer, String> typeProvider
      ) {
         super(0, 0, 12, 14, Component.empty());
         this.kind = kind;
         this.row = row;
         this.openPicker = openPicker;
         this.selectedStackProvider = selectedStackProvider;
         this.typeProvider = typeProvider;
      }

      public void setRow(int row) {
         this.row = row;
      }

      public void onPress(InputWithModifiers input) {
         if (this.openPicker != null) {
            this.openPicker.apply(this.kind, this.row);
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         boolean focused = this.isFocused();
         int bg = !hovered && !focused ? -16777216 : -15724528;
         int border = !hovered && !focused ? -7697782 : -1;
         gg.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), bg);
         gg.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + 1, border);
         gg.fill(this.getX(), this.getY() + this.getHeight() - 1, this.getX() + this.getWidth(), this.getY() + this.getHeight(), border);
         gg.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.getHeight(), border);
         gg.fill(this.getX() + this.getWidth() - 1, this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), border);
         ItemStack stack = this.selectedStackProvider == null ? ItemStack.EMPTY : this.selectedStackProvider.apply(this.kind, this.row);
         String type = this.typeProvider == null ? "" : this.typeProvider.apply(this.kind, this.row);
         if (!stack.isEmpty()) {
            gg.pose().pushMatrix();
            gg.pose().translate(this.getX() + 2.0F, this.getY() + 2.0F);
            gg.pose().scale(0.5F, 0.5F);
            if ("effect".equals(type)) {
               QuestEditorItemIcons.renderEffectPickerIcon(gg, stack, 0, 0);
            } else {
               gg.item(stack, 0, 0);
            }

            gg.pose().popMatrix();
         } else {
            gg.text(Minecraft.getInstance().font, "?", this.getX() + 3, this.getY() + 2, -256, false);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class EntryRemoveButton extends AbstractButton {
      private final QuestEditorModels.EntryRowKind kind;
      private final QuestEditorRowControls.RemoveEntryHandler onRemove;

      public EntryRemoveButton(QuestEditorModels.EntryRowKind kind, QuestEditorRowControls.RemoveEntryHandler onRemove) {
         super(0, 0, 10, 14, Component.literal("X"));
         this.kind = kind;
         this.onRemove = onRemove;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onRemove != null) {
            this.onRemove.remove(this.kind, this);
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         int bg = this.active ? (this.isMouseOver(mouseX, mouseY) ? -1436935654 : -1439034862) : 1429869074;
         int fg = this.active ? -43691 : -8372160;
         gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
         gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, -4144960);
         gg.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, -4144960);
         gg.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, -4144960);
         gg.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, -4144960);
         Font font = Minecraft.getInstance().font;
         gg.text(font, "X", this.getX() + (this.width - font.width("X")) / 2, this.getY() + (this.height - 9) / 2, fg, false);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class EntryTypeButton extends AbstractButton {
      private final QuestEditorModels.EntryRowKind kind;
      private final QuestEditorRowControls.OpenTypeMenuHandler openTypeMenu;
      private final BiFunction<QuestEditorModels.EntryRowKind, Integer, String> labelProvider;
      private int row;

      public EntryTypeButton(
         QuestEditorModels.EntryRowKind kind,
         int row,
         QuestEditorRowControls.OpenTypeMenuHandler openTypeMenu,
         BiFunction<QuestEditorModels.EntryRowKind, Integer, String> labelProvider
      ) {
         super(0, 0, 24, 14, Component.empty());
         this.kind = kind;
         this.row = row;
         this.openTypeMenu = openTypeMenu;
         this.labelProvider = labelProvider;
      }

      public void setRow(int row) {
         this.row = row;
      }

      public void onPress(InputWithModifiers input) {
         if (this.openTypeMenu != null) {
            this.openTypeMenu.open(this.kind, this.row, this.getX(), this.getY(), this.getWidth());
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         String text = this.labelProvider == null ? "" : this.labelProvider.apply(this.kind, this.row);
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         boolean focused = this.isFocused();
         int bg = !hovered && !focused ? -16777216 : -15724528;
         int border = !hovered && !focused ? -7697782 : -1;
         gg.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), bg);
         gg.fill(this.getX(), this.getY(), this.getX() + this.getWidth(), this.getY() + 1, border);
         gg.fill(this.getX(), this.getY() + this.getHeight() - 1, this.getX() + this.getWidth(), this.getY() + this.getHeight(), border);
         gg.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.getHeight(), border);
         gg.fill(this.getX() + this.getWidth() - 1, this.getY(), this.getX() + this.getWidth(), this.getY() + this.getHeight(), border);
         Font font = Minecraft.getInstance().font;
         float availableWidth = Math.max(1, this.getWidth() - 3);
         float textScale = Math.max(0.3F, Math.min(0.45F, availableWidth / Math.max(1, font.width(text))));
         int textW = Math.round(font.width(text) * textScale);
         int tx = this.getX() + (this.getWidth() - textW) / 2;
         gg.pose().pushMatrix();
         gg.pose().translate(tx, this.getY() + 3);
         gg.pose().scale(textScale, textScale);
         gg.text(font, text, 0, 0, -256, false);
         gg.pose().popMatrix();
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class IconPickerBox extends EditBox {
      public IconPickerBox(Font font, Component message) {
         super(font, 0, 0, 20, 20, message);
      }

      public void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      }
   }

   @FunctionalInterface
   public interface OpenTypeMenuHandler {
      void open(QuestEditorModels.EntryRowKind var1, int var2, int var3, int var4, int var5);
   }

   @FunctionalInterface
   public interface RemoveEntryHandler {
      void remove(QuestEditorModels.EntryRowKind var1, QuestEditorRowControls.EntryRemoveButton var2);
   }
}
