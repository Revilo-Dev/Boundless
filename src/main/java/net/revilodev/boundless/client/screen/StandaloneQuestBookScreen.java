package net.revilodev.boundless.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.CategoryHeaderWidget;
import net.revilodev.boundless.client.CategoryTabsWidget;
import net.revilodev.boundless.client.QuestDetailsPanel;
import net.revilodev.boundless.client.QuestFilterBar;
import net.revilodev.boundless.client.QuestListWidget;
import net.revilodev.boundless.client.QuestPanelBackgroundRenderer;
import net.revilodev.boundless.client.QuestPanelExpandButton;
import net.revilodev.boundless.client.QuestTreeWidget;
import net.revilodev.boundless.quest.QuestData;

public final class StandaloneQuestBookScreen extends Screen {
   private static final Identifier PANEL_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/quest_panel.png");
   private static final Identifier BTN_SETTINGS = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_settings.png");
   private static final Identifier BTN_SETTINGS_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_settings_hovered.png");
   private static String lastSelectedCategory = "all";
   private int panelWidth = 147;
   private int detailsPanelWidth = 147;
   private int panelHeight = 166;
   private int leftX;
   private int rightX;
   private int topY;
   private CategoryTabsWidget tabs;
   private CategoryHeaderWidget header;
   private QuestListWidget list;
   private QuestTreeWidget tree;
   private QuestDetailsPanel details;
   private QuestFilterBar filter;
   private StandaloneQuestBookScreen.SettingsButton settingsButton;
   private QuestPanelExpandButton expandButton;
   private EditBox searchBox;
   private boolean showingDetails = false;
   private boolean expanded = false;
   private QuestData.Quest selectedQuest;
   private String searchQuery = "";
   private String selectedCategory = "all";
   private float uiScale = 1.0F;

   public StandaloneQuestBookScreen() {
      super(Component.translatable("ui.boundless.questbook.title"));
   }

