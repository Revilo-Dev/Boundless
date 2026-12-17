package net.revilodev.boundless.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.CategoryTabsWidget;
import net.revilodev.boundless.client.CategoryHeaderWidget;
import net.revilodev.boundless.client.QuestDetailsPanel;
import net.revilodev.boundless.client.QuestFilterBar;
import net.revilodev.boundless.client.QuestListWidget;
import net.revilodev.boundless.client.QuestPanelBackgroundRenderer;
import net.revilodev.boundless.client.QuestPanelExpandButton;
import net.revilodev.boundless.client.QuestSearchBox;
import net.revilodev.boundless.client.QuestTreeWidget;
import net.revilodev.boundless.quest.QuestData;

@OnlyIn(Dist.CLIENT)
public final class StandaloneQuestBookScreen extends Screen {

    // book screen textures
    private static final ResourceLocation PANEL_TEX =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/quest_panel.png");
    private static final ResourceLocation BTN_SETTINGS =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_settings.png");
    private static final ResourceLocation BTN_SETTINGS_HOVER =
            ResourceLocation.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_settings_hovered.png");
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
    private SettingsButton settingsButton;
    private QuestPanelExpandButton expandButton;
    private EditBox searchBox;

    private boolean showingDetails = false;
    private boolean expanded = false;
    private QuestData.Quest selectedQuest;
    private String selectedQuestId = "";
    private String searchQuery = "";
    private String selectedCategory = "all";
    private float uiScale = 1.0f;

    public StandaloneQuestBookScreen() {
        super(Component.translatable("ui.boundless.questbook.title"));
    }

