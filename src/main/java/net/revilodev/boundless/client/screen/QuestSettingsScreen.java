package net.revilodev.boundless.client.screen;

import com.mojang.blaze3d.Blaze3D;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.BoundlessPermissions;
import net.revilodev.boundless.client.CategoryHeaderWidget;
import net.revilodev.boundless.client.QuestListWidget;
import net.revilodev.boundless.client.QuestPanelClient;
import net.revilodev.boundless.client.QuestTextFormatting;
import net.revilodev.boundless.client.editor.QuestEditorModels;
import net.revilodev.boundless.client.editor.QuestEditorPopupMenus;
import net.revilodev.boundless.client.editor.QuestEditorTooltips;
import net.revilodev.boundless.network.BoundlessNetwork;
import net.revilodev.boundless.quest.QuestData;

public final class QuestSettingsScreen extends Screen {
   private static final Identifier PANEL_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/quest_panel.png");
   private static final int PANEL_W = 147;
   private static final int PANEL_H = 166;
   private static final Identifier ROW_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget.png");
   private static final Identifier VANILLA_BUTTON_SPRITE = Identifier.withDefaultNamespace("widget/button");
   private static final Identifier VANILLA_BUTTON_HOVER_SPRITE = Identifier.withDefaultNamespace("widget/button_highlighted");
   private static final Identifier VANILLA_BUTTON_DISABLED_SPRITE = Identifier.withDefaultNamespace("widget/button_disabled");
   private static final Identifier TOGGLE_OFF_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_off.png");
   private static final Identifier TOGGLE_OFF_HOVER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_off-hovered.png");
   private static final Identifier TOGGLE_ON_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_on.png");
   private static final Identifier TOGGLE_ON_HOVER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_on-hovered.png");
   private static final int TOGGLE_WIDTH = 20;
   private static final int TOGGLE_HEIGHT = 11;
   private static final Identifier BACK_TAB_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/back_tab.png");
   private static final Identifier BACK_TAB_HOVER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/back_tab-hovered.png");
   private static final Identifier HEADER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/3-slice-header.png");
   private static final Identifier TAB_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab.png");
   private static final Identifier TAB_SELECTED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab_selected.png");
   private static final Identifier CONFIG_TAB_ALL_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/search.png");
   private static final Identifier CONFIG_TAB_STYLE_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/style-icon.png");
   private static final Identifier CONFIG_TAB_UI_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/ui.png");
   private static final Identifier CONFIG_TAB_FEATURES_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/features.png");
   private static final Identifier SCOPE_TAB_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab.png");
   private static final Identifier SCOPE_TAB_HOVER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-pulled.png");
   private static final Identifier SCOPE_TAB_SELECTED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-select.png");
   private static final Identifier CLIENT_SCOPE_ICON = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/client.png");
   private static final Identifier SERVER_SCOPE_ICON = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/server.png");
   private static final Identifier MENU_CONFIG_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/style-icon.png");
   private static final Identifier MENU_EDITOR_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/editor-icon.png");
   private static final Identifier MENU_DISCORD_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/discord.png");
   private static final Identifier DEBUG_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/debug.png");
   private static final Identifier UNDEBUG_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/un-debug.png");
   private static final int TAB_W = 35;
   private static final int TAB_H = 27;
   private static final int TAB_GAP = 3;
   private static final int BACK_TAB_W = 27;
   private static final int BACK_TAB_H = 17;
   private static final int SIDE_TAB_X_OFFSET = 4;
   private static final int BACK_TAB_X_OFFSET = 10;
   private static final int BACK_TAB_BOTTOM_MARGIN = 6;
   private static final int HEADER_TEX_W = 72;
   private static final int HEADER_TEX_H = 10;
   private static final int HEADER_SLICE = 3;
   private static final int[] COLOR_PICKER_PALETTE = {
      0xFFFFFF, 0xFF9F0F, 0x1D9633, 0xFF5555, 0x55FFFF, 0xB46CFF, 0x55CC55, 0xA8FFA8,
      0x55FF55, 0xFFD700, 0xCFCFCF, 0x555555, 0xFFAA55, 0x55CCFF, 0xFFAAFF, 0x000000
   };
   private static final String MENU_ID_CONFIG = "01_settings_config";
   private static final String MENU_ID_EDITOR = "02_settings_editor";
   private static final String MENU_ID_ASSETS = "03_settings_assets";
   private static final String MENU_ID_DISCORD = "04_settings_discord";
   private static final List<String> HUD_POSITIONS = List.of("bottom_left", "bottom_right", "top_left", "top_right");
   private final Screen parent;
   private QuestSettingsScreen.Page page = QuestSettingsScreen.Page.MENU;
   private int leftX;
   private int topY;
   private int px;
   private int py;
   private int pw;
   private int ph;
   private QuestListWidget menuList;
   private CategoryHeaderWidget header;
   private QuestSettingsScreen.ConfigRow uiPinnedRow;
   private QuestSettingsScreen.ConfigRow uiHideInventoryRow;
   private QuestSettingsScreen.ConfigRow uiInventoryButtonPositionRow;
   private QuestSettingsScreen.ConfigRow uiQuestBookSideRow;
   private QuestSettingsScreen.ConfigRow uiCenterInventoryWithPanelRow;
   private QuestSettingsScreen.ConfigRow uiHideHeaderRow;
   private QuestSettingsScreen.ConfigRow uiFilterDisplayRow;
   private QuestSettingsScreen.ConfigRow uiDisableCategoriesRow;
   private QuestSettingsScreen.ConfigRow uiShowIdFieldRow;
   private QuestSettingsScreen.ConfigRow uiHideQuestWidgetIconsRow;
   private QuestSettingsScreen.ConfigRow uiQuestTextScaleRow;
   private QuestSettingsScreen.ConfigRow uiQuestIconScaleRow;
   private QuestSettingsScreen.ConfigRow uiEnableSearchBoxRow;
   private QuestSettingsScreen.ConfigRow uiExpandTreeToggleRow;
   private QuestSettingsScreen.ConfigRow uiCustomBackgroundsRow;
   private QuestSettingsScreen.ConfigRow uiBackgroundThemesRow;
   private QuestSettingsScreen.ConfigRow uiStickySubCategoryHeadersRow;
   private QuestSettingsScreen.ConfigRow uiStickyDescriptionHeadersRow;
   private QuestSettingsScreen.ConfigRow uiEnableDescriptionColorsRow;
   private QuestSettingsScreen.ConfigRow uiQuestWidgetTextColorRow;
   private QuestSettingsScreen.ConfigRow uiDescriptionTextColorRow;
   private EditBox questWidgetTextColorField;
   private EditBox descriptionTextColorField;
   private EditBox questBookInventoryButtonXField;
   private EditBox questBookInventoryButtonYField;
   private EditBox configSearchField;
   private String configSearchQuery = "";
   private final List<QuestSettingsScreen.ColorConfigControl> detailColorControls = new ArrayList<>();
   private QuestSettingsScreen.ColorConfigControl openColorPicker;
   private QuestSettingsScreen.ConfigRow uiEnableDescriptionReadMoreRow;
   private QuestSettingsScreen.ConfigRow uiEnableDescriptionWrappingRow;
   private QuestSettingsScreen.ConfigRow uiDescriptionAlignmentRow;
   private QuestSettingsScreen.ConfigRow uiEnableQuestToastsRow;
   private QuestSettingsScreen.ConfigRow functionalityDisablePinningRow;
   private QuestSettingsScreen.ConfigRow functionalityAutoClaimRow;
   private QuestSettingsScreen.ConfigRow functionalityQuestRejectingRow;
   private QuestSettingsScreen.ConfigRow functionalityQuestScrollsRow;
   private QuestSettingsScreen.ConfigRow functionalityQuickEditRow;
   private QuestSettingsScreen.ConfigRow functionalityMultiLanguageRow;
   private QuestSettingsScreen.ConfigRow functionalityPreferredLanguageRow;
   private QuestSettingsScreen.ConfigRow gameplayDisableQuestBookRow;
   private QuestSettingsScreen.ConfigRow gameplaySpawnWithBookRow;
   private QuestSettingsScreen.BackButton backButton;
   private QuestSettingsScreen.HoldResetButton resetConfigButton;
   private QuestSettingsScreen.DebugButton debugButton;
   private final List<QuestSettingsScreen.ConfigTabButton> configTabButtons = new ArrayList<>();
   private final List<QuestSettingsScreen.ConfigScopeButton> configScopeButtons = new ArrayList<>();
   private final List<QuestSettingsScreen.ConfigRow> configRows = new ArrayList<>();
   private List<Component> pendingTooltip = List.of();
   private int pendingTooltipX;
   private int pendingTooltipY;
   private float configScrollY = 0.0F;
   private boolean configScrollbarDragging = false;
   private int uiHeaderBaseY;
   private int functionalityHeaderBaseY;
   private int gameplayHeaderBaseY;
   private int uiPinnedBaseY;
   private int uiHideInventoryBaseY;
   private int uiInventoryButtonPositionBaseY;
   private int uiQuestBookSideBaseY;
   private int uiCenterInventoryWithPanelBaseY;
   private int uiHideHeaderBaseY;
   private int uiFilterDisplayBaseY;
   private int uiDisableCategoriesBaseY;
   private int uiShowIdFieldBaseY;
   private int uiHideQuestWidgetIconsBaseY;
   private int uiQuestTextScaleBaseY;
   private int uiQuestIconScaleBaseY;
   private int uiEnableSearchBoxBaseY;
   private int uiEnableDescriptionColorsBaseY;
   private int uiQuestWidgetTextColorBaseY;
   private int uiDescriptionTextColorBaseY;
   private int uiEnableDescriptionReadMoreBaseY;
   private int uiEnableDescriptionWrappingBaseY;
   private int uiDescriptionAlignmentBaseY;
   private int uiEnableQuestToastsBaseY;
   private int functionalityDisablePinningBaseY;
   private int functionalityAutoClaimBaseY;
   private int functionalityQuestRejectingBaseY;
   private int functionalityQuestScrollsBaseY;
   private int functionalityQuickEditBaseY;
   private int gameplayDisableQuestBookBaseY;
   private int gameplaySpawnWithBookBaseY;
   private String pinnedHudPos;
   private boolean hideQuestBookInInventory;
   private String questBookInventoryButtonPosition;
   private int questBookInventoryButtonX;
   private int questBookInventoryButtonY;
   private String questBookSide;
   private boolean centerInventoryWithQuestPanel;
   private boolean hideCategoryHeader;
   private String filterDisplayMode;
   private boolean disableCategories;
   private boolean showIdField;
   private boolean hideQuestWidgetIcons;
   private double questTextScale;
   private double questIconScale;
   private boolean enableQuestSearchBox;
   private boolean expandTreeToggle;
   private boolean customBackgrounds;
   private boolean enableBackgroundThemes;
   private boolean stickySubCategoryHeaders;
   private boolean stickyDescriptionHeaders;
   private boolean enableDescriptionColors;
   private String questWidgetTextColor;
   private String descriptionTextColor;
   private boolean enableDescriptionReadMore;
   private boolean enableDescriptionTextWrapping;
   private String descriptionTextAlignment;
   private boolean enableQuestToasts;
   private boolean disableQuestPinning;
   private boolean autoClaimQuestRewards;
   private boolean enableQuestRejecting;
   private boolean enableQuestScrolls;
   private boolean quickEdit;
   private boolean multiLanguageQuests;
   private String preferredLanguage;
   private boolean disableQuestBook;
   private boolean spawnWithQuestBook;
   private QuestSettingsScreen.ConfigTab configTab = QuestSettingsScreen.ConfigTab.ALL;
   private boolean showClientSettings = true;
   private boolean showServerSettings = true;
   private boolean configDirty;
   private boolean serverConfigDirty;
   private boolean operatorAccess;
   private final QuestEditorPopupMenus popupMenus = new QuestEditorPopupMenus();

   public QuestSettingsScreen(Screen parent) {
      super(tr("title"));
      this.parent = parent;
   }

   private boolean canManageServerSettings() {
      return BoundlessPermissions.canManageQuests();
   }

