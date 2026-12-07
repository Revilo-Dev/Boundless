package net.revilodev.boundless.client.editor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.client.QuestCategoryBackgroundRenderer;
import net.revilodev.boundless.quest.QuestData;

public final class QuestEditorTreeWidget extends AbstractWidget {
   private static final int KEY_NUMPAD_SUBTRACT = 86;
   private static final int DETAILED_ROUTING_MAX_QUESTS = 128;
   private static final int SPATIAL_CELL_SIZE = 64;
   private static final int NODE_SIZE = 32;
   private static final int CONNECTOR_HIT_RADIUS = 4;
   private static final long SHIFT_DOUBLE_CLICK_MS = 350L;
   private static final long STICKER_DOUBLE_CLICK_MS = 350L;
   private static final Identifier ZOOM_IN = texture("button-zoom-in");
   private static final Identifier ZOOM_OUT = texture("button-zoom-out");
   private static final Identifier ZOOM_CENTRE = texture("button-zoom-centre");
   private static final Identifier ORIGIN_STAR = Identifier.fromNamespaceAndPath("boundless", "textures/icon/emoji/star.png");
   private static final Identifier IMPORT_WARNING = Identifier.fromNamespaceAndPath("boundless", "textures/icon/exclamation.png");
   private static final Map<String, Identifier> NODE_TEXTURES = Map.of(
      "circle",
      texture("circle-incomplete"),
      "circle-selected",
      texture("circle-incomplete-selected"),
      "diamond",
      texture("diamond-incomplete"),
      "diamond-selected",
      texture("diamond-incomplete-selected"),
      "rounded-square",
      texture("rounded-square-incomplete"),
      "rounded-square-selected",
      texture("rounded-square-incomplete-selected"),
      "square",
      texture("square-incomplete"),
      "square-selected",
      texture("square-incomplete-selected")
   );
   private final Minecraft minecraft = Minecraft.getInstance();
   private final Consumer<QuestEditorModels.QuestEntryData> onSelect;
   private final BiConsumer<Integer, Integer> onPlace;
   private final QuestEditorTreeWidget.NodeMoved onMoved;
   private final QuestEditorTreeWidget.NodeDeleteRequested onDeleteRequested;
   private final QuestEditorTreeWidget.DependencyChanged onDependencyChanged;
   private final BiConsumer<QuestEditorModels.QuestEntryData, String> onIncompatibilityToggle;
   private final Consumer<List<QuestData.Sticker>> onStickersChanged;
   private final BiConsumer<Integer, Integer> onStickerIconRequested;
   private final BiConsumer<Integer, QuestData.Sticker> onStickerTextEditRequested;
   private List<QuestEditorModels.QuestEntryData> quests = List.of();
   private Map<String, QuestEditorModels.QuestEntryData> questsById = Map.of();
   private Map<QuestEditorModels.QuestEntryData, QuestEditorTreeWidget.Point> questPositions = new IdentityHashMap<>();
   private Map<QuestEditorModels.QuestEntryData, ItemStack> questIcons = new IdentityHashMap<>();
   private Map<Long, List<QuestEditorModels.QuestEntryData>> questSpatialIndex = Map.of();
   private Set<QuestEditorModels.QuestEntryData> originQuests = Set.of();
   private List<QuestEditorTreeWidget.RenderedConnector> renderedConnectors = List.of();
   private String background = "";
   private float backgroundTileScale = 0.5F;
   private boolean backgroundDarkening;
   private float backgroundDarkeningOpacity = 0.45F;
   private float zoom = 1.0F;
   private float panX;
   private float panY;
   private QuestEditorModels.QuestEntryData draggedQuest;
   private int questDragOffsetX;
   private int questDragOffsetY;
   private QuestEditorModels.QuestEntryData connectorSource;
   private QuestEditorModels.QuestEntryData selectedQuest;
   private boolean draggedQuestMoved;
   private boolean draggingCanvas;
   private QuestEditorTreeWidget.Tool tool = QuestEditorTreeWidget.Tool.NONE;
   private String lastShiftEdgeKey = "";
   private long lastShiftEdgeClickMs;
   private boolean tooltipSuppressed;
   private List<QuestData.Sticker> stickers = List.of();
   private boolean stickerMenuOpen;
   private int stickerMenuX;
   private int stickerMenuY;
   private int pendingStickerX;
   private int pendingStickerY;
   private boolean editingStickerText;
   private String stickerText = "";
   private int selectedStickerIndex = -1;
   private int draggedStickerIndex = -1;
   private QuestData.Sticker draggedStickerPreview;
   private int stickerDragOffsetX;
   private int stickerDragOffsetY;
   private boolean draggedStickerMoved;
   private int resizingStickerIndex = -1;
   private float resizeStartScale;
   private double resizeStartDistance;
   private double resizeCenterX;
   private double resizeCenterY;
   private int lastStickerClickIndex = -1;
   private long lastStickerClickMs;

   public QuestEditorTreeWidget(
      int x,
      int y,
      int width,
      int height,
      Consumer<QuestEditorModels.QuestEntryData> onSelect,
      BiConsumer<Integer, Integer> onPlace,
      QuestEditorTreeWidget.NodeMoved onMoved,
      QuestEditorTreeWidget.NodeDeleteRequested onDeleteRequested,
      QuestEditorTreeWidget.DependencyChanged onDependencyChanged,
      BiConsumer<QuestEditorModels.QuestEntryData, String> onIncompatibilityToggle,
      Consumer<List<QuestData.Sticker>> onStickersChanged,
      BiConsumer<Integer, Integer> onStickerIconRequested,
      BiConsumer<Integer, QuestData.Sticker> onStickerTextEditRequested
   ) {
      super(x, y, width, height, Component.empty());
      this.onSelect = onSelect;
      this.onPlace = onPlace;
      this.onMoved = onMoved;
      this.onDeleteRequested = onDeleteRequested;
      this.onDependencyChanged = onDependencyChanged;
      this.onIncompatibilityToggle = onIncompatibilityToggle;
      this.onStickersChanged = onStickersChanged;
      this.onStickerIconRequested = onStickerIconRequested;
      this.onStickerTextEditRequested = onStickerTextEditRequested;
   }

   public void setQuests(List<QuestEditorModels.QuestEntryData> quests) {
      this.quests = quests == null ? List.of() : List.copyOf(quests);
      this.rebuildCaches();
      if (this.connectorSource != null && this.questById(this.connectorSource.id) == null) {
         this.connectorSource = null;
      }
   }

   public void setBackground(String background) {
      this.setBackground(background, false, 0.45F);
   }

   public void setBackground(String background, boolean darkening, float darkeningOpacity) {
      this.setBackground(background, darkening, darkeningOpacity, 0.5F);
   }

   public void setBackground(String background, boolean darkening, float darkeningOpacity, float tileScale) {
      this.background = background == null ? "" : background;
      this.backgroundTileScale = Math.max(0.1F, Math.min(2.0F, tileScale));
      this.backgroundDarkening = darkening;
      this.backgroundDarkeningOpacity = Math.max(0.0F, Math.min(1.0F, darkeningOpacity));
   }

   public void setStickers(List<QuestData.Sticker> stickers) {
      this.stickers = stickers == null ? List.of() : List.copyOf(stickers);
      this.draggedStickerPreview = null;
      if (this.selectedStickerIndex >= this.stickers.size()) {
         this.selectedStickerIndex = -1;
      }
   }

