package net.revilodev.boundless.client.editor;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.client.editor.QuestEditorModels.EntryRowKind;
import net.revilodev.boundless.client.editor.QuestEditorModels.Mode;

import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

// editor row controls
public final class QuestEditorRowControls {
    private static final ResourceLocation TAB_TEX =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab.png");
    private static final ResourceLocation TAB_SELECTED_TEX =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab_selected.png");
    private static final ResourceLocation REMOVE_TEX =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject.png");
    private static final ResourceLocation REMOVE_HOVER_TEX =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject_hovered.png");
    private static final ResourceLocation REMOVE_DISABLED_TEX =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject_disabled.png");
    private static final int TAB_W = 35;
    private static final int TAB_H = 27;
    private static final int ENTRY_ROW_H = 16;
    private static final int ENTRY_REMOVE_BTN_W = 16;
    private static final int ENTRY_TYPE_BTN_W = 24;
    private static final int ENTRY_ITEM_PICK_BTN_W = 12;
    private static final int ENTRY_COUNT_BTN_W = 12;
    private static final float ENTRY_COUNT_TEXT_SCALE = 0.55f;
    private static final float ENTRY_TYPE_TEXT_SCALE = 0.45f;
    private static final float ENTRY_TYPE_MIN_TEXT_SCALE = 0.3f;
    private static final float ENTRY_ARROW_SCALE = 0.5f;

    private QuestEditorRowControls() {
    }

    @FunctionalInterface
    public interface RemoveEntryHandler {
        void remove(EntryRowKind kind, EntryRemoveButton button);
    }

    @FunctionalInterface
    public interface OpenTypeMenuHandler {
        void open(EntryRowKind kind, int row, int x, int y, int width);
    }

    @FunctionalInterface
    public interface OpenValueMenuHandler {
        void open(EntryRowKind kind, int row, int x, int y, int width);
    }

    @FunctionalInterface
    public interface EntryCountHandler {
        void update(EntryRowKind kind, int row, int count);
    }

    // editor tab button
    public static final class EditorTabButton extends AbstractButton {
        private final String tooltip;
        private final String iconId;
        private final ResourceLocation iconTexture;
        private final Mode targetMode;
        private final BooleanSupplier canSelect;
        private final Supplier<Mode> currentMode;
        private final Consumer<Mode> onSelect;

        public EditorTabButton(String tooltip, String iconId, Mode targetMode, BooleanSupplier canSelect, Supplier<Mode> currentMode, Consumer<Mode> onSelect) {
            this(tooltip, iconId, null, targetMode, canSelect, currentMode, onSelect);
        }

        public EditorTabButton(String tooltip, ResourceLocation iconTexture, Mode targetMode, BooleanSupplier canSelect, Supplier<Mode> currentMode, Consumer<Mode> onSelect) {
            this(tooltip, "", iconTexture, targetMode, canSelect, currentMode, onSelect);
        }

        private EditorTabButton(String tooltip, String iconId, ResourceLocation iconTexture, Mode targetMode, BooleanSupplier canSelect, Supplier<Mode> currentMode, Consumer<Mode> onSelect) {
            super(0, 0, TAB_W, TAB_H, Component.empty());
            this.tooltip = tooltip == null ? "" : tooltip;
            this.iconId = iconId == null ? "" : iconId;
            this.iconTexture = iconTexture;
            this.targetMode = targetMode;
            this.canSelect = canSelect;
            this.currentMode = currentMode;
            this.onSelect = onSelect;
        }

        public String tooltip() {
            return tooltip;
        }

        @Override
        public void onPress() {
            if ((canSelect != null && !canSelect.getAsBoolean()) || currentMode != null && currentMode.get() == targetMode) return;
            if (onSelect != null) onSelect.accept(targetMode);
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            boolean selected = currentMode != null && currentMode.get() == targetMode;
            int renderX = getX() + 1 - (selected ? 1 : 0);
            gg.blit(selected ? TAB_SELECTED_TEX : TAB_TEX, renderX, getY(), 0, 0, TAB_W, TAB_H, TAB_W, TAB_H);
            int iconX = renderX + (TAB_W - 16) / 2;
            int iconY = getY() + 5;
            if (iconTexture != null) {
                gg.blit(iconTexture, iconX, iconY, 0, 0, 16, 16, 16, 16);
                return;
            }
            ItemStack icon = QuestEditorItemIcons.iconStackFromId(iconId);
            if (!icon.isEmpty()) {
                gg.renderItem(icon, iconX, iconY);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
        }
    }