   protected void init() {
      this.uiScale = 1.0F;
      this.width = Math.max(1, Math.round(this.width / this.uiScale));
      this.height = Math.max(1, Math.round(this.height / this.uiScale));
      if (Config.disableQuestBook()) {
         if (this.minecraft != null) {
            this.minecraft.gui.setScreen(null);
         }
      } else {
         this.selectedCategory = lastSelectedCategory;
         if (!Config.expandTreeToggle()) {
            this.expanded = false;
         }

         boolean expandTree = this.expanded && this.usesTreeView();
         this.detailsPanelWidth = Math.min(147, Math.max(96, (this.width - 49) / 2));
         int maxTreeWidth = Math.max(96, this.width - 49 - this.detailsPanelWidth - 4);
         this.panelWidth = Math.min(expandTree ? 220 : 147, maxTreeWidth);
         this.panelHeight = Math.min(166, Math.max(120, this.height - 16));
         int cy = this.height / 2;
         int tabsWidth = Config.disableCategories() ? 0 : 41;
         int fullWidth = tabsWidth + this.panelWidth + this.detailsPanelWidth + 4;
         this.leftX = Math.max(tabsWidth + 2, (this.width - fullWidth) / 2 + tabsWidth);
         this.rightX = this.leftX + this.panelWidth + 4;
         this.topY = cy - this.panelHeight / 2;
         int pxLeft = this.leftX + 10;
         int pxRight = this.rightX + 10;
         int py = this.topY + 10;
         int leftWidth = this.panelWidth - 20;
         int detailsWidth = this.detailsPanelWidth - 20;
         int ph = this.panelHeight - 20;
         this.tabs = new CategoryTabsWidget(this.leftX - 41, this.topY + 4, 44, this.panelHeight + 34, id -> {
            if (!Config.disableCategories()) {
               this.selectedCategory = id;
               lastSelectedCategory = id;
               this.list.setCategory(id);
               this.refreshTree();
               this.showingDetails = false;
               this.selectedQuest = null;
               if (this.expanded && !this.usesTreeView()) {
                  this.expanded = false;
                  this.resize(Math.round(this.width * this.uiScale), Math.round(this.height * this.uiScale));
               } else {
                  this.updateVisibility();
               }
            }
         });
         if (!Config.disableCategories()) {
            this.tabs.setSelected(this.selectedCategory);
            this.tabs.setCategories(QuestData.categoriesOrdered());
            this.selectedCategory = this.tabs.getSelectedId();
            if (this.selectedCategory == null || this.selectedCategory.isBlank()) {
               this.selectedCategory = this.tabs.selectFirstCategory();
            }

            lastSelectedCategory = this.selectedCategory;
         } else {
            this.selectedCategory = "all";
            lastSelectedCategory = "all";
         }

         this.searchBox = new EditBox(this.font, pxLeft, py, leftWidth, 16, Component.translatable("ui.boundless.questbook.search_quests"));
         this.searchBox.setHint(Component.translatable("ui.boundless.questbook.search"));
         this.searchBox.setMaxLength(64);
         this.searchBox.setValue(this.searchQuery);
         this.searchBox.setResponder(value -> {
            this.searchQuery = value == null ? "" : value;
            if (this.list != null) {
               this.list.setSearchQuery(this.searchQuery);
            }
         });
         this.list = new QuestListWidget(pxLeft, py, leftWidth, ph, q -> {
            this.details.setQuest(q);
            this.selectedQuest = q;
            this.showingDetails = true;
            this.updateVisibility();
         });
         this.list.setBackgroundBounds(this.leftX + 8, this.topY + 8, this.panelWidth - 17, this.panelHeight - 17);
         this.list.setTopInset(Config.enableQuestSearchBox() ? 18 : 0);
         this.list.setQuests(QuestData.all());
         this.list.setCategory(this.selectedCategory);
         this.list.setSearchQuery(this.searchQuery);
         this.tree = new QuestTreeWidget(this.leftX + 8, this.topY + 8, this.panelWidth - 17, this.panelHeight - 17, q -> {
            this.details.setQuest(q);
            this.selectedQuest = q;
            this.showingDetails = true;
            this.updateVisibility();
         });
         this.refreshTree();
         this.details = new QuestDetailsPanel(pxRight, py, detailsWidth, ph, () -> {
            this.showingDetails = false;
            this.selectedQuest = null;
            this.updateVisibility();
         });
         this.details.setBounds(pxRight, py, detailsWidth, ph);
         if (this.showingDetails && this.selectedQuest != null) {
            this.details.setQuest(this.selectedQuest);
         }

         int filterX = pxLeft;
         this.filter = new QuestFilterBar(filterX, 0, () -> {
            if (this.canAccessSettings()) {
               this.minecraft.gui.setScreen(new QuestSettingsScreen(this));
            }
         });
         int filterY = this.topY + this.panelHeight - this.filter.getPreferredHeight() + 29;
         this.filter.setBounds(filterX, filterY, this.filter.getPreferredWidth(), this.filter.getPreferredHeight());
         this.header = new CategoryHeaderWidget(this.leftX, this.topY, this.panelWidth, this::sectionTitle);
         this.header.setPanelBounds(this.leftX, this.topY, this.panelWidth);
         this.settingsButton = new StandaloneQuestBookScreen.SettingsButton(this.leftX - 22, this.topY + this.panelHeight - 20, () -> {
            if (this.canAccessSettings()) {
               this.minecraft.gui.setScreen(new QuestSettingsScreen(this));
            }
         });
         this.expandButton = new QuestPanelExpandButton(this.leftX + this.panelWidth - 49, this.topY + 11, () -> this.expanded, () -> {
            this.expanded = !this.expanded;
            this.resize(Math.round(this.width * this.uiScale), Math.round(this.height * this.uiScale));
         });
         this.addRenderableWidget(this.tabs);
         this.addRenderableWidget(this.header);
         this.addRenderableWidget(this.list);
         this.addRenderableWidget(this.tree);
         this.addRenderableWidget(this.details);
         this.addRenderableWidget(this.details.backButton());
         this.addRenderableWidget(this.details.completeButton());
         this.addRenderableWidget(this.details.rejectButton());
         this.addRenderableWidget(this.details.scrollButton());
         this.addRenderableWidget(this.searchBox);
         this.addRenderableWidget(this.filter);
         this.addRenderableWidget(this.settingsButton);
         this.addRenderableWidget(this.expandButton);
         this.updateVisibility();
      }
   }