    // build the standalone quest book
    @Override
    protected void init() {
        uiScale = 1.0f;
        width = Math.max(1, Math.round(width / uiScale));
        height = Math.max(1, Math.round(height / uiScale));
        if (Config.disableQuestBook()) {
            if (minecraft != null) minecraft.setScreen(null);
            return;
        }

        selectedCategory = lastSelectedCategory;
        if (selectedQuestId.isBlank() && selectedQuest != null) selectedQuestId = selectedQuest.id;
        if (!selectedQuestId.isBlank()) {
            selectedQuest = QuestData.byId(selectedQuestId).orElse(null);
            showingDetails = selectedQuest != null;
        }
        if (!Config.expandTreeToggle()) expanded = false;
        boolean expandTree = expanded && usesTreeView();
        detailsPanelWidth = Math.min(147, Math.max(96, (this.width - 49) / 2));
        int maxTreeWidth = Math.max(96, this.width - 49 - detailsPanelWidth - 4);
        panelWidth = Math.min(expandTree ? 220 : 147, maxTreeWidth);
        panelHeight = Math.min(166, Math.max(120, this.height - 16));

        int cy = this.height / 2;

        int tabsWidth = Config.disableCategories() ? 0 : 41;
        int fullWidth = tabsWidth + panelWidth + detailsPanelWidth + 4;
        leftX = Math.max(tabsWidth + 2, (this.width - fullWidth) / 2 + tabsWidth);
        rightX = leftX + panelWidth + 4;
        topY = cy - panelHeight / 2;

        int pxLeft = leftX + 10;
        int pxRight = rightX + 10;
        int py = topY + 10;
        int leftWidth = panelWidth - 20;
        int detailsWidth = detailsPanelWidth - 20;
        int ph = panelHeight - 20;

        tabs = new CategoryTabsWidget(leftX - 41, topY + 4, 44, panelHeight + 34, id -> {
            if (Config.disableCategories()) return;
            selectedCategory = id;
            lastSelectedCategory = id;
            list.setCategory(id);
            refreshTree();
            showingDetails = false;
            selectedQuest = null;
            selectedQuestId = "";
            if (expanded && !usesTreeView()) {
                expanded = false;
                resize(minecraft, Math.round(width * uiScale), Math.round(height * uiScale));
                return;
            }
            updateVisibility();
        });
        if (!Config.disableCategories()) {
            tabs.setSelected(selectedCategory);
            tabs.setCategories(QuestData.categoriesOrdered());
            selectedCategory = tabs.getSelectedId();
            if (selectedCategory == null || selectedCategory.isBlank()) {
                selectedCategory = tabs.selectFirstCategory();
            }
            lastSelectedCategory = selectedCategory;
        } else {
            selectedCategory = "all";
            lastSelectedCategory = "all";
        }

        searchBox = new QuestSearchBox(font, pxLeft, py, leftWidth, 16, Component.translatable("ui.boundless.questbook.search_quests"));
        searchBox.setHint(Component.translatable("ui.boundless.questbook.search"));
        searchBox.setMaxLength(64);
        searchBox.setValue(searchQuery);
        searchBox.setResponder(value -> {
            searchQuery = value == null ? "" : value;
            if (list != null) list.setSearchQuery(searchQuery);
        });

        list = new QuestListWidget(pxLeft, py, leftWidth, ph, q -> {
            details.setQuest(q);
            selectedQuest = q;
            selectedQuestId = q.id;
            showingDetails = true;
            updateVisibility();
        });
        list.setBackgroundBounds(leftX + 8, topY + 8, panelWidth - 17, panelHeight - 17);
        list.setTopInset(Config.enableQuestSearchBox() ? 18 : 0);
        list.setQuests(QuestData.all());
        list.setCategory(selectedCategory);
        list.setSearchQuery(searchQuery);

        tree = new QuestTreeWidget(leftX + 8, topY + 8, panelWidth - 17, panelHeight - 17, q -> {
            details.setQuest(q);
            selectedQuest = q;
            selectedQuestId = q.id;
            showingDetails = true;
            updateVisibility();
        });
        refreshTree();
        tree.selectQuest(selectedQuestId);

        details = new QuestDetailsPanel(pxRight, py, detailsWidth, ph, () -> {
            showingDetails = false;
            selectedQuest = null;
            selectedQuestId = "";
            updateVisibility();
        });
        details.setBounds(pxRight, py, detailsWidth, ph);
        if (showingDetails && selectedQuest != null) details.setQuest(selectedQuest);

        int filterX = pxLeft;
        filter = new QuestFilterBar(filterX, 0, () -> {
            if (!canAccessSettings()) return;
            minecraft.setScreen(new QuestSettingsScreen(this));
        });
        int filterY = topY + panelHeight - filter.getPreferredHeight() + 29;
        filter.setBounds(filterX, filterY, filter.getPreferredWidth(), filter.getPreferredHeight());

        header = new CategoryHeaderWidget(leftX, topY, panelWidth, this::sectionTitle);
        header.setPanelBounds(leftX, topY, panelWidth);
        settingsButton = new SettingsButton(leftX - 22, topY + panelHeight - 20, () -> {
            if (!canAccessSettings()) return;
            minecraft.setScreen(new QuestSettingsScreen(this));
        });
        expandButton = new QuestPanelExpandButton(leftX + panelWidth - 49, topY + 11, () -> expanded, () -> {
            expanded = !expanded;
            resize(minecraft, Math.round(width * uiScale), Math.round(height * uiScale));
        });

        addRenderableWidget(tabs);
        addRenderableWidget(header);
        addRenderableWidget(list);
        addRenderableWidget(tree);
        addRenderableWidget(details);
        addRenderableWidget(details.backButton());
        addRenderableWidget(details.completeButton());
        addRenderableWidget(details.rejectButton());
        addRenderableWidget(details.scrollButton());
        addRenderableWidget(searchBox);
        addRenderableWidget(filter);
        addRenderableWidget(settingsButton);
        addRenderableWidget(expandButton);

        updateVisibility();
    }

