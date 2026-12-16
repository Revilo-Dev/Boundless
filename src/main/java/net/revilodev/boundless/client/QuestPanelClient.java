package net.revilodev.boundless.client;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ScreenEvent.Closing;
import net.neoforged.neoforge.client.event.ScreenEvent.Init.Post;
import net.neoforged.neoforge.client.event.ScreenEvent.Render.Pre;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.screen.QuestSettingsScreen;
import net.revilodev.boundless.compat.AuraCompat;
import net.revilodev.boundless.compat.JeiCompat;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestTracker;

public final class QuestPanelClient {
   private static final Identifier BTN_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_button.png");
   private static final Identifier BTN_TEX_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_button_hovered.png");
   private static final Identifier BTN_TEX_TOAST = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_book_toast.png");
   private static final Identifier BTN_TEX_TOAST_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_book_toast_highlighted.png");
   private static final Identifier BTN_SETTINGS = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_settings.png");
   private static final Identifier BTN_SETTINGS_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_settings_hovered.png");
   private static final Identifier PANEL_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/quest_panel.png");
   private static final int PANEL_W = 147;
   private static final int PANEL_H = 166;
   private static final int BTN_X_BESIDE_RECIPE = 125;
   private static final int BTN_Y_BESIDE_RECIPE = 61;
   private static final int BTN_X_ABOVE_OFFHAND = 76;
   private static final int BTN_Y_ABOVE_OFFHAND = 43;
   private static final int QUEST_LOAD_BATCH = 64;
   private static final Map<Screen, QuestPanelClient.State> STATES = new WeakHashMap<>();
   private static Field LEFT_FIELD;
   private static Field RECIPE_BOOK_FIELD;
   private static boolean lastQuestOpen = false;
   private static String lastSelectedCategory = "all";
   private static Screen pendingQuickEditSource;
   private static String pendingQuickEditQuestId = "";

   private QuestPanelClient() {
   }

   public static List<Rect2i> getJeiExtraAreas(InventoryScreen inv) {
      QuestPanelClient.State st = STATES.get(inv);
      if (st != null && st.open) {
         if (Config.questBookOnRight()) {
            JeiCompat.setIngredientListHidden(inv, true);
         }

         int panelX = computePanelX(inv, st);
         int panelY = computePanelY(inv, st);
         int left = Config.disableCategories() ? panelX : computeTabsX(inv, st);
         if (st.settingsButton != null && st.settingsButton.visible) {
            left = Math.min(left, st.settingsButton.getX());
         }

         int right = panelX + st.panelWidth;
         if (Config.questBookOnRight()) {
            right += 41;
         }

         if (detailsDocked(st)) {
            right = Math.max(right, computeDetailsX(inv, st) + st.detailsPanelWidth);
         }
         int bottom = panelY + st.panelHeight;
         if (st.filter != null && st.filter.visible) {
            bottom = Math.max(bottom, st.filter.getY() + st.filter.getHeight());
         }

         return List.of(new Rect2i(left, panelY, right - left, bottom - panelY));
      } else {
         return List.of();
      }
   }