   private void updateVisibility() {
      boolean treeView = this.usesTreeView();
      this.list.visible = !treeView;
      this.list.active = !treeView;
      this.tree.visible = treeView;
      this.tree.active = treeView;
      if (this.searchBox != null) {
         boolean showSearch = !treeView && Config.enableQuestSearchBox();
         this.searchBox.visible = showSearch;
         this.searchBox.active = showSearch;
      }

      this.details.visible = this.showingDetails;
      this.details.active = this.showingDetails;
      this.details.backButton().visible = this.showingDetails;
      this.details.backButton().active = this.showingDetails;
      this.details.completeButton().visible = this.showingDetails;
      this.details.completeButton().active = this.showingDetails;
      this.details.rejectButton().visible = this.showingDetails;
      this.details.rejectButton().active = this.showingDetails;
      this.details.scrollButton().visible = this.showingDetails;
      this.details.scrollButton().active = this.showingDetails;
      boolean showTabs = !Config.disableCategories();
      this.tabs.visible = showTabs;
      this.tabs.active = showTabs;
      if (this.header != null) {
         boolean showHeader = !Config.hideCategoryHeader() && !Config.disableCategories();
         this.header.visible = showHeader;
         this.header.active = false;
      }

      if (this.filter != null) {
         boolean showFilters = !Config.hideFilters();
         this.filter.setTreeMode(treeView);
         this.filter.visible = showFilters;
         this.filter.active = showFilters;
      }

      if (this.settingsButton != null) {
         boolean showSettings = !Config.displayFiltersAsTabs() && this.canAccessSettings();
         this.settingsButton.visible = showSettings;
         this.settingsButton.active = showSettings;
      }

      if (this.expandButton != null) {
         boolean showExpand = treeView && !this.showingDetails && Config.expandTreeToggle();
         this.expandButton.visible = showExpand;
         this.expandButton.active = showExpand;
      }
   }

   public void refreshSyncedData() {
      if (Config.disableQuestBook()) {
         if (this.minecraft != null) {
            this.minecraft.gui.setScreen(null);
         }
      } else {
         if (this.list != null) {
            this.list.setTopInset(Config.enableQuestSearchBox() ? 18 : 0);
            this.list.setQuests(QuestData.all());
            this.list.setCategory(this.selectedCategory);
            this.list.setSearchQuery(this.searchQuery);
         }

         this.refreshTree();
         if (this.tabs != null) {
            if (!Config.disableCategories()) {
               this.tabs.setSelected(this.selectedCategory);
               this.tabs.setCategories(QuestData.categoriesOrdered());
               this.selectedCategory = this.tabs.getSelectedId();
               if (this.selectedCategory == null || this.selectedCategory.isBlank()) {
                  this.selectedCategory = this.tabs.selectFirstCategory();
               }

               lastSelectedCategory = this.selectedCategory;
               if (this.list != null) {
                  this.list.setCategory(this.selectedCategory);
               }

               this.refreshTree();
            } else {
               this.selectedCategory = "all";
               lastSelectedCategory = "all";
               if (this.list != null) {
                  this.list.setCategory("all");
               }

               this.refreshTree();
            }
         }

         this.showingDetails = false;
         if (this.expanded && !this.usesTreeView()) {
            this.expanded = false;
            this.resize(Math.round(this.width * this.uiScale), Math.round(this.height * this.uiScale));
         } else {
            this.updateVisibility();
         }
      }
   }

   private String sectionTitle() {
      return this.tabs == null ? "" : this.tabs.getSelectedName();
   }