   protected void init() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null) {
         mc.gui.setScreen(this.parent);
      } else {
         this.leftX = (this.width - 147) / 2;
         this.topY = (this.height - 166) / 2;
         this.px = this.leftX + 8;
         this.py = this.topY + 8;
         this.pw = 130;
         this.ph = 149;
         this.initMenu();
         this.initConfigWidgets();
         this.initNavButtons();
         this.initHeader();
         this.operatorAccess = this.canManageServerSettings();
         this.setPage(QuestSettingsScreen.Page.MENU);
      }
   }

   public void tick() {
      super.tick();
      boolean nextOperatorAccess = this.canManageServerSettings();
      if (this.operatorAccess != nextOperatorAccess) {
         this.operatorAccess = nextOperatorAccess;
         if (this.menuList != null) {
            this.menuList.setQuests(this.buildMenuQuests());
         }

         if (this.operatorAccess) {
            this.showClientSettings = true;
            this.showServerSettings = true;
         } else {
            this.showClientSettings = true;
            this.showServerSettings = false;
         }

         this.setPage(this.page);
      }
   }

   private void initMenu() {
      this.menuList = new QuestListWidget(this.px + 2, this.py, this.pw, this.ph, this::handleMenuClick);
      this.menuList.setUseConfigScaling(false);
      this.menuList.setAlwaysShowIcons(true);
      this.menuList.setQuests(this.buildMenuQuests());
      this.menuList.setCategory("all");
      this.menuList.setBypassFilters(true);
      this.addRenderableWidget(this.menuList);
   }

   private void initConfigWidgets() {
      this.configRows.clear();
      this.configTabButtons.clear();
      this.configScopeButtons.clear();
      int uiHeaderY = this.py + 2;
      int uiRow1 = uiHeaderY + 10;
      int rowGap = 21;
      this.uiHeaderBaseY = uiHeaderY;
      this.uiPinnedBaseY = uiRow1;
      this.uiHideInventoryBaseY = uiRow1 + rowGap;
      this.uiInventoryButtonPositionBaseY = uiRow1 + rowGap * 2;
      this.uiQuestBookSideBaseY = uiRow1 + rowGap * 3;
      this.uiCenterInventoryWithPanelBaseY = uiRow1 + rowGap * 4;
      this.uiHideHeaderBaseY = uiRow1 + rowGap * 5;
      this.uiFilterDisplayBaseY = uiRow1 + rowGap * 6;
      this.uiDisableCategoriesBaseY = uiRow1 + rowGap * 7;
      this.uiShowIdFieldBaseY = uiRow1 + rowGap * 8;
      this.uiHideQuestWidgetIconsBaseY = uiRow1 + rowGap * 9;
      this.uiQuestTextScaleBaseY = uiRow1 + rowGap * 10;
      this.uiQuestIconScaleBaseY = uiRow1 + rowGap * 11;
      this.uiEnableSearchBoxBaseY = uiRow1 + rowGap * 12;
      this.uiEnableDescriptionColorsBaseY = uiRow1 + rowGap * 13;
      this.uiQuestWidgetTextColorBaseY = uiRow1 + rowGap * 14;
      this.uiDescriptionTextColorBaseY = uiRow1 + rowGap * 15;
      this.uiEnableDescriptionReadMoreBaseY = uiRow1 + rowGap * 16;
      this.uiEnableDescriptionWrappingBaseY = uiRow1 + rowGap * 17;
      this.uiDescriptionAlignmentBaseY = uiRow1 + rowGap * 18;
      this.uiEnableQuestToastsBaseY = uiRow1 + rowGap * 19;
      this.functionalityHeaderBaseY = uiRow1 + rowGap * 20 + 4;
      this.functionalityDisablePinningBaseY = this.functionalityHeaderBaseY + 10;
      this.functionalityAutoClaimBaseY = this.functionalityDisablePinningBaseY + rowGap;
      this.functionalityQuestRejectingBaseY = this.functionalityAutoClaimBaseY + rowGap;
      this.functionalityQuestScrollsBaseY = this.functionalityQuestRejectingBaseY + rowGap;
      this.functionalityQuickEditBaseY = this.functionalityQuestScrollsBaseY + rowGap;
      this.gameplayHeaderBaseY = this.functionalityQuickEditBaseY + rowGap + 2;
      this.gameplayDisableQuestBookBaseY = this.gameplayHeaderBaseY + 10;
      this.gameplaySpawnWithBookBaseY = this.gameplayDisableQuestBookBaseY + rowGap;
      this.uiPinnedRow = new QuestSettingsScreen.ConfigRow(
         this.px, this.uiPinnedBaseY, this.pw, trs("row.pinned_gui"), trs("row.pinned_gui.subtitle"), () -> this.pinnedHudPos, this::cyclePinnedHudPosition
      );
      this.uiHideInventoryRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiHideInventoryBaseY,
         this.pw,
         trs("row.inventory_questbook"),
         trs("row.inventory_questbook.subtitle"),
         () -> trs(this.hideQuestBookInInventory ? "state.on" : "state.off"),
         () -> {
            this.hideQuestBookInInventory = !this.hideQuestBookInInventory;
            if (this.hideQuestBookInInventory) {
               this.disableQuestBook = false;
            }
         }
      );
      this.uiInventoryButtonPositionRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiInventoryButtonPositionBaseY,
         this.pw,
         trs("row.book_gui_position"),
         trs("row.book_gui_position.subtitle"),
         this::formatQuestBookInventoryButtonPosition,
         this::cycleQuestBookInventoryButtonPosition
      );
      this.uiQuestBookSideRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiQuestBookSideBaseY,
         this.pw,
         trs("row.questbook_side"),
         trs("row.questbook_side.subtitle"),
         this::formatQuestBookSide,
         this::cycleQuestBookSide
      );
      this.uiCenterInventoryWithPanelRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiCenterInventoryWithPanelBaseY,
         this.pw,
         trs("row.centre_quest_ui"),
         trs("row.centre_quest_ui.subtitle"),
         () -> trs(this.centerInventoryWithQuestPanel ? "state.enabled" : "state.disabled"),
         () -> this.centerInventoryWithQuestPanel = !this.centerInventoryWithQuestPanel
      );
      this.uiHideHeaderRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiHideHeaderBaseY,
         this.pw,
         trs("row.display_headers"),
         trs("row.display_headers.subtitle"),
         () -> trs(this.hideCategoryHeader ? "state.disabled" : "state.enabled"),
         () -> this.hideCategoryHeader = !this.hideCategoryHeader
      );
      this.uiFilterDisplayRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiFilterDisplayBaseY,
         this.pw,
         trs("row.display_filters"),
         trs("row.display_filters.subtitle"),
         this::formatFilterDisplayMode,
         this::cycleFilterDisplayMode
      );
      this.uiDisableCategoriesRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiDisableCategoriesBaseY,
         this.pw,
         trs("row.categories"),
         trs("row.categories.subtitle"),
         () -> trs(this.disableCategories ? "state.disabled" : "state.enabled"),
         () -> this.disableCategories = !this.disableCategories
      );
      this.uiShowIdFieldRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiShowIdFieldBaseY,
         this.pw,
         trs("row.show_id_field"),
         trs("row.show_id_field.subtitle"),
         () -> trs(this.showIdField ? "state.on" : "state.off"),
         () -> this.showIdField = !this.showIdField
      );
      this.uiHideQuestWidgetIconsRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiHideQuestWidgetIconsBaseY,
         this.pw,
         trs("row.disable_widget_icons"),
         trs("row.disable_widget_icons.subtitle"),
         () -> trs(this.hideQuestWidgetIcons ? "state.on" : "state.off"),
         () -> this.hideQuestWidgetIcons = !this.hideQuestWidgetIcons
      );
      this.uiQuestTextScaleRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiQuestTextScaleBaseY,
         this.pw,
         trs("row.text_scale"),
         trs("row.text_scale.subtitle"),
         this::formatQuestTextScale,
         this::cycleQuestTextScale
      );
      this.uiQuestIconScaleRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiQuestIconScaleBaseY,
         this.pw,
         trs("row.icon_scale"),
         trs("row.icon_scale.subtitle"),
         this::formatQuestIconScale,
         this::cycleQuestIconScale
      );
      this.uiEnableSearchBoxRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableSearchBoxBaseY,
         this.pw,
         trs("row.search_widget"),
         trs("row.search_widget.subtitle"),
         () -> trs(this.enableQuestSearchBox ? "state.on" : "state.off"),
         () -> this.enableQuestSearchBox = !this.enableQuestSearchBox
      );
      this.uiExpandTreeToggleRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableSearchBoxBaseY,
         this.pw,
         trs("row.expand_tree_toggle"),
         trs("row.expand_tree_toggle.subtitle"),
         () -> trs(this.expandTreeToggle ? "state.on" : "state.off"),
         () -> this.expandTreeToggle = !this.expandTreeToggle
      );
      this.uiCustomBackgroundsRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableSearchBoxBaseY,
         this.pw,
         "Custom backgrounds",
         "Render category backgrounds in quest lists and trees.",
         () -> trs(this.customBackgrounds ? "state.on" : "state.off"),
         () -> this.customBackgrounds = !this.customBackgrounds
      );
      this.uiBackgroundThemesRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableSearchBoxBaseY,
         this.pw,
         trs("row.background_themes"),
         trs("row.background_themes.subtitle"),
         () -> trs(this.enableBackgroundThemes ? "state.on" : "state.off"),
         () -> this.enableBackgroundThemes = !this.enableBackgroundThemes
      );
      this.uiStickySubCategoryHeadersRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableSearchBoxBaseY,
         this.pw,
         "Sticky sub-category headers",
         "Keep the active sub-category heading visible while scrolling.",
         () -> trs(this.stickySubCategoryHeaders ? "state.on" : "state.off"),
         () -> this.stickySubCategoryHeaders = !this.stickySubCategoryHeaders
      );
      this.uiStickyDescriptionHeadersRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableSearchBoxBaseY,
         this.pw,
         "Sticky description headers",
         "Keep the quest title visible above long descriptions.",
         () -> trs(this.stickyDescriptionHeaders ? "state.on" : "state.off"),
         () -> this.stickyDescriptionHeaders = !this.stickyDescriptionHeaders
      );
      this.uiEnableDescriptionColorsRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableDescriptionColorsBaseY,
         this.pw,
         trs("row.text_coloring"),
         trs("row.text_coloring.subtitle"),
         () -> trs(this.enableDescriptionColors ? "state.on" : "state.off"),
         () -> this.enableDescriptionColors = !this.enableDescriptionColors
      );
      this.uiQuestWidgetTextColorRow = new QuestSettingsScreen.ConfigRow(
         this.px, this.uiQuestWidgetTextColorBaseY, this.pw, trs("row.widget_text_color"), trs("row.widget_text_color.subtitle"), () -> "", null
      );
      this.uiDescriptionTextColorRow = new QuestSettingsScreen.ConfigRow(
         this.px, this.uiDescriptionTextColorBaseY, this.pw, trs("row.description_color"), trs("row.description_color.subtitle"), () -> "", null
      );
      this.uiEnableDescriptionReadMoreRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableDescriptionReadMoreBaseY,
         this.pw,
         trs("row.read_more"),
         trs("row.read_more.subtitle"),
         () -> trs(this.enableDescriptionReadMore ? "state.on" : "state.off"),
         () -> this.enableDescriptionReadMore = !this.enableDescriptionReadMore
      );
      this.uiEnableDescriptionWrappingRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableDescriptionWrappingBaseY,
         this.pw,
         trs("row.description_wrap"),
         trs("row.description_wrap.subtitle"),
         () -> trs(this.enableDescriptionTextWrapping ? "state.on" : "state.off"),
         () -> this.enableDescriptionTextWrapping = !this.enableDescriptionTextWrapping
      );
      this.uiDescriptionAlignmentRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiDescriptionAlignmentBaseY,
         this.pw,
         trs("row.description_align"),
         trs("row.description_align.subtitle"),
         this::formatDescriptionTextAlignment,
         this::cycleDescriptionTextAlignment
      );
      this.uiEnableQuestToastsRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.uiEnableQuestToastsBaseY,
         this.pw,
         trs("row.quest_toasts"),
         trs("row.quest_toasts.subtitle"),
         () -> trs(this.enableQuestToasts ? "state.on" : "state.off"),
         () -> this.enableQuestToasts = !this.enableQuestToasts
      );
      this.functionalityDisablePinningRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.functionalityDisablePinningBaseY,
         this.pw,
         trs("row.quest_pinning"),
         trs("row.quest_pinning.subtitle"),
         () -> trs(this.disableQuestPinning ? "state.disabled" : "state.enabled"),
         () -> this.disableQuestPinning = !this.disableQuestPinning
      );
      this.functionalityAutoClaimRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.functionalityAutoClaimBaseY,
         this.pw,
         trs("row.auto_claim_rewards"),
         trs("row.auto_claim_rewards.subtitle"),
         () -> trs(this.autoClaimQuestRewards ? "state.on" : "state.off"),
         () -> this.autoClaimQuestRewards = !this.autoClaimQuestRewards
      );
      this.functionalityQuestRejectingRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.functionalityQuestRejectingBaseY,
         this.pw,
         "Enable quest rejecting",
         "Allow players to reject and restore optional quests.",
         () -> trs(this.enableQuestRejecting ? "state.on" : "state.off"),
         () -> this.enableQuestRejecting = !this.enableQuestRejecting
      );
      this.functionalityQuestScrollsRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.functionalityQuestScrollsBaseY,
         this.pw,
         trs("row.quest_scrolls"),
         trs("row.quest_scrolls.subtitle"),
         () -> trs(this.enableQuestScrolls ? "state.on" : "state.off"),
         () -> this.enableQuestScrolls = !this.enableQuestScrolls
      );
      this.functionalityQuickEditRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.functionalityQuickEditBaseY,
         this.pw,
         "Quick edit",
         "Show an operator-only edit button on quest pages.",
         () -> trs(this.quickEdit ? "state.on" : "state.off"),
         () -> this.quickEdit = !this.quickEdit
      );
      this.functionalityMultiLanguageRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.functionalityQuickEditBaseY,
         this.pw,
         trs("row.multi_language"),
         trs("row.multi_language.subtitle"),
         () -> trs(this.multiLanguageQuests ? "state.on" : "state.off"),
         () -> this.multiLanguageQuests = !this.multiLanguageQuests
      );
      this.functionalityPreferredLanguageRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.functionalityQuickEditBaseY,
         this.pw,
         trs("row.preferred_language"),
         trs("row.preferred_language.subtitle"),
         this::formatPreferredLanguage,
         this::openPreferredLanguageDropdown
      );
      this.gameplayDisableQuestBookRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.gameplayDisableQuestBookBaseY,
         this.pw,
         trs("row.quest_book"),
         trs("row.quest_book.subtitle"),
         () -> trs(this.disableQuestBook ? "state.disabled" : "state.enabled"),
         () -> {
            this.disableQuestBook = !this.disableQuestBook;
            if (this.disableQuestBook) {
               this.hideQuestBookInInventory = false;
            }
         }
      );
      this.gameplaySpawnWithBookRow = new QuestSettingsScreen.ConfigRow(
         this.px,
         this.gameplaySpawnWithBookBaseY,
         this.pw,
         trs("row.spawn_with_quest_book"),
         trs("row.spawn_with_quest_book.subtitle"),
         () -> trs(this.spawnWithQuestBook ? "state.on" : "state.off"),
         () -> this.spawnWithQuestBook = !this.spawnWithQuestBook
      );
      this.uiDisableCategoriesRow.serverOnly = true;
      this.uiCustomBackgroundsRow.serverOnly = true;
      this.functionalityDisablePinningRow.serverOnly = true;
      this.functionalityAutoClaimRow.serverOnly = true;
      this.functionalityQuestRejectingRow.serverOnly = true;
      this.functionalityQuestScrollsRow.serverOnly = true;
      this.functionalityQuickEditRow.serverOnly = true;
      this.gameplayDisableQuestBookRow.serverOnly = true;
      this.gameplaySpawnWithBookRow.serverOnly = true;
      this.addConfigRow(this.uiHideQuestWidgetIconsRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiQuestTextScaleRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiQuestIconScaleRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiEnableDescriptionColorsRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiQuestWidgetTextColorRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiDescriptionTextColorRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.initDetailColorControls();
      this.addConfigRow(this.uiEnableDescriptionReadMoreRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiEnableDescriptionWrappingRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiDescriptionAlignmentRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiHideHeaderRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiCustomBackgroundsRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiBackgroundThemesRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiPinnedRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiHideInventoryRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiInventoryButtonPositionRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiQuestBookSideRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiCenterInventoryWithPanelRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiFilterDisplayRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiDisableCategoriesRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiShowIdFieldRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiEnableSearchBoxRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiExpandTreeToggleRow, QuestSettingsScreen.ConfigTab.UI);
      this.addConfigRow(this.uiStickySubCategoryHeadersRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiStickyDescriptionHeadersRow, QuestSettingsScreen.ConfigTab.STYLE);
      this.addConfigRow(this.uiEnableQuestToastsRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.functionalityDisablePinningRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.functionalityAutoClaimRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.functionalityQuestRejectingRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.functionalityQuestScrollsRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.functionalityQuickEditRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.functionalityMultiLanguageRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.functionalityPreferredLanguageRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.gameplayDisableQuestBookRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigRow(this.gameplaySpawnWithBookRow, QuestSettingsScreen.ConfigTab.FEATURES);
      this.addConfigTabButton(QuestSettingsScreen.ConfigTab.ALL, CONFIG_TAB_ALL_TEX, trs("tab.all"));
      this.addConfigTabButton(QuestSettingsScreen.ConfigTab.STYLE, CONFIG_TAB_STYLE_TEX, trs("tab.style"));
      this.addConfigTabButton(QuestSettingsScreen.ConfigTab.COLORS, CONFIG_TAB_STYLE_TEX, trs("tab.colors"));
      this.addConfigTabButton(QuestSettingsScreen.ConfigTab.UI, CONFIG_TAB_UI_TEX, trs("tab.ui"));
      this.addConfigTabButton(QuestSettingsScreen.ConfigTab.FEATURES, CONFIG_TAB_FEATURES_TEX, trs("tab.features"));
      this.addConfigScopeButton(QuestSettingsScreen.ConfigScope.CLIENT, CLIENT_SCOPE_ICON, trs("scope.client"));
      this.addConfigScopeButton(QuestSettingsScreen.ConfigScope.SERVER, SERVER_SCOPE_ICON, trs("scope.server"));
      this.initColorFields();
      this.initConfigSearch();
      this.applyConfigScrollLayout();
   }

   private void initConfigSearch() {
      this.configSearchField = new EditBox(this.font, this.px + 2, this.configViewportTop() + 2, this.pw - 4, 16, Component.literal("Search settings"));
      this.configSearchField.setHint(Component.literal("Search settings"));
      this.configSearchField.setMaxLength(64);
      this.configSearchField.setValue(this.configSearchQuery);
      this.configSearchField.setResponder(value -> {
         this.configSearchQuery = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
         this.configScrollY = 0.0F;
         this.applyConfigScrollLayout();
      });
      this.addRenderableWidget(this.configSearchField);
   }

   private void initColorFields() {
      this.questWidgetTextColorField = new EditBox(this.font, this.px + this.pw - 45, this.uiQuestWidgetTextColorBaseY + 3, 39, 14, Component.empty());
      this.descriptionTextColorField = new EditBox(this.font, this.px + this.pw - 45, this.uiDescriptionTextColorBaseY + 3, 39, 14, Component.empty());
      this.configureColorField(this.questWidgetTextColorField, true);
      this.configureColorField(this.descriptionTextColorField, false);
      this.addRenderableWidget(this.questWidgetTextColorField);
      this.addRenderableWidget(this.descriptionTextColorField);
      this.questBookInventoryButtonXField = this.createCoordinateField();
      this.questBookInventoryButtonYField = this.createCoordinateField();
      this.addRenderableWidget(this.questBookInventoryButtonXField);
      this.addRenderableWidget(this.questBookInventoryButtonYField);
   }

   private EditBox createCoordinateField() {
      EditBox field = new EditBox(this.font, 0, 0, 30, 14, Component.empty());
      field.setMaxLength(4);
      field.setEditable(true);
      field.setResponder(value -> {
         if (value.matches("-?[0-9]{0,3}") && !value.isBlank()) {
            try {
               int parsed = Integer.parseInt(value);
               if (field == this.questBookInventoryButtonXField) {
                  this.questBookInventoryButtonX = Math.max(-512, Math.min(512, parsed));
               } else {
                  this.questBookInventoryButtonY = Math.max(-512, Math.min(512, parsed));
               }
               if (field.isFocused()) {
                  this.configDirty = true;
               }
            } catch (NumberFormatException ignored) {
            }
         } else if (!value.isBlank()) {
            field.setValue(field == this.questBookInventoryButtonXField ? Integer.toString(this.questBookInventoryButtonX) : Integer.toString(this.questBookInventoryButtonY));
         }
      });
      return field;
   }

   private void configureColorField(EditBox field, boolean widgetColor) {
      field.setMaxLength(7);
      field.setEditable(true);
      field.setResponder(value -> {
         if (!value.matches("#?[0-9a-fA-F]{0,6}")) {
            field.setValue(widgetColor ? this.questWidgetTextColor : this.descriptionTextColor);
         } else {
            if (widgetColor) {
               this.questWidgetTextColor = value;
            } else {
               this.descriptionTextColor = value;
            }

            if (field.isFocused()) {
               this.configDirty = true;
            }

            this.updateColorFieldText(field, value, widgetColor ? "FFFFFF" : "CFCFCF");
         }
      });
   }

   private void addConfigRow(QuestSettingsScreen.ConfigRow row, QuestSettingsScreen.ConfigTab group) {
      row.group = group;
      this.configRows.add(row);
      this.addRenderableWidget(row);
   }

   private void addConfigTabButton(QuestSettingsScreen.ConfigTab tab, Identifier icon, String tooltip) {
      QuestSettingsScreen.ConfigTabButton button = new QuestSettingsScreen.ConfigTabButton(tab, icon, tooltip);
      this.configTabButtons.add(button);
      this.addRenderableWidget(button);
   }

   private void addConfigScopeButton(QuestSettingsScreen.ConfigScope scope, Identifier icon, String tooltip) {
      QuestSettingsScreen.ConfigScopeButton button = new QuestSettingsScreen.ConfigScopeButton(scope, icon, tooltip);
      this.configScopeButtons.add(button);
      this.addRenderableWidget(button);
   }

   private void initNavButtons() {
      int btnY = this.py + this.ph - 20;
      this.backButton = new QuestSettingsScreen.BackButton(this.leftX - 35 + 10, this.topY + 166 - 17 - 6, this::goBack);
      this.resetConfigButton = new QuestSettingsScreen.HoldResetButton(
         this.px + 2,
         btnY,
         this.pw - 4,
         20,
         () -> tr(this.configTab == QuestSettingsScreen.ConfigTab.ALL ? "reset.all" : "reset.current"),
         this::resetCurrentConfigTab
      );
      this.debugButton = new QuestSettingsScreen.DebugButton(this.leftX + 147 - 24, this.topY + 166 - 36);
      this.addRenderableWidget(this.backButton);
      this.addRenderableWidget(this.resetConfigButton);
      this.addRenderableWidget(this.debugButton);
   }

   private void goBack() {
      if (this.page == QuestSettingsScreen.Page.MENU) {
         Minecraft.getInstance().gui.setScreen(this.parent);
      } else {
         this.saveConfig(false);
         this.setPage(QuestSettingsScreen.Page.MENU);
      }
   }

   private void initHeader() {
      this.header = new CategoryHeaderWidget(this.leftX, this.topY, 147, () -> trs("header"));
      this.header.setPanelBounds(this.leftX, this.topY, 147);
      this.addRenderableWidget(this.header);
   }

   private void handleMenuClick(QuestData.Quest q) {
      if (q != null) {
         if ("01_settings_config".equals(q.id)) {
            this.setPage(QuestSettingsScreen.Page.CONFIG);
         } else if ("02_settings_editor".equals(q.id) && this.canManageServerSettings()) {
            Minecraft.getInstance().gui.setScreen(new QuestEditorScreen(this));
         } else if ("03_settings_assets".equals(q.id) && this.canManageServerSettings()) {
            Minecraft.getInstance().gui.setScreen(new QuestAssetManagerScreen(this));
         } else if ("04_settings_discord".equals(q.id)) {
            Blaze3D.openUri(URI.create("https://discord.gg/DARzByw6VW"));
         }
      }
   }

   private void setPage(QuestSettingsScreen.Page next) {
      this.popupMenus.close();
      this.openColorPicker = null;
      this.page = next;
      boolean menu = this.page == QuestSettingsScreen.Page.MENU;
      this.menuList.visible = menu;
      this.menuList.active = menu;
      boolean config = this.page == QuestSettingsScreen.Page.CONFIG;
      if (this.questWidgetTextColorField != null) {
         this.questWidgetTextColorField.visible = false;
         this.questWidgetTextColorField.active = false;
      }

      if (this.descriptionTextColorField != null) {
         this.descriptionTextColorField.visible = false;
         this.descriptionTextColorField.active = false;
      }

      if (this.questBookInventoryButtonXField != null) {
         this.questBookInventoryButtonXField.visible = false;
         this.questBookInventoryButtonXField.active = false;
      }

      if (this.questBookInventoryButtonYField != null) {
         this.questBookInventoryButtonYField.visible = false;
         this.questBookInventoryButtonYField.active = false;
      }

      if (this.configSearchField != null) {
         this.configSearchField.visible = false;
         this.configSearchField.active = false;
      }

      for (QuestSettingsScreen.ColorConfigControl control : this.detailColorControls) {
         if (control.field != null) {
            control.field.visible = false;
            control.field.active = false;
         }

         if (control.swatch != null) {
            control.swatch.visible = false;
            control.swatch.active = false;
         }
      }

      for (QuestSettingsScreen.ConfigRow row : this.configRows) {
         boolean show = config && (!row.serverOnly || this.canManageServerSettings());
         row.visible = show;
         row.active = show;
      }

      for (QuestSettingsScreen.ConfigTabButton button : this.configTabButtons) {
         button.visible = config;
         button.active = config;
      }

      boolean showScopeFilters = config && this.canManageServerSettings();
      if (!this.canManageServerSettings()) {
         this.showClientSettings = true;
         this.showServerSettings = false;
      }

      for (QuestSettingsScreen.ConfigScopeButton button : this.configScopeButtons) {
         button.visible = showScopeFilters;
         button.active = showScopeFilters;
      }

      this.resetConfigButton.visible = config;
      this.resetConfigButton.active = config;
      this.debugButton.visible = menu;
      this.debugButton.active = menu;
      this.backButton.visible = true;
      this.backButton.active = true;
      if (this.header != null) {
         this.header.visible = true;
         this.header.active = false;
      }

      if (config) {
         this.refreshConfigFields();
         this.applyConfigScrollLayout();
      }
   }

   private void refreshConfigFields() {
      this.pinnedHudPos = this.normalizeHudPos(Config.pinnedQuestHudPosition());
      this.hideQuestBookInInventory = Config.hideQuestBookInInventory();
      this.questBookInventoryButtonPosition = this.normalizeQuestBookInventoryButtonPosition(Config.questBookInventoryButtonPosition());
      this.questBookInventoryButtonX = Config.questBookInventoryButtonX();
      this.questBookInventoryButtonY = Config.questBookInventoryButtonY();
      this.questBookSide = Config.questBookOnRight() ? "right" : "left";
      this.centerInventoryWithQuestPanel = Config.centerInventoryWithQuestPanel();
      this.hideCategoryHeader = Config.hideCategoryHeader();
      this.filterDisplayMode = Config.filterDisplayMode();
      this.disableCategories = Config.disableCategories();
      this.showIdField = Config.showIdField();
      this.hideQuestWidgetIcons = Config.hideQuestWidgetIcons();
      this.questTextScale = Config.questTextScale();
      this.questIconScale = Config.questIconScale();
      this.enableQuestSearchBox = Config.enableQuestSearchBox();
      this.expandTreeToggle = Config.expandTreeToggle();
      this.customBackgrounds = Config.customBackgrounds();
      this.enableBackgroundThemes = Config.enableBackgroundThemes();
      this.stickySubCategoryHeaders = Config.stickySubCategoryHeaders();
      this.stickyDescriptionHeaders = Config.stickyDescriptionHeaders();
      this.enableDescriptionColors = Config.enableDescriptionColors();
      this.questWidgetTextColor = String.format(Locale.ROOT, "%06X", Config.questWidgetTextColor());
      this.descriptionTextColor = String.format(Locale.ROOT, "%06X", Config.descriptionTextColor());
      if (this.questWidgetTextColorField != null) {
         this.questWidgetTextColorField.setValue(this.questWidgetTextColor);
      }

      if (this.descriptionTextColorField != null) {
         this.descriptionTextColorField.setValue(this.descriptionTextColor);
      }

      for (QuestSettingsScreen.ColorConfigControl control : this.detailColorControls) {
         control.value = this.normalizeThemeColor((String)control.config.get(), control.fallback);
         if (control.field != null) {
            control.field.setValue(control.value);
         }
      }

      if (this.questBookInventoryButtonXField != null) {
         this.questBookInventoryButtonXField.setValue(Integer.toString(this.questBookInventoryButtonX));
      }

      if (this.questBookInventoryButtonYField != null) {
         this.questBookInventoryButtonYField.setValue(Integer.toString(this.questBookInventoryButtonY));
      }

      this.enableDescriptionReadMore = Config.enableDescriptionReadMore();
      this.enableDescriptionTextWrapping = Config.enableDescriptionTextWrapping();
      this.descriptionTextAlignment = this.normalizeDescriptionTextAlignment(Config.descriptionTextAlignment());
      this.enableQuestToasts = Config.enableQuestToasts();
      this.disableQuestPinning = Config.disableQuestPinning();
      this.autoClaimQuestRewards = Config.autoClaimQuestRewards();
      this.enableQuestRejecting = Config.enableQuestRejecting();
      this.enableQuestScrolls = Config.enableQuestScrolls();
      this.quickEdit = Config.quickEdit();
      this.multiLanguageQuests = Config.multiLanguageQuests();
      this.preferredLanguage = Config.preferredLanguage();
      this.disableQuestBook = Config.disableQuestBook();
      this.spawnWithQuestBook = Config.spawnWithQuestBook();
   }

   private void cyclePinnedHudPosition() {
      int idx = HUD_POSITIONS.indexOf(this.pinnedHudPos);
      int next = idx < 0 ? 0 : (idx + 1) % HUD_POSITIONS.size();
      this.pinnedHudPos = HUD_POSITIONS.get(next);
   }

   private void cycleFilterDisplayMode() {
      this.filterDisplayMode = switch (this.filterDisplayMode == null ? "tabs" : this.filterDisplayMode) {
         case "buttons" -> "tabs";
         case "tabs" -> "hidden";
         default -> "buttons";
      };
   }

   private String formatFilterDisplayMode() {
      return switch (this.filterDisplayMode == null ? "tabs" : this.filterDisplayMode) {
         case "buttons" -> trs("filter.buttons");
         case "hidden" -> trs("filter.hidden");
         default -> trs("filter.tabs");
      };
   }

   private void cycleQuestBookInventoryButtonPosition() {
      this.questBookInventoryButtonPosition = switch (this.questBookInventoryButtonPosition) {
         case "beside_recipe_book" -> "above_offhand_slot";
         case "above_offhand_slot" -> "custom";
         default -> "beside_recipe_book";
      };
   }

   private String formatQuestBookInventoryButtonPosition() {
      return switch (this.questBookInventoryButtonPosition) {
         case "above_offhand_slot" -> trs("book_position.above_offhand_slot");
         case "custom" -> trs("book_position.custom");
         default -> trs("book_position.beside_recipe_book");
      };
   }

   private void cycleQuestBookSide() {
      this.questBookSide = "right".equals(this.questBookSide) ? "left" : "right";
   }

   private String formatQuestBookSide() {
      return trs("book_side." + ("right".equals(this.questBookSide) ? "right" : "left"));
   }

   private void cycleQuestTextScale() {
      this.questTextScale = Math.round((this.questTextScale + 0.1) * 10.0) / 10.0;
      if (this.questTextScale > 1.0) {
         this.questTextScale = 0.5;
      }
   }

   private String formatQuestTextScale() {
      return String.format(Locale.ROOT, "%.1fx", Math.max(0.5, Math.min(1.0, this.questTextScale)));
   }

   private void cycleQuestIconScale() {
      this.questIconScale = Math.round((this.questIconScale + 0.1) * 10.0) / 10.0;
      if (this.questIconScale > 1.0) {
         this.questIconScale = 0.5;
      }
   }

   private String formatQuestIconScale() {
      return String.format(Locale.ROOT, "%.1fx", Math.max(0.5, Math.min(1.0, this.questIconScale)));
   }

   private void initDetailColorControls() {
      this.detailColorControls.clear();
      this.addDetailColorControl("color.description_title", "color.description_title.subtitle", Config.DESCRIPTION_TITLE_COLOR, "FFFFFF");
      this.addDetailColorControl("color.requires", "color.requires.subtitle", Config.REQUIRES_TEXT_COLOR, "FF9F0F");
      this.addDetailColorControl("color.submit", "color.submit.subtitle", Config.SUBMIT_TEXT_COLOR, "1D9633");
      this.addDetailColorControl("color.collect", "color.collect.subtitle", Config.COLLECT_TEXT_COLOR, "1D9633");
      this.addDetailColorControl("color.kill", "color.kill.subtitle", Config.KILL_TEXT_COLOR, "FF5555");
      this.addDetailColorControl("color.effect", "color.effect.subtitle", Config.EFFECT_TEXT_COLOR, "55FFFF");
      this.addDetailColorControl("color.achieve", "color.achieve.subtitle", Config.ACHIEVE_TEXT_COLOR, "55FFFF");
      this.addDetailColorControl("color.observe", "color.observe.subtitle", Config.OBSERVE_TEXT_COLOR, "B46CFF");
      this.addDetailColorControl("color.biome", "color.biome.subtitle", Config.BIOME_TEXT_COLOR, "55CC55");
      this.addDetailColorControl("color.dimension", "color.dimension.subtitle", Config.DIMENSION_TEXT_COLOR, "FF5555");
      this.addDetailColorControl("color.reward", "color.reward.subtitle", Config.REWARD_TEXT_COLOR, "A8FFA8");
      this.addDetailColorControl("color.completed", "color.completed.subtitle", Config.COMPLETED_TEXT_COLOR, "55FF55");
      this.addDetailColorControl("color.incomplete", "color.incomplete.subtitle", Config.INCOMPLETE_TEXT_COLOR, "FF5555");
      this.addDetailColorControl("color.unlock", "color.unlock.subtitle", Config.UNLOCK_TEXT_COLOR, "FFD700");
   }

   private void addDetailColorControl(String label, String subtitle, ConfigValue<String> config, String fallback) {
      QuestSettingsScreen.ColorConfigControl control = new QuestSettingsScreen.ColorConfigControl(config, fallback);
      control.row = new QuestSettingsScreen.ConfigRow(this.px, this.uiDescriptionTextColorBaseY, this.pw, trs(label), trs(subtitle), () -> "", null);
      this.addConfigRow(control.row, QuestSettingsScreen.ConfigTab.COLORS);
      control.field = new EditBox(this.font, this.px + this.pw - 45, this.uiDescriptionTextColorBaseY + 3, 39, 14, Component.empty());
      control.field.setMaxLength(7);
      control.field.setEditable(true);
      control.field.setResponder(value -> {
         if (!value.matches("#?[0-9a-fA-F]{0,6}")) {
            control.field.setValue(control.value == null ? "" : control.value);
         } else {
            control.value = value;
            if (control.field.isFocused()) {
               this.configDirty = true;
            }

            this.updateColorFieldText(control.field, value, control.fallback);
         }
      });
      control.swatch = new QuestSettingsScreen.ColorSwatchButton(control);
      this.detailColorControls.add(control);
      this.addRenderableWidget(control.field);
      this.addRenderableWidget(control.swatch);
   }

   private void cycleQuestWidgetTextColor() {
      this.questWidgetTextColor = this.nextThemeColor(this.questWidgetTextColor, "FFFFFF");
   }

   private String formatQuestWidgetTextColor() {
      return "#" + this.normalizeThemeColor(this.questWidgetTextColor, "FFFFFF");
   }

   private void cycleDescriptionTextColor() {
      this.descriptionTextColor = this.nextThemeColor(this.descriptionTextColor, "CFCFCF");
   }

   private String formatDescriptionTextColor() {
      return "#" + this.normalizeThemeColor(this.descriptionTextColor, "CFCFCF");
   }

   private void cycleDescriptionTextAlignment() {
      this.descriptionTextAlignment = switch (this.normalizeDescriptionTextAlignment(this.descriptionTextAlignment)) {
         case "center" -> "right";
         case "right" -> "adjust";
         case "adjust" -> "left";
         default -> "center";
      };
   }

   private String formatDescriptionTextAlignment() {
      return switch (this.normalizeDescriptionTextAlignment(this.descriptionTextAlignment)) {
         case "center" -> trs("align.center");
         case "right" -> trs("align.right");
         case "adjust" -> trs("align.adjust");
         default -> trs("align.left");
      };
   }

   private void openPreferredLanguageDropdown() {
      this.popupMenus
         .openDropdownMenu(
            QuestEditorModels.DropdownMenuTarget.PREFERRED_LANGUAGE,
            this.functionalityPreferredLanguageRow,
            this.configViewportTop(),
            this.configViewportBottom() - this.configViewportTop(),
            this::preferredLanguageOptions
         );
   }

   private List<String> preferredLanguageOptions(QuestEditorModels.DropdownMenuTarget target) {
      if (target != QuestEditorModels.DropdownMenuTarget.PREFERRED_LANGUAGE) {
         return List.of();
      }

      List<String> options = new ArrayList<>();
      options.add("client");

      try {
         options.addAll(Minecraft.getInstance().getLanguageManager().getLanguages().keySet());
      } catch (Throwable ignored) {
         options.add("en_us");
      }

      return options.stream().distinct().toList();
   }

   private String formatPreferredLanguage() {
      String normalized = this.normalizePreferredLanguage(this.preferredLanguage);
      if ("client".equals(normalized)) {
         return trs("language.client");
      }

      try {
         LanguageInfo language = Minecraft.getInstance().getLanguageManager().getLanguage(normalized);
         if (language != null) {
            return language.toComponent().getString();
         }
      } catch (Throwable var3) {
      }

      return normalized;
   }

   private String normalizePreferredLanguage(String language) {
      return language != null && !language.isBlank() ? language.trim().toLowerCase(Locale.ROOT).replace('-', '_') : "client";
   }

   private void applyPreferredLanguage(QuestEditorModels.DropdownMenuTarget target, String language) {
      if (target == QuestEditorModels.DropdownMenuTarget.PREFERRED_LANGUAGE) {
         this.preferredLanguage = this.normalizePreferredLanguage(language);
         this.configDirty = true;
         this.saveConfig(false);
         this.applyConfigScrollLayout();
      }
   }

   private void saveConfig() {
      this.saveConfig(false);
   }

   private void saveConfig(boolean close) {
      if (!this.configDirty) {
         if (close) {
            Minecraft.getInstance().gui.setScreen(this.parent);
         }
      } else {
         boolean languageChanged = Config.multiLanguageQuests() != this.multiLanguageQuests
            || !Config.preferredLanguage().equals(this.normalizePreferredLanguage(this.preferredLanguage));
         boolean syncServer = this.serverConfigDirty && this.canManageServerSettings();
         if (this.disableQuestBook && this.hideQuestBookInInventory) {
            this.hideQuestBookInInventory = false;
         }

         Config.PINNED_QUEST_HUD_POSITION.set(this.pinnedHudPos);
         Config.HIDE_QUEST_BOOK_IN_INVENTORY.set(this.hideQuestBookInInventory);
         Config.QUEST_BOOK_INVENTORY_BUTTON_POSITION.set(this.questBookInventoryButtonPosition);
         Config.QUEST_BOOK_INVENTORY_BUTTON_X.set(Math.max(-512, Math.min(512, this.questBookInventoryButtonX)));
         Config.QUEST_BOOK_INVENTORY_BUTTON_Y.set(Math.max(-512, Math.min(512, this.questBookInventoryButtonY)));
         Config.QUEST_BOOK_SIDE.set("right".equals(this.questBookSide) ? "right" : "left");
         Config.CENTER_INVENTORY_WITH_QUEST_PANEL.set(this.centerInventoryWithQuestPanel);
         Config.HIDE_CATEGORY_HEADER.set(this.hideCategoryHeader);
         Config.FILTER_DISPLAY_MODE.set(this.filterDisplayMode);
         Config.SHOW_ID_FIELD.set(this.showIdField);
         Config.HIDE_QUEST_WIDGET_ICONS.set(this.hideQuestWidgetIcons);
         Config.QUEST_TEXT_SCALE.set(Math.max(0.5, Math.min(1.0, this.questTextScale)));
         Config.QUEST_ICON_SCALE.set(Math.max(0.5, Math.min(1.0, this.questIconScale)));
         Config.ENABLE_QUEST_SEARCH_BOX.set(this.enableQuestSearchBox);
         Config.EXPAND_TREE_TOGGLE.set(this.expandTreeToggle);
         Config.ENABLE_BACKGROUND_THEMES.set(this.enableBackgroundThemes);
         Config.STICKY_SUBCATEGORY_HEADERS.set(this.stickySubCategoryHeaders);
         Config.STICKY_DESCRIPTION_HEADERS.set(this.stickyDescriptionHeaders);
         Config.ENABLE_DESCRIPTION_COLORS.set(this.enableDescriptionColors);
         Config.QUEST_WIDGET_TEXT_COLOR.set(this.normalizeThemeColor(this.questWidgetTextColor, "FFFFFF"));
         Config.DESCRIPTION_TEXT_COLOR.set(this.normalizeThemeColor(this.descriptionTextColor, "CFCFCF"));

         for (QuestSettingsScreen.ColorConfigControl control : this.detailColorControls) {
            control.config.set(this.normalizeThemeColor(control.value, control.fallback));
         }

         Config.ENABLE_DESCRIPTION_READ_MORE.set(this.enableDescriptionReadMore);
         Config.ENABLE_DESCRIPTION_TEXT_WRAPPING.set(this.enableDescriptionTextWrapping);
         Config.DESCRIPTION_TEXT_ALIGNMENT.set(this.normalizeDescriptionTextAlignment(this.descriptionTextAlignment));
         Config.ENABLE_QUEST_TOASTS.set(this.enableQuestToasts);
         Config.MULTI_LANGUAGE_QUESTS.set(this.multiLanguageQuests);
         Config.PREFERRED_LANGUAGE.set(this.normalizePreferredLanguage(this.preferredLanguage));
         if (this.canManageServerSettings()) {
            Config.DISABLE_CATEGORIES.set(this.disableCategories);
            Config.CUSTOM_BACKGROUNDS.set(this.customBackgrounds);
            Config.DISABLE_QUEST_PINNING.set(this.disableQuestPinning);
            Config.AUTO_CLAIM_QUEST_REWARDS.set(this.autoClaimQuestRewards);
            Config.ENABLE_QUEST_REJECTING.set(this.enableQuestRejecting);
            Config.ENABLE_QUEST_SCROLLS.set(this.enableQuestScrolls);
            Config.QUICK_EDIT.set(this.quickEdit);
            Config.DISABLE_QUEST_BOOK.set(this.disableQuestBook);
            Config.SPAWN_WITH_QUEST_BOOK.set(this.spawnWithQuestBook);
         }

         Config.saveLater();
         if (syncServer) {
            this.sendConfigToServer();
         }

         if (languageChanged) {
            QuestData.relocalizeClientTranslations();
         }

         QuestPanelClient.applyConfigChanges();
         this.configDirty = false;
         this.serverConfigDirty = false;
         if (close) {
            Minecraft.getInstance().gui.setScreen(this.parent);
         }
      }
   }

   private void sendConfigToServer() {
      try {
         ClientPacketDistributor.sendToServer(
            new BoundlessNetwork.UpdateServerConfig(
               this.pinnedHudPos,
               this.hideQuestBookInInventory,
               this.questBookInventoryButtonPosition,
               this.centerInventoryWithQuestPanel,
               this.hideCategoryHeader,
               this.filterDisplayMode,
               this.disableCategories,
               this.hideQuestWidgetIcons,
               this.questTextScale,
               this.questIconScale,
               this.enableQuestSearchBox,
               this.customBackgrounds,
               this.enableDescriptionColors,
               this.normalizeThemeColor(this.questWidgetTextColor, "FFFFFF"),
               this.normalizeThemeColor(this.descriptionTextColor, "CFCFCF"),
               this.enableDescriptionReadMore,
               this.enableDescriptionTextWrapping,
               this.normalizeDescriptionTextAlignment(this.descriptionTextAlignment),
               this.enableQuestToasts,
               this.disableQuestPinning,
               this.autoClaimQuestRewards,
               this.enableQuestRejecting,
               this.enableQuestScrolls,
               this.quickEdit,
               this.disableQuestBook,
               this.spawnWithQuestBook
            ),
            new CustomPacketPayload[0]
         );
      } catch (Throwable var2) {
      }
   }

   private void resetCurrentConfigTab() {
      this.resetConfigTab(this.configTab);
      this.configDirty = true;
      this.serverConfigDirty = this.canManageServerSettings();
      this.saveConfig(false);
      this.refreshConfigFields();
      this.applyConfigScrollLayout();
   }

   private void resetConfigTab(QuestSettingsScreen.ConfigTab tab) {
      if (tab == QuestSettingsScreen.ConfigTab.ALL || tab == QuestSettingsScreen.ConfigTab.UI) {
         this.pinnedHudPos = "bottom_left";
         this.hideQuestBookInInventory = false;
         this.questBookInventoryButtonPosition = "beside_recipe_book";
         this.questBookInventoryButtonX = 125;
         this.questBookInventoryButtonY = 61;
         this.questBookSide = "left";
         this.centerInventoryWithQuestPanel = true;
         this.filterDisplayMode = "tabs";
         if (this.canManageServerSettings()) {
            this.disableCategories = false;
         }

         this.showIdField = false;
         this.enableQuestSearchBox = false;
         this.expandTreeToggle = true;
      }

      if (tab == QuestSettingsScreen.ConfigTab.ALL || tab == QuestSettingsScreen.ConfigTab.STYLE || tab == QuestSettingsScreen.ConfigTab.COLORS) {
         this.hideQuestWidgetIcons = false;
         this.questTextScale = 1.0;
         this.questIconScale = 1.0;
         this.enableDescriptionColors = true;
         this.questWidgetTextColor = "FFFFFF";
         this.descriptionTextColor = "CFCFCF";

         for (QuestSettingsScreen.ColorConfigControl control : this.detailColorControls) {
            control.value = control.fallback;
         }

         this.enableDescriptionReadMore = true;
         this.enableDescriptionTextWrapping = true;
         this.descriptionTextAlignment = "left";
         this.hideCategoryHeader = false;
         this.stickySubCategoryHeaders = true;
         this.stickyDescriptionHeaders = true;
         this.customBackgrounds = true;
         this.enableBackgroundThemes = true;
      }

      if (tab == QuestSettingsScreen.ConfigTab.ALL || tab == QuestSettingsScreen.ConfigTab.FEATURES) {
         this.enableQuestToasts = true;
         this.multiLanguageQuests = true;
         this.preferredLanguage = "client";
         if (this.canManageServerSettings()) {
            this.disableQuestPinning = false;
            this.autoClaimQuestRewards = false;
            this.enableQuestRejecting = true;
            this.enableQuestScrolls = true;
            this.quickEdit = false;
            this.disableQuestBook = false;
            this.spawnWithQuestBook = false;
         }
      }
   }

   private List<QuestData.Quest> buildMenuQuests() {
      List<QuestData.Quest> out = new ArrayList<>();
      out.add(this.buildMenuQuest("01_settings_config", trs("menu.config"), MENU_CONFIG_TEX.toString()));
      if (this.canManageServerSettings()) {
         out.add(this.buildMenuQuest("02_settings_editor", trs("menu.editor"), MENU_EDITOR_TEX.toString()));
         out.add(this.buildMenuQuest("03_settings_assets", trs("menu.assets"), "minecraft:painting"));
      }

      out.add(this.buildMenuQuest("settings_spacer_1", "", "minecraft:air"));
      out.add(this.buildMenuQuest("settings_spacer_2", "", "minecraft:air"));
      out.add(this.buildMenuQuest("04_settings_discord", trs("menu.discord"), MENU_DISCORD_TEX.toString()));
      return out;
   }

   private QuestData.Quest buildMenuQuest(String id, String name, String icon) {
      return new QuestData.Quest(
         id,
         name,
         icon,
         "",
         List.of(),
         false,
         false,
         false,
         false,
         false,
         new QuestData.Rewards(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), "", 0),
         "all",
         null,
         "",
         "",
         id
      );
   }

   private String normalizeHudPos(String raw) {
      if (raw == null) {
         return HUD_POSITIONS.get(0);
      }

      String lower = raw.trim().toLowerCase();
      return HUD_POSITIONS.contains(lower) ? lower : HUD_POSITIONS.get(0);
   }

   private String normalizeQuestBookInventoryButtonPosition(String raw) {
      if (raw == null) {
         return "beside_recipe_book";
      }

      String lower = raw.trim().toLowerCase();
      return !"beside_recipe_book".equals(lower) && !"above_offhand_slot".equals(lower) && !"custom".equals(lower) ? "beside_recipe_book" : lower;
   }

   private String normalizeDescriptionTextAlignment(String raw) {
      if (raw == null) {
         return "left";
      }

      String lower = raw.trim().toLowerCase();
      return !"left".equals(lower) && !"center".equals(lower) && !"right".equals(lower) && !"adjust".equals(lower) ? "left" : lower;
   }

   private String normalizeThemeColor(String raw, String fallback) {
      String value = raw == null ? "" : raw.trim();
      if (value.startsWith("#")) {
         value = value.substring(1);
      }

      value = value.toUpperCase(Locale.ROOT);
      return value.matches("[0-9A-F]{6}") ? value : fallback;
   }

   private void updateColorFieldText(EditBox field, String raw, String fallback) {
      if (field != null) {
         field.setTextColor(QuestTextFormatting.opaque(Integer.parseInt(this.normalizeThemeColor(raw, fallback), 16)));
      }
   }

   private String nextThemeColor(String current, String fallback) {
      List<String> palette = List.of("FFFFFF", "CFCFCF", "FFD166", "55CCFF", "A8FFA8", "FFAA55");
      String normalized = this.normalizeThemeColor(current, fallback);
      int index = palette.indexOf(normalized);
      return palette.get(index < 0 ? 0 : (index + 1) % palette.size());
   }

   public void extractBackground(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      this.pendingTooltip = List.of();
      gg.fill(0, 0, this.width, this.height, -1610612736);
      gg.blit(RenderPipelines.GUI_TEXTURED, PANEL_TEX, this.leftX, this.topY, 0.0F, 0.0F, 147, 166, 147, 166);
      if (this.page != QuestSettingsScreen.Page.CONFIG) {
         super.extractRenderState(gg, mouseX, mouseY, partialTick);
         this.renderVersionFooter(gg);
         this.renderPendingTooltipOnTop(gg);
      } else {
         boolean backVisible = this.backButton != null && this.backButton.visible;
         boolean resetVisible = this.resetConfigButton != null && this.resetConfigButton.visible;
         boolean debugVisible = this.debugButton != null && this.debugButton.visible;
         boolean searchVisible = this.configSearchField != null && this.configSearchField.visible;
         List<Boolean> tabVisible = new ArrayList<>();

         for (QuestSettingsScreen.ConfigTabButton button : this.configTabButtons) {
            tabVisible.add(button.visible);
            button.visible = false;
         }

         if (this.backButton != null) {
            this.backButton.visible = false;
         }

         if (this.resetConfigButton != null) {
            this.resetConfigButton.visible = false;
         }

         if (this.debugButton != null) {
            this.debugButton.visible = false;
         }

         if (this.configSearchField != null) {
            this.configSearchField.visible = false;
         }

         this.renderConfigPageHeader(gg);
         int top = this.configScrollViewportTop();
         int bottom = this.configViewportBottom();
         gg.enableScissor(this.px, top, this.px + this.pw, bottom);
         super.extractRenderState(gg, mouseX, mouseY, partialTick);
         gg.disableScissor();

         for (int i = 0; i < this.configTabButtons.size(); i++) {
            QuestSettingsScreen.ConfigTabButton button = this.configTabButtons.get(i);
            button.visible = i < tabVisible.size() ? tabVisible.get(i) : true;
            if (button.visible) {
               button.extractRenderState(gg, mouseX, mouseY, partialTick);
            }
         }

         for (QuestSettingsScreen.ConfigScopeButton button : this.configScopeButtons) {
            if (button.visible) {
               button.extractRenderState(gg, mouseX, mouseY, partialTick);
            }
         }

         if (this.backButton != null) {
            this.backButton.visible = backVisible;
         }

         if (this.resetConfigButton != null) {
            this.resetConfigButton.visible = resetVisible;
         }

         if (this.debugButton != null) {
            this.debugButton.visible = debugVisible;
         }

         if (this.configSearchField != null) {
            this.configSearchField.visible = searchVisible;
         }

         if (this.configSearchField != null && this.configSearchField.visible) {
            this.configSearchField.extractRenderState(gg, mouseX, mouseY, partialTick);
         }

         if (this.backButton != null && this.backButton.visible) {
            this.backButton.extractRenderState(gg, mouseX, mouseY, partialTick);
         }

         if (this.resetConfigButton != null && this.resetConfigButton.visible) {
            this.resetConfigButton.extractRenderState(gg, mouseX, mouseY, partialTick);
         }

         if (this.debugButton != null && this.debugButton.visible) {
            this.debugButton.extractRenderState(gg, mouseX, mouseY, partialTick);
         }

         this.renderConfigScrollbar(gg);
         this.popupMenus.renderDropdownMenu(gg, this.font, mouseX, mouseY, this::preferredLanguageOptions);
         this.renderColorPicker(gg, mouseX, mouseY);
         if (!this.popupMenus.hasOpenMenu()) {
            this.renderPendingTooltipOnTop(gg);
         }
      }
   }

   private void renderVersionFooter(GuiGraphicsExtractor graphics) {
      String label = this.versionLabel();
      int availableWidth = 125;
      float scale = Math.min(1.0F, (float)availableWidth / Math.max(1, this.font.width(label)));
      int scaledWidth = Math.round(this.font.width(label) * scale);
      graphics.pose().pushMatrix();
      graphics.pose().translate(this.leftX + (147 - scaledWidth) / 2.0F, this.topY + 166 - 9.0F * scale - 13.0F);
      graphics.pose().scale(scale, scale);
      graphics.text(this.font, label, 0, 0, -5592406, false);
      graphics.pose().popMatrix();
   }

   private String versionLabel() {
      String modVersion = ModList.get().getModContainerById("boundless").map(container -> container.getModInfo().getVersion().toString()).orElse("unknown");
      String loaderVersion = ModList.get().getModContainerById("neoforge").map(container -> container.getModInfo().getVersion().toString()).orElse("unknown");
      return "Boundless " + modVersion + " | NeoForge " + loaderVersion;
   }

   private void queueTooltip(List<Component> tooltip, int mouseX, int mouseY) {
      if (tooltip != null && !tooltip.isEmpty()) {
         this.pendingTooltip = tooltip;
         this.pendingTooltipX = mouseX;
         this.pendingTooltipY = mouseY;
      }
   }

   private void renderPendingTooltipOnTop(GuiGraphicsExtractor gg) {
      if (this.pendingTooltip != null && !this.pendingTooltip.isEmpty()) {
         gg.pose().pushMatrix();
         gg.nextStratum();
         gg.setComponentTooltipForNextFrame(Minecraft.getInstance().font, this.pendingTooltip, this.pendingTooltipX, this.pendingTooltipY);
         gg.pose().popMatrix();
         this.pendingTooltip = List.of();
      }
   }

   private void renderSectionHeader(GuiGraphicsExtractor gg, String text, int x, int y, int color) {
      if (text != null && !text.isBlank()) {
         int top = this.configScrollViewportTop();
         int bottom = this.configViewportBottom();
         if (y >= top && y <= bottom - 8) {
            float scale = 0.72F;
            gg.pose().pushMatrix();
            gg.pose().scale(scale, scale);
            float inv = 1.0F / scale;
            gg.text(this.font, text, (int)(x * inv), (int)(y * inv), QuestTextFormatting.opaque(color), false);
            gg.pose().popMatrix();
         }
      }
   }

   private void renderConfigPageHeader(GuiGraphicsExtractor gg) {
      String text = Component.translatable(this.configTab.title).getString();
      int textW = this.font.width(text);
      int headerW = Math.max(22, textW + 10);
      int x = this.leftX + 5;
      int y = this.topY - 7;
      this.blitHeader(gg, x, y, headerW);
      gg.text(this.font, text, x + (headerW - textW) / 2, y + 4, -12566464, false);
   }

   private void blitHeader(GuiGraphicsExtractor gg, int x, int y, int w) {
      int middleW = Math.max(0, w - 6);
      gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x, y, 0.0F, 0.0F, 3, 10, 72, 10);

      for (int i = 0; i < middleW; i++) {
         gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x + 3 + i, y, 3.0F, 0.0F, 1, 10, 72, 10);
      }

      gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x + 3 + middleW, y, 69.0F, 0.0F, 3, 10, 72, 10);
   }

   private int configViewportTop() {
      return this.topY + 8;
   }

   private int configViewportBottom() {
      return this.topY + 157;
   }

   private int configScrollViewportTop() {
      return this.configViewportTop() + (this.configTab == QuestSettingsScreen.ConfigTab.ALL ? 20 : 0);
   }

   private int configScrollViewportHeight() {
      return Math.max(0, this.configViewportBottom() - this.configScrollViewportTop());
   }

   private int configContentHeight() {
      return Math.max(0, this.visibleConfigRows().size() * 21 + 27);
   }

   private int maxConfigScroll() {
      return Math.max(0, this.configContentHeight() - this.configScrollViewportHeight());
   }

   private int scrolledY(int baseY) {
      return baseY - Math.round(this.configScrollY);
   }

   private void applyConfigScrollLayout() {
      int max = this.maxConfigScroll();
      if (this.configScrollY < 0.0F) {
         this.configScrollY = 0.0F;
      }

      if (this.configScrollY > max) {
         this.configScrollY = max;
      }

      this.layoutBackButton();
      int top = this.configScrollViewportTop();
      int bottom = this.configViewportBottom();
      int baseY = top + 2;
      int rowGap = 21;
      List<QuestSettingsScreen.ConfigRow> visibleRows = this.visibleConfigRows();

      for (QuestSettingsScreen.ConfigRow row : this.configRows) {
         row.visible = false;
         row.active = false;
      }

      for (int i = 0; i < visibleRows.size(); i++) {
         this.layoutRow(visibleRows.get(i), baseY + i * rowGap, top, bottom);
      }

      this.layoutColorField(this.questWidgetTextColorField, this.uiQuestWidgetTextColorRow, top, bottom);
      this.layoutColorField(this.descriptionTextColorField, this.uiDescriptionTextColorRow, top, bottom);
      this.layoutCoordinateFields(top, bottom);

      for (QuestSettingsScreen.ColorConfigControl control : this.detailColorControls) {
         this.layoutColorField(control.field, control.row, top, bottom);
         this.layoutColorSwatch(control.swatch, control.row, top, bottom);
      }

      if (this.configSearchField != null) {
         this.configSearchField.setPosition(this.px + 2, this.configViewportTop() + 2);
         this.configSearchField.setWidth(this.pw - 4);
         this.configSearchField.visible = this.page == QuestSettingsScreen.Page.CONFIG && this.configTab == QuestSettingsScreen.ConfigTab.ALL;
         this.configSearchField.active = this.configSearchField.visible;
      }

      if (this.resetConfigButton != null) {
         this.resetConfigButton.setX(this.px + 2);
         this.resetConfigButton.setWidth(this.pw - 4);
         this.resetConfigButton.setY(this.scrolledY(baseY + visibleRows.size() * rowGap + 2));
         boolean inView = this.resetConfigButton.getY() + this.resetConfigButton.getHeight() > top && this.resetConfigButton.getY() < bottom;
         this.resetConfigButton.visible = this.page == QuestSettingsScreen.Page.CONFIG && inView;
         this.resetConfigButton.active = this.page == QuestSettingsScreen.Page.CONFIG && inView;
      }

      this.layoutConfigTabButtons();
      this.layoutConfigScopeButtons();
   }

   private List<QuestSettingsScreen.ConfigRow> visibleConfigRows() {
      List<QuestSettingsScreen.ConfigRow> out = new ArrayList<>();

      for (QuestSettingsScreen.ConfigRow row : this.configRows) {
         if ((!row.serverOnly || this.canManageServerSettings())
            && (!row.serverOnly || this.showServerSettings)
            && (row.serverOnly || this.showClientSettings)
            && (this.configTab == QuestSettingsScreen.ConfigTab.ALL || row.group == this.configTab)
            && (this.configTab != QuestSettingsScreen.ConfigTab.ALL || this.configSearchQuery.isBlank() || row.matches(this.configSearchQuery))) {
            out.add(row);
         }
      }

      return out;
   }

   private void layoutConfigTabButtons() {
      int x = this.leftX - 35 + 4;
      int startY = this.py + 6;

      for (int i = 0; i < this.configTabButtons.size(); i++) {
         QuestSettingsScreen.ConfigTabButton button = this.configTabButtons.get(i);
         button.setX(x);
         button.setY(startY + i * 30);
         button.visible = this.page == QuestSettingsScreen.Page.CONFIG;
         button.active = this.page == QuestSettingsScreen.Page.CONFIG;
      }
   }

   private void layoutConfigScopeButtons() {
      int startX = this.leftX + 10;
      int y = this.topY + 166 - 35 + 29;

      for (int index = 0; index < this.configScopeButtons.size(); index++) {
         QuestSettingsScreen.ConfigScopeButton button = this.configScopeButtons.get(index);
         button.setX(startX + index * 30);
         button.setY(y);
      }
   }

   private void layoutBackButton() {
      if (this.backButton != null) {
         this.backButton.setX(this.leftX - 35 + 10);
         this.backButton.setY(this.topY + 166 - 17 - 6);
      }
   }

   private void layoutRow(QuestSettingsScreen.ConfigRow row, int baseY, int top, int bottom) {
      if (row != null) {
         int y = this.scrolledY(baseY);
         row.setY(y);
         boolean inView = y + row.getHeight() > top && y < bottom;
         row.visible = this.page == QuestSettingsScreen.Page.CONFIG && inView;
         row.active = row.visible;
      }
   }

   private void layoutColorField(EditBox field, QuestSettingsScreen.ConfigRow row, int top, int bottom) {
      if (field != null && row != null) {
         field.setY(row.getY() + 3);
         boolean visible = row.visible && row.getY() + row.getHeight() > top && row.getY() < bottom;
         field.visible = visible;
         field.active = visible;
      }
   }

   private void layoutColorSwatch(QuestSettingsScreen.ColorSwatchButton swatch, QuestSettingsScreen.ConfigRow row, int top, int bottom) {
      if (swatch != null && row != null) {
         swatch.setPosition(this.px + this.pw - 80, row.getY() + 3);
         boolean visible = row.visible && row.getY() + row.getHeight() > top && row.getY() < bottom;
         swatch.visible = visible;
         swatch.active = visible;
      }
   }

   private void layoutCoordinateFields(int top, int bottom) {
      if (this.questBookInventoryButtonXField == null || this.questBookInventoryButtonYField == null || this.uiInventoryButtonPositionRow == null) {
         return;
      }

      boolean visible = this.page == QuestSettingsScreen.Page.CONFIG
         && "custom".equals(this.questBookInventoryButtonPosition)
         && this.uiInventoryButtonPositionRow.visible
         && this.uiInventoryButtonPositionRow.getY() + this.uiInventoryButtonPositionRow.getHeight() > top
         && this.uiInventoryButtonPositionRow.getY() < bottom;
      int y = this.uiInventoryButtonPositionRow.getY() + 3;
      this.questBookInventoryButtonXField.setPosition(this.px + this.pw - 66, y);
      this.questBookInventoryButtonYField.setPosition(this.px + this.pw - 33, y);
      this.questBookInventoryButtonXField.visible = visible;
      this.questBookInventoryButtonXField.active = visible;
      this.questBookInventoryButtonYField.visible = visible;
      this.questBookInventoryButtonYField.active = visible;
   }

   private void renderConfigScrollbar(GuiGraphicsExtractor gg) {
      int max = this.maxConfigScroll();
      if (max > 0) {
         int trackX1 = this.px + this.pw + 4;
         int trackX2 = this.px + this.pw + 6;
         int top = this.configScrollViewportTop();
         int vh = this.configScrollViewportHeight();
         int content = this.configContentHeight();
         if (vh > 0 && content > 0) {
            int thumbH = Math.max(12, (int)((float)vh * vh / content));
            float t = max <= 0 ? 0.0F : this.configScrollY / max;
            int thumbY = top + (int)((vh - thumbH) * t);
            gg.fill(trackX1, thumbY, trackX2, thumbY + thumbH, -7303024);
         }
      }
   }

   private void openColorPicker(QuestSettingsScreen.ColorConfigControl control) {
      this.openColorPicker = control;
      this.configDirty = true;
   }

   private void renderColorPicker(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      QuestSettingsScreen.ColorConfigControl control = this.openColorPicker;
      if (control == null || control.swatch == null || !control.swatch.visible) {
         return;
      }

      int width = 80;
      int height = 28;
      int x = Math.max(2, Math.min(this.width - width - 2, control.swatch.getX() - 60));
      int y = Math.max(2, Math.min(this.height - height - 2, control.swatch.getY() + 17));
      gg.fill(x, y, x + width, y + height, -16777216);
      gg.fill(x + 1, y + 1, x + width - 1, y + height - 1, -7697782);
      for (int index = 0; index < COLOR_PICKER_PALETTE.length; index++) {
         int cellX = x + 4 + index % 8 * 9;
         int cellY = y + 4 + index / 8 * 10;
         int color = QuestTextFormatting.opaque(COLOR_PICKER_PALETTE[index]);
         gg.fill(cellX, cellY, cellX + 8, cellY + 9, color);
         if (mouseX >= cellX && mouseX < cellX + 8 && mouseY >= cellY && mouseY < cellY + 9) {
            gg.fill(cellX, cellY, cellX + 8, cellY + 1, -1);
            gg.fill(cellX, cellY + 8, cellX + 8, cellY + 9, -1);
            gg.fill(cellX, cellY, cellX + 1, cellY + 9, -1);
            gg.fill(cellX + 7, cellY, cellX + 8, cellY + 9, -1);
         }
      }
   }

   private boolean clickColorPicker(double mouseX, double mouseY) {
      QuestSettingsScreen.ColorConfigControl control = this.openColorPicker;
      if (control == null || control.swatch == null) {
         return false;
      }

      int width = 80;
      int height = 28;
      int x = Math.max(2, Math.min(this.width - width - 2, control.swatch.getX() - 60));
      int y = Math.max(2, Math.min(this.height - height - 2, control.swatch.getY() + 17));
      if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) {
         this.openColorPicker = null;
         return true;
      }

      int column = (int)(mouseX - x - 4) / 9;
      int row = (int)(mouseY - y - 4) / 10;
      int index = row * 8 + column;
      if (column >= 0 && column < 8 && row >= 0 && row < 2 && index < COLOR_PICKER_PALETTE.length) {
         String value = String.format(Locale.ROOT, "%06X", COLOR_PICKER_PALETTE[index]);
         control.value = value;
         control.field.setValue(value);
         this.configDirty = true;
         this.openColorPicker = null;
      }
      return true;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (this.page == QuestSettingsScreen.Page.CONFIG) {
         if (this.popupMenus.scrollDropdownMenu(mouseX, mouseY, scrollY, this::preferredLanguageOptions)) {
            return true;
         }

         int top = this.configViewportTop();
         int bottom = this.configViewportBottom();
         if (mouseX < this.px || mouseX > this.px + this.pw || mouseY < top || mouseY > bottom) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
         }

         int max = this.maxConfigScroll();
         if (max > 0) {
            this.configScrollY = Math.max(0.0F, Math.min(max, this.configScrollY - (float)(scrollY * 12.0)));
            this.applyConfigScrollLayout();
            return true;
         }
      }

      return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (this.page == QuestSettingsScreen.Page.CONFIG && button == 1) {
         if (this.openColorPicker != null) {
            return this.clickColorPicker(mouseX, mouseY);
         }

         if (this.popupMenus.hasOpenMenu()) {
            this.popupMenus.clickDropdownMenu(mouseX, mouseY, this::preferredLanguageOptions, this::applyPreferredLanguage);
            return true;
         }

         if (this.questWidgetTextColorField != null && this.questWidgetTextColorField.visible && this.questWidgetTextColorField.isMouseOver(mouseX, mouseY)) {
            this.questWidgetTextColorField.setFocused(true);
            this.setFocused(this.questWidgetTextColorField);
            return true;
         }

         if (this.descriptionTextColorField != null && this.descriptionTextColorField.visible && this.descriptionTextColorField.isMouseOver(mouseX, mouseY)) {
            this.descriptionTextColorField.setFocused(true);
            this.setFocused(this.descriptionTextColorField);
            return true;
         }

         for (QuestSettingsScreen.ColorConfigControl control : this.detailColorControls) {
            if (control.field != null && control.field.visible && control.field.isMouseOver(mouseX, mouseY)) {
               control.field.setFocused(true);
               this.setFocused(control.field);
               return true;
            }
         }

         if (this.backButton != null && this.backButton.visible && this.backButton.active && this.backButton.isMouseOver(mouseX, mouseY)) {
            this.backButton.onPress(event);
            return true;
         }

         if (this.resetConfigButton != null
            && this.resetConfigButton.visible
            && this.resetConfigButton.active
            && this.resetConfigButton.isMouseOver(mouseX, mouseY)) {
            return this.resetConfigButton.mouseClicked(event, doubleClick);
         }

         if (this.isOverConfigScrollbar(mouseX, mouseY) && this.maxConfigScroll() > 0) {
            this.configScrollbarDragging = true;
            this.setConfigScrollFromMouse(mouseY);
            return true;
         }
      }

      return super.mouseClicked(event, doubleClick);
   }

   public boolean keyPressed(KeyEvent event) {
      return this.page == QuestSettingsScreen.Page.CONFIG && this.popupMenus.keyPressed(event.key(), this::preferredLanguageOptions)
         ? true
         : super.keyPressed(event);
   }

   public boolean charTyped(CharacterEvent event) {
      return this.page == QuestSettingsScreen.Page.CONFIG && this.popupMenus.charTyped((char)event.codepoint(), this::preferredLanguageOptions)
         ? true
         : super.charTyped(event);
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (event.button() == 1 && this.configScrollbarDragging) {
         this.configScrollbarDragging = false;
         return true;
      } else {
         return super.mouseReleased(event);
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (this.page == QuestSettingsScreen.Page.CONFIG && event.button() == 1 && this.configScrollbarDragging) {
         this.setConfigScrollFromMouse(event.y());
         return true;
      } else {
         return super.mouseDragged(event, dragX, dragY);
      }
   }

   private boolean isOverConfigScrollbar(double mouseX, double mouseY) {
      int top = this.configScrollViewportTop();
      int bottom = this.configViewportBottom();
      return mouseX >= this.px + this.pw + 2 && mouseX <= this.px + this.pw + 8 && mouseY >= top && mouseY <= bottom;
   }

   private void setConfigScrollFromMouse(double mouseY) {
      int max = this.maxConfigScroll();
      int vh = this.configScrollViewportHeight();
      int content = this.configContentHeight();
      if (max > 0 && vh > 0 && content > 0) {
         int thumbH = Math.max(12, (int)((float)vh * vh / content));
         float t = (float)((mouseY - this.configScrollViewportTop() - thumbH / 2.0) / Math.max(1.0, vh - thumbH));
         this.configScrollY = Math.max(0.0F, Math.min(max, t * max));
         this.applyConfigScrollLayout();
      }
   }

   public void onClose() {
      if (this.page == QuestSettingsScreen.Page.CONFIG) {
         this.saveConfig(false);
      }

      Minecraft.getInstance().gui.setScreen(this.parent);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private static Component tr(String key, Object... args) {
      return Component.translatable("ui.boundless.settings." + key, args);
   }

   private static String trs(String key, Object... args) {
      return tr(key, args).getString();
   }

   private static final class ActionButton extends AbstractButton {
      private final Runnable onPress;

      public ActionButton(int x, int y, int w, int h, Component text, Runnable onPress) {
         super(x, y, w, h, text);
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.active && this.isMouseOver(mouseX, mouseY);
         Identifier sprite = !this.active
            ? QuestSettingsScreen.VANILLA_BUTTON_DISABLED_SPRITE
            : (hovered ? QuestSettingsScreen.VANILLA_BUTTON_HOVER_SPRITE : QuestSettingsScreen.VANILLA_BUTTON_SPRITE);
         gg.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(), this.width, this.height);
         Font font = Minecraft.getInstance().font;
         int textW = font.width(this.getMessage());
         int textX = this.getX() + (this.width - textW) / 2 - 3;
         int textY = this.getY() + (this.height - 9) / 2 + 1;
         int color = this.active ? -1 : -8355712;
         gg.text(font, this.getMessage(), textX, textY, color, false);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class BackButton extends AbstractButton {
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
         Identifier tex = hovered ? QuestSettingsScreen.BACK_TAB_HOVER_TEX : QuestSettingsScreen.BACK_TAB_TEX;
         gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class ColorConfigControl {
      private final ConfigValue<String> config;
      private final String fallback;
      private String value;
      private QuestSettingsScreen.ConfigRow row;
      private EditBox field;
      private QuestSettingsScreen.ColorSwatchButton swatch;

      private ColorConfigControl(ConfigValue<String> config, String fallback) {
         this.config = config;
         this.fallback = fallback;
         this.value = fallback;
      }
   }

   private final class ColorSwatchButton extends AbstractButton {
      private final QuestSettingsScreen.ColorConfigControl control;

      private ColorSwatchButton(QuestSettingsScreen.ColorConfigControl control) {
         super(0, 0, 14, 14, Component.empty());
         this.control = control;
      }

      public void onPress(InputWithModifiers input) {
         QuestSettingsScreen.this.openColorPicker(this.control);
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         int color = QuestTextFormatting.opaque(Integer.parseInt(QuestSettingsScreen.this.normalizeThemeColor(this.control.value, this.control.fallback), 16));
         gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, -16777216);
         gg.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, color);
         if (this.isMouseOver(mouseX, mouseY)) {
            gg.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, -1);
            gg.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, -1);
            gg.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, -1);
            gg.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, -1);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private final class ConfigRow extends AbstractButton {
      private final String label;
      private final String subtitle;
      private final Supplier<String> value;
      private final Runnable onPress;
      private QuestSettingsScreen.ConfigTab group = QuestSettingsScreen.ConfigTab.ALL;
      private boolean serverOnly;

      private boolean matches(String query) {
         if (query != null && !query.isBlank()) {
            String searchable = (this.label + " " + this.subtitle).toLowerCase(Locale.ROOT);
            return searchable.contains(query);
         } else {
            return true;
         }
      }

      public ConfigRow(int x, int y, int w, String label, String subtitle, Supplier<String> value, Runnable onPress) {
         super(x, y, w, 20, Component.empty());
         this.label = label == null ? "" : label;
         this.subtitle = subtitle == null ? "" : subtitle;
         this.value = value;
         this.onPress = onPress;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
            QuestSettingsScreen.this.configDirty = true;
            if (this.serverOnly) {
               QuestSettingsScreen.this.serverConfigDirty = true;
            }

            QuestSettingsScreen.this.saveConfig(false);
            QuestSettingsScreen.this.applyConfigScrollLayout();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         gg.blit(
            RenderPipelines.GUI_TEXTURED, QuestSettingsScreen.ROW_TEX, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height
         );
         Font font = Minecraft.getInstance().font;
         String valueText = this.value == null ? "" : this.value.get();
         if (valueText == null) {
            valueText = "";
         }

         Boolean toggleState = this.toggleState(valueText);
         int labelX = this.getX() + 7;
         float valueScale = 0.72F;
         int valueW = toggleState == null ? (int)(font.width(valueText) * valueScale) : 20;
         int valueX = this.getX() + this.width - valueW - 5;
         String labelText = this.label;
         int maxLabelW = valueX - labelX + 9;
         if (maxLabelW > 0 && font.width(labelText) > maxLabelW) {
            int ellipsisW = font.width("...");
            int allowed = Math.max(0, maxLabelW - ellipsisW);
            labelText = font.plainSubstrByWidth(labelText, allowed) + "...";
         }

         this.drawScaledString(gg, labelText, 0.82F, labelX, this.getY() + 5, 16777215);
         if (toggleState == null) {
            this.drawScaledString(gg, valueText, valueScale, valueX, this.getY() + 7, 10537215);
         } else {
            Identifier texture = toggleState
               ? (hovered ? QuestSettingsScreen.TOGGLE_ON_HOVER_TEX : QuestSettingsScreen.TOGGLE_ON_TEX)
               : (hovered ? QuestSettingsScreen.TOGGLE_OFF_HOVER_TEX : QuestSettingsScreen.TOGGLE_OFF_TEX);
            int toggleY = this.getY() + (this.height - 11) / 2;
            gg.blit(RenderPipelines.GUI_TEXTURED, texture, valueX, toggleY, 0.0F, 0.0F, 20, 11, 20, 11);
         }

         if (hovered) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal(this.label));
            if (!this.subtitle.isBlank()) {
               tooltip.add(Component.literal(this.subtitle));
            }

            tooltip.add(
               Component.literal(QuestSettingsScreen.trs(this.serverOnly ? "scope.server" : "scope.client"))
                  .withStyle(style -> style.withColor(this.serverOnly ? 16777045 : 5636095))
            );
            QuestSettingsScreen.this.queueTooltip(tooltip, mouseX, mouseY);
         }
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

      private Boolean toggleState(String valueText) {
         if (valueText.equals(QuestSettingsScreen.trs("state.on")) || valueText.equals(QuestSettingsScreen.trs("state.enabled"))) {
            return true;
         } else {
            return !valueText.equals(QuestSettingsScreen.trs("state.off")) && !valueText.equals(QuestSettingsScreen.trs("state.disabled")) ? null : false;
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private enum ConfigScope {
      CLIENT,
      SERVER;
   }

   private final class ConfigScopeButton extends AbstractButton {
      private final QuestSettingsScreen.ConfigScope scope;
      private final Identifier icon;
      private final String tooltip;

      private ConfigScopeButton(QuestSettingsScreen.ConfigScope scope, Identifier icon, String tooltip) {
         super(0, 0, 32, 35, Component.empty());
         this.scope = scope;
         this.icon = icon;
         this.tooltip = tooltip;
      }

      public void onPress(InputWithModifiers input) {
         if (this.scope == QuestSettingsScreen.ConfigScope.CLIENT) {
            if (QuestSettingsScreen.this.showClientSettings && !QuestSettingsScreen.this.showServerSettings) {
               return;
            }

            QuestSettingsScreen.this.showClientSettings = !QuestSettingsScreen.this.showClientSettings;
         } else {
            if (QuestSettingsScreen.this.showServerSettings && !QuestSettingsScreen.this.showClientSettings) {
               return;
            }

            QuestSettingsScreen.this.showServerSettings = !QuestSettingsScreen.this.showServerSettings;
         }

         QuestSettingsScreen.this.configScrollY = 0.0F;
         QuestSettingsScreen.this.applyConfigScrollLayout();
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean selected = this.scope == QuestSettingsScreen.ConfigScope.CLIENT
            ? QuestSettingsScreen.this.showClientSettings
            : QuestSettingsScreen.this.showServerSettings;
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         Identifier texture = selected
            ? QuestSettingsScreen.SCOPE_TAB_SELECTED_TEX
            : (hovered ? QuestSettingsScreen.SCOPE_TAB_HOVER_TEX : QuestSettingsScreen.SCOPE_TAB_TEX);
         int textureHeight = selected ? 35 : 32;
         int textureY = this.getY() + this.getHeight() - textureHeight;
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, this.getX(), textureY, 0.0F, 0.0F, 32, textureHeight, 32, textureHeight);
         gg.blit(RenderPipelines.GUI_TEXTURED, this.icon, this.getX() + 11, this.getY() + 7 + (hovered ? 1 : 0), 0.0F, 0.0F, 9, 9, 9, 9);
         if (hovered) {
            QuestSettingsScreen.this.queueTooltip(List.of(Component.literal(this.tooltip)), mouseX, mouseY);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private enum ConfigTab {
      ALL("ui.boundless.settings.tab.all"),
      STYLE("ui.boundless.settings.tab.style"),
      COLORS("ui.boundless.settings.tab.colors"),
      UI("ui.boundless.settings.tab.ui"),
      FEATURES("ui.boundless.settings.tab.features");

      final String title;

      ConfigTab(String title) {
         this.title = title;
      }
   }

   private final class ConfigTabButton extends AbstractButton {
      private final QuestSettingsScreen.ConfigTab tab;
      private final Identifier icon;
      private final String tooltip;

      ConfigTabButton(QuestSettingsScreen.ConfigTab tab, Identifier icon, String tooltip) {
         super(0, 0, 35, 27, Component.empty());
         this.tab = tab;
         this.icon = icon;
         this.tooltip = tooltip == null ? "" : tooltip;
      }

      public void onPress(InputWithModifiers input) {
         if (QuestSettingsScreen.this.configTab != this.tab) {
            QuestSettingsScreen.this.configTab = this.tab;
            QuestSettingsScreen.this.configScrollY = 0.0F;
            QuestSettingsScreen.this.applyConfigScrollLayout();
         }
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean selected = QuestSettingsScreen.this.configTab == this.tab;
         int renderX = this.getX() + 1 - (selected ? 1 : 0);
         gg.blit(
            RenderPipelines.GUI_TEXTURED,
            selected ? QuestSettingsScreen.TAB_SELECTED_TEX : QuestSettingsScreen.TAB_TEX,
            renderX,
            this.getY(),
            0.0F,
            0.0F,
            35,
            27,
            35,
            27
         );
         gg.blit(RenderPipelines.GUI_TEXTURED, this.icon, renderX + 9, this.getY() + 5, 0.0F, 0.0F, 16, 16, 16, 16);
         if (this.isMouseOver(mouseX, mouseY)) {
            QuestSettingsScreen.this.queueTooltip(List.of(Component.literal(this.tooltip)), mouseX, mouseY);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class DebugButton extends AbstractButton {
      private DebugButton(int x, int y) {
         super(x, y, 10, 13, Component.empty());
      }

      public void onPress(InputWithModifiers input) {
         Config.DEV_MODE.set(!Config.devMode());
         Config.saveLater();
      }

      protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         Identifier texture = Config.devMode() ? QuestSettingsScreen.UNDEBUG_TEX : QuestSettingsScreen.DEBUG_TEX;
         graphics.blit(RenderPipelines.GUI_TEXTURED, texture, this.getX(), this.getY(), 0.0F, 0.0F, 10, 13, 10, 13);
         if (this.isMouseOver(mouseX, mouseY)) {
            QuestEditorTooltips.render(
               graphics,
               Minecraft.getInstance().font,
               Component.literal(Config.devMode() ? "Disable debug diagnostics" : "Enable quest, UI, and network diagnostics"),
               mouseX,
               mouseY - 12
            );
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private static final class HoldResetButton extends AbstractButton {
      private static final long HOLD_MS = 3000L;
      private final Supplier<Component> label;
      private final Runnable onComplete;
      private boolean holding;
      private long holdStartMs;
      private boolean completed;

      HoldResetButton(int x, int y, int w, int h, Supplier<Component> label, Runnable onComplete) {
         super(x, y, w, h, Component.empty());
         this.label = label;
         this.onComplete = onComplete;
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         if (this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
            this.holding = true;
            this.completed = false;
            this.holdStartMs = Util.getMillis();
            return true;
         } else {
            return false;
         }
      }

      public boolean mouseReleased(MouseButtonEvent event) {
         if (event.button() == 1) {
            this.holding = false;
            this.completed = false;
         }

         return super.mouseReleased(event);
      }

      public void onPress(InputWithModifiers input) {
      }

      protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         if (this.holding && (!this.isMouseOver(mouseX, mouseY) || !this.active || !this.visible)) {
            this.holding = false;
            this.completed = false;
         }

         float progress = 0.0F;
         if (this.holding) {
            progress = Math.min(1.0F, (float)(Util.getMillis() - this.holdStartMs) / 3000.0F);
            if (progress >= 1.0F && !this.completed) {
               this.completed = true;
               this.holding = false;
               if (this.onComplete != null) {
                  this.onComplete.run();
               }
            }
         }

         if (progress > 0.0F) {
            gg.fill(
               this.getX() + 2, this.getY() + this.height - 3, this.getX() + 2 + Math.round((this.width - 4) * progress), this.getY() + this.height - 1, -53200
            );
         }

         Component message = (Component)(this.label == null ? Component.empty() : this.label.get());
         String text = message.getString();
         Font font = Minecraft.getInstance().font;
         float scale = 0.72F;
         int textW = Math.round(font.width(text) * scale);
         int textX = this.getX() + (this.width - textW) / 2 - 5;
         int textY = this.getY() + (this.height - Math.round(9.0F * scale)) / 2;
         boolean hovered = this.active && this.isMouseOver(mouseX, mouseY);
         gg.pose().pushMatrix();
         gg.pose().scale(scale, scale);
         float inv = 1.0F / scale;
         gg.text(font, text, (int)(textX * inv), (int)(textY * inv), this.active ? -53200 : -8376272, false);
         gg.pose().popMatrix();
         if (hovered) {
            gg.setComponentTooltipForNextFrame(font, List.of(QuestSettingsScreen.tr("tooltip.hold_reset")), mouseX, mouseY);
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   private enum Page {
      MENU,
      CONFIG;
   }
}