    // entry remove button
   private static final ResourceLocation MOVE_UP = ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_up.png");
   private static final ResourceLocation MOVE_UP_HOVER = ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_up_highlighted.png");
   private static final ResourceLocation MOVE_DOWN = ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_down.png");
   private static final ResourceLocation MOVE_DOWN_HOVER = ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_down_highlighted.png");
   private static void renderEntryButtonFrame(GuiGraphics gg, AbstractButton button, int mouseX, int mouseY) {
      int x = button.getX();
      int y = button.getY();
      int right = x + button.getWidth();
      int bottom = y + button.getHeight();
      boolean highlighted = button.active && (button.isMouseOver(mouseX, mouseY) || button.isFocused());
      int background = highlighted ? -15724528 : -16777216;
      int border = highlighted ? -1 : -7697782;
      gg.fill(x, y, right, bottom, background);
      gg.fill(x, y, right, y + 1, border);
      gg.fill(x, bottom - 1, right, bottom, border);
      gg.fill(x, y, x + 1, bottom, border);
      gg.fill(right - 1, y, right, bottom, border);
   }


    public static final class EntryRemoveButton extends AbstractButton {
        private final EntryRowKind kind;
        private final RemoveEntryHandler onRemove;

        public EntryRemoveButton(EntryRowKind kind, RemoveEntryHandler onRemove) {
            super(0, 0, ENTRY_REMOVE_BTN_W, ENTRY_ROW_H,
                    Component.translatable("ui.boundless.editor.tooltip.delete"));
            this.kind = kind;
            this.onRemove = onRemove;
        }

        public EntryRemoveButton(Component label, Runnable onRemove) {
            super(0, 0, ENTRY_REMOVE_BTN_W, ENTRY_ROW_H, label);
            this.kind = null;
            this.onRemove = (kind, button) -> onRemove.run();
        }

        @Override
        public void onPress() {
            if (onRemove != null) onRemove.remove(kind, this);
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            ResourceLocation texture = !active
                    ? REMOVE_DISABLED_TEX
                    : isMouseOver(mouseX, mouseY) ? REMOVE_HOVER_TEX : REMOVE_TEX;
            gg.blit(texture, getX(), getY(), width, height, 0, 0, 20, 20, 20, 20);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
        }
    }

    // entry type button
    public static final class EntryTypeButton extends AbstractButton {
        private final EntryRowKind kind;
        private final OpenTypeMenuHandler openTypeMenu;
        private final BiFunction<EntryRowKind, Integer, String> labelProvider;
        private int row;

        public EntryTypeButton(EntryRowKind kind, int row, OpenTypeMenuHandler openTypeMenu, BiFunction<EntryRowKind, Integer, String> labelProvider) {
            super(0, 0, ENTRY_TYPE_BTN_W, ENTRY_ROW_H, Component.empty());
            this.kind = kind;
            this.row = row;
            this.openTypeMenu = openTypeMenu;
            this.labelProvider = labelProvider;
        }

        public void setRow(int row) {
            this.row = row;
        }

        @Override
        public void onPress() {
            if (openTypeMenu != null) openTypeMenu.open(kind, row, getX(), getY(), getWidth());
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            String text = labelProvider == null ? "" : labelProvider.apply(kind, row);
            renderCompactButton(gg, this, text, mouseX, mouseY);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
        }
    }

    // entry value dropdown button
    public static final class EntryValueButton extends AbstractButton {
        private final EntryRowKind kind;
        private final OpenValueMenuHandler openValueMenu;
        private final BiFunction<EntryRowKind, Integer, String> labelProvider;
        private int row;

