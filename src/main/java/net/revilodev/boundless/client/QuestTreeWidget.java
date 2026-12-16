package net.revilodev.boundless.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.editor.QuestEditorItemIcons;
import net.revilodev.boundless.client.editor.QuestEditorTooltips;
import net.revilodev.boundless.client.editor.QuestStickerTextRenderer;
import net.revilodev.boundless.client.editor.QuestTreeConnectorRenderer;
import net.revilodev.boundless.client.editor.QuestTreeConnectorRouting;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestItemSpec;
import net.revilodev.boundless.quest.QuestTracker;

public final class QuestTreeWidget extends AbstractWidget {
   private static final int KEY_NUMPAD_SUBTRACT = 86;
   private static final Identifier ZOOM_IN = texture("button-zoom-in");
   private static final Identifier ZOOM_OUT = texture("button-zoom-out");
   private static final Identifier ZOOM_CENTRE = texture("button-zoom-centre");
   private static final Identifier ICON_COMPLETE = texture("icon-complete");
   private static final Identifier ICON_ATTENTION = texture("icon-attention");
   private static final int NODE_SIZE = 32;
   private static final Map<String, QuestTreeWidget.ViewState> SAVED_VIEWS = new HashMap<>();
   private final Minecraft minecraft = Minecraft.getInstance();
   private final Consumer<QuestData.Quest> onQuestSelected;
   private List<QuestData.Quest> quests = List.of();
   private List<QuestTreeWidget.RenderedConnector> renderedConnectors = List.of();
   private final Map<String, Integer> questIndexes = new HashMap<>();
   private List<QuestData.Sticker> stickers = List.of();
   private float zoom = 1.0F;
   private float panX;
   private float panY;
   private boolean dragging;
   private String selectedQuestId = "";
   private String background = "";
   private float backgroundTileScale = 0.5F;
   private boolean backgroundDarkening;
   private float backgroundDarkeningOpacity = 0.45F;
   private boolean tooltipSuppressed;
   private String viewKey = "all";
   private boolean viewInitialized;
   private boolean centreWhenQuestsLoad;
   private final Map<String, QuestTreeWidget.QuestState> questStates = new HashMap<>();
   private long questStateTick = Long.MIN_VALUE;
   private long connectorGeneration;
   private boolean connectorLayoutRequested;

   public QuestTreeWidget(int x, int y, int width, int height, Consumer<QuestData.Quest> onQuestSelected) {
      super(x, y, width, height, Component.empty());
      this.onQuestSelected = onQuestSelected;
   }

   public void setQuests(List<QuestData.Quest> quests) {
      this.setQuests(quests, true);
   }

   public void setQuests(List<QuestData.Quest> quests, boolean categoryLoaded) {
      List<QuestData.Quest> source = quests == null ? List.of() : quests;
      if (this.quests.equals(source)) {
         if (categoryLoaded && !this.connectorLayoutRequested) {
            this.rebuildConnectorCacheAsync();
         }

         if (this.centreWhenQuestsLoad && !this.quests.isEmpty()) {
            this.centreWhenQuestsLoad = false;
            this.centreView();
         }
      } else {
         this.quests = List.copyOf(source);
         this.questIndexes.clear();

         for (int index = 0; index < this.quests.size(); index++) {
            QuestData.Quest quest = this.quests.get(index);
            if (quest != null && quest.id != null) {
               this.questIndexes.put(quest.id, index);
            }
         }

         this.connectorGeneration++;
         this.connectorLayoutRequested = false;
         this.renderedConnectors = List.of();
         if (categoryLoaded) {
            this.rebuildConnectorCacheAsync();
         }

         if (this.centreWhenQuestsLoad && !this.quests.isEmpty()) {
            this.centreWhenQuestsLoad = false;
            this.centreView();
         }

         this.invalidateQuestStates();
      }
   }