   public void extractBackground(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      if (Config.disableQuestBook()) {
         if (this.minecraft != null) {
            this.minecraft.gui.setScreen(null);
         }
      } else {
         mouseX = Math.round(mouseX / this.uiScale);
         mouseY = Math.round(mouseY / this.uiScale);
         gg.pose().pushMatrix();
         gg.pose().scale(this.uiScale, this.uiScale);
         gg.fill(0, 0, this.width, this.height, -1610612736);
         QuestPanelBackgroundRenderer.render(gg, PANEL_TEX, this.leftX, this.topY, this.panelWidth, this.panelHeight);
         QuestPanelBackgroundRenderer.render(gg, PANEL_TEX, this.rightX, this.topY, this.detailsPanelWidth, this.panelHeight);
         if (this.tree != null) {
            this.tree.setTooltipSuppressed(this.expandButton != null && this.expandButton.visible && this.expandButton.isMouseOver(mouseX, mouseY));
         }

         super.extractRenderState(gg, mouseX, mouseY, partialTick);
         if (this.tabs != null && this.tabs.visible) {
            this.tabs.renderHoverTooltipOnTop(gg);
         }

         if (this.filter != null && this.filter.visible) {
            this.filter.renderHoverTooltipOnTop(gg);
         }

         gg.pose().popMatrix();
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      mouseX /= this.uiScale;
      mouseY /= this.uiScale;
      boolean overSearch = this.searchBox != null
         && this.searchBox.visible
         && mouseX >= this.searchBox.getX()
         && mouseX <= this.searchBox.getX() + this.searchBox.getWidth()
         && mouseY >= this.searchBox.getY()
         && mouseY <= this.searchBox.getY() + this.searchBox.getHeight();
      if (this.list.visible
         && this.list.active
         && !overSearch
         && mouseX >= this.list.getX()
         && mouseX <= this.list.getX() + this.list.getWidth()
         && mouseY >= this.list.getY()
         && mouseY <= this.list.getY() + this.list.getHeight()
         && this.list.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
         return true;
      } else if (this.tree.visible
         && this.tree.active
         && mouseX >= this.tree.getX()
         && mouseX <= this.tree.getX() + this.tree.getWidth()
         && mouseY >= this.tree.getY()
         && mouseY <= this.tree.getY() + this.tree.getHeight()
         && this.tree.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
         return true;
      } else {
         return this.details.visible
               && this.details.active
               && mouseX >= this.details.getX()
               && mouseX <= this.details.getX() + this.details.getWidth()
               && mouseY >= this.details.getY()
               && mouseY <= this.details.getY() + this.details.getHeight()
               && this.details.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
            ? true
            : super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      MouseButtonEvent scaled = new MouseButtonEvent(event.x() / this.uiScale, event.y() / this.uiScale, event.buttonInfo());
      return !this.click(this.searchBox, scaled, doubleClick)
            && !this.click(this.expandButton, scaled, doubleClick)
            && !this.click(this.details, scaled, doubleClick)
            && !this.click(this.tabs, scaled, doubleClick)
            && !this.click(this.filter, scaled, doubleClick)
            && !this.click(this.settingsButton, scaled, doubleClick)
            && !this.click(this.tree, scaled, doubleClick)
            && !this.click(this.list, scaled, doubleClick)
         ? super.mouseClicked(scaled, doubleClick)
         : true;
   }

   private boolean click(GuiEventListener listener, MouseButtonEvent event, boolean doubleClick) {
      if (listener == null || !listener.isMouseOver(event.x(), event.y())) {
         return false;
      }

      if (!listener.mouseClicked(event, doubleClick)) {
         return false;
      }

      this.setFocused(listener);
      this.setDragging(event.button() == 1);
      return true;
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      MouseButtonEvent scaled = new MouseButtonEvent(event.x() / this.uiScale, event.y() / this.uiScale, event.buttonInfo());
      return super.mouseReleased(scaled);
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      MouseButtonEvent scaled = new MouseButtonEvent(event.x() / this.uiScale, event.y() / this.uiScale, event.buttonInfo());
      return super.mouseDragged(scaled, dragX / this.uiScale, dragY / this.uiScale);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private void refreshTree() {
      if (this.tree != null) {
         this.tree.setViewKey(this.selectedCategory);
         List<QuestData.Quest> quests = new ArrayList<>();

         for (QuestData.Quest quest : QuestData.all()) {
            if ("all".equalsIgnoreCase(this.selectedCategory) || this.selectedCategory.equalsIgnoreCase(quest.category)) {
               quests.add(quest);
            }
         }

         this.tree.setQuests(quests);
         QuestData.Category category = QuestData.categoryById(this.selectedCategory).orElse(null);
         this.tree
            .setBackground(
               category == null ? "" : category.background,
               category != null && category.backgroundDarkening,
               category == null ? 0.45F : category.backgroundDarkeningOpacity,
               category == null ? 0.5F : category.backgroundTileScale
            );
         this.tree.setStickers(category == null ? List.of() : category.stickers);
      }
   }

   private boolean usesTreeView() {
      if ("all".equalsIgnoreCase(this.selectedCategory)) {
         for (QuestData.Category category : QuestData.categoriesOrdered()) {
            if (category.treeLayout) {
               return true;
            }
         }
      } else {
         QuestData.Category category = QuestData.categoryById(this.selectedCategory).orElse(null);
         if (category != null && category.treeLayout) {
            return true;
         }
      }

      for (QuestData.Quest quest : QuestData.all()) {
         if (("all".equalsIgnoreCase(this.selectedCategory) || this.selectedCategory.equalsIgnoreCase(quest.category))
            && (quest.treeX != -1 || quest.treeY != -1)) {
            return true;
         }
      }

      return false;
   }

   private boolean canAccessSettings() {
      return this.minecraft != null && this.minecraft.player != null;
   }

   private static final class SettingsButton extends AbstractButton {
      private final Runnable onPress;

      SettingsButton(int x, int y, Runnable onPress) {
         super(x, y, 20, 20, Component.empty());
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         Identifier tex = this.isMouseOver(mouseX, mouseY) ? StandaloneQuestBookScreen.BTN_SETTINGS_HOVER : StandaloneQuestBookScreen.BTN_SETTINGS;
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }
}