   public static void onScreenInit(Post e) {
      Screen s = e.getScreen();
      if (s instanceof InventoryScreen inv) {
         QuestData.loadClient(false);
         QuestPanelClient.State st = new QuestPanelClient.State(inv);
         updatePanelSize(inv, st);
         st.selectedCategory = lastSelectedCategory;
         STATES.put(s, st);
         ImageButton recipeAtInit = findRecipeButton(inv);
         if (recipeAtInit != null) {
            st.recipeOffsetX = recipeAtInit.getX() - inv.getLeftPos();
            st.recipeOffsetY = recipeAtInit.getY() - inv.getTopPos();
            st.hasRecipeOffset = true;
         }

         if (shouldShowInventoryQuestButton()) {
            int btnX = computeQuestButtonX(inv);
            int btnY = computeQuestButtonY(inv);
            QuestToggleButton btn = new QuestToggleButton(btnX, btnY, BTN_TEX, BTN_TEX_HOVER, () -> toggle(st));
            st.btn = btn;
            e.addListener(btn);
         }

         st.bg = new QuestPanelClient.PanelBackground(0, 0, st.panelWidth, st.panelHeight);
         e.addListener(st.bg);
         st.detailsBg = new QuestPanelClient.PanelBackground(0, 0, st.detailsPanelWidth, st.panelHeight);
         e.addListener(st.detailsBg);
         st.list = new QuestListWidget(0, 0, st.panelWidth - 20, st.panelHeight - 20, q -> openDetails(st, q));
         st.list.setCategory(st.selectedCategory);
         e.addListener(st.list);
         st.tree = new QuestTreeWidget(0, 0, st.panelWidth - 17, st.panelHeight - 17, q -> openDetails(st, q));
         st.tree.setQuests(List.of(), false);
         e.addListener(st.tree);
         st.searchBox = new EditBox(Minecraft.getInstance().font, 0, 0, 127, 16, Component.translatable("ui.boundless.questbook.search_quests"));
         st.searchBox.setHint(Component.translatable("ui.boundless.questbook.search"));
         st.searchBox.setMaxLength(64);
         st.searchBox.setValue(st.searchQuery);
         st.searchBox.setResponder(value -> {
            st.searchQuery = value == null ? "" : value;
            if (st.list != null) {
               st.list.setSearchQuery(st.searchQuery);
            }
         });
         st.list.setSearchQuery(st.searchQuery);
         st.details = new QuestDetailsPanel(0, 0, st.panelWidth - 20, st.panelHeight - 20, () -> closeDetails(st));
         e.addListener(st.details);
         e.addListener(st.details.backButton());
         e.addListener(st.details.completeButton());
         e.addListener(st.details.rejectButton());
         e.addListener(st.details.scrollButton());
         e.addListener(st.searchBox);
         st.tabs = new CategoryTabsWidget(0, 0, 44, st.panelHeight + 34, id -> {
            if (!Config.disableCategories()) {
               st.selectedCategory = id;
               lastSelectedCategory = id;
               startCategoryLoad(st);
               st.showingDetails = false;
               if (!usesTreeView(st)) {
                  st.expanded = false;
               }

               relayoutPanel(inv, st);
            }
         });
         if (!Config.disableCategories()) {
            st.tabs.setSelected(st.selectedCategory);
            st.tabs.setCategories(QuestData.categoriesOrdered());
            st.selectedCategory = st.tabs.getSelectedId();
            if (st.selectedCategory == null || st.selectedCategory.isBlank()) {
               st.selectedCategory = st.tabs.selectFirstCategory();
            }

            lastSelectedCategory = st.selectedCategory;
            if (st.list != null) {
               st.list.setCategory(st.selectedCategory);
            }
         } else {
            st.selectedCategory = "all";
            lastSelectedCategory = "all";
            if (st.list != null) {
               st.list.setCategory("all");
            }
         }

         e.addListener(st.tabs);
         st.header = new CategoryHeaderWidget(0, 0, st.panelWidth, () -> sectionTitle(st));
         e.addListener(st.header);
         int filterX = computePanelX(inv, st) + 10;
         int filterY = computePanelY(inv, st) + st.panelHeight + 6;
         st.filter = new QuestFilterBar(filterX, filterY, () -> openSettings(inv));
         e.addListener(st.filter);
         st.settingsButton = new QuestPanelClient.SettingsButton(0, 0, () -> openSettings(inv));
         e.addListener(st.settingsButton);
         st.expandButton = new QuestPanelExpandButton(0, 0, () -> st.expanded, () -> {
            st.expanded = !st.expanded;
            relayoutPanel(inv, st);
         });
         e.addListener(st.expandButton);
         startCategoryLoad(st);
         st.questBookDataRevision = QuestData.clientRevision();
         st.disabledCategoriesSignature = Config.disabledCategories().hashCode();
         reposition(inv, st);
         if (lastQuestOpen && isQuestBookEnabled()) {
            st.open = true;
            if (requiresResponsiveCenter(inv, st)) {
               st.originalLeft = getLeft(inv);
               setLeft(inv, computeCenteredLeft(inv, st));
            }

            updateVisibility(st);
         }

         if (pendingQuickEditSource == s && !pendingQuickEditQuestId.isBlank()) {
            String questId = pendingQuickEditQuestId;
            pendingQuickEditSource = null;
            pendingQuickEditQuestId = "";
            QuestData.byId(questId).ifPresent(quest -> {
               st.open = true;
               lastQuestOpen = true;
               openDetails(st, quest);
            });
         }
      }
   }

   public static void rememberQuickEditReturn(Screen source, String questId) {
      if (source != null && questId != null && !questId.isBlank() && STATES.containsKey(source)) {
         pendingQuickEditSource = source;
         pendingQuickEditQuestId = questId;
      }
   }

   public static void onScreenClosing(Closing e) {
      QuestPanelClient.State st = STATES.remove(e.getScreen());
      if (st != null) {
         JeiCompat.setIngredientListHidden(st.inv, false);
         if (st.selectedCategory != null && !st.selectedCategory.isBlank()) {
            lastSelectedCategory = st.selectedCategory;
         }

         if (st.open && st.originalLeft != null) {
            setLeft(st.inv, st.originalLeft);
         }
      }
   }

