package net.revilodev.boundless.client.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.GuiTextColors;
import net.revilodev.boundless.client.QuestPanelSlider;
import net.revilodev.boundless.client.QuestSubCategoryHeaderRenderer;
import net.revilodev.boundless.client.QuestTextFormatting;

public final class QuestEditorControls {
   private static final Identifier VANILLA_BUTTON_SPRITE = Identifier.withDefaultNamespace("widget/button");
   private static final Identifier VANILLA_BUTTON_HOVER_SPRITE = Identifier.withDefaultNamespace("widget/button_highlighted");
   private static final Identifier VANILLA_BUTTON_DISABLED_SPRITE = Identifier.withDefaultNamespace("widget/button_disabled");
   private static final Identifier COMPLETE_ICON = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/complete.png");
   private static final Identifier CREATE_BTN_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button.png");
   private static final int CREATE_BTN_TEX_W = 130;
   private static final int CREATE_BTN_TEX_H = 20;
   private static final Identifier TOGGLE_TEX_OFF = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_off.png");
   private static final Identifier TOGGLE_TEX_OFF_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_off-hovered.png");
   private static final Identifier TOGGLE_TEX_ON = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_on.png");
   private static final Identifier TOGGLE_TEX_ON_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_on-hovered.png");
   private static final Identifier LOCK_TEX_ENABLED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_locked.png");
   private static final Identifier LOCK_TEX_DISABLED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_locked_disabled.png");
   private static final Identifier LOCK_TEX_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_locked_hovered.png");
   private static final Identifier BACK_TAB_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/back_tab.png");
   private static final Identifier BACK_TAB_HOVER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/back_tab-hovered.png");
   private static final int TOGGLE_WIDTH = 20;
   private static final int TOGGLE_HEIGHT = 11;
   private static final int BACK_TAB_W = 27;
   private static final int BACK_TAB_H = 17;
   private static final int FORMAT_BAR_H = 9;
   private static final Identifier MOVE_UP_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_up.png");
   private static final Identifier MOVE_DOWN_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_down.png");
   private static final Identifier MOVE_UP_HIGHLIGHTED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_up_highlighted.png");
   private static final Identifier MOVE_DOWN_HIGHLIGHTED_TEX = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/sprites/editor/move_down_highlighted.png"
   );
   private static final int ROW_H = 27;
   private static final int ROW_PAD = 1;
   private static final int LIST_CREATE_BUTTON_W = 127;
   private static final int LIST_CREATE_BUTTON_H = 20;
   private static final int MOVE_ICON_SIZE = 14;
   private static final int MOVE_ICON_INSET_RIGHT = 3;
   private static final int MOVE_ICON_TOP_OFFSET = 1;
   private static final int MOVE_ICON_BOTTOM_OFFSET = 13;
   private static final int EDITOR_SUBHEADER_H = 12;
   private static final int EDITOR_SUBHEADER_GAP = 3;
   private static final String ENTRY_NEW = "__new__";

   private QuestEditorControls() {
   }

   public static final class ActionButton extends AbstractButton {
      private final Runnable onPress;
      private final List<Component> tooltip;

      public ActionButton(int x, int y, int w, int h, Component text, Runnable onPress) {
         this(x, y, w, h, text, List.of(), onPress);
      }

      public ActionButton(int x, int y, int w, int h, Component text, List<Component> tooltip, Runnable onPress) {
         super(x, y, w, h, text);
         this.onPress = onPress;
         this.tooltip = tooltip == null ? List.of() : List.copyOf(tooltip);
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      public void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.active && this.isMouseOver(mouseX, mouseY);
         Identifier sprite = !this.active
            ? QuestEditorControls.VANILLA_BUTTON_DISABLED_SPRITE
            : (hovered ? QuestEditorControls.VANILLA_BUTTON_HOVER_SPRITE : QuestEditorControls.VANILLA_BUTTON_SPRITE);
         gg.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(), this.width, this.height);
         Font font = Minecraft.getInstance().font;
         int textW = font.width(this.getMessage());
         int textX = this.getX() + (this.width - textW) / 2;
         int iconX = textX - 15;
         int textY = this.getY() + (this.height - 9) / 2 + 1;
         int color = this.active ? -1 : -8355712;
         gg.blit(RenderPipelines.GUI_TEXTURED, QuestEditorControls.COMPLETE_ICON, iconX, this.getY() + (this.height - 9) / 2, 0.0F, 0.0F, 9, 9, 9, 9);
         gg.text(font, this.getMessage(), textX, textY, color, false);
         if (hovered && !this.tooltip.isEmpty()) {
            QuestEditorTooltips.renderComponents(gg, font, this.tooltip, mouseX, mouseY);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class BackButton extends AbstractButton {
      private final Runnable onPress;

      public BackButton(int x, int y, Runnable onPress) {
         super(x, y, 27, 17, Component.empty());
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         Identifier tex = hovered ? QuestEditorControls.BACK_TAB_HOVER_TEX : QuestEditorControls.BACK_TAB_TEX;
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class CompactActionButton extends AbstractButton {
      private final Runnable onPress;

      public CompactActionButton(int x, int y, int w, int h, Component text, Runnable onPress) {
         super(x, y, w, h, text);
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         int bg = !this.active ? -12961222 : (this.isMouseOver(mouseX, mouseY) ? -9803158 : -11184811);
         int border = this.active ? -6645094 : -10066330;
         gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
         gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, border);
         gg.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, border);
         gg.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, border);
         gg.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, border);
         Font font = Minecraft.getInstance().font;
         int color = this.active ? -1 : -7697782;
         int textX = this.getX() + (this.width - font.width(this.getMessage())) / 2;
         int textY = this.getY() + (this.height - 9) / 2;
         gg.text(font, this.getMessage(), textX, textY, color, false);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class CreateButton extends AbstractButton {
      private final Runnable onPress;

      public CreateButton(int x, int y, int w, int h, Component text, Runnable onPress) {
         super(x, y, w, h, text);
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      public void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         gg.blit(RenderPipelines.GUI_TEXTURED, QuestEditorControls.CREATE_BTN_TEX, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, 130, 20);
         Font font = Minecraft.getInstance().font;
         int textW = font.width(this.getMessage());
         int textX = this.getX() + (this.width - textW) / 2;
         int textY = this.getY() + (this.height - 9) / 2 + 1;
         gg.text(font, this.getMessage(), textX, textY, -1, false);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class EditorListWidget extends AbstractButton {
      private final List<QuestEditorModels.EditorEntry> entries = new ArrayList<>();
      private final Consumer<QuestEditorModels.EditorEntry> onClick;
      private final Consumer<QuestEditorModels.EditorEntry> onActionClick;
      private final Consumer<QuestEditorModels.EditorEntry> onSecondaryClick;
      private final BiConsumer<QuestEditorModels.EditorEntry, QuestEditorModels.MoveDirection> onMoveClick;
      private final Runnable onBackgroundClick;
      private final Function<String, ItemStack> iconResolver;
      private float scrollY = 0.0F;
      private int[] entryOffsets = new int[0];
      private int contentHeight;
      private String selectedId = "";
      private boolean draggingScrollbar;
      private List<Component> pendingTooltip = List.of();
      private int pendingTooltipX;
      private int pendingTooltipY;

      public EditorListWidget(
         int x,
         int y,
         int w,
         int h,
         Consumer<QuestEditorModels.EditorEntry> onClick,
         Consumer<QuestEditorModels.EditorEntry> onActionClick,
         Consumer<QuestEditorModels.EditorEntry> onSecondaryClick,
         BiConsumer<QuestEditorModels.EditorEntry, QuestEditorModels.MoveDirection> onMoveClick,
         Runnable onBackgroundClick,
         Function<String, ItemStack> iconResolver
      ) {
         super(x, y, w, h, Component.empty());
         this.onClick = onClick;
         this.onActionClick = onActionClick;
         this.onSecondaryClick = onSecondaryClick;
         this.onMoveClick = onMoveClick;
         this.onBackgroundClick = onBackgroundClick;
         this.iconResolver = iconResolver;
      }

      public void setBounds(int x, int y, int w, int h) {
         this.setX(x);
         this.setY(y);
         this.width = w;
         this.height = h;
      }

      public void setEntries(List<QuestEditorModels.EditorEntry> list) {
         this.entries.clear();
         this.entries.addAll(list);
         this.entryOffsets = new int[this.entries.size()];
         this.contentHeight = 0;

         for (int index = 0; index < this.entries.size(); index++) {
            this.entryOffsets[index] = this.contentHeight;
            QuestEditorModels.EditorEntry entry = this.entries.get(index);
            boolean headerEntry = entry.kind == QuestEditorModels.EditorEntryKind.CATEGORY_HEADER
               || entry.kind == QuestEditorModels.EditorEntryKind.SUBCATEGORY_HEADER;
            this.contentHeight += (headerEntry ? 12 : 27) + (headerEntry ? 3 : 1);
         }

         this.scrollY = 0.0F;
      }

      public void setSelectedId(String id) {
         this.selectedId = id == null ? "" : id;
      }

      public QuestEditorModels.EditorEntry entryById(String id) {
         String target = id == null ? "" : id;

         for (QuestEditorModels.EditorEntry entry : this.entries) {
            if (Objects.equals(entry.id, target)) {
               return entry;
            }
         }

         return null;
      }

      public float getScrollY() {
         return this.scrollY;
      }

      public void setScrollY(float value) {
         float max = Math.max(0.0F, this.contentHeight - this.height);
         this.scrollY = Math.max(0.0F, Math.min(value, max));
      }

      public void onPress(InputWithModifiers input) {
      }

      public void renderHoverTooltipOnTop(GuiGraphicsExtractor gg) {
         if (this.pendingTooltip != null && !this.pendingTooltip.isEmpty()) {
            gg.pose().pushMatrix();
            gg.nextStratum();
            QuestEditorTooltips.renderComponents(gg, Minecraft.getInstance().font, this.pendingTooltip, this.pendingTooltipX, this.pendingTooltipY);
            gg.pose().popMatrix();
            this.pendingTooltip = List.of();
         }
      }

      public void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         this.pendingTooltip = List.of();
         gg.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
         int startIndex = this.firstVisibleEntryIndex();
         int yCursor = this.getY() + (startIndex < this.entryOffsets.length ? this.entryOffsets[startIndex] : 0) - (int)this.scrollY;

         for (int entryIndex = startIndex; entryIndex < this.entries.size(); entryIndex++) {
            QuestEditorModels.EditorEntry entry = this.entries.get(entryIndex);
            boolean headerEntry = entry.kind == QuestEditorModels.EditorEntryKind.CATEGORY_HEADER
               || entry.kind == QuestEditorModels.EditorEntryKind.SUBCATEGORY_HEADER;
            int top = yCursor;
            int rowH = headerEntry ? 12 : 27;
            int rowGap = headerEntry ? 3 : 1;
            if (top > this.getY() + this.height) {
               break;
            }

            if (top + rowH < this.getY()) {
               yCursor += rowH + rowGap;
            } else if (!headerEntry || top >= this.getY() && top + rowH <= this.getY() + this.height) {
               if ("__new__".equals(entry.id)) {
                  int buttonWidth = 127;
                  int buttonHeight = 20;
                  int buttonX = this.getX() + (this.width - buttonWidth) / 2;
                  int buttonY = top + (rowH - buttonHeight) / 2;
                  boolean hovered = mouseX >= buttonX && mouseX <= buttonX + buttonWidth && mouseY >= buttonY && mouseY <= buttonY + buttonHeight;
                  gg.blitSprite(
                     RenderPipelines.GUI_TEXTURED,
                     hovered ? QuestEditorControls.VANILLA_BUTTON_HOVER_SPRITE : QuestEditorControls.VANILLA_BUTTON_SPRITE,
                     buttonX,
                     buttonY,
                     buttonWidth,
                     buttonHeight
                  );
                  Font font = Minecraft.getInstance().font;
                  gg.centeredText(font, entry.label, buttonX + buttonWidth / 2, buttonY + (buttonHeight - 9) / 2 + 1, -1);
               } else {
                  int textX = this.getX() + 6 + entry.indent;
                  ItemStack iconStack = this.iconResolver == null ? ItemStack.EMPTY : this.iconResolver.apply(entry.icon);
                  boolean hoverRow = mouseX >= this.getX() && mouseX <= this.getX() + this.width && mouseY >= top && mouseY <= top + rowH;
                  if (headerEntry) {
                     gg.pose().pushMatrix();
                     gg.nextStratum();
                     if (entry.kind == QuestEditorModels.EditorEntryKind.CATEGORY_HEADER) {
                        QuestSubCategoryHeaderRenderer.renderBackground(gg, this.getX(), top, this.width, rowH);
                     }

                     float iconScale = 0.45F;
                     int iconSize = (int)(16.0F * iconScale);
                     int iconX = this.getX() + 2;
                     int iconY = top + (rowH - iconSize) / 2;
                     int textIconSize = iconStack.isEmpty() ? 0 : iconSize;
                     if (!iconStack.isEmpty()) {
                        gg.pose().pushMatrix();
                        gg.pose().translate(iconX, iconY);
                        gg.pose().scale(iconScale, iconScale);
                        gg.item(iconStack, 0, 0);
                        gg.pose().popMatrix();
                     }

                     float textScale = 0.66F;
                     boolean collapsed = entry.label != null && entry.label.startsWith("+ ");
                     String marker = collapsed ? "+" : "-";
                     String name = entry.label == null ? "" : entry.label.substring(Math.min(2, entry.label.length()));
                     textX = iconX + textIconSize + 2;
                     int textH = (int)(9.0F * textScale);
                     int textY = top + (rowH - textH) / 2 + 1;
                     int markerX = this.getX() + this.width - 7;
                     int maxW = markerX - textX - 3;
                     int maxWUnscaled = maxW > 0 ? (int)(maxW / textScale) : 0;
                     int headerColor = entry.kind == QuestEditorModels.EditorEntryKind.CATEGORY_HEADER
                        ? GuiTextColors.color("headerTextColor", Config.headerTextColor())
                        : GuiTextColors.color("subCategoryTextColor", Config.subCategoryTextColor());
                     Component formattedName = QuestTextFormatting.componentByWidth(name, headerColor, Minecraft.getInstance().font, maxWUnscaled, hoverRow);
                     QuestSubCategoryHeaderRenderer.drawOutlinedText(gg, Minecraft.getInstance().font, formattedName, textScale, textX, textY, headerColor);
                     QuestSubCategoryHeaderRenderer.drawOutlinedText(gg, Minecraft.getInstance().font, marker, textScale, markerX, textY, headerColor);
                     gg.pose().popMatrix();
                     yCursor += rowH + rowGap;
                     continue;
                  }

                  this.blitQuestWidget(gg, entry.rowTexture, this.getX(), top, this.width, 27, hoverRow);
                  if (!this.selectedId.isBlank() && this.selectedId.equals(entry.id)) {
                     gg.fill(this.getX() + 1, top + 1, this.getX() + this.width - 1, top + 27 - 1, 553648127);
                  }

                  if (!iconStack.isEmpty()) {
                     gg.item(iconStack, this.getX() + 6 + entry.indent, top + 5);
                     textX = this.getX() + 25 + entry.indent;
                  } else if (QuestEditorItemIcons.hasRenderableIcon(entry.icon)) {
                     QuestEditorItemIcons.renderIcon(gg, entry.icon, this.getX() + 6 + entry.indent, top + 5);
                     textX = this.getX() + 25 + entry.indent;
                  }

                  int labelColor = -1;
                  Component formattedLabel = QuestTextFormatting.componentByWidth(
                     entry.label, labelColor, Minecraft.getInstance().font, Math.max(0, this.getX() + this.width - textX - 24), hoverRow
                  );
                  gg.text(Minecraft.getInstance().font, formattedLabel, textX, top + 7, labelColor, false);
                  if (entry.kind == QuestEditorModels.EditorEntryKind.NORMAL && entry.subtitle != null && !entry.subtitle.isBlank()) {
                     this.drawScaledString(gg, entry.subtitle, 0.55F, textX, top + 18, 11579568);
                  }

                  if (entry.showMoveArrows) {
                     int moveX = this.getX() + this.width - 14 - 3;
                     int upY = top + 1;
                     int downY = top + 13;
                     boolean hoverUp = mouseX >= moveX && mouseX <= moveX + 14 && mouseY >= upY && mouseY <= upY + 14;
                     boolean hoverDown = mouseX >= moveX && mouseX <= moveX + 14 && mouseY >= downY && mouseY <= downY + 14;
                     gg.blit(
                        RenderPipelines.GUI_TEXTURED,
                        hoverUp ? QuestEditorControls.MOVE_UP_HIGHLIGHTED_TEX : QuestEditorControls.MOVE_UP_TEX,
                        moveX,
                        upY,
                        0.0F,
                        0.0F,
                        14,
                        14,
                        14,
                        14
                     );
                     gg.blit(
                        RenderPipelines.GUI_TEXTURED,
                        hoverDown ? QuestEditorControls.MOVE_DOWN_HIGHLIGHTED_TEX : QuestEditorControls.MOVE_DOWN_TEX,
                        moveX,
                        downY,
                        0.0F,
                        0.0F,
                        14,
                        14,
                        14,
                        14
                     );
                  }

                  if (hoverRow && entry.rowTooltip != null && !entry.rowTooltip.isBlank()) {
                     this.pendingTooltip = List.of(Component.literal(entry.rowTooltip));
                     this.pendingTooltipX = mouseX;
                     this.pendingTooltipY = mouseY;
                  }

                  if (entry.actionIcon != null) {
                     int actionWidth = this.actionIconWidth(entry);
                     int actionHeight = this.actionIconHeight(entry);
                     int actionRightInset = entry.showMoveArrows ? 21 : 8;
                     int iconX = this.getX() + this.width - actionWidth - actionRightInset;
                     int iconY = top + (27 - actionHeight) / 2;
                     boolean hoverAction = mouseX >= iconX && mouseX <= iconX + actionWidth && mouseY >= iconY && mouseY <= iconY + actionHeight;
                     Identifier actionTexture = this.actionIconTexture(entry.actionIcon, hoverAction);
                     gg.blit(RenderPipelines.GUI_TEXTURED, actionTexture, iconX, iconY, 0.0F, 0.0F, actionWidth, actionHeight, actionWidth, actionHeight);
                     if (hoverAction && entry.actionTooltip != null && !entry.actionTooltip.isBlank()) {
                        this.pendingTooltip = List.of(Component.literal(entry.actionTooltip));
                        this.pendingTooltipX = mouseX;
                        this.pendingTooltipY = mouseY;
                     }
                  }

                  if (entry.typeIcon != null) {
                     int iconX = this.getX() + this.width - 35;
                     int iconY = top + 6;
                     gg.blit(RenderPipelines.GUI_TEXTURED, entry.typeIcon, iconX, iconY, 0.0F, 0.0F, 16, 16, 16, 16);
                  }
               }

               yCursor += rowH + rowGap;
            } else {
               yCursor += rowH + rowGap;
            }
         }

         gg.disableScissor();
         int trackX = this.getX() + this.width + 4;
         int trackY = this.getY() - 3;
         int barH = 0;
         int barY = trackY;
         if (this.contentHeight > this.height) {
            barH = this.scrollbarHeight();
            float scrollRatio = this.scrollY / (this.contentHeight - this.height);
            barY = trackY + (int)((QuestPanelSlider.TRACK_HEIGHT - barH) * scrollRatio);
         }

         if (this.contentHeight > this.height) {
            if (Config.sliderStyle().equals("classic")) {
               QuestPanelSlider.renderClassic(gg, trackX, trackY, barY, barH);
            } else {
               QuestPanelSlider.render(gg, trackX, trackY, barY, barH);
            }
         }
      }

      private void blitQuestWidget(GuiGraphicsExtractor gg, Identifier texture, int x, int y, int w, int h, boolean hovered) {
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, w, h, w, h);
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (this.visible && this.active && button == 1 && this.scrollbarContains(mouseX, mouseY)) {
            this.draggingScrollbar = true;
            this.setScrollFromMouse(mouseY);
            return true;
         }

         if (this.visible && this.active && (button == 1 || button == 3)) {
            if (!(mouseX < this.getX()) && !(mouseX > this.getX() + this.width) && !(mouseY < this.getY()) && !(mouseY > this.getY() + this.height)) {
               int localY = (int)(mouseY - this.getY() + this.scrollY);
               int yCursor = 0;

               for (QuestEditorModels.EditorEntry entry : this.entries) {
                  boolean headerEntry = entry.kind == QuestEditorModels.EditorEntryKind.CATEGORY_HEADER
                     || entry.kind == QuestEditorModels.EditorEntryKind.SUBCATEGORY_HEADER;
                  int rowH = headerEntry ? 12 : 27;
                  int rowGap = headerEntry ? 3 : 1;
                  if (localY >= yCursor && localY < yCursor + rowH + rowGap) {
                     int top = this.getY() - (int)this.scrollY + yCursor;
                     if (entry.showMoveArrows && button == 1) {
                        int moveX = this.getX() + this.width - 14 - 3;
                        int upY = top + 1;
                        int downY = top + 13;
                        if (mouseX >= moveX && mouseX <= moveX + 14 && mouseY >= upY && mouseY <= upY + 14) {
                           if (this.onMoveClick != null) {
                              this.onMoveClick.accept(entry, QuestEditorModels.MoveDirection.UP);
                           }

                           return true;
                        }

                        if (mouseX >= moveX && mouseX <= moveX + 14 && mouseY >= downY && mouseY <= downY + 14) {
                           if (this.onMoveClick != null) {
                              this.onMoveClick.accept(entry, QuestEditorModels.MoveDirection.DOWN);
                           }

                           return true;
                        }
                     }

                     if (entry.actionIcon != null) {
                        int actionWidth = this.actionIconWidth(entry);
                        int actionHeight = this.actionIconHeight(entry);
                        int actionRightInset = entry.showMoveArrows ? 21 : 8;
                        int iconX = this.getX() + this.width - actionWidth - actionRightInset;
                        int iconY = top + (27 - actionHeight) / 2;
                        if (button == 1 && mouseX >= iconX && mouseX <= iconX + actionWidth && mouseY >= iconY && mouseY <= iconY + actionHeight) {
                           if (this.onActionClick != null) {
                              this.onActionClick.accept(entry);
                           }

                           return true;
                        }
                     }

                     if (button == 3) {
                        if (this.onSecondaryClick != null) {
                           this.onSecondaryClick.accept(entry);
                        }

                        return true;
                     }

                     if (this.onClick != null) {
                        this.onClick.accept(entry);
                     }

                     return true;
                  }

                  yCursor += rowH + rowGap;
               }

               if (button == 1 && this.onBackgroundClick != null) {
                  this.onBackgroundClick.run();
                  return true;
               } else {
                  return false;
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      }

      public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
         if (!this.visible || !this.active) {
            return false;
         }

         if (this.contentHeight <= this.height) {
            return false;
         }

         this.scrollY = Math.max(0.0F, Math.min(this.scrollY - (float)(delta * 12.0), this.contentHeight - this.height));
         return true;
      }

      public boolean isMouseOver(double mouseX, double mouseY) {
         return super.isMouseOver(mouseX, mouseY) || this.scrollbarContains(mouseX, mouseY);
      }

      public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
         if (this.draggingScrollbar && event.button() == 1) {
            this.setScrollFromMouse(event.y());
            return true;
         }

         return false;
      }

      public boolean mouseReleased(MouseButtonEvent event) {
         if (event.button() == 1 && this.draggingScrollbar) {
            this.draggingScrollbar = false;
            return true;
         }

         return false;
      }

      private int firstVisibleEntryIndex() {
         if (this.entryOffsets.length != 0 && !(this.scrollY <= 0.0F)) {
            int target = (int)this.scrollY;
            int low = 0;
            int high = this.entryOffsets.length - 1;

            while (low <= high) {
               int middle = low + high >>> 1;
               if (this.entryOffsets[middle] <= target) {
                  low = middle + 1;
               } else {
                  high = middle - 1;
               }
            }

            return Math.max(0, high);
         } else {
            return 0;
         }
      }

      private int actionIconWidth(QuestEditorModels.EditorEntry entry) {
         return this.isToggleTexture(entry.actionIcon) ? 20 : entry.actionIconWidth;
      }

      private int actionIconHeight(QuestEditorModels.EditorEntry entry) {
         return this.isToggleTexture(entry.actionIcon) ? 11 : entry.actionIconHeight;
      }

      private boolean isToggleTexture(Identifier texture) {
         return QuestEditorControls.TOGGLE_TEX_ON.equals(texture) || QuestEditorControls.TOGGLE_TEX_OFF.equals(texture);
      }

      private Identifier actionIconTexture(Identifier texture, boolean hovered) {
         if (!hovered) {
            return texture;
         } else if (QuestEditorControls.TOGGLE_TEX_ON.equals(texture)) {
            return QuestEditorControls.TOGGLE_TEX_ON_HOVER;
         } else {
            return QuestEditorControls.TOGGLE_TEX_OFF.equals(texture) ? QuestEditorControls.TOGGLE_TEX_OFF_HOVER : texture;
         }
      }

      public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
         return this.mouseScrolled(mouseX, mouseY, deltaY);
      }

      private int scrollbarHeight() {
         return Math.max(12, QuestPanelSlider.TRACK_HEIGHT * this.height / Math.max(1, this.contentHeight));
      }

      private int scrollbarY() {
         int barHeight = this.scrollbarHeight();
         float maxScroll = Math.max(0.0F, this.contentHeight - this.height);
         float ratio = maxScroll <= 0.0F ? 0.0F : this.scrollY / maxScroll;
         return this.getY() - 3 + (int)((QuestPanelSlider.TRACK_HEIGHT - barHeight) * ratio);
      }

      private boolean scrollbarContains(double mouseX, double mouseY) {
         if (this.contentHeight <= this.height) {
            return false;
         }

         int barHeight = this.scrollbarHeight();
         return mouseX >= this.getX() + this.width + 1
            && mouseX <= this.getX() + this.width + 7
            && mouseY >= this.scrollbarY()
            && mouseY <= this.scrollbarY() + barHeight;
      }

      private void setScrollFromMouse(double mouseY) {
         int barHeight = this.scrollbarHeight();
         int track = Math.max(1, QuestPanelSlider.TRACK_HEIGHT - barHeight);
         double target = mouseY - (this.getY() - 3) - barHeight * 0.5;
         this.scrollY = Mth.clamp((float)(target / track * Math.max(0, this.contentHeight - this.height)), 0.0F, Math.max(0, this.contentHeight - this.height));
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }

      private void drawScaledString(GuiGraphicsExtractor gg, String text, float scale, int x, int y, int color) {
         if (text != null && !text.isEmpty()) {
            gg.pose().pushMatrix();
            gg.pose().scale(scale, scale);
            float inv = 1.0F / scale;
            gg.text(Minecraft.getInstance().font, text, (int)(x * inv), (int)(y * inv), QuestTextFormatting.opaque(color), false);
            gg.pose().popMatrix();
         }
      }
   }

   public static final class IconButton extends AbstractButton {
      private Identifier texture;
      private Identifier hoverTexture;
      private final Runnable onPress;

      public IconButton(int x, int y, int size, Identifier texture, Identifier hoverTexture, Runnable onPress) {
         super(x, y, size, size, Component.empty());
         this.texture = texture;
         this.hoverTexture = hoverTexture == null ? texture : hoverTexture;
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      public void setTexture(Identifier texture) {
         if (texture != null) {
            this.texture = texture;
         }
      }

      public void setTextures(Identifier texture, Identifier hoverTexture) {
         if (texture != null) {
            this.texture = texture;
         }

         this.hoverTexture = hoverTexture == null ? this.texture : hoverTexture;
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         float alpha = this.active ? 1.0F : 0.5F;
         Identifier tex = this.isMouseOver(mouseX, mouseY) ? (this.hoverTexture == null ? this.texture : this.hoverTexture) : this.texture;
         int color = (int)(alpha * 255.0F) << 24 | 16777215;
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height, color);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class LockToggleButton extends AbstractButton {
      private boolean on;

      public LockToggleButton(int x, int y, int w, int h, boolean initial) {
         super(x, y, w, h, Component.empty());
         this.on = initial;
      }

      public void onPress(InputWithModifiers input) {
         this.on = !this.on;
      }

      public boolean isOn() {
         return this.on;
      }

      public void setState(boolean next) {
         this.on = next;
      }

      public void setSize(int w, int h) {
         this.width = w;
         this.height = h;
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         Identifier tex;
         if (this.isMouseOver(mouseX, mouseY)) {
            tex = QuestEditorControls.LOCK_TEX_HOVER;
         } else {
            tex = this.on ? QuestEditorControls.LOCK_TEX_ENABLED : QuestEditorControls.LOCK_TEX_DISABLED;
         }

         gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   public static final class TextInsertButton extends AbstractButton {
      private final String insertText;
      private final int fillColor;
      private final float textScale;
      private final Consumer<String> onPress;

      public TextInsertButton(int x, int y, int width, String label, String insertText, int fillColor, float textScale, Consumer<String> onPress) {
         super(x, y, width, 9, Component.literal(label));
         this.insertText = insertText == null ? "" : insertText;
         this.fillColor = fillColor;
         this.textScale = textScale <= 0.0F ? 1.0F : textScale;
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.accept(this.insertText);
         }
      }

      public String insertText() {
         return this.insertText;
      }

      @Override
      public boolean shouldTakeFocusAfterInteraction() {
         return false;
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         if (!"__emoji__".equals(this.insertText)) {
            int bg = this.fillColor;
            if (!this.active) {
               bg = -11908534;
            } else if (this.isMouseOver(mouseX, mouseY)) {
               bg = this.brighten(this.fillColor, 24);
            }

            int border = this.active ? -4276546 : -9539986;
            gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, border);
            gg.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, border);
            gg.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, border);
            gg.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, border);
            if (!this.getMessage().getString().isBlank()) {
               Font font = Minecraft.getInstance().font;
               int textColor = this.active ? -1 : -7697782;
               float scale = this.textScale;
               int textWidth = Math.round(font.width(this.getMessage()) * scale);
               int textHeight = Math.round(9.0F * scale);
               int textX = this.getX() + (this.width - textWidth) / 2;
               int textY = this.getY() + (this.height - textHeight) / 2;
               gg.pose().pushMatrix();
               gg.pose().translate(textX, textY);
               gg.pose().scale(scale, scale);
               gg.text(font, this.getMessage(), 0, 0, textColor, false);
               gg.pose().popMatrix();
            }
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }

      private int brighten(int color, int amount) {
         int a = color >>> 24 & 0xFF;
         int r = Math.min(255, (color >>> 16 & 0xFF) + amount);
         int g = Math.min(255, (color >>> 8 & 0xFF) + amount);
         int b = Math.min(255, (color & 0xFF) + amount);
         return a << 24 | r << 16 | g << 8 | b;
      }
   }

   public static final class ToggleButton extends AbstractButton {
      private boolean on;

      public ToggleButton(int x, int y, int w, int h, boolean initial) {
         super(x, y, w, h, Component.empty());
         this.on = initial;
      }

      public void onPress(InputWithModifiers input) {
         this.on = !this.on;
      }

      public boolean isOn() {
         return this.on;
      }

      public void setState(boolean next) {
         this.on = next;
      }

      public void setSize(int w, int h) {
         this.width = w;
         this.height = h;
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         Identifier tex = this.on
            ? (hovered ? QuestEditorControls.TOGGLE_TEX_ON_HOVER : QuestEditorControls.TOGGLE_TEX_ON)
            : (hovered ? QuestEditorControls.TOGGLE_TEX_OFF_HOVER : QuestEditorControls.TOGGLE_TEX_OFF);
         int renderX = this.getX() + (this.width - 20) / 2;
         int renderY = this.getY() + (this.height - 11) / 2;
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, renderX, renderY, 0.0F, 0.0F, 20, 11, 20, 11);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }
}