   public void setViewKey(String viewKey) {
      String nextKey = viewKey != null && !viewKey.isBlank() ? viewKey : "all";
      if (!this.viewInitialized || !this.viewKey.equals(nextKey)) {
         if (this.viewInitialized) {
            this.saveView();
         }

         this.viewKey = nextKey;
         QuestTreeWidget.ViewState saved = SAVED_VIEWS.get(this.viewKey);
         if (saved == null) {
            this.zoom = 1.0F;
            this.panX = 0.0F;
            this.panY = 0.0F;
            this.centreWhenQuestsLoad = true;
         } else {
            this.zoom = saved.zoom;
            this.panX = saved.panX;
            this.panY = saved.panY;
            this.centreWhenQuestsLoad = false;
         }

         this.viewInitialized = true;
      }
   }

   public void setStickers(List<QuestData.Sticker> stickers) {
      List<QuestData.Sticker> source = stickers == null ? List.of() : stickers;
      if (!this.stickers.equals(source)) {
         this.stickers = List.copyOf(source);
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

   public void setTooltipSuppressed(boolean tooltipSuppressed) {
      this.tooltipSuppressed = tooltipSuppressed;
   }

   public void centreView() {
      this.zoom = 1.0F;
      QuestData.Quest origin = this.quests.stream().filter(quest -> quest.treeOrigin).findFirst().orElse(null);
      this.panX = origin == null ? 0.0F : -origin.treeX;
      this.panY = origin == null ? 0.0F : -origin.treeY;
      this.saveView();
   }

   protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      if (this.visible) {
         QuestData.Quest hovered = !this.tooltipSuppressed && !this.isOverZoomControls(mouseX, mouseY) ? this.questAt(mouseX, mouseY) : null;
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
         this.renderStickers(gg);
         this.renderConnectors(gg);
         this.renderNodes(gg, hovered);
         gg.pose().popMatrix();
         gg.disableScissor();
         this.renderZoomButtons(gg);
      }
   }

   public void renderHoverTooltipOnTop(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      if (this.visible && !this.tooltipSuppressed && !this.isOverZoomControls(mouseX, mouseY)) {
         QuestData.Quest hovered = this.questAt(mouseX, mouseY);
         if (hovered != null) {
            gg.pose().pushMatrix();
            gg.nextStratum();
            QuestEditorTooltips.renderComponents(gg, this.minecraft.font, this.questTooltip(hovered), mouseX, mouseY);
            gg.pose().popMatrix();
         }
      }
   }

   private void renderConnectors(GuiGraphicsExtractor gg) {
      for (QuestTreeWidget.RenderedConnector connector : this.renderedConnectors) {
         if (this.isQuestShown(connector.quest) && this.isQuestShown(connector.dependency)) {
            boolean highlighted = this.selectedQuestId.equals(connector.quest.id) || this.selectedQuestId.equals(connector.dependency.id);
            QuestTracker.Status dependencyStatus = this.questState(connector.dependency).status;
            boolean completed = dependencyStatus == QuestTracker.Status.REDEEMED;
            this.drawConnector(gg, connector.connector, connector.incompatible, completed, highlighted);
         }
      }
   }

   private void rebuildConnectorCacheAsync() {
      long generation = ++this.connectorGeneration;
      this.connectorLayoutRequested = true;
      List<QuestTreeConnectorRouting.Node> nodes = new ArrayList<>();

      for (QuestData.Quest quest : this.quests) {
         if (quest != null && quest.id != null && !quest.id.isBlank()) {
            nodes.add(new QuestTreeConnectorRouting.Node(quest.id, this.nodeX(quest), this.nodeY(quest)));
         }
      }

      List<QuestTreeConnectorRouting.Edge> edges = new ArrayList<>();

      for (QuestData.Quest quest : this.quests) {
         if (quest != null && quest.id != null && !quest.id.isBlank()) {
            for (String dependencyId : quest.dependencies) {
               if (this.questIndexes.containsKey(dependencyId)) {
                  edges.add(new QuestTreeConnectorRouting.Edge(dependencyId, quest.id));
               }
            }
         }
      }

      List<QuestTreeConnectorRouting.Node> nodeSnapshot = List.copyOf(nodes);
      List<QuestTreeConnectorRouting.Edge> edgeSnapshot = List.copyOf(edges);
      CompletableFuture.<List<QuestTreeConnectorRouting.RoutedEdge>>supplyAsync(() -> QuestTreeConnectorRouting.route(nodeSnapshot, edgeSnapshot))
         .exceptionally(ignored -> List.of())
         .thenAccept(routed -> this.minecraft.execute(() -> this.applyConnectorRoutes(generation, (List<QuestTreeConnectorRouting.RoutedEdge>)routed)));
   }

   private void applyConnectorRoutes(long generation, List<QuestTreeConnectorRouting.RoutedEdge> routedEdges) {
      if (generation == this.connectorGeneration) {
         Map<String, QuestData.Quest> byId = new HashMap<>();

         for (QuestData.Quest quest : this.quests) {
            if (quest != null && quest.id != null) {
               byId.put(quest.id, quest);
            }
         }

         List<QuestTreeWidget.RenderedConnector> connectors = new ArrayList<>();

         for (QuestTreeConnectorRouting.RoutedEdge routed : routedEdges) {
            QuestData.Quest dependency = byId.get(routed.edge().fromId());
            QuestData.Quest quest = byId.get(routed.edge().toId());
            if (dependency != null && quest != null) {
               List<QuestTreeWidget.Point> points = routed.points().stream().map(point -> new QuestTreeWidget.Point(point.x(), point.y())).toList();
               connectors.add(
                  new QuestTreeWidget.RenderedConnector(
                     dependency, quest, new QuestTreeWidget.Connector(points), quest.incompatibleDependencies.contains(dependency.id)
                  )
               );
            }
         }

         this.renderedConnectors = List.copyOf(connectors);
      }
   }

   private void renderNodes(GuiGraphicsExtractor gg, QuestData.Quest hovered) {
      for (QuestData.Quest quest : this.quests) {
         if (this.isQuestShown(quest)) {
            int x = this.nodeX(quest);
            int y = this.nodeY(quest);
            QuestTreeWidget.QuestState state = this.questState(quest);
            boolean complete = this.isComplete(quest);
            boolean selected = this.selectedQuestId.equals(quest.id);
            gg.blit(RenderPipelines.GUI_TEXTURED, nodeTexture(quest.treeBackground, complete, selected || quest == hovered), x, y, 0.0F, 0.0F, 32, 32, 32, 32);
            QuestEditorItemIcons.renderIcon(gg, quest.icon, x + 8, y + 8);
            if (complete) {
               gg.blit(RenderPipelines.GUI_TEXTURED, ICON_COMPLETE, x + 18, y + 18, 0.0F, 0.0F, 11, 11, 11, 11);
            } else if (state.redeemable || QuestTracker.canAcknowledge(quest, this.minecraft.player)) {
               gg.blit(RenderPipelines.GUI_TEXTURED, ICON_ATTENTION, x + 23, y + 10, 0.0F, 0.0F, 6, 13, 6, 13);
            }
         }
      }
   }

   private void renderStickers(GuiGraphicsExtractor gg) {
      for (QuestData.Sticker sticker : this.stickers) {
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
      }
   }

   private void applyCanvasTransform(GuiGraphicsExtractor gg) {
      gg.pose().translate(this.getX() + this.width / 2.0F, this.getY() + this.height / 2.0F);
      gg.pose().scale(this.zoom, this.zoom);
      gg.pose().translate(this.panX, this.panY);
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

   private int nodeX(QuestData.Quest quest) {
      int index = this.questIndexes.getOrDefault(quest.id, 0);
      int baseX = quest.treeX != -1 ? quest.treeX : (index % 4 - 2) * 48;
      return baseX - 16;
   }

   private int nodeY(QuestData.Quest quest) {
      int index = this.questIndexes.getOrDefault(quest.id, 0);
      int baseY = quest.treeY != -1 ? quest.treeY : index / 4 * 48;
      return baseY - 16;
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
         this.saveView();
      }
   }

   private boolean isOverZoomControls(double mouseX, double mouseY) {
      int x = this.getX() + this.width - 31;
      int y = this.getY() + 2;
      return mouseX >= x && mouseX <= x + 29 && mouseY >= y && mouseY <= y + 10;
   }

   private void drawConnector(GuiGraphicsExtractor gg, QuestTreeWidget.Connector connector, boolean incompatible, boolean completed, boolean highlighted) {
      int color = highlighted ? -1 : (incompatible ? -53200 : (completed ? -11367321 : -9934744));

      for (int index = 1; index < connector.points.size(); index++) {
         QuestTreeWidget.Point start = connector.points.get(index - 1);
         QuestTreeWidget.Point end = connector.points.get(index);
         QuestTreeConnectorRenderer.drawSegment(gg, start.x, start.y, end.x, end.y, color);
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (this.active && this.visible && button == 1 && this.isMouseOver(mouseX, mouseY)) {
         int zoomX = this.getX() + this.width - 31;
         int zoomY = this.getY() + 3;
         if (mouseY >= zoomY - 1 && mouseY <= zoomY + 9) {
            if (mouseX >= zoomX && mouseX <= zoomX + 7) {
               this.zoomAt(mouseX, mouseY, this.zoom - 0.1F);
            } else if (mouseX >= zoomX + 10 && mouseX <= zoomX + 19) {
               this.centreView();
            } else {
               if (!(mouseX >= zoomX + 22) || !(mouseX <= zoomX + 29)) {
                  return false;
               }

               this.zoomAt(mouseX, mouseY, this.zoom + 0.1F);
            }

            return true;
         } else {
            QuestData.Quest quest = this.questAt(mouseX, mouseY);
            if (quest != null) {
               this.selectedQuestId = quest.id;
               if (this.onQuestSelected != null) {
                  this.onQuestSelected.accept(quest);
               }

               return true;
            } else {
               this.dragging = true;
               this.setFocused(true);
               return true;
            }
         }
      } else {
         return false;
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      int button = event.button();
      if (this.dragging && button == 1) {
         this.panX = this.panX + (float)dragX / this.zoom;
         this.panY = this.panY + (float)dragY / this.zoom;
         this.saveView();
         return true;
      } else {
         return false;
      }
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      int button = event.button();
      if (button != 1) {
         return false;
      }

      this.dragging = false;
      return true;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
      if (this.visible && this.active && this.isMouseOver(mouseX, mouseY)) {
         this.zoomAt(mouseX, mouseY, this.zoom + (float)deltaY * 0.1F);
         return true;
      } else {
         return false;
      }
   }

   public boolean keyPressed(KeyEvent event) {
      int keyCode = event.key();
      if (this.visible && this.active) {
         double centerX = this.getX() + this.width / 2.0;
         double centerY = this.getY() + this.height / 2.0;
         if (keyCode == 46 || keyCode == 87) {
            this.zoomAt(centerX, centerY, this.zoom + 0.1F);
            return true;
         } else if (keyCode == 45 || keyCode == 86) {
            this.zoomAt(centerX, centerY, this.zoom - 0.1F);
            return true;
         } else if (keyCode == 44) {
            this.centreView();
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static Identifier texture(String name) {
      return Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/tree/" + name + ".png");
   }

   private static Identifier nodeTexture(String background, boolean complete, boolean selected) {
      String shape = background != null && !background.isBlank() ? background.replace('_', '-') : "square";
      return texture(shape + (complete ? "-complete" : "-incomplete") + (selected ? "-selected" : ""));
   }

   private boolean isComplete(QuestData.Quest quest) {
      return this.questState(quest).status == QuestTracker.Status.REDEEMED;
   }

   private boolean isQuestShown(QuestData.Quest quest) {
      if (quest != null && this.minecraft.player != null) {
         QuestTreeWidget.QuestState state = this.questState(quest);
         if (!QuestFilterBar.treeAllowCompleted() && state.status == QuestTracker.Status.REDEEMED) {
            return false;
         } else {
            return !QuestFilterBar.treeAllowRejected() && state.status == QuestTracker.Status.REJECTED
               ? false
               : QuestFilterBar.treeAllowLocked() || state.dependenciesMet;
         }
      } else {
         return quest != null;
      }
   }

   private QuestTreeWidget.QuestState questState(QuestData.Quest quest) {
      if (quest != null && this.minecraft.player != null) {
         long tick = this.minecraft.level == null ? Long.MIN_VALUE : this.minecraft.level.getGameTime();
         if (this.questStateTick != tick) {
            this.questStates.clear();
            this.questStateTick = tick;
         }

         return this.questStates
            .computeIfAbsent(
               quest.id,
               ignored -> new QuestTreeWidget.QuestState(
                  QuestTracker.getStatus(quest, this.minecraft.player),
                  QuestTracker.dependenciesMet(quest, this.minecraft.player),
                  QuestTracker.isRedeemable(quest, this.minecraft.player)
               )
            );
      } else {
         return new QuestTreeWidget.QuestState(QuestTracker.Status.INCOMPLETE, true, false);
      }
   }

   private void invalidateQuestStates() {
      this.questStates.clear();
      this.questStateTick = Long.MIN_VALUE;
   }

   private void saveView() {
      if (this.viewInitialized && this.viewKey != null && !this.viewKey.isBlank()) {
         SAVED_VIEWS.put(this.viewKey, new QuestTreeWidget.ViewState(this.zoom, this.panX, this.panY));
      }
   }

   private List<Component> questTooltip(QuestData.Quest quest) {
      List<Component> lines = new ArrayList<>();
      lines.add(Component.literal(quest.name));
      if (quest.completion != null && !quest.completion.targets.isEmpty()) {
         for (QuestData.Target target : quest.completion.targets) {
            lines.add(this.requirementLine(quest, target));
         }

         return lines;
      } else {
         return lines;
      }
   }

   private Component requirementLine(QuestData.Quest quest, QuestData.Target target) {
      if (target == null) {
         return Component.translatable("ui.boundless.questbook.unknown");
      }

      boolean complete = this.minecraft.player != null && QuestTracker.isTargetSatisfied(quest, target, this.minecraft.player);
      MutableComponent line = this.objectiveLabel(target).withStyle(style -> style.withColor(this.objectiveLabelColor(target)));
      return line.append(
         Component.literal(" " + this.objectiveText(quest, target))
            .withStyle(style -> style.withColor(complete ? Config.completedTextColor() : Config.incompleteTextColor()))
      );
   }

   private MutableComponent objectiveLabel(QuestData.Target target) {
      if (target.isAdvancement()) {
         return Component.translatable("ui.boundless.questbook.advance");
      } else if (target.isItem()) {
         return Component.translatable("ui.boundless.questbook.collect");
      } else if (target.isSubmit() || target.isXp() || target.isLevelUpLevel()) {
         return Component.translatable("ui.boundless.questbook.submit");
      } else if (target.isEntity()) {
         return Component.translatable("ui.boundless.questbook.kill");
      } else if (target.isEffect()) {
         return Component.translatable("ui.boundless.questbook.have_effect");
      } else if (target.isObserve()) {
         return Component.translatable("ui.boundless.questbook.observe");
      } else if (target.isBiome()) {
         return Component.translatable("ui.boundless.questbook.biome");
      } else {
         return target.isDimension()
            ? Component.translatable("ui.boundless.questbook.dimension")
            : Component.translatable("quest.boundless.complete").append(":");
      }
   }

   private int objectiveLabelColor(QuestData.Target target) {
      if (target.isItem()) {
         return Config.collectTextColor();
      } else if (target.isSubmit() || target.isXp() || target.isLevelUpLevel() || target.isFieldInput()) {
         return Config.submitTextColor();
      } else if (target.isEntity()) {
         return Config.killTextColor();
      } else if (target.isEffect()) {
         return Config.effectTextColor();
      } else if (target.isAdvancement()) {
         return Config.achieveTextColor();
      } else if (target.isObserve()) {
         return Config.observeTextColor();
      } else if (target.isBiome()) {
         return Config.biomeTextColor();
      } else {
         return target.isDimension() ? Config.dimensionTextColor() : Config.requiresTextColor();
      }
   }

   private String objectiveText(QuestData.Quest quest, QuestData.Target target) {
      String name = this.objectiveName(target);
      if (this.minecraft.player == null) {
         return name;
      } else if (target.isItem() || target.isSubmit()) {
         int have = Math.min(QuestTracker.getTrackedItemProgress(quest, target, this.minecraft.player), target.count);
         return name + " " + have + "/" + target.count;
      } else if (target.isEntity()) {
         int have = Math.min(QuestTracker.getAcceptedKillCount(target, this.minecraft.player), target.count);
         return name + " " + have + "/" + target.count;
      } else if (target.isXp()) {
         int have = Math.min(QuestTracker.getXpAmount(this.minecraft.player, target.id), target.count);
         return name + " " + have + "/" + target.count;
      } else {
         return name;
      }
   }

   private String objectiveName(QuestData.Target target) {
      if (target.hint != null && !target.hint.isBlank()) {
         return target.hint;
      }

      if (target.isAdvancement()) {
         Identifier id = Identifier.tryParse(target.id);
         AdvancementHolder holder = id != null && this.minecraft.getConnection() != null ? this.minecraft.getConnection().getAdvancements().get(id) : null;
         if (holder != null) {
            DisplayInfo display = (DisplayInfo)holder.value().display().orElse(null);
            if (display != null) {
               return display.title().getString();
            }
         }
      }

      if (target.isItem() || target.isSubmit()) {
         QuestItemSpec spec = QuestItemSpec.parse(target.id);
         Item item = spec.item();
         if (item != null) {
            return new ItemStack(item).getHoverName().getString();
         }
      }

      if (target.isEntity()) {
         Identifier id = Identifier.tryParse(target.id);
         if (id != null) {
            EntityType<?> entity = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
            if (entity != null) {
               return entity.getDescription().getString();
            }
         }
      }

      return target.id != null && !target.id.isBlank() ? target.id : Component.translatable("ui.boundless.questbook.unknown").getString();
   }

   private QuestData.Quest questAt(double mouseX, double mouseY) {
      if (mouseX < this.getX() || mouseX > this.getX() + this.width || mouseY < this.getY() || mouseY > this.getY() + this.height) {
         return null;
      }

      double canvasX = this.canvasX(mouseX);
      double canvasY = this.canvasY(mouseY);

      for (int index = this.quests.size() - 1; index >= 0; index--) {
         QuestData.Quest quest = this.quests.get(index);
         if (this.isQuestShown(quest)) {
            int x = this.nodeX(quest);
            int y = this.nodeY(quest);
            if (canvasX >= x && canvasX <= x + 32 && canvasY >= y && canvasY <= y + 32) {
               return quest;
            }
         }
      }

      return null;
   }

   private double canvasX(double screenX) {
      return (screenX - (this.getX() + this.width / 2.0)) / this.zoom - this.panX;
   }

   private double canvasY(double screenY) {
      return (screenY - (this.getY() + this.height / 2.0)) / this.zoom - this.panY;
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }

   private record Connector(List<QuestTreeWidget.Point> points) {
   }

   private record Point(int x, int y) {
   }

   private record QuestState(QuestTracker.Status status, boolean dependenciesMet, boolean redeemable) {
   }

   private record RenderedConnector(QuestData.Quest dependency, QuestData.Quest quest, QuestTreeWidget.Connector connector, boolean incompatible) {
   }

   private record ViewState(float zoom, float panX, float panY) {
   }
}