   public static void onScreenRenderPre(Pre e) {
      long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
      Screen s = e.getScreen();
      QuestPanelClient.State st = STATES.get(s);
      if (st != null && s instanceof InventoryScreen inv) {
         if (st.open && Config.questBookOnRight()) {
            JeiCompat.setIngredientListHidden(inv, true);
         }

         if (!isQuestBookEnabled() && st.open) {
            st.open = false;
            JeiCompat.setIngredientListHidden(inv, false);
            if (st.originalLeft != null) {
               setLeft(inv, st.originalLeft);
            }
         }

         if (st.btn != null && Minecraft.getInstance().player != null) {
            LocalPlayer player = Minecraft.getInstance().player;
            long tick = player.level().getGameTime();
            if (st.questButtonStatusTick != tick) {
               st.questButtonHasCompleted = QuestTracker.hasAnyCompleted(player);
               st.questButtonStatusTick = tick;
            }

            if (st.questButtonHasCompleted) {
               st.btn.setTextures(BTN_TEX_TOAST, BTN_TEX_TOAST_HOVER);
            } else {
               st.btn.setTextures(BTN_TEX, BTN_TEX_HOVER);
            }
         }

         if (st.open && requiresResponsiveCenter(inv, st)) {
            if (st.originalLeft == null) {
               st.originalLeft = getLeft(inv);
            }

            setLeft(inv, computeCenteredLeft(inv, st));
         } else if (st.open && st.originalLeft != null && !Config.centerInventoryWithQuestPanel()) {
            setLeft(inv, st.originalLeft);
            st.originalLeft = null;
         }

         refreshQuestBookData(st);
         if (st.open) {
            advanceCategoryLoad(st);
         }

         reposition(inv, st);
         updateVisibility(st);
         if (st.tree != null) {
            st.tree.setTooltipSuppressed(st.expandButton != null && st.expandButton.visible && st.expandButton.isMouseOver(e.getMouseX(), e.getMouseY()));
         }

         handleRecipeButtonRules(inv, st);
         if (startedAt != 0L) {
            long elapsedMicros = (System.nanoTime() - startedAt) / 1000L;
            if (elapsedMicros >= 4000L) {
               BoundlessDebug.rateLimited(
                  "quest-panel-render", 2000L, "elapsed={}ms, panelOpen={}, questCount={}", elapsedMicros / 1000.0, st.open, QuestData.all().size()
               );
            }
         }
      }
   }

   public static void onMouseScrolled(net.neoforged.neoforge.client.event.ScreenEvent.MouseScrolled.Pre e) {
      Screen s = e.getScreen();
      QuestPanelClient.State st = STATES.get(s);
      if (st != null && s instanceof InventoryScreen inv) {
         if (st.open) {
            int px = computePanelX(inv, st) + 10;
            int py = computePanelY(inv, st) + 10;
            int pw = st.panelWidth - 20;
            int ph = st.panelHeight - 20;
            double mx = e.getMouseX();
            double my = e.getMouseY();
            boolean used = false;
            boolean overSearch = st.searchBox != null
               && st.searchBox.visible
               && mx >= st.searchBox.getX()
               && mx <= st.searchBox.getX() + st.searchBox.getWidth()
               && my >= st.searchBox.getY()
               && my <= st.searchBox.getY() + st.searchBox.getHeight();
            if (st.tabs != null && st.tabs.visible && st.tabs.isMouseOver(mx, my)) {
               used = st.tabs.mouseScrolled(mx, my, e.getScrollDeltaX(), e.getScrollDeltaY());
            }

            if (st.list != null && st.list.visible && !used && !overSearch && mx >= px && mx <= px + pw && my >= py && my <= py + ph) {
               double dY = e.getScrollDeltaY();
               used = st.list.mouseScrolled(mx, my, dY) || st.list.mouseScrolled(mx, my, 0.0, dY);
            }

            if (!used
               && st.tree != null
               && st.tree.visible
               && mx >= st.tree.getX()
               && mx <= st.tree.getX() + st.tree.getWidth()
               && my >= st.tree.getY()
               && my <= st.tree.getY() + st.tree.getHeight()) {
               used = st.tree.mouseScrolled(mx, my, 0.0, e.getScrollDeltaY());
            }

            if (st.details != null && st.details.visible && mx >= px && mx <= px + pw && my >= py && my <= py + ph) {
               double dY = e.getScrollDeltaY();
               used = st.details.mouseScrolled(mx, my, dY) || st.details.mouseScrolled(mx, my, 0.0, dY) || used;
            }

            if (used) {
               e.setCanceled(true);
            }
         }
      }
   }

   public static void onMouseButtonPressed(net.neoforged.neoforge.client.event.ScreenEvent.MouseButtonPressed.Pre e) {
      if (e.getButton() == 1) {
         Screen s = e.getScreen();
         QuestPanelClient.State st = STATES.get(s);
         if (st != null && s instanceof InventoryScreen inv) {
            if (st.open) {
               ImageButton recipe = findRecipeButton(inv);
               if (recipe != null && recipe.visible && recipe.active && recipe.isMouseOver(e.getMouseX(), e.getMouseY())) {
                  st.open = false;
                  lastQuestOpen = false;
                  relayoutPanel(inv, st);
               } else {
                  MouseButtonEvent event = new MouseButtonEvent(e.getMouseX(), e.getMouseY(), new MouseButtonInfo(e.getButton(), 0));
                  if (dispatchPanelClick(inv, st, event)) {
                     e.setCanceled(true);
                  }
               }
            }
         }
      }
   }

   public static void closeAllOpenPanels() {
      for (QuestPanelClient.State st : STATES.values()) {
         if (st != null && st.open) {
            st.open = false;
            relayoutPanel(st.inv, st);
         }
      }

      lastQuestOpen = false;
   }