        public EntryValueButton(EntryRowKind kind, int row, OpenValueMenuHandler openValueMenu,
                                BiFunction<EntryRowKind, Integer, String> labelProvider) {
            super(0, 0, ENTRY_TYPE_BTN_W, ENTRY_ROW_H, Component.empty());
            this.kind = kind;
            this.row = row;
            this.openValueMenu = openValueMenu;
            this.labelProvider = labelProvider;
        }

        public void setRow(int row) {
            this.row = row;
        }

        @Override
        public void onPress() {
            if (openValueMenu != null) openValueMenu.open(kind, row, getX(), getY(), getWidth());
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            String text = labelProvider == null ? "" : labelProvider.apply(kind, row);
            renderCompactButton(gg, this, text, mouseX, mouseY);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narration) {
        }
    }

    private static void renderCompactButton(GuiGraphics gg, AbstractButton button, String text,
                                            int mouseX, int mouseY) {
        boolean hovered = button.isMouseOver(mouseX, mouseY);
        boolean focused = button.isFocused();
        int bg = hovered || focused ? 0xFF101010 : 0xFF000000;
        int border = hovered || focused ? 0xFFFFFFFF : 0xFF8A8A8A;
        int x = button.getX();
        int y = button.getY();
        int width = button.getWidth();
        int height = button.getHeight();
        gg.fill(x, y, x + width, y + height, bg);
        gg.fill(x, y, x + width, y + 1, border);
        gg.fill(x, y + height - 1, x + width, y + height, border);
        gg.fill(x, y, x + 1, y + height, border);
        gg.fill(x + width - 1, y, x + width, y + height, border);
        Font font = Minecraft.getInstance().font;
        String arrow = "\u25BC";
        int arrowWidth = Math.round(font.width(arrow) * ENTRY_ARROW_SCALE);
        float availableWidth = Math.max(1, width - arrowWidth - 5);
        float textScale = Math.max(ENTRY_TYPE_MIN_TEXT_SCALE,
                Math.min(ENTRY_TYPE_TEXT_SCALE, availableWidth / Math.max(1, font.width(text))));
        int textW = Math.round(font.width(text) * textScale);
        int textX = x + (width - arrowWidth - 2 - textW) / 2;
        gg.pose().pushPose();
        gg.pose().translate(textX, y + (height - Math.round(font.lineHeight * textScale)) / 2f, 0f);
        gg.pose().scale(textScale, textScale, 1f);
        gg.drawString(font, text, 0, 0, 0xFFFFFF00, false);
        gg.pose().popPose();
        gg.pose().pushPose();
        gg.pose().translate(x + width - arrowWidth - 2,
                y + (height - Math.round(font.lineHeight * ENTRY_ARROW_SCALE)) / 2f + 1, 0f);
        gg.pose().scale(ENTRY_ARROW_SCALE, ENTRY_ARROW_SCALE, 1f);
        gg.drawString(font, arrow, 0, 0, 0xFFFFFF00, false);
        gg.pose().popPose();
    }

    // entry item picker button
   public static final class EntryItemPickerButton extends AbstractButton {
      private final EntryRowKind kind;
      private final BiFunction<EntryRowKind, Integer, ItemStack> selectedStackProvider;
      private final BiFunction<EntryRowKind, Integer, String> typeProvider;
      private final BiFunction<EntryRowKind, Integer, Boolean> openPicker;
      private final Supplier<String> iconProvider;
      private int row;

      public EntryItemPickerButton(
         EntryRowKind kind,
         int row,
         BiFunction<EntryRowKind, Integer, Boolean> openPicker,
         BiFunction<EntryRowKind, Integer, ItemStack> selectedStackProvider,
         BiFunction<EntryRowKind, Integer, String> typeProvider
      ) {
         this(kind, row, openPicker, selectedStackProvider, typeProvider, null);
      }

      public EntryItemPickerButton(Component label, Runnable openPicker, Supplier<String> iconProvider) {
         this(null, 0, (kind, row) -> {
            openPicker.run();
            return true;
         }, null, null, iconProvider);
         this.setMessage(label);
      }