   public void addIconSticker(int x, int y, String icon) {
      if (icon != null && !icon.isBlank()) {
         this.addSticker(new QuestData.Sticker("icon", icon, x, y));
      }
   }

   public void setTooltipSuppressed(boolean tooltipSuppressed) {
      this.tooltipSuppressed = tooltipSuppressed;
   }

   public void setTool(QuestEditorTreeWidget.Tool tool) {
      this.tool = tool == null ? QuestEditorTreeWidget.Tool.NONE : tool;
      this.connectorSource = null;
      this.draggedQuest = null;
      this.draggedQuestMoved = false;
      this.draggedStickerIndex = -1;
      this.resizingStickerIndex = -1;
      this.draggedStickerMoved = false;
      if (this.tool != QuestEditorTreeWidget.Tool.MOVE) {
         this.selectedStickerIndex = -1;
      }

      this.draggingCanvas = false;
   }

   public QuestEditorTreeWidget.Tool tool() {
      return this.tool;
   }

   public void setPlacing(boolean placing) {
      this.setTool(placing ? QuestEditorTreeWidget.Tool.CREATE : QuestEditorTreeWidget.Tool.NONE);
   }

   public boolean isPlacing() {
      return this.tool == QuestEditorTreeWidget.Tool.CREATE;
   }

   public boolean hasNodeAt(double mouseX, double mouseY) {
      return this.questAt(mouseX, mouseY) != null;
   }

   public void centreView() {
      this.zoom = 1.0F;
      QuestEditorModels.QuestEntryData origin = this.quests.stream().filter(this.originQuests::contains).findFirst().orElse(null);
      this.panX = origin == null ? 0.0F : -(this.nodeX(origin) + 16.0F);
      this.panY = origin == null ? 0.0F : -(this.nodeY(origin) + 16.0F);
   }

   public QuestEditorTreeWidget.ViewState viewState() {
      return new QuestEditorTreeWidget.ViewState(this.zoom, this.panX, this.panY);
   }

   public void restoreView(QuestEditorTreeWidget.ViewState state) {
      if (state != null) {
         this.zoom = Mth.clamp(state.zoom, 0.15F, 2.0F);
         this.panX = state.panX;
         this.panY = state.panY;
      }
   }

   protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      QuestEditorModels.QuestEntryData hovered = !this.tooltipSuppressed && !this.isOverZoomControls(mouseX, mouseY) ? this.questAt(mouseX, mouseY) : null;
      QuestEditorModels.QuestEntryData hoveredWarning = hovered != null && this.isOverImportWarning(hovered, mouseX, mouseY) ? hovered : null;
      QuestCategoryBackgroundRenderer.render(
         gg,
         this.background,
         this.backgroundDarkening,
         this.backgroundDarkeningOpacity,
         this.backgroundTileScale,
         this.getX(),
         this.getY(),
         this.width,
         this.height
      );
      gg.enableScissor(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height);
      gg.pose().pushMatrix();
      this.applyCanvasTransform(gg);
      QuestEditorTreeWidget.CanvasBounds visibleBounds = this.visibleCanvasBounds();
      this.renderStickers(gg, visibleBounds);
      this.renderConnectors(gg, visibleBounds);
      this.renderNodes(gg, hovered, visibleBounds);
      gg.pose().popMatrix();
      gg.disableScissor();
      this.renderZoomButtons(gg);
      this.renderStickerMenu(gg, mouseX, mouseY);
      if (hoveredWarning != null) {
         this.renderImportWarningTooltip(gg, hoveredWarning, mouseX, mouseY);
      } else if (hovered != null) {
         this.renderTreeTooltip(gg, Component.literal(displayName(hovered)), mouseX, mouseY);
      } else if (this.tool == QuestEditorTreeWidget.Tool.CONNECT && this.connectorSource != null && this.isMouseOver(mouseX, mouseY)) {
         this.renderTreeTooltip(gg, Component.literal("Select the quest that should depend on " + displayName(this.connectorSource)), mouseX, mouseY - 14);
      }
   }

   private void renderConnectors(GuiGraphicsExtractor gg, QuestEditorTreeWidget.CanvasBounds visibleBounds) {
      for (QuestEditorTreeWidget.RenderedConnector connector : this.renderedConnectors) {
         if (this.connectorVisible(connector.connector, visibleBounds)) {
            this.drawConnector(gg, connector);
         }
      }
   }

   private void renderStickers(GuiGraphicsExtractor gg, QuestEditorTreeWidget.CanvasBounds visibleBounds) {
      for (int index = 0; index < this.stickers.size(); index++) {
         QuestData.Sticker sticker = this.displayedSticker(index);
         float[] bounds = this.stickerBounds(sticker);
         if (visibleBounds.intersects(bounds[0], bounds[1], bounds[2], bounds[3])) {
            gg.pose().pushMatrix();
            if ("icon".equals(sticker.type())) {
               gg.pose().translate(sticker.x(), sticker.y());
               gg.pose().scale(sticker.scale(), sticker.scale());
               QuestEditorItemIcons.renderIcon(gg, sticker.value(), -8, -8);
            } else {
               gg.pose().translate(sticker.x(), sticker.y());
               gg.pose().scale(sticker.scale(), sticker.scale());
               QuestStickerTextRenderer.render(gg, this.minecraft.font, sticker.value(), 0, 0);
            }

            gg.pose().popMatrix();
            if (this.tool == QuestEditorTreeWidget.Tool.MOVE && index == this.selectedStickerIndex) {
               this.drawStickerSelection(gg, sticker);
            }
         }
      }
   }

   private void drawStickerSelection(GuiGraphicsExtractor gg, QuestData.Sticker sticker) {
      float[] bounds = this.stickerBounds(sticker);
      int left = Mth.floor(bounds[0]) - 2;
      int top = Mth.floor(bounds[1]) - 2;
      int right = Mth.ceil(bounds[2]) + 2;
      int bottom = Mth.ceil(bounds[3]) + 2;
      gg.fill(left, top, right, top + 1, -1);
      gg.fill(left, bottom - 1, right, bottom, -1);
      gg.fill(left, top, left + 1, bottom, -1);
      gg.fill(right - 1, top, right, bottom, -1);
      this.drawResizeHandle(gg, left, top);
      this.drawResizeHandle(gg, right - 3, top);
      this.drawResizeHandle(gg, left, bottom - 3);
      this.drawResizeHandle(gg, right - 3, bottom - 3);
   }

   private void drawResizeHandle(GuiGraphicsExtractor gg, int x, int y) {
      gg.fill(x, y, x + 3, y + 3, -16777216);
      gg.fill(x + 1, y + 1, x + 2, y + 2, -1);
   }

   private void renderStickerMenu(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      if (this.stickerMenuOpen || this.editingStickerText) {
         int x = this.stickerMenuX;
         int y = this.stickerMenuY;
         gg.pose().pushMatrix();
         gg.nextStratum();
         if (this.editingStickerText) {
            gg.fill(x, y, x + 116, y + 22, -1);
            gg.fill(x + 2, y + 2, x + 114, y + 20, -13619152);
            String shown = this.stickerText.isEmpty() ? "Type text, press Enter" : this.stickerText;
            gg.text(this.minecraft.font, this.minecraft.font.plainSubstrByWidth(shown, 108), x + 5, y + 7, -1, false);
         } else {
            this.drawOutlinedMenuRow(gg, x, y, 78, 18, mouseX >= x && mouseX <= x + 78 && mouseY >= y && mouseY < y + 18);
            this.drawOutlinedMenuRow(gg, x, y + 20, 78, 18, mouseX >= x && mouseX <= x + 78 && mouseY >= y + 20 && mouseY < y + 38);
            gg.text(this.minecraft.font, "Add text", x + 7, y + 6, -1, false);
            gg.text(this.minecraft.font, "Add icon", x + 7, y + 24, -1, false);
         }

         gg.pose().popMatrix();
      }
   }

   private void drawOutlinedMenuRow(GuiGraphicsExtractor gg, int x, int y, int width, int height, boolean hovered) {
      gg.fill(x, y, x + width, y + height, -1);
      gg.fill(x + 1, y + 1, x + width - 1, y + height - 1, hovered ? -12961222 : -300608235);
   }

   private void renderNodes(GuiGraphicsExtractor gg, QuestEditorModels.QuestEntryData hovered, QuestEditorTreeWidget.CanvasBounds visibleBounds) {
      for (QuestEditorModels.QuestEntryData quest : this.questsInBounds(visibleBounds)) {
         int x = this.nodeX(quest);
         int y = this.nodeY(quest);
         if (visibleBounds.intersects(x, y, x + 32, y + 32)) {
            boolean selected = quest == hovered || quest == this.selectedQuest || quest == this.connectorSource;
            String textureKey = normalizeBackground(quest.treeBackground) + (selected ? "-selected" : "");
            gg.blit(RenderPipelines.GUI_TEXTURED, NODE_TEXTURES.getOrDefault(textureKey, NODE_TEXTURES.get("square")), x, y, 0.0F, 0.0F, 32, 32, 32, 32);
            ItemStack icon = this.questIcons.computeIfAbsent(quest, value -> QuestEditorItemIcons.iconStackFromId(value.icon));
            if (!icon.isEmpty()) {
               gg.item(icon, x + 8, y + 8);
            }

            if (quest == this.connectorSource) {
               this.drawNodeSelection(gg, x, y, -1);
            }

            if (this.originQuests.contains(quest)) {
               gg.blit(RenderPipelines.GUI_TEXTURED, ORIGIN_STAR, x + 32 - 8, y - 2, 0.0F, 0.0F, 10, 10, 10, 10);
            }

            if (!quest.importWarnings.isEmpty()) {
               gg.blit(RenderPipelines.GUI_TEXTURED, IMPORT_WARNING, x + 32 - 5, y + 32 - 13, 0.0F, 0.0F, 4, 11, 4, 11);
            }
         }
      }
   }

   private boolean isOverImportWarning(QuestEditorModels.QuestEntryData quest, double mouseX, double mouseY) {
      if (quest.importWarnings.isEmpty()) {
         return false;
      }

      double x = this.canvasX(mouseX);
      double y = this.canvasY(mouseY);
      int iconX = this.nodeX(quest) + 32 - 5;
      int iconY = this.nodeY(quest) + 32 - 13;
      return x >= iconX && x <= iconX + 4 && y >= iconY && y <= iconY + 11;
   }

   private void renderImportWarningTooltip(GuiGraphicsExtractor gg, QuestEditorModels.QuestEntryData quest, int mouseX, int mouseY) {
      List<FormattedCharSequence> lines = new ArrayList<>();
      lines.add(Component.literal("FTB import warning").getVisualOrderText());
      int lineWidth = Math.max(80, Math.min(240, this.width - 24));

      for (String warning : quest.importWarnings) {
         lines.addAll(this.minecraft.font.split(Component.literal(warning), lineWidth));
      }

      QuestEditorTooltips.renderFormatted(gg, this.minecraft.font, lines, mouseX, mouseY);
   }

   private void applyCanvasTransform(GuiGraphicsExtractor gg) {
      gg.pose().translate(this.getX() + this.width / 2.0F, this.getY() + this.height / 2.0F);
      gg.pose().scale(this.zoom, this.zoom);
      gg.pose().translate(this.panX, this.panY);
   }

   private QuestEditorTreeWidget.CanvasBounds visibleCanvasBounds() {
      float halfWidth = this.width / (2.0F * this.zoom);
      float halfHeight = this.height / (2.0F * this.zoom);
      return new QuestEditorTreeWidget.CanvasBounds(
         -this.panX - halfWidth - 32.0F, -this.panY - halfHeight - 32.0F, -this.panX + halfWidth + 32.0F, -this.panY + halfHeight + 32.0F
      );
   }

   private boolean connectorVisible(QuestEditorTreeWidget.Connector connector, QuestEditorTreeWidget.CanvasBounds visibleBounds) {
      for (int index = 1; index < connector.points.size(); index++) {
         QuestEditorTreeWidget.Point start = connector.points.get(index - 1);
         QuestEditorTreeWidget.Point end = connector.points.get(index);
         if (visibleBounds.intersects(Math.min(start.x, end.x), Math.min(start.y, end.y), Math.max(start.x, end.x), Math.max(start.y, end.y))) {
            return true;
         }
      }

      return false;
   }

   private void renderTreeTooltip(GuiGraphicsExtractor gg, Component text, int mouseX, int mouseY) {
      gg.pose().pushMatrix();
      gg.nextStratum();
      QuestEditorTooltips.render(gg, this.minecraft.font, text, mouseX, mouseY);
      gg.pose().popMatrix();
   }

   private void drawNodeSelection(GuiGraphicsExtractor gg, int x, int y, int color) {
      gg.fill(x - 2, y - 2, x + 32 + 2, y, -16777216);
      gg.fill(x - 2, y + 32, x + 32 + 2, y + 32 + 2, -16777216);
      gg.fill(x - 2, y, x, y + 32, -16777216);
      gg.fill(x + 32, y, x + 32 + 2, y + 32, -16777216);
      gg.fill(x - 1, y - 1, x + 32 + 1, y, color);
      gg.fill(x - 1, y + 32, x + 32 + 1, y + 32 + 1, color);
      gg.fill(x - 1, y, x, y + 32, color);
      gg.fill(x + 32, y, x + 32 + 1, y + 32, color);
   }

   private void renderZoomButtons(GuiGraphicsExtractor gg) {
      int x = this.getX() + this.width - 31;
      int y = this.getY() + 3;
      gg.pose().pushMatrix();
      gg.nextStratum();
      gg.blit(RenderPipelines.GUI_TEXTURED, ZOOM_OUT, x, y, 0.0F, 0.0F, 7, 7, 7, 7);
      gg.blit(RenderPipelines.GUI_TEXTURED, ZOOM_CENTRE, x + 10, y - 1, 0.0F, 0.0F, 9, 9, 9, 9);
      gg.blit(RenderPipelines.GUI_TEXTURED, ZOOM_IN, x + 22, y, 0.0F, 0.0F, 7, 7, 7, 7);
      gg.pose().popMatrix();
   }

   private boolean isOverZoomControls(double mouseX, double mouseY) {
      int x = this.getX() + this.width - 31;
      int y = this.getY() + 2;
      return mouseX >= x && mouseX <= x + 29 && mouseY >= y && mouseY <= y + 10;
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (this.active && this.visible) {
         if (this.stickerMenuOpen && button == 1) {
            if (mouseX >= this.stickerMenuX && mouseX <= this.stickerMenuX + 78 && mouseY >= this.stickerMenuY && mouseY <= this.stickerMenuY + 38) {
               if (mouseY < this.stickerMenuY + 20) {
                  this.stickerMenuOpen = false;
                  if (this.onStickerTextEditRequested != null) {
                     this.onStickerTextEditRequested.accept(-1, new QuestData.Sticker("text", "", this.pendingStickerX, this.pendingStickerY));
                  } else {
                     this.editingStickerText = true;
                     this.stickerText = "";
                  }
               } else {
                  this.stickerMenuOpen = false;
                  if (this.onStickerIconRequested != null) {
                     this.onStickerIconRequested.accept(this.pendingStickerX, this.pendingStickerY);
                  }
               }

               return true;
            }

            this.stickerMenuOpen = false;
         }

         if (this.editingStickerText) {
            return true;
         }

         if (!this.isMouseOver(mouseX, mouseY)) {
            return false;
         }

         if (button == 3 && this.questAt(mouseX, mouseY) == null) {
            this.pendingStickerX = this.canvasNodeX(mouseX);
            this.pendingStickerY = this.canvasNodeY(mouseY);
            this.stickerMenuX = Mth.floor(mouseX);
            this.stickerMenuY = Mth.floor(mouseY);
            this.stickerMenuOpen = true;
            return true;
         }

         if (button != 1) {
            return false;
         }

         if (this.handleZoomClick(mouseX, mouseY)) {
            return true;
         }

         if (this.tool == QuestEditorTreeWidget.Tool.MOVE
            && this.selectedStickerIndex >= 0
            && this.resizeHandleContains(this.selectedStickerIndex, mouseX, mouseY)) {
            QuestData.Sticker sticker = this.stickers.get(this.selectedStickerIndex);
            float[] bounds = this.stickerBounds(sticker);
            this.resizingStickerIndex = this.selectedStickerIndex;
            this.draggedStickerIndex = -1;
            this.resizeCenterX = (bounds[0] + bounds[2]) / 2.0;
            this.resizeCenterY = (bounds[1] + bounds[3]) / 2.0;
            this.resizeStartDistance = Math.max(1.0, Math.hypot(this.canvasX(mouseX) - this.resizeCenterX, this.canvasY(mouseY) - this.resizeCenterY));
            this.resizeStartScale = sticker.scale();
            this.draggedStickerPreview = sticker;
            this.draggedStickerMoved = false;
            return true;
         }

         int clickedStickerIndex = this.stickerAt(mouseX, mouseY);
         if (clickedStickerIndex >= 0
            && this.tool != QuestEditorTreeWidget.Tool.DELETE
            && this.tool != QuestEditorTreeWidget.Tool.CONNECT
            && this.tool != QuestEditorTreeWidget.Tool.CREATE) {
            QuestData.Sticker sticker = this.stickers.get(clickedStickerIndex);
            long now = Util.getMillis();
            if (!"icon".equals(sticker.type()) && clickedStickerIndex == this.lastStickerClickIndex && now - this.lastStickerClickMs <= 350L) {
               this.lastStickerClickIndex = -1;
               this.lastStickerClickMs = 0L;
               this.draggedStickerIndex = -1;
               this.draggingCanvas = false;
               if (this.onStickerTextEditRequested != null) {
                  this.onStickerTextEditRequested.accept(clickedStickerIndex, sticker);
               }

               return true;
            }

            this.lastStickerClickIndex = clickedStickerIndex;
            this.lastStickerClickMs = now;
            this.selectedStickerIndex = clickedStickerIndex;
            if (this.tool == QuestEditorTreeWidget.Tool.NONE) {
               return true;
            }
         } else if (clickedStickerIndex < 0) {
            this.lastStickerClickIndex = -1;
            this.lastStickerClickMs = 0L;
         }

         QuestEditorModels.QuestEntryData quest = this.questAt(mouseX, mouseY);
         QuestEditorTreeWidget.DependencyEdge clickedEdge = quest == null ? this.edgeAt(mouseX, mouseY) : null;
         if (this.tool != QuestEditorTreeWidget.Tool.DELETE && event.hasShiftDown() && clickedEdge != null) {
            long now = Util.getMillis();
            String edgeKey = clickedEdge.dependency.id + "->" + clickedEdge.quest.id;
            if (edgeKey.equals(this.lastShiftEdgeKey) && now - this.lastShiftEdgeClickMs <= 350L) {
               this.lastShiftEdgeKey = "";
               this.lastShiftEdgeClickMs = 0L;
               if (this.onIncompatibilityToggle != null) {
                  this.onIncompatibilityToggle.accept(clickedEdge.quest, clickedEdge.dependency.id);
               }
            } else {
               this.lastShiftEdgeKey = edgeKey;
               this.lastShiftEdgeClickMs = now;
            }

            return true;
         } else if (this.tool == QuestEditorTreeWidget.Tool.DELETE) {
            if (clickedStickerIndex >= 0) {
               this.removeSticker(clickedStickerIndex);
               return true;
            }

            if (quest != null) {
               if (this.onDeleteRequested != null) {
                  this.onDeleteRequested.accept(quest, event.hasShiftDown());
               }

               return true;
            } else {
               QuestEditorTreeWidget.DependencyEdge edge = clickedEdge == null ? this.edgeAt(mouseX, mouseY) : clickedEdge;
               if (edge != null && this.onDependencyChanged != null) {
                  this.onDependencyChanged.accept(edge.quest, edge.dependency.id, false, event.hasShiftDown());
                  return true;
               } else {
                  return this.isMouseOver(mouseX, mouseY);
               }
            }
         } else if (this.tool == QuestEditorTreeWidget.Tool.CONNECT) {
            if (quest == null) {
               return this.isMouseOver(mouseX, mouseY);
            }

            if (this.connectorSource == null) {
               this.connectorSource = quest;
            } else if (this.connectorSource == quest) {
               this.connectorSource = null;
            } else {
               if (this.onDependencyChanged != null) {
                  this.onDependencyChanged.accept(quest, this.connectorSource.id, true, false);
               }

               this.connectorSource = null;
            }

            return true;
         } else if (this.tool == QuestEditorTreeWidget.Tool.MOVE) {
            this.setFocused(true);
            int stickerIndex = this.stickerAt(mouseX, mouseY);
            if (stickerIndex >= 0) {
               this.selectedQuest = null;
               this.selectedStickerIndex = stickerIndex;
               this.draggedStickerIndex = stickerIndex;
               QuestData.Sticker sticker = this.stickers.get(stickerIndex);
               this.draggedStickerPreview = sticker;
               this.stickerDragOffsetX = this.canvasNodeX(mouseX) - sticker.x();
               this.stickerDragOffsetY = this.canvasNodeY(mouseY) - sticker.y();
               this.draggedStickerMoved = false;
            } else if (quest != null) {
               this.selectedQuest = quest;
               this.selectedStickerIndex = -1;
               this.draggedQuest = quest;
               this.questDragOffsetX = this.canvasNodeX(mouseX) - parse(quest.treeX, 0);
               this.questDragOffsetY = this.canvasNodeY(mouseY) - parse(quest.treeY, 0);
               this.draggedQuestMoved = false;
            } else {
               this.selectedQuest = null;
               this.selectedStickerIndex = -1;
               this.draggingCanvas = true;
            }

            return true;
         } else if (quest != null) {
            this.setFocused(true);
            this.selectedQuest = quest;
            if (this.tool == QuestEditorTreeWidget.Tool.CREATE) {
               this.setTool(QuestEditorTreeWidget.Tool.NONE);
            }

            if (this.onSelect != null) {
               this.onSelect.accept(quest);
            }

            return true;
         } else if (this.tool == QuestEditorTreeWidget.Tool.CREATE) {
            int[] position = this.snapPosition(this.canvasNodeX(mouseX), this.canvasNodeY(mouseY), null);
            if (this.onPlace != null) {
               this.onPlace.accept(position[0], position[1]);
            }

            return true;
         } else {
            this.draggingCanvas = true;
            this.setFocused(true);
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (this.active && this.visible && button == 1) {
         if (this.tool == QuestEditorTreeWidget.Tool.MOVE && this.draggedStickerIndex >= 0 && this.draggedStickerIndex < this.stickers.size()) {
            QuestData.Sticker sticker = this.displayedSticker(this.draggedStickerIndex);
            int nextX = this.canvasNodeX(mouseX) - this.stickerDragOffsetX;
            int nextY = this.canvasNodeY(mouseY) - this.stickerDragOffsetY;
            if (nextX != sticker.x() || nextY != sticker.y()) {
               this.draggedStickerPreview = new QuestData.Sticker(sticker.type(), sticker.value(), nextX, nextY, sticker.scale());
               this.draggedStickerMoved = true;
            }

            return true;
         } else if (this.tool == QuestEditorTreeWidget.Tool.MOVE && this.resizingStickerIndex >= 0 && this.resizingStickerIndex < this.stickers.size()) {
            QuestData.Sticker sticker = this.displayedSticker(this.resizingStickerIndex);
            double distance = Math.hypot(this.canvasX(mouseX) - this.resizeCenterX, this.canvasY(mouseY) - this.resizeCenterY);
            float nextScale = Mth.clamp((float)(this.resizeStartScale * distance / this.resizeStartDistance), 0.25F, 4.0F);
            if (Math.abs(nextScale - sticker.scale()) > 0.001F) {
               this.draggedStickerPreview = new QuestData.Sticker(sticker.type(), sticker.value(), sticker.x(), sticker.y(), nextScale);
               this.draggedStickerMoved = true;
            }

            return true;
         } else {
            if (this.draggingCanvas) {
               this.panX = this.panX + (float)dragX / this.zoom;
               this.panY = this.panY + (float)dragY / this.zoom;
               return true;
            }

            if (this.tool != QuestEditorTreeWidget.Tool.MOVE) {
               return false;
            }

            if (this.draggedQuest == null) {
               return false;
            }

            int[] position = this.snapPosition(
               this.canvasNodeX(mouseX) - this.questDragOffsetX, this.canvasNodeY(mouseY) - this.questDragOffsetY, this.draggedQuest
            );
            int nextX = position[0];
            int nextY = position[1];
            if (nextX != parse(this.draggedQuest.treeX, 0) || nextY != parse(this.draggedQuest.treeY, 0)) {
               this.draggedQuest.treeX = Integer.toString(nextX);
               this.draggedQuest.treeY = Integer.toString(nextY);
               this.updateQuestPosition(this.draggedQuest, nextX, nextY);
               this.draggedQuestMoved = true;
               this.updateConnectorPreview(this.draggedQuest);
            }

            return true;
         }
      } else {
         return false;
      }
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      int button = event.button();
      if (button != 1) {
         return false;
      }

      if (this.draggedQuest != null && this.draggedQuestMoved && this.onMoved != null) {
         this.onMoved.accept(this.draggedQuest, parse(this.draggedQuest.treeX, 0), parse(this.draggedQuest.treeY, 0));
      }

      if (this.draggedQuest != null && this.draggedQuestMoved) {
         this.rebuildConnectorCache();
      }

      if (this.draggedStickerMoved && this.draggedStickerPreview != null) {
         int changedIndex = this.draggedStickerIndex >= 0 ? this.draggedStickerIndex : this.resizingStickerIndex;
         if (changedIndex >= 0 && changedIndex < this.stickers.size()) {
            List<QuestData.Sticker> updated = new ArrayList<>(this.stickers);
            updated.set(changedIndex, this.draggedStickerPreview);
            this.stickers = List.copyOf(updated);
            if (this.onStickersChanged != null) {
               this.onStickersChanged.accept(this.stickers);
            }
         }
      }

      this.draggedQuest = null;
      this.draggedQuestMoved = false;
      this.draggedStickerIndex = -1;
      this.resizingStickerIndex = -1;
      this.draggedStickerPreview = null;
      this.draggedStickerMoved = false;
      this.draggingCanvas = false;
      return true;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
      if (!this.isMouseOver(mouseX, mouseY)) {
         return false;
      }

      this.zoomAt(mouseX, mouseY, this.zoom + (float)deltaY * 0.1F);
      return true;
   }

   public boolean keyPressed(KeyEvent event) {
      int keyCode = event.key();
      int modifiers = event.modifiers();
      if (!this.visible || !this.active) {
         return false;
      }

      if (!this.editingStickerText) {
         double centerX = this.getX() + this.width / 2.0;
         double centerY = this.getY() + this.height / 2.0;
         if (this.tool == QuestEditorTreeWidget.Tool.MOVE && this.selectedQuest != null) {
            int moveX = keyCode == 80 ? -1 : (keyCode == 79 ? 1 : 0);
            int moveY = keyCode == 82 ? -1 : (keyCode == 81 ? 1 : 0);
            if (moveX != 0 || moveY != 0) {
               int step = (modifiers & 3) != 0 ? 8 : 1;
               int nextX = parse(this.selectedQuest.treeX, 0) + moveX * step;
               int nextY = parse(this.selectedQuest.treeY, 0) + moveY * step;
               this.selectedQuest.treeX = Integer.toString(nextX);
               this.selectedQuest.treeY = Integer.toString(nextY);
               this.updateQuestPosition(this.selectedQuest, nextX, nextY);
               this.rebuildConnectorCache();
               if (this.onMoved != null) {
                  this.onMoved.accept(this.selectedQuest, nextX, nextY);
               }

               return true;
            }
         }

         if (keyCode == 46 || keyCode == 87) {
            this.zoomAt(centerX, centerY, this.zoom + 0.1F);
            return true;
         } else if (keyCode == 45 || keyCode == 86) {
            this.zoomAt(centerX, centerY, this.zoom - 0.1F);
            return true;
         } else if (keyCode == 44) {
            this.centreView();
            return true;
         } else if (keyCode == 41 && this.tool != QuestEditorTreeWidget.Tool.NONE) {
            this.setTool(QuestEditorTreeWidget.Tool.NONE);
            return true;
         } else {
            return false;
         }
      } else if (keyCode != 40 && keyCode != 88) {
         if (keyCode == 41) {
            this.editingStickerText = false;
            return true;
         } else if (keyCode == 42 && !this.stickerText.isEmpty()) {
            this.stickerText = this.stickerText.substring(0, this.stickerText.offsetByCodePoints(this.stickerText.length(), -1));
            return true;
         } else {
            return true;
         }
      } else {
         if (!this.stickerText.isBlank()) {
            this.addSticker(new QuestData.Sticker("text", this.stickerText, this.pendingStickerX, this.pendingStickerY));
         }

         this.editingStickerText = false;
         return true;
      }
   }

   public boolean charTyped(CharacterEvent event) {
      int codePoint = event.codepoint();
      if (!this.editingStickerText) {
         return false;
      }

      if (!Character.isISOControl(codePoint) && this.stickerText.length() < 80) {
         this.stickerText = this.stickerText + event.codepointAsString();
      }

      return true;
   }

   private void addSticker(QuestData.Sticker sticker) {
      List<QuestData.Sticker> updated = new ArrayList<>(this.stickers);
      updated.add(sticker);
      this.stickers = List.copyOf(updated);
      if (this.onStickersChanged != null) {
         this.onStickersChanged.accept(this.stickers);
      }
   }

   private void removeSticker(int index) {
      if (index >= 0 && index < this.stickers.size()) {
         List<QuestData.Sticker> updated = new ArrayList<>(this.stickers);
         updated.remove(index);
         this.stickers = List.copyOf(updated);
         this.selectedStickerIndex = -1;
         this.draggedStickerIndex = -1;
         if (this.onStickersChanged != null) {
            this.onStickersChanged.accept(this.stickers);
         }
      }
   }

   private boolean handleZoomClick(double mouseX, double mouseY) {
      int x = this.getX() + this.width - 31;
      int y = this.getY() + 3;
      if (!(mouseY < y - 1) && !(mouseY > y + 9)) {
         if (mouseX >= x && mouseX <= x + 7) {
            this.zoomAt(mouseX, mouseY, this.zoom - 0.1F);
         } else if (mouseX >= x + 10 && mouseX <= x + 19) {
            this.centreView();
         } else {
            if (!(mouseX >= x + 22) || !(mouseX <= x + 29)) {
               return false;
            }

            this.zoomAt(mouseX, mouseY, this.zoom + 0.1F);
         }

         return true;
      } else {
         return false;
      }
   }

   private QuestEditorModels.QuestEntryData questAt(double mouseX, double mouseY) {
      double canvasX = this.canvasX(mouseX);
      double canvasY = this.canvasY(mouseY);
      int cellX = Math.floorDiv(Mth.floor(canvasX), 64);
      int cellY = Math.floorDiv(Mth.floor(canvasY), 64);
      List<QuestEditorModels.QuestEntryData> candidates = this.questSpatialIndex.getOrDefault(this.packPoint(cellX, cellY), List.of());

      for (int index = candidates.size() - 1; index >= 0; index--) {
         QuestEditorModels.QuestEntryData quest = candidates.get(index);
         int x = this.nodeX(quest);
         int y = this.nodeY(quest);
         if (canvasX >= x && canvasX <= x + 32 && canvasY >= y && canvasY <= y + 32) {
            return quest;
         }
      }

      return null;
   }

   private int stickerAt(double mouseX, double mouseY) {
      double canvasX = this.canvasX(mouseX);
      double canvasY = this.canvasY(mouseY);

      for (int index = this.stickers.size() - 1; index >= 0; index--) {
         QuestData.Sticker sticker = this.displayedSticker(index);
         float[] bounds = this.stickerBounds(sticker);
         if (canvasX >= bounds[0] && canvasX <= bounds[2] && canvasY >= bounds[1] && canvasY <= bounds[3]) {
            return index;
         }
      }

      return -1;
   }

   private float[] stickerBounds(QuestData.Sticker sticker) {
      if ("icon".equals(sticker.type())) {
         float radius = 8.0F * sticker.scale();
         return new float[]{sticker.x() - radius, sticker.y() - radius, sticker.x() + radius, sticker.y() + radius};
      } else {
         QuestStickerTextRenderer.Metrics metrics = QuestStickerTextRenderer.measure(this.minecraft.font, sticker.value());
         float width = metrics.width() * sticker.scale();
         float height = metrics.height() * sticker.scale();
         return new float[]{sticker.x(), sticker.y(), sticker.x() + width, sticker.y() + height};
      }
   }

   private QuestData.Sticker displayedSticker(int index) {
      return this.draggedStickerPreview == null || index != this.draggedStickerIndex && index != this.resizingStickerIndex
         ? this.stickers.get(index)
         : this.draggedStickerPreview;
   }

   private boolean resizeHandleContains(int index, double mouseX, double mouseY) {
      if (index >= 0 && index < this.stickers.size()) {
         float[] bounds = this.stickerBounds(this.displayedSticker(index));
         double x = this.canvasX(mouseX);
         double y = this.canvasY(mouseY);
         float tolerance = 5.0F / Math.max(0.15F, this.zoom);
         return this.nearCorner(x, y, bounds[0], bounds[1], tolerance)
            || this.nearCorner(x, y, bounds[2], bounds[1], tolerance)
            || this.nearCorner(x, y, bounds[0], bounds[3], tolerance)
            || this.nearCorner(x, y, bounds[2], bounds[3], tolerance);
      } else {
         return false;
      }
   }

   private boolean nearCorner(double x, double y, float cornerX, float cornerY, float tolerance) {
      return Math.abs(x - cornerX) <= tolerance && Math.abs(y - cornerY) <= tolerance;
   }

   private QuestEditorTreeWidget.DependencyEdge edgeAt(double mouseX, double mouseY) {
      double canvasX = this.canvasX(mouseX);
      double canvasY = this.canvasY(mouseY);

      for (QuestEditorTreeWidget.RenderedConnector rendered : this.renderedConnectors) {
         if (this.connectorHit(rendered.connector, canvasX, canvasY)) {
            return new QuestEditorTreeWidget.DependencyEdge(rendered.dependency, rendered.quest);
         }
      }

      return null;
   }

   private boolean connectorHit(QuestEditorTreeWidget.Connector connector, double mouseX, double mouseY) {
      List<QuestEditorTreeWidget.Point> points = connector.points;

      for (int index = 1; index < points.size(); index++) {
         QuestEditorTreeWidget.Point start = points.get(index - 1);
         QuestEditorTreeWidget.Point end = points.get(index);
         if (distanceToSegment(mouseX, mouseY, start.x, start.y, end.x, end.y) <= 4.0) {
            return true;
         }
      }

      return false;
   }

   private static double distanceToSegment(double px, double py, int x1, int y1, int x2, int y2) {
      double dx = x2 - x1;
      double dy = y2 - y1;
      if (dx == 0.0 && dy == 0.0) {
         return Math.hypot(px - x1, py - y1);
      }

      double t = Math.max(0.0, Math.min(1.0, ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy)));
      return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
   }

   private QuestEditorModels.QuestEntryData questById(String id) {
      return this.questsById.get(id);
   }

   private int nodeX(QuestEditorModels.QuestEntryData quest) {
      QuestEditorTreeWidget.Point position = this.questPositions.get(quest);
      return position == null ? -16 : position.x;
   }

   private int nodeY(QuestEditorModels.QuestEntryData quest) {
      QuestEditorTreeWidget.Point position = this.questPositions.get(quest);
      return position == null ? -16 : position.y;
   }

   private void updateQuestPosition(QuestEditorModels.QuestEntryData quest, int centerX, int centerY) {
      QuestEditorTreeWidget.Point previous = this.questPositions.get(quest);
      if (previous != null) {
         this.removeFromSpatialIndex(quest, previous);
      }

      QuestEditorTreeWidget.Point updated = new QuestEditorTreeWidget.Point(centerX - 16, centerY - 16);
      this.questPositions.put(quest, updated);
      this.addToSpatialIndex(quest, updated);
   }

   private void zoomAt(double mouseX, double mouseY, float targetZoom) {
      float nextZoom = Mth.clamp(targetZoom, 0.15F, 2.0F);
      if (nextZoom != this.zoom) {
         float centerX = this.getX() + this.width / 2.0F;
         float centerY = this.getY() + this.height / 2.0F;
         float canvasX = (float)((mouseX - centerX) / this.zoom - this.panX);
         float canvasY = (float)((mouseY - centerY) / this.zoom - this.panY);
         this.zoom = nextZoom;
         this.panX = (float)((mouseX - centerX) / this.zoom - canvasX);
         this.panY = (float)((mouseY - centerY) / this.zoom - canvasY);
      }
   }

   private long packPoint(int x, int y) {
      return (long)x << 32 | y & 4294967295L;
   }

   private void drawConnector(GuiGraphicsExtractor gg, QuestEditorTreeWidget.RenderedConnector connector) {
      int color = connector.incompatible ? -53200 : -9934744;

      for (int index = 1; index < connector.connector.points.size(); index++) {
         QuestEditorTreeWidget.Point start = connector.connector.points.get(index - 1);
         QuestEditorTreeWidget.Point end = connector.connector.points.get(index);
         QuestTreeConnectorRenderer.drawSegment(gg, start.x, start.y, end.x, end.y, color);
      }
   }

   private void rebuildCaches() {
      Map<String, QuestEditorModels.QuestEntryData> byId = new HashMap<>();
      Map<QuestEditorModels.QuestEntryData, QuestEditorTreeWidget.Point> positions = new IdentityHashMap<>();
      Set<QuestEditorModels.QuestEntryData> origins = Collections.newSetFromMap(new IdentityHashMap<>());

      for (int index = 0; index < this.quests.size(); index++) {
         QuestEditorModels.QuestEntryData quest = this.quests.get(index);
         if (quest.id != null && !quest.id.isBlank()) {
            byId.put(quest.id, quest);
         }

         int centerX = parse(quest.treeX, (index % 4 - 2) * 48);
         int centerY = parse(quest.treeY, index / 4 * 48);
         positions.put(quest, new QuestEditorTreeWidget.Point(centerX - 16, centerY - 16));
         if (parseBoolean(quest.treeOrigin)) {
            origins.add(quest);
         }
      }

      this.questsById = byId;
      this.questPositions = positions;
      this.questIcons = new IdentityHashMap<>();
      this.rebuildSpatialIndex();
      this.originQuests = origins;
      this.rebuildConnectorCache();
   }

   private void rebuildConnectorCache() {
      List<QuestTreeConnectorRouting.Node> nodes = new ArrayList<>();
      List<QuestTreeConnectorRouting.Edge> edges = new ArrayList<>();

      for (QuestEditorModels.QuestEntryData quest : this.quests) {
         if (quest != null && quest.id != null && !quest.id.isBlank()) {
            nodes.add(new QuestTreeConnectorRouting.Node(quest.id, this.nodeX(quest), this.nodeY(quest)));

            for (String dependencyId : dependencies(quest)) {
               if (this.questById(dependencyId) != null) {
                  edges.add(new QuestTreeConnectorRouting.Edge(dependencyId, quest.id));
               }
            }
         }
      }

      List<QuestEditorTreeWidget.RenderedConnector> connectors = new ArrayList<>();

      for (QuestTreeConnectorRouting.RoutedEdge routed : QuestTreeConnectorRouting.route(nodes, edges)) {
         QuestEditorModels.QuestEntryData dependency = this.questById(routed.edge().fromId());
         QuestEditorModels.QuestEntryData quest = this.questById(routed.edge().toId());
         if (dependency != null && quest != null) {
            List<QuestEditorTreeWidget.Point> points = routed.points().stream().map(point -> new QuestEditorTreeWidget.Point(point.x(), point.y())).toList();
            connectors.add(
               new QuestEditorTreeWidget.RenderedConnector(
                  dependency, quest, new QuestEditorTreeWidget.Connector(points), incompatibleDependencies(quest).contains(dependency.id)
               )
            );
         }
      }

      this.renderedConnectors = List.copyOf(connectors);
   }

   private void updateConnectorPreview(QuestEditorModels.QuestEntryData moved) {
      if (moved != null && !this.renderedConnectors.isEmpty()) {
         List<QuestEditorTreeWidget.RenderedConnector> updated = new ArrayList<>(this.renderedConnectors.size());

         for (QuestEditorTreeWidget.RenderedConnector connector : this.renderedConnectors) {
            boolean movedStart = connector.dependency == moved;
            boolean movedEnd = connector.quest == moved;
            if (!movedStart && !movedEnd) {
               updated.add(connector);
            } else {
               List<QuestEditorTreeWidget.Point> points = new ArrayList<>(connector.connector.points);
               if (!points.isEmpty()) {
                  QuestEditorTreeWidget.Point movedCenter = new QuestEditorTreeWidget.Point(this.nodeX(moved) + 16, this.nodeY(moved) + 16);
                  if (movedStart) {
                     this.moveConnectorEnd(points, 0, 1, movedCenter);
                  }

                  if (movedEnd) {
                     this.moveConnectorEnd(points, points.size() - 1, points.size() - 2, movedCenter);
                  }

                  updated.add(
                     new QuestEditorTreeWidget.RenderedConnector(
                        connector.dependency, connector.quest, new QuestEditorTreeWidget.Connector(List.copyOf(points)), connector.incompatible
                     )
                  );
               }
            }
         }

         this.renderedConnectors = List.copyOf(updated);
      }
   }

   private void moveConnectorEnd(List<QuestEditorTreeWidget.Point> points, int endIndex, int bendIndex, QuestEditorTreeWidget.Point movedEnd) {
      QuestEditorTreeWidget.Point oldEnd = points.get(endIndex);
      points.set(endIndex, movedEnd);
      if (points.size() > 2) {
         QuestEditorTreeWidget.Point bend = points.get(bendIndex);
         if (oldEnd.x == bend.x) {
            points.set(bendIndex, new QuestEditorTreeWidget.Point(movedEnd.x, bend.y));
         } else if (oldEnd.y == bend.y) {
            points.set(bendIndex, new QuestEditorTreeWidget.Point(bend.x, movedEnd.y));
         }
      }
   }

   private void rebuildSpatialIndex() {
      Map<Long, List<QuestEditorModels.QuestEntryData>> spatialIndex = new HashMap<>();
      this.questSpatialIndex = spatialIndex;

      for (QuestEditorModels.QuestEntryData quest : this.quests) {
         QuestEditorTreeWidget.Point position = this.questPositions.get(quest);
         if (position != null) {
            this.addToSpatialIndex(quest, position);
         }
      }
   }

   private void addToSpatialIndex(QuestEditorModels.QuestEntryData quest, QuestEditorTreeWidget.Point position) {
      int minCellX = Math.floorDiv(position.x, 64);
      int minCellY = Math.floorDiv(position.y, 64);
      int maxCellX = Math.floorDiv(position.x + 32, 64);
      int maxCellY = Math.floorDiv(position.y + 32, 64);

      for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
         for (int cellY = minCellY; cellY <= maxCellY; cellY++) {
            this.questSpatialIndex.computeIfAbsent(this.packPoint(cellX, cellY), ignored -> new ArrayList<>()).add(quest);
         }
      }
   }

   private void removeFromSpatialIndex(QuestEditorModels.QuestEntryData quest, QuestEditorTreeWidget.Point position) {
      int minCellX = Math.floorDiv(position.x, 64);
      int minCellY = Math.floorDiv(position.y, 64);
      int maxCellX = Math.floorDiv(position.x + 32, 64);
      int maxCellY = Math.floorDiv(position.y + 32, 64);

      for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
         for (int cellY = minCellY; cellY <= maxCellY; cellY++) {
            long key = this.packPoint(cellX, cellY);
            List<QuestEditorModels.QuestEntryData> cell = this.questSpatialIndex.get(key);
            if (cell != null) {
               cell.remove(quest);
               if (cell.isEmpty()) {
                  this.questSpatialIndex.remove(key);
               }
            }
         }
      }
   }

   private List<QuestEditorModels.QuestEntryData> questsInBounds(QuestEditorTreeWidget.CanvasBounds bounds) {
      int minCellX = Math.floorDiv(Mth.floor(bounds.left), 64);
      int minCellY = Math.floorDiv(Mth.floor(bounds.top), 64);
      int maxCellX = Math.floorDiv(Mth.floor(bounds.right), 64);
      int maxCellY = Math.floorDiv(Mth.floor(bounds.bottom), 64);
      long cellCount = (long)(maxCellX - minCellX + 1) * (maxCellY - minCellY + 1);
      if (cellCount > this.quests.size()) {
         return this.quests.stream().filter(questx -> {
            QuestEditorTreeWidget.Point position = this.questPositions.get(questx);
            return position != null && bounds.intersects(position.x, position.y, position.x + 32, position.y + 32);
         }).toList();
      }

      Set<QuestEditorModels.QuestEntryData> seen = Collections.newSetFromMap(new IdentityHashMap<>());
      List<QuestEditorModels.QuestEntryData> visible = new ArrayList<>();

      for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
         for (int cellY = minCellY; cellY <= maxCellY; cellY++) {
            for (QuestEditorModels.QuestEntryData quest : this.questSpatialIndex.getOrDefault(this.packPoint(cellX, cellY), List.of())) {
               if (seen.add(quest)) {
                  visible.add(quest);
               }
            }
         }
      }

      return visible;
   }

   private int canvasNodeX(double mouseX) {
      return Mth.floor((float)this.canvasX(mouseX));
   }

   private int canvasNodeY(double mouseY) {
      return Mth.floor((float)this.canvasY(mouseY));
   }

   private double canvasX(double screenX) {
      return (screenX - (this.getX() + this.width / 2.0)) / this.zoom - this.panX;
   }

   private double canvasY(double screenY) {
      return (screenY - (this.getY() + this.height / 2.0)) / this.zoom - this.panY;
   }

   private int[] snapPosition(int rawX, int rawY, QuestEditorModels.QuestEntryData moving) {
      List<QuestEditorModels.QuestEntryData> snapCandidates = this.quests.size() <= 128
         ? this.quests
         : this.questsInBounds(new QuestEditorTreeWidget.CanvasBounds(rawX - 128, rawY - 128, rawX + 128, rawY + 128));
      List<QuestTreeSnap.Position> anchors = new ArrayList<>(snapCandidates.size());

      for (QuestEditorModels.QuestEntryData quest : snapCandidates) {
         if (quest != moving) {
            int otherX = this.nodeX(quest) + 16;
            int otherY = this.nodeY(quest) + 16;
            anchors.add(new QuestTreeSnap.Position(otherX, otherY));
         }
      }

      QuestTreeSnap.Position snapped = QuestTreeSnap.snap(rawX, rawY, anchors);
      return new int[]{snapped.x(), snapped.y()};
   }

   private static List<String> dependencies(QuestEditorModels.QuestEntryData quest) {
      return QuestEditorEntryCodec.extractEntryLines(quest == null ? "" : quest.dependencies);
   }

   private static List<String> incompatibleDependencies(QuestEditorModels.QuestEntryData quest) {
      if (quest == null) {
         return List.of();
      }

      List<String> incompatible = QuestEditorEntryCodec.extractEntryLines(quest.incompatibleDependencies);
      return incompatible.isEmpty() && parseBoolean(quest.lockAfterDependency) ? dependencies(quest) : incompatible;
   }

   private static int parse(String raw, int fallback) {
      try {
         return Integer.parseInt(raw == null ? "" : raw.trim());
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   private static boolean parseBoolean(String raw) {
      return "true".equalsIgnoreCase(raw == null ? "" : raw.trim());
   }

   private static boolean isDiagonal(int dx, int dy) {
      int longest = Math.max(Math.abs(dx), Math.abs(dy));
      return Math.abs(Math.abs(dx) - Math.abs(dy)) <= Math.max(12, longest / 5);
   }

   private static String displayName(QuestEditorModels.QuestEntryData quest) {
      return quest != null && quest.name != null && !quest.name.isBlank() ? quest.name : (quest == null ? "quest" : quest.id);
   }

   private static String normalizeBackground(String raw) {
      return switch (raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT)) {
         case "circle", "diamond", "square" -> raw.trim().toLowerCase(Locale.ROOT);
         case "rounded_square", "rounded-square" -> "rounded-square";
         default -> "square";
      };
   }

   private static Identifier texture(String name) {
      return Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/tree/" + name + ".png");
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }

   private record CanvasBounds(float left, float top, float right, float bottom) {
      private boolean intersects(float otherLeft, float otherTop, float otherRight, float otherBottom) {
         return otherRight >= this.left && otherLeft <= this.right && otherBottom >= this.top && otherTop <= this.bottom;
      }
   }

   private record Connector(List<QuestEditorTreeWidget.Point> points) {
   }

   @FunctionalInterface
   public interface DependencyChanged {
      void accept(QuestEditorModels.QuestEntryData var1, String var2, boolean var3, boolean var4);
   }

   private record DependencyEdge(QuestEditorModels.QuestEntryData dependency, QuestEditorModels.QuestEntryData quest) {
   }

   @FunctionalInterface
   public interface NodeDeleteRequested {
      void accept(QuestEditorModels.QuestEntryData var1, boolean var2);
   }

   @FunctionalInterface
   public interface NodeMoved {
      void accept(QuestEditorModels.QuestEntryData var1, int var2, int var3);
   }

   private record Point(int x, int y) {
   }

   private record RenderedConnector(
      QuestEditorModels.QuestEntryData dependency, QuestEditorModels.QuestEntryData quest, QuestEditorTreeWidget.Connector connector, boolean incompatible
   ) {
   }

   public enum Tool {
      NONE,
      MOVE,
      CREATE,
      DELETE,
      CONNECT;
   }

   public record ViewState(float zoom, float panX, float panY) {
   }
}