   public static void openQuestBook() {
      Minecraft minecraft = Minecraft.getInstance();
      if (!isQuestBookEnabled() || minecraft.player == null) {
         return;
      }

      if (minecraft.gui.screen() == null) {
         minecraft.gui.setScreen(new net.revilodev.boundless.client.screen.StandaloneQuestBookScreen());
      } else if (minecraft.gui.screen() instanceof InventoryScreen inv) {
         State state = STATES.get(inv);
         if (state != null) {
            state.open = true;
            lastQuestOpen = true;
            relayoutPanel(inv, state);
         }
      }
   }

   public static void closeQuestBook() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.gui.screen() instanceof net.revilodev.boundless.client.screen.StandaloneQuestBookScreen) {
         minecraft.gui.setScreen(null);
      } else {
         closeAllOpenPanels();
      }
   }

   public static void applyConfigChanges() {
      for (QuestPanelClient.State st : STATES.values()) {
         if (st != null) {
            if (st.tabs != null) {
               if (!Config.disableCategories()) {
                  st.tabs.setSelected(st.selectedCategory);
                  st.tabs.setCategories(QuestData.categoriesOrdered());
                  st.selectedCategory = st.tabs.getSelectedId();
                  if (st.selectedCategory == null || st.selectedCategory.isBlank()) {
                     st.selectedCategory = st.tabs.selectFirstCategory();
                  }

                  lastSelectedCategory = st.selectedCategory;
                  if (st.list != null) {
                     st.list.setCategory(st.selectedCategory);
                  }
               } else {
                  st.selectedCategory = "all";
                  lastSelectedCategory = "all";
                  if (st.list != null) {
                     st.list.setCategory("all");
                  }
               }
            }

            boolean collapseExpandedTree = st.expanded && !Config.expandTreeToggle();
            if (collapseExpandedTree) {
               st.expanded = false;
            }

            if (st.btn != null) {
               boolean show = shouldShowInventoryQuestButton();
               st.btn.visible = show;
               st.btn.active = show;
            }

            startCategoryLoad(st);
            if (collapseExpandedTree) {
               relayoutPanel(st.inv, st);
            } else {
               reposition(st.inv, st);
               updateVisibility(st);
            }
         }
      }
   }

   private static void toggle(QuestPanelClient.State st) {
      if (isQuestBookEnabled()) {
         st.open = !st.open;
         lastQuestOpen = st.open;
         if (st.open) {
            AuraCompat.closeAuraInventoryPanels();
            if (isRecipePanelOpen(st.inv)) {
               ImageButton recipe = findRecipeButton(st.inv);
               if (recipe != null && recipe.visible && recipe.active) {
                  recipe.onPress(new KeyEvent(0, 0, 0));
               }
            }

            if (requiresResponsiveCenter(st.inv, st)) {
               if (st.originalLeft == null) {
                  st.originalLeft = getLeft(st.inv);
               }

               setLeft(st.inv, computeCenteredLeft(st.inv, st));
            }

            applySelectedCategory(st);
            st.showingDetails = false;
         } else if (st.originalLeft != null) {
            setLeft(st.inv, st.originalLeft);
         }

         relayoutPanel(st.inv, st);
      }
   }

   private static int computeCenteredLeft(InventoryScreen inv, QuestPanelClient.State st) {
      int screenW = inv.width;
      int invW = inv.getImageWidth();
      int tabsWidth = Config.disableCategories() ? 0 : 41;
      int panelSpan = st.panelWidth + (detailsDocked(st) ? st.detailsPanelWidth + 2 : 0);
      int total = tabsWidth + panelSpan + 2 + invW;
      int centered = (screenW - total) / 2;
      if (!Config.questBookOnRight()) {
         centered += tabsWidth + panelSpan + 2;
      }

      return Math.min(screenW - invW, Math.max(2, centered));
   }

   private static int computePanelX(InventoryScreen inv, QuestPanelClient.State st) {
      int dockedDetailsWidth = detailsDocked(st) ? st.detailsPanelWidth + 2 : 0;
      return Config.questBookOnRight()
         ? inv.getLeftPos() + inv.getImageWidth() + 2
         : inv.getLeftPos() - st.panelWidth - dockedDetailsWidth - 2;
   }

   private static int computeDetailsX(InventoryScreen inv, QuestPanelClient.State st) {
      return detailsDocked(st) ? computePanelX(inv, st) + st.panelWidth + 2 : computePanelX(inv, st);
   }

   private static int computeTabsX(InventoryScreen inv, QuestPanelClient.State st) {
      int panelX = computePanelX(inv, st);
      return Config.questBookOnRight() ? panelX + st.panelWidth - 14 : panelX - 41;
   }

   private static int computePanelY(InventoryScreen inv, QuestPanelClient.State st) {
      return (inv.height - st.panelHeight) / 2;
   }

   private static void updatePanelSize(InventoryScreen inv, QuestPanelClient.State st) {
      float scale = 1.0F;
      st.detailsPanelWidth = Math.round(147.0F * scale);
      int reservedDetails = detailsDocked(st) ? st.detailsPanelWidth + 2 : 0;
      int maxWidth = Math.max(96, inv.width - inv.getImageWidth() - 49 - reservedDetails);
      int desiredWidth = Math.round((st.expanded ? 220 : 147) * scale);
      int desiredHeight = Math.round(166.0F * scale);
      st.panelWidth = Math.min(desiredWidth, maxWidth);
      st.panelHeight = Math.min(desiredHeight, Math.max(120, inv.height - 16));
   }

   private static void relayoutPanel(InventoryScreen inv, QuestPanelClient.State st) {
      updatePanelSize(inv, st);
      if (st.open && requiresResponsiveCenter(inv, st)) {
         if (st.originalLeft == null) {
            st.originalLeft = getLeft(inv);
         }

         setLeft(inv, computeCenteredLeft(inv, st));
      } else if (st.originalLeft != null) {
         setLeft(inv, st.originalLeft);
         st.originalLeft = null;
      }

      reposition(inv, st);
      updateVisibility(st);
      JeiCompat.setIngredientListHidden(inv, st.open && Config.questBookOnRight());
      JeiCompat.refreshScreenLayout(inv);
   }

   private static boolean requiresResponsiveCenter(InventoryScreen inv, QuestPanelClient.State st) {
      int naturalLeft = st.originalLeft == null ? getLeft(inv) : st.originalLeft;
      return Config.centerInventoryWithQuestPanel()
         || (!Config.questBookOnRight() && naturalLeft - st.panelWidth - 2 < (Config.disableCategories() ? 2 : 41))
         || (Config.questBookOnRight() && naturalLeft + inv.getImageWidth() + st.panelWidth + 2 > inv.width - 2);
   }

   private static void setPanelChildBounds(InventoryScreen inv, QuestPanelClient.State st) {
      updatePanelSize(inv, st);
      int bgx = computePanelX(inv, st);
      int bgy = computePanelY(inv, st);
      int px = bgx + 10;
      int py = bgy + 10;
      int pw = st.panelWidth - 20;
      int ph = st.panelHeight - 20;
      if (st.bg != null) {
         st.bg.setBounds(bgx, bgy, st.panelWidth, st.panelHeight);
      }

      if (st.detailsBg != null) {
         st.detailsBg.setBounds(computeDetailsX(inv, st), bgy, st.detailsPanelWidth, st.panelHeight);
      }

      if (st.searchBox != null) {
         st.searchBox.setPosition(px, py);
         st.searchBox.setWidth(pw);
         st.searchBox.setHeight(16);
      }

      if (st.list != null) {
         st.list.setBounds(px, py, pw, ph);
         st.list.setBackgroundBounds(bgx + 8, bgy + 8, st.panelWidth - 17, st.panelHeight - 17);
         st.list.setTopInset(Config.enableQuestSearchBox() ? 18 : 0);
      }

      if (st.tree != null) {
         st.tree.setX(bgx + 8);
         st.tree.setY(bgy + 8);
         st.tree.setWidth(st.panelWidth - 17);
         st.tree.setHeight(st.panelHeight - 17);
      }

      if (st.details != null) {
         if (detailsDocked(st)) {
            st.details.setBounds(computeDetailsX(inv, st) + 10, py, st.detailsPanelWidth - 20, ph);
         } else {
            st.details.setBounds(px, py, pw, ph);
         }
      }

      if (st.tabs != null) {
         st.tabs.setMirrored(Config.questBookOnRight());
         st.tabs.setBounds(computeTabsX(inv, st), bgy + 4, 44, st.panelHeight + 34);
      }

      if (st.header != null) {
         st.header.setPanelBounds(bgx, bgy, st.panelWidth);
      }

      if (st.filter != null) {
         int filterX = px;
         int filterY = bgy + st.panelHeight - st.filter.getPreferredHeight() + 29;
         st.filter.setBounds(filterX, filterY, st.filter.getPreferredWidth(), st.filter.getPreferredHeight());
      }
   }

   private static void reposition(InventoryScreen inv, QuestPanelClient.State st) {
      updatePanelSize(inv, st);
      repositionRecipeButton(inv, st);
      if (st.btn != null) {
         int x = computeQuestButtonX(inv);
         int y = computeQuestButtonY(inv);
         st.btn.setPosition(x, y);
      }

      setPanelChildBounds(inv, st);
      if (st.settingsButton != null) {
         int bgx = computePanelX(inv, st);
         int bgy = computePanelY(inv, st);
         int settingsX = Config.questBookOnRight() ? bgx + st.panelWidth + 2 : bgx - 22;
         st.settingsButton.setPosition(settingsX, bgy + st.panelHeight - st.settingsButton.getHeight());
      }

      if (st.expandButton != null && st.tree != null) {
         st.expandButton.setPosition(st.tree.getX() + st.tree.getWidth() - 40, st.tree.getY() + 3);
      }
   }

   private static void handleRecipeButtonRules(InventoryScreen inv, QuestPanelClient.State st) {
      if (st.btn != null) {
         boolean show = shouldShowInventoryQuestButton();
         st.btn.visible = show;
         st.btn.active = show;
      }
   }

   private static ImageButton findRecipeButton(InventoryScreen inv) {
      for (GuiEventListener child : inv.children()) {
         if (child instanceof ImageButton btn && btn.getWidth() == 20 && btn.getHeight() == 18) {
            return btn;
         }
      }

      return null;
   }

   private static void repositionRecipeButton(InventoryScreen inv, QuestPanelClient.State st) {
      ImageButton recipe = findRecipeButton(inv);
      if (recipe != null) {
         if (!st.hasRecipeOffset) {
            st.recipeOffsetX = recipe.getX() - inv.getLeftPos();
            st.recipeOffsetY = recipe.getY() - inv.getTopPos();
            st.hasRecipeOffset = true;
         }

         recipe.setPosition(inv.getLeftPos() + st.recipeOffsetX, inv.getTopPos() + st.recipeOffsetY);
      }
   }

   private static boolean isRecipePanelOpen(InventoryScreen inv) {
      try {
         if (RECIPE_BOOK_FIELD == null) {
            RECIPE_BOOK_FIELD = findField(inv.getClass(), RecipeBookComponent.class);
         }

         RecipeBookComponent<?> recipeBook = (RecipeBookComponent<?>)RECIPE_BOOK_FIELD.get(inv);
         return recipeBook != null && recipeBook.isVisible();
      } catch (Throwable ignored) {
         return false;
      }
   }

   private static Integer getLeft(InventoryScreen inv) {
      try {
         if (LEFT_FIELD == null) {
            LEFT_FIELD = findLeftField(inv.getClass());
         }

         return (Integer)LEFT_FIELD.get(inv);
      } catch (Throwable t) {
         return inv.getLeftPos();
      }
   }

   private static void setLeft(InventoryScreen inv, int v) {
      try {
         if (LEFT_FIELD == null) {
            LEFT_FIELD = findLeftField(inv.getClass());
         }

         LEFT_FIELD.setInt(inv, v);
      } catch (Throwable var3) {
      }
   }

   private static Field findLeftField(Class<?> c) throws NoSuchFieldException {
      for (Class<?> cur = c; cur != null; cur = cur.getSuperclass()) {
         try {
            Field f = cur.getDeclaredField("leftPos");
            f.setAccessible(true);
            return f;
         } catch (NoSuchFieldException ignored) {
         }
      }

      throw new NoSuchFieldException("leftPos");
   }

   public static void onScreenRenderPost(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post e) {
      QuestPanelClient.State st = STATES.get(e.getScreen());
      if (st != null && st.open) {
         if (st.tabs != null && st.tabs.visible) {
            st.tabs.renderHoverTooltipOnTop(e.getGuiGraphics());
         }

         if (st.filter != null && st.filter.visible) {
            st.filter.renderHoverTooltipOnTop(e.getGuiGraphics());
         }

         if (st.tree != null && st.tree.visible) {
            st.tree.renderHoverTooltipOnTop(e.getGuiGraphics(), e.getMouseX(), e.getMouseY());
         }
      }
   }

   private static Field findField(Class<?> type, Class<?> fieldType) throws NoSuchFieldException {
      for (Class<?> current = type; current != null; current = current.getSuperclass()) {
         for (Field field : current.getDeclaredFields()) {
            if (fieldType.isAssignableFrom(field.getType())) {
               field.setAccessible(true);
               return field;
            }
         }
      }

      throw new NoSuchFieldException(fieldType.getName());
   }

   private static void openDetails(QuestPanelClient.State st, QuestData.Quest quest) {
      if (st.details != null) {
         st.details.setQuest(quest);
         st.showingDetails = true;
         if (!usesTreeView(st)) {
            st.expanded = false;
         }

         relayoutPanel(st.inv, st);
      }
   }

   private static void refreshQuestBookData(QuestPanelClient.State st) {
      long revision = QuestData.clientRevision();
      int disabledSignature = Config.disabledCategories().hashCode();
      if (revision != st.questBookDataRevision || disabledSignature != st.disabledCategoriesSignature) {
         st.questBookDataRevision = revision;
         st.disabledCategoriesSignature = disabledSignature;
         if (st.tabs != null && !Config.disableCategories()) {
            st.tabs.setSelected(st.selectedCategory);
            st.tabs.setCategories(QuestData.categoriesOrdered());
            st.selectedCategory = st.tabs.getSelectedId();
            if (st.selectedCategory == null || st.selectedCategory.isBlank()) {
               st.selectedCategory = st.tabs.selectFirstCategory();
            }

            lastSelectedCategory = st.selectedCategory;
         }

         startCategoryLoad(st);
      }
   }

   private static void startCategoryLoad(QuestPanelClient.State st) {
      if (st != null) {
         List<QuestData.Quest> categoryQuests = QuestData.questsForCategory(st.selectedCategory);
         st.categoryQuests = categoryQuests;
         st.loadedCategoryQuests.clear();
         st.loadedQuestCount = 0;
         st.categoryLoadComplete = false;
         if (st.list != null) {
            st.list.setCategory(st.selectedCategory);
            st.list.setSearchQuery(st.searchQuery);
            st.list.beginQuestLoad();
         }

         if (st.tree != null) {
            st.tree.setViewKey(st.selectedCategory);
            st.tree.setQuests(List.of(), false);
            QuestData.Category category = QuestData.categoryById(st.selectedCategory).orElse(null);
            st.tree
               .setBackground(
                  category == null ? "" : category.background,
                  category != null && category.backgroundDarkening,
                  category == null ? 0.45F : category.backgroundDarkeningOpacity,
                  category == null ? 0.5F : category.backgroundTileScale
               );
            st.tree.setStickers(category == null ? List.of() : category.stickers);
            st.treeView = category != null && category.treeLayout;
            if ("all".equalsIgnoreCase(st.selectedCategory)) {
               for (QuestData.Category current : QuestData.categoriesOrdered()) {
                  if (current.treeLayout) {
                     st.treeView = true;
                     break;
                  }
               }
            }

            if (!st.treeView) {
               for (QuestData.Quest quest : categoryQuests) {
                  if (quest.treeX != -1 || quest.treeY != -1) {
                     st.treeView = true;
                     break;
                  }
               }
            }

            advanceCategoryLoad(st);
         }
      }
   }

   private static void advanceCategoryLoad(QuestPanelClient.State st) {
      if (st != null && !st.categoryLoadComplete) {
         int total = st.categoryQuests.size();
         int end = Math.min(total, st.loadedQuestCount + 64);
         if (end > st.loadedQuestCount) {
            List<QuestData.Quest> batch = st.categoryQuests.subList(st.loadedQuestCount, end);
            st.loadedCategoryQuests.addAll(batch);
            if (st.list != null && !st.treeView) {
               st.list.appendQuests(batch);
            }

            st.loadedQuestCount = end;
         }

         boolean complete = st.loadedQuestCount >= total;
         if (st.tree != null && st.treeView) {
            st.tree.setQuests(st.loadedCategoryQuests, complete);
         }

         st.categoryLoadComplete = complete;
      }
   }

   private static boolean usesTreeView(QuestPanelClient.State st) {
      return st != null && st.treeView;
   }

   private static boolean detailsDocked(QuestPanelClient.State st) {
      return st != null && st.expanded && st.showingDetails && usesTreeView(st);
   }

   private static void closeDetails(QuestPanelClient.State st) {
      st.showingDetails = false;
      relayoutPanel(st.inv, st);
   }

   private static void updateVisibility(QuestPanelClient.State st) {
      boolean treeView = usesTreeView(st);
      boolean listVisible = st.open && !st.showingDetails && !treeView;
      boolean treeVisible = st.open && treeView && (!st.showingDetails || st.expanded);
      boolean detailsVisible = st.open && st.showingDetails;
      if (st.bg != null) {
         st.bg.visible = st.open;
         st.bg.active = st.open;
      }

      if (st.list != null) {
         st.list.visible = listVisible;
         st.list.active = listVisible;
      }

      if (st.tree != null) {
         st.tree.visible = treeVisible;
         st.tree.active = treeVisible;
      }

      if (st.searchBox != null) {
         boolean showSearch = listVisible && Config.enableQuestSearchBox();
         st.searchBox.visible = showSearch;
         st.searchBox.active = showSearch;
      }

      if (st.details != null) {
         st.details.visible = detailsVisible;
         st.details.active = detailsVisible;
         if (st.details.backButton() != null) {
            st.details.backButton().visible = detailsVisible;
            st.details.backButton().active = detailsVisible;
         }

         if (st.details.completeButton() != null) {
            st.details.completeButton().visible = detailsVisible;
            st.details.completeButton().active = detailsVisible;
         }

         if (st.details.rejectButton() != null) {
            st.details.rejectButton().visible = detailsVisible;
            st.details.rejectButton().active = detailsVisible;
         }

         if (st.details.scrollButton() != null) {
            st.details.scrollButton().visible = detailsVisible;
            st.details.scrollButton().active = detailsVisible;
         }
      }

      if (st.tabs != null) {
         boolean showTabs = st.open && !Config.disableCategories();
         st.tabs.visible = showTabs;
         st.tabs.active = showTabs;
      }

      if (st.header != null) {
         boolean showHeader = st.open && !Config.hideCategoryHeader() && !Config.disableCategories();
         st.header.visible = showHeader;
         st.header.active = false;
      }

      if (st.filter != null) {
         boolean showFilters = st.open && !Config.hideFilters();
         st.filter.setTreeMode(treeView);
         st.filter.visible = showFilters;
         st.filter.active = showFilters;
      }

      if (st.detailsBg != null) {
         boolean showDetailsBackground = detailsVisible && detailsDocked(st);
         st.detailsBg.visible = showDetailsBackground;
         st.detailsBg.active = false;
      }

      if (st.settingsButton != null) {
         boolean canAccessSettings = canAccessSettings();
         boolean showSettings = st.open && !Config.displayFiltersAsTabs() && canAccessSettings;
         st.settingsButton.visible = showSettings;
         st.settingsButton.active = showSettings;
      }

      if (st.expandButton != null) {
         boolean showExpand = treeVisible && Config.expandTreeToggle();
         st.expandButton.visible = showExpand;
         st.expandButton.active = showExpand;
      }
   }

   private static boolean dispatchPanelClick(InventoryScreen screen, QuestPanelClient.State st, MouseButtonEvent event) {
      return click(screen, st.searchBox, event)
         || click(screen, st.expandButton, event)
         || click(screen, st.details == null ? null : st.details.backButton(), event)
         || click(screen, st.details == null ? null : st.details.completeButton(), event)
         || click(screen, st.details == null ? null : st.details.rejectButton(), event)
         || click(screen, st.details == null ? null : st.details.scrollButton(), event)
         || click(screen, st.details, event)
         || click(screen, st.tabs, event)
         || click(screen, st.filter, event)
         || click(screen, st.settingsButton, event)
         || click(screen, st.tree, event)
         || click(screen, st.list, event);
   }

   private static boolean click(InventoryScreen screen, GuiEventListener listener, MouseButtonEvent event) {
      if (listener == null || !listener.isMouseOver(event.x(), event.y())) {
         return false;
      }

      if (!listener.mouseClicked(event, false)) {
         return false;
      }

      screen.setFocused(listener);
      screen.setDragging(event.button() == 1);
      return true;
   }

   private static boolean isQuestBookEnabled() {
      return !Config.disableQuestBook();
   }

   private static boolean shouldShowInventoryQuestButton() {
      return isQuestBookEnabled() && !Config.hideQuestBookInInventory();
   }

   private static int computeQuestButtonX(InventoryScreen inv) {
      String mode = Config.questBookInventoryButtonPosition();
      int offset = "above_offhand_slot".equals(mode) ? 76 : 125;
      return inv.getLeftPos() + offset;
   }

   private static int computeQuestButtonY(InventoryScreen inv) {
      String mode = Config.questBookInventoryButtonPosition();
      int offset = "above_offhand_slot".equals(mode) ? 43 : 61;
      return inv.getTopPos() + offset;
   }

   private static void openSettings(InventoryScreen inv) {
      Minecraft mc = Minecraft.getInstance();
      if (canAccessSettings()) {
         mc.gui.setScreen(new QuestSettingsScreen(inv));
      }
   }

   private static boolean canAccessSettings() {
      Minecraft mc = Minecraft.getInstance();
      return mc.player != null;
   }

   private static void applySelectedCategory(QuestPanelClient.State st) {
      if (st.tabs != null) {
         if (Config.disableCategories()) {
            st.selectedCategory = "all";
            lastSelectedCategory = "all";
            if (st.list != null) {
               st.list.setCategory("all");
            }
         } else {
            st.tabs.setSelected(st.selectedCategory);
            st.selectedCategory = st.tabs.getSelectedId();
            if (st.selectedCategory == null || st.selectedCategory.isBlank()) {
               st.selectedCategory = st.tabs.selectFirstCategory();
            }

            lastSelectedCategory = st.selectedCategory;
            if (st.list != null) {
               st.list.setCategory(st.selectedCategory);
            }
         }
      }
   }

   private static String sectionTitle(QuestPanelClient.State st) {
      if (st == null) {
         return "";
      } else {
         return st.tabs == null ? "" : st.tabs.getSelectedName();
      }
   }

   private static final class PanelBackground extends AbstractWidget {
      public PanelBackground(int x, int y, int w, int h) {
         super(x, y, w, h, Component.empty());
      }

      public void setBounds(int x, int y, int w, int h) {
         this.setX(x);
         this.setY(y);
         this.width = w;
         this.height = h;
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         QuestPanelBackgroundRenderer.render(gg, QuestPanelClient.PANEL_TEX, this.getX(), this.getY(), this.width, this.height);
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         return false;
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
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
         Identifier tex = this.isMouseOver(mouseX, mouseY) ? QuestPanelClient.BTN_SETTINGS_HOVER : QuestPanelClient.BTN_SETTINGS;
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class State {
      final InventoryScreen inv;
      QuestToggleButton btn;
      QuestPanelClient.SettingsButton settingsButton;
      QuestPanelExpandButton expandButton;
      QuestPanelClient.PanelBackground bg;
      QuestPanelClient.PanelBackground detailsBg;
      QuestListWidget list;
      QuestTreeWidget tree;
      QuestDetailsPanel details;
      CategoryTabsWidget tabs;
      CategoryHeaderWidget header;
      QuestFilterBar filter;
      EditBox searchBox;
      boolean showingDetails;
      boolean expanded;
      int panelWidth = 147;
      int detailsPanelWidth = 147;
      int panelHeight = 166;
      boolean open;
      Integer originalLeft;
      String selectedCategory = "all";
      String searchQuery = "";
      int recipeOffsetX;
      int recipeOffsetY;
      boolean hasRecipeOffset;
      long questBookDataRevision = Long.MIN_VALUE;
      int disabledCategoriesSignature = Integer.MIN_VALUE;
      long questButtonStatusTick = Long.MIN_VALUE;
      boolean questButtonHasCompleted;
      List<QuestData.Quest> categoryQuests = List.of();
      final List<QuestData.Quest> loadedCategoryQuests = new ArrayList<>();
      int loadedQuestCount;
      boolean categoryLoadComplete;
      boolean treeView;

      State(InventoryScreen inv) {
         this.inv = inv;
      }
   }
}