      private EntryItemPickerButton(
         EntryRowKind kind,
         int row,
         BiFunction<EntryRowKind, Integer, Boolean> openPicker,
         BiFunction<EntryRowKind, Integer, ItemStack> selectedStackProvider,
         BiFunction<EntryRowKind, Integer, String> typeProvider,
         Supplier<String> iconProvider
      ) {
         super(0, 0, ENTRY_ITEM_PICK_BTN_W, ENTRY_ROW_H, Component.empty());
         this.kind = kind;
         this.row = row;
         this.openPicker = openPicker;
         this.selectedStackProvider = selectedStackProvider;
         this.typeProvider = typeProvider;
         this.iconProvider = iconProvider;
      }

      public void setRow(int row) {
         this.row = row;
      }

      public void onPress() {
         if (this.openPicker != null) {
            this.openPicker.apply(this.kind, this.row);
         }
      }

      protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
         renderEntryButtonFrame(gg, this, mouseX, mouseY);
         String icon = this.iconProvider == null ? "" : this.iconProvider.get();
         ItemStack stack = this.selectedStackProvider == null ? ItemStack.EMPTY : this.selectedStackProvider.apply(this.kind, this.row);
         String type = this.typeProvider == null ? "" : this.typeProvider.apply(this.kind, this.row);
         if (stack.isEmpty() && icon.isBlank()) {
            gg.drawString(Minecraft.getInstance().font, "?", this.getX() + 3, this.getY() + 2, -256, false);
            return;
         }

         gg.pose().pushPose();
         gg.pose().translate(this.getX() + 2.0F, this.getY() + 2.0F, 0f);
         gg.pose().scale(0.5F, 0.5F, 1f);
         if (!icon.isBlank()) {
            QuestEditorItemIcons.renderIcon(gg, icon, 0, 0);
         } else if ("effect".equals(type)) {
            QuestEditorItemIcons.renderEffectPickerIcon(gg, stack, 0, 0);
         } else {
            gg.renderItem(stack, 0, 0);
         }
         gg.pose().popPose();
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class EntryMoveButton extends AbstractButton {
      private final boolean up;
      private final Runnable onMove;

      public EntryMoveButton(Component label, boolean up, Runnable onMove) {
         super(0, 0, ENTRY_ITEM_PICK_BTN_W, ENTRY_ROW_H, label);
         this.up = up;
         this.onMove = onMove;
      }

      @Override
      public void onPress() {
         this.onMove.run();
      }

      @Override
      protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
         renderEntryButtonFrame(gg, this, mouseX, mouseY);
         boolean highlighted = this.active && (this.isMouseOver(mouseX, mouseY) || this.isFocused());
         ResourceLocation texture = this.up ? (highlighted ? MOVE_UP_HOVER : MOVE_UP) : (highlighted ? MOVE_DOWN_HOVER : MOVE_DOWN);
         // the original sprites offset their arrows for stacked controls
         if (!active) gg.setColor(0.5f, 0.5f, 0.5f, 1f);
         gg.blit(texture, getX() + 2, getY() + 5, 8, 6, 18f, up ? 5f : 20f, 11, 7, 32, 32);
         if (!active) gg.setColor(1f, 1f, 1f, 1f);
      }

      @Override
      protected void updateWidgetNarration(NarrationElementOutput narration) {
         this.defaultButtonNarrationText(narration);
      }
   }

    // entry count box
    public static final class EntryCountBox extends EditBox {
        private final EntryRowKind kind;
        private final EntryCountHandler countHandler;
        private int row;
        private boolean settingValue;

        public EntryCountBox(Font font, EntryRowKind kind, int row, EntryCountHandler countHandler) {
            super(font, 0, 0, ENTRY_COUNT_BTN_W, ENTRY_ROW_H,
                    Component.translatable("ui.boundless.editor.field.count"));
            this.kind = kind;
            this.row = row;
            this.countHandler = countHandler;
            setMaxLength(3);
            setBordered(true);
            setTooltip(Tooltip.create(Component.translatable("ui.boundless.editor.field.count")));
            setValue("1");
            setResponder(this::handleValueChanged);
        }