    // swap between list and details
    private void updateVisibility() {
        boolean treeView = usesTreeView();
        list.visible = !treeView;
        list.active = !treeView;
        tree.visible = treeView;
        tree.active = treeView;

        if (searchBox != null) {
            boolean showSearch = !treeView && Config.enableQuestSearchBox();
            searchBox.visible = showSearch;
            searchBox.active = showSearch;
        }

        details.visible = showingDetails;
        details.active = showingDetails;

        details.backButton().visible = showingDetails;
        details.backButton().active = showingDetails;

        details.completeButton().visible = showingDetails;
        details.completeButton().active = showingDetails;

        details.rejectButton().visible = showingDetails;
        details.rejectButton().active = showingDetails;

        details.scrollButton().visible = showingDetails;
        details.scrollButton().active = showingDetails;

        boolean showTabs = !Config.disableCategories();
        tabs.visible = showTabs;
        tabs.active = showTabs;

        if (header != null) {
            boolean showHeader = !Config.hideCategoryHeader() && !Config.disableCategories();
            header.visible = showHeader;
            header.active = false;
        }

        if (filter != null) {
            boolean showFilters = !Config.hideFilters();
            filter.setTreeMode(treeView);
            filter.visible = showFilters;
            filter.active = showFilters;
        }
        if (settingsButton != null) {
            boolean showSettings = !Config.displayFiltersAsTabs() && canAccessSettings();
            settingsButton.visible = showSettings;
            settingsButton.active = showSettings;
        }
        if (expandButton != null) {
            boolean showExpand = treeView && !showingDetails && Config.expandTreeToggle();
            expandButton.visible = showExpand;
            expandButton.active = showExpand;
        }
    }

    public void refreshSyncedData() {
        if (Config.disableQuestBook()) {
            if (minecraft != null) minecraft.setScreen(null);
            return;
        }

        if (list != null) {
            list.setTopInset(Config.enableQuestSearchBox() ? 18 : 0);
            list.setQuests(QuestData.all());
            list.setCategory(selectedCategory);
            list.setSearchQuery(searchQuery);
        }
        refreshTree();

        if (tabs != null) {
            if (!Config.disableCategories()) {
                tabs.setSelected(selectedCategory);
                tabs.setCategories(QuestData.categoriesOrdered());
                selectedCategory = tabs.getSelectedId();
                if (selectedCategory == null || selectedCategory.isBlank()) {
                    selectedCategory = tabs.selectFirstCategory();
                }
                lastSelectedCategory = selectedCategory;
                if (list != null) list.setCategory(selectedCategory);
                refreshTree();
            } else {
                selectedCategory = "all";
                lastSelectedCategory = "all";
                if (list != null) list.setCategory("all");
                refreshTree();
            }
        }

        selectedQuest = selectedQuestId.isBlank() ? null : QuestData.byId(selectedQuestId).orElse(null);
        showingDetails = selectedQuest != null;
        if (showingDetails && details != null) details.setQuest(selectedQuest);
        if (tree != null) tree.selectQuest(selectedQuestId);
        if (expanded && !usesTreeView()) {
            expanded = false;
            resize(minecraft, Math.round(width * uiScale), Math.round(height * uiScale));
            return;
        }
        updateVisibility();
    }

    public void returnToQuest(String questId) {
        selectedQuestId = questId == null ? "" : questId;
        selectedQuest = selectedQuestId.isBlank() ? null : QuestData.byId(selectedQuestId).orElse(null);
        showingDetails = selectedQuest != null;
        if (showingDetails && details != null) details.setQuest(selectedQuest);
        if (tree != null) tree.selectQuest(selectedQuestId);
        if (details != null) updateVisibility();
    }

    private String sectionTitle() {
        return tabs == null ? "" : tabs.getSelectedName();
    }

    @Override
    public void renderBackground(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
        if (Config.disableQuestBook()) {
            if (minecraft != null) minecraft.setScreen(null);
            return;
        }
        mouseX = Math.round(mouseX / uiScale);
        mouseY = Math.round(mouseY / uiScale);
        gg.pose().pushPose();
        gg.pose().scale(uiScale, uiScale, 1.0f);
        gg.fill(0, 0, this.width, this.height, 0xA0000000);
        QuestPanelBackgroundRenderer.render(gg, PANEL_TEX, leftX, topY, panelWidth, panelHeight);
        QuestPanelBackgroundRenderer.render(gg, PANEL_TEX, rightX, topY, detailsPanelWidth, panelHeight);
        if (tree != null) tree.setTooltipSuppressed(expandButton != null && expandButton.visible && expandButton.isMouseOver(mouseX, mouseY));
        super.render(gg, mouseX, mouseY, partialTick);
        if (tree != null) tree.renderHoverTooltipOnTop(gg, mouseX, mouseY);
        gg.pose().popPose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        mouseX /= uiScale;
        mouseY /= uiScale;
        boolean overSearch = searchBox != null && searchBox.visible
                && mouseX >= searchBox.getX() && mouseX <= searchBox.getX() + searchBox.getWidth()
                && mouseY >= searchBox.getY() && mouseY <= searchBox.getY() + searchBox.getHeight();
        if (list.visible && list.active) {
            if (!overSearch && mouseX >= list.getX() && mouseX <= list.getX() + list.getWidth()
                    && mouseY >= list.getY() && mouseY <= list.getY() + list.getHeight()) {
                if (list.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
            }
        }
        if (tree.visible && tree.active
                && mouseX >= tree.getX() && mouseX <= tree.getX() + tree.getWidth()
                && mouseY >= tree.getY() && mouseY <= tree.getY() + tree.getHeight()) {
            if (tree.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
        }
        if (details.visible && details.active) {
            if (mouseX >= details.getX() && mouseX <= details.getX() + details.getWidth()
                    && mouseY >= details.getY() && mouseY <= details.getY() + details.getHeight()) {
                if (details.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(mouseX / uiScale, mouseY / uiScale, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(mouseX / uiScale, mouseY / uiScale, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return super.mouseDragged(mouseX / uiScale, mouseY / uiScale, button, dragX / uiScale, dragY / uiScale);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (tree != null && tree.visible && tree.active
                && (searchBox == null || !searchBox.isFocused())
                && tree.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void refreshTree() {
        if (tree == null) return;
        tree.setViewKey(selectedCategory);
        java.util.List<QuestData.Quest> quests = new java.util.ArrayList<>();
        for (QuestData.Quest quest : QuestData.all()) {
            if ("all".equalsIgnoreCase(selectedCategory) || selectedCategory.equalsIgnoreCase(quest.category)) {
                quests.add(quest);
            }
        }
        tree.setQuests(quests);
        QuestData.Category category = QuestData.categoryById(selectedCategory).orElse(null);
        tree.setBackground(category == null ? "" : category.background,
                category != null && category.backgroundDarkening,
                category == null ? 0.45f : category.backgroundDarkeningOpacity,
                category == null ? 0.5f : category.backgroundTileScale);
        tree.setStickers(category == null ? java.util.List.of() : category.stickers);
    }

    private boolean usesTreeView() {
        if ("all".equalsIgnoreCase(selectedCategory)) {
            for (QuestData.Category category : QuestData.categoriesOrdered()) {
                if (category.treeLayout) return true;
            }
        } else {
            QuestData.Category category = QuestData.categoryById(selectedCategory).orElse(null);
            if (category != null && category.treeLayout) return true;
        }
        for (QuestData.Quest quest : QuestData.all()) {
            if (("all".equalsIgnoreCase(selectedCategory) || selectedCategory.equalsIgnoreCase(quest.category))
                    && (quest.treeX != -1 || quest.treeY != -1)) return true;
        }
        return false;
    }

    private boolean canAccessSettings() {
        return minecraft != null && minecraft.player != null;
    }

    private static final class SettingsButton extends AbstractButton {
        private final Runnable onPress;

        SettingsButton(int x, int y, Runnable onPress) {
            super(x, y, 20, 20, Component.empty());
            this.onPress = onPress;
        }

        @Override
        public void onPress() {
            if (onPress != null) onPress.run();
        }

        @Override
        protected void renderWidget(GuiGraphics gg, int mouseX, int mouseY, float partialTick) {
            ResourceLocation tex = isMouseOver(mouseX, mouseY) ? BTN_SETTINGS_HOVER : BTN_SETTINGS;
            gg.blit(tex, getX(), getY(), 0, 0, this.width, this.height, this.width, this.height);
        }

        @Override
        protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narration) {
        }
    }
}