        public void setRow(int row) {
            this.row = row;
        }

        public void setValueSilently(String value) {
            settingValue = true;
            try {
                setValue(value);
            } finally {
                settingValue = false;
            }
        }

        public void selectAllText() {
            setCursorPosition(0);
            setHighlightPos(getValue().length());
        }

        private void handleValueChanged(String value) {
            if (settingValue) return;
            String digits = safe(value).replaceAll("[^0-9]", "");
            if (!digits.equals(value)) {
                int cursor = Math.min(digits.length(), getCursorPosition());
                setValueSilently(digits);
                setCursorPosition(cursor);
            }
            if (digits.isBlank()) {
                updateRowCount(1);
                return;
            }
            int count;
            try {
                count = Math.max(1, Integer.parseInt(digits));
            } catch (NumberFormatException ignored) {
                count = 1;
            }
            String normalized = Integer.toString(count);
            if (!normalized.equals(value)) {
                int cursor = Math.min(normalized.length(), getCursorPosition());
                setValueSilently(normalized);
                setCursorPosition(cursor);
            }
            updateRowCount(count);
        }

        private void updateRowCount(int count) {
            if (countHandler != null) countHandler.update(kind, row, count);
        }

        @Override
        public void setFocused(boolean focused) {
            boolean wasFocused = isFocused();
            super.setFocused(focused);
            if (wasFocused && !focused && safe(getValue()).trim().isBlank()) {
                setValueSilently("1");
                updateRowCount(1);
            }
        }

        @Override
        public void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            boolean hovered = this.isMouseOver(mouseX, mouseY);
            boolean focused = this.isFocused();
            int bg = 0xFF000000;
            int border = focused ? 0xFFFFFFFF : (hovered ? 0xFFE0E0E0 : 0xFF8A8A8A);
            gg.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            gg.fill(getX(), getY(), getX() + getWidth(), getY() + 1, border);
            gg.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(), border);
            gg.fill(getX(), getY(), getX() + 1, getY() + getHeight(), border);
            gg.fill(getX() + getWidth() - 1, getY(), getX() + getWidth(), getY() + getHeight(), border);
            if (focused) {
                gg.fill(getX() + 2, getY() + 2, getX() + getWidth() - 2, getY() + getHeight() - 2, 0xFF101010);
            }

            String text = getValue();
            Font font = Minecraft.getInstance().font;
            int textW = Math.round(font.width(text) * ENTRY_COUNT_TEXT_SCALE);
            int textH = Math.round(font.lineHeight * ENTRY_COUNT_TEXT_SCALE);
            int textX = getX() + (getWidth() - textW) / 2;
            int textY = getY() + (getHeight() - textH) / 2;
            gg.pose().pushPose();
            gg.pose().translate(textX, textY, 0f);
            gg.pose().scale(ENTRY_COUNT_TEXT_SCALE, ENTRY_COUNT_TEXT_SCALE, 1f);
            gg.drawString(font, text, 0, 0, 0xFFFFFFFF, false);
            gg.pose().popPose();
            if (focused && (Util.getMillis() / 300L) % 2L == 0L) {
                int cursorPos = Math.max(0, Math.min(getCursorPosition(), text.length()));
                int cursorOffset = Math.round(font.width(text.substring(0, cursorPos)) * ENTRY_COUNT_TEXT_SCALE);
                int cursorX = textX + cursorOffset;
                gg.fill(cursorX, getY() + 2, cursorX + 1, getY() + getHeight() - 2, 0xFFFFFFFF);
            }
        }

        private String safe(String value) {
            return value == null ? "" : value;
        }
    }

    // invisible text input used by the editor's icon picker overlay
    public static final class IconPickerBox extends EditBox {
        public IconPickerBox(Font font, Component message) {
            super(font, 0, 0, 20, 20, message);
        }

        @Override
        public void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            // The icon overlay is the visual control; never draw the icon id over it.
        }
    }
}
