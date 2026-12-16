package net.revilodev.boundless.client.screen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.Blaze3D;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.BoundlessMod;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.BoundlessPermissions;
import net.revilodev.boundless.client.QuestPanelClient;
import net.revilodev.boundless.client.QuestPanelExpandButton;
import net.revilodev.boundless.client.editor.FtbQuestImporter;
import net.revilodev.boundless.client.editor.QuestEditorControls;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;
import net.revilodev.boundless.client.editor.QuestEditorEntryCodec;
import net.revilodev.boundless.client.editor.QuestEditorEntryRows;
import net.revilodev.boundless.client.editor.QuestEditorEntryTypes;
import net.revilodev.boundless.client.editor.QuestEditorItemIcons;
import net.revilodev.boundless.client.editor.QuestEditorItemPickerData;
import net.revilodev.boundless.client.editor.QuestEditorJsonBuilder;
import net.revilodev.boundless.client.editor.QuestEditorJsonFiles;
import net.revilodev.boundless.client.editor.QuestEditorModels;
import net.revilodev.boundless.client.editor.QuestEditorNaming;
import net.revilodev.boundless.client.editor.QuestEditorPackFiles;
import net.revilodev.boundless.client.editor.QuestEditorPopupMenus;
import net.revilodev.boundless.client.editor.QuestEditorQuestOrdering;
import net.revilodev.boundless.client.editor.QuestEditorRowControls;
import net.revilodev.boundless.client.editor.QuestEditorStateSignatures;
import net.revilodev.boundless.client.editor.QuestEditorSuggestionCaches;
import net.revilodev.boundless.client.editor.QuestEditorTreeWidget;
import net.revilodev.boundless.client.editor.QuestNativeDialogs;
import net.revilodev.boundless.client.editor.ScaledMultiLineEditBox;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestItemSpec;
import net.revilodev.boundless.quest.QuestPackStorage;

public abstract class QuestEditor extends Screen {
   protected static final List<String> QUEST_LANGUAGE_CODES = buildQuestLanguageCodes();
   protected static final Identifier PANEL_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/quest_panel.png");
   protected static final Identifier ROW_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget.png");
   protected static final Identifier DUPLICATE_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/duplicate_button.png");
   protected static final Identifier DUPLICATE_TEX_HOVER = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/sprites/editor/duplicate_button-hovered.png"
   );
   protected static final Identifier DELETE_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject.png");
   protected static final Identifier DELETE_ENABLED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject_hovered.png");
   protected static final Identifier MOVE_NODE_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/move.png");
   protected static final Identifier CONNECT_NODE_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/connect.png");
   protected static final Identifier DELETE_CONFIRM_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/are_you_sure_button.png");
   protected static final Identifier DELETE_CONFIRM_TEX_HOVER = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/sprites/editor/are_you_sure_button-hovered.png"
   );
   protected static final Identifier HEADER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/3-slice-header.png");
   protected static final Identifier UNSAVED_POPUP_BG_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/20x20-9-slice.png");
   protected static final Identifier UNSAVED_EXCLAMATION_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/icon/exclamation.png");
   protected static final Identifier FTB_IMPORT_WARNING_TEX = UNSAVED_EXCLAMATION_TEX;
   protected static final Identifier BUILTIN_PACK_ENABLED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_on.png");
   protected static final Identifier BUILTIN_PACK_DISABLED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/toggle_off.png");
   protected static final Identifier ORIGIN_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/origin.png");
   protected static final Identifier ORIGIN_HOVER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/origin-hover.png");
   protected static final Identifier CATEGORY_SCROLL_UP_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/arrow_up.png");
   protected static final Identifier CATEGORY_SCROLL_UP_HOVER_TEX = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/sprites/arrow_up-highlighted.png"
   );
   protected static final Identifier CATEGORY_SCROLL_DOWN_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/arrow_down.png");
   protected static final Identifier CATEGORY_SCROLL_DOWN_HOVER_TEX = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/sprites/arrow_down-highlighted.png"
   );
   protected static final int TOGGLE_SIZE = 20;
   protected static final int SMALL_BTN_SIZE = 20;
   protected static final int HEADER_ICON_SIZE = 10;
   protected static final int SMALL_BTN_GAP = 4;
   protected static final int TAB_W = 35;
   protected static final int TAB_H = 27;
   protected static final int TAB_GAP = 3;
   protected static final int CATEGORY_TAB_PAGE_SIZE = 4;
   protected static final int CATEGORY_SCROLL_SIZE = 16;
   protected static final int BACK_TAB_H = 17;
   protected static final int SIDE_TAB_X_OFFSET = 4;
   protected static final int BACK_TAB_X_OFFSET = 10;
   protected static final int BACK_TAB_BOTTOM_MARGIN = 6;
   protected static final int HEADER_TEX_W = 72;
   protected static final int HEADER_TEX_H = 10;
   protected static final int HEADER_SLICE = 3;
   protected static final int UNSAVED_POPUP_TEX_SIZE = 20;
   protected static final int UNSAVED_POPUP_SLICE = 5;
   protected static final int UNSAVED_EXCLAMATION_W = 4;
   protected static final int UNSAVED_EXCLAMATION_H = 11;
   protected static final int UNSAVED_EXCLAMATION_GAP = 4;
   protected static final int INLINE_FLAG_LABEL_H = 8;
   protected static final int BACKUP_ROW_H = 18;
   protected static final int BACKUP_ROW_GAP = 2;
   protected static final DateTimeFormatter BACKUP_DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT);
   protected static final int PANEL_W = 147;
   protected static final int PANEL_H = 166;
   protected static final int BOTTOM_BAR_H = 24;
   protected static final int FIELD_LABEL_GAP = 2;
   protected static final int FIELD_ROW_GAP = 6;
   protected static final int BOX_H = 20;
   protected static final int BOX_H_TALL = 30;
   protected static final float INPUT_TEXT_SCALE = 0.5F;
   protected static final int FORMAT_BAR_GAP = 3;
   protected static final int FORMAT_BAR_H = 9;
   protected static final int FORMAT_BTN_GAP = 1;
   protected static final int DEP_LOCK_SIZE = 13;
   protected static final int DEP_LOCK_GAP = 2;
   protected static final int DEP_ENTRY_ICON_SPACE = 12;
   protected static final float DEP_ENTRY_ICON_SCALE = 0.625F;
   protected static final Identifier IMPORT_PACK_BUTTON_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/import-button.png");
   protected static final Identifier IMPORT_PACK_BUTTON_TEX_HOVER = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/sprites/editor/import-button-hovered.png"
   );
   protected static final Identifier PLUS_BUTTON_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/plus_button.png");
   protected static final Identifier PLUS_BUTTON_HOVER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/plus_button-hovered.png");
   protected static final Identifier PACK_ACTION_NEEDED_TEX = Identifier.fromNamespaceAndPath(
      "boundless", "textures/gui/sprites/editor/quest_widget-action-needed.png"
   );
   protected static final Identifier PACK_CHANGED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget_completed.png");
   protected static final int DEFAULT_INPUT_TEXT_COLOR = -2039584;
   protected static final int DROPDOWN_INPUT_TEXT_COLOR = -1;
   protected static final int INVALID_INPUT_TEXT_COLOR = -49088;
   protected static final int ID_SUGGESTION_MAX = 5000;
   protected static final int ID_SUGGESTION_VISIBLE_ROWS = 6;
   protected static final int ID_SUGGESTION_ROW_H = 8;
   protected static final long DELETE_HOLD_MS = 2000L;
   protected static final int ENTRY_ROW_H = 14;
   protected static final int ENTRY_ROW_GAP = 2;
   protected static final float ENTRY_INPUT_TEXT_SCALE = 0.5F;
   protected static final int ENTRY_REMOVE_BTN_W = 10;
   protected static final int ENTRY_TYPE_BTN_W = 24;
   protected static final int ENTRY_ITEM_PICK_BTN_W = 12;
   protected static final int ENTRY_COUNT_BTN_W = 12;
   protected static final float ENTRY_COUNT_TEXT_SCALE = 0.55F;
   protected static final int ITEM_PICKER_COLS = 9;
   protected static final int ITEM_PICKER_ROWS = 4;
   protected static final int ITEM_PICKER_CELL = 18;
   protected static final int ITEM_PICKER_W = 172;
   protected static final int ITEM_PICKER_H = 112;
   protected static final int ITEM_PICKER_GRID_X = 5;
   protected static final int ITEM_PICKER_GRID_Y = 19;
   protected static final int ITEM_PICKER_GRID_RIGHT = 163;
   protected static final int ITEM_PICKER_GRID_BOTTOM = 95;
   protected static final int ITEM_PICKER_SEARCH_W = 146;
   protected static final int ITEM_PICKER_SEARCH_H = 12;
   protected static final int ITEM_PICKER_CLOSE_SIZE = 13;
   protected static final float ENTRY_TYPE_TEXT_SCALE = 0.45F;
   protected static final String ENTRY_CREATE_PACK = "__create_pack__";
   protected static final String ENTRY_BUILTIN_PACK = "__builtin_pack__";
   protected static final String ENTRY_NEW = "__new__";
   protected static final String ENTRY_CATEGORIES = "__categories__";
   protected static final String ENTRY_SUBCATEGORIES = "__subcategories__";
   protected static final String ENTRY_QUESTS = "__quests__";
   protected static final long PENDING_INIT_TTL_MS = 15000L;
   protected static QuestEditorModels.ScreenState pendingInitState;
   protected static long pendingInitUntil = 0L;
   protected final Screen parent;
   protected boolean returnToParentOnBack;
   protected String initialQuestId = "";
   protected final Gson gson = new GsonBuilder().setPrettyPrinting().create();
   protected final QuestEditorSuggestionCaches suggestionCaches = new QuestEditorSuggestionCaches();
   protected int leftX;
   protected int rightX;
   protected int topY;
   protected int pxLeft;
   protected int pxRight;
   protected int py;
   protected int pw;
   protected int leftPw;
   protected int ph;
   protected int listH;
   protected int panelWidth = 147;
   protected int editorPanelWidth = 147;
   protected int panelHeight = 166;
   protected boolean treePanelExpanded;
   protected QuestEditorControls.BackButton backButton;
   protected EditBox questSearchBox;
   protected Button createPackButton;
   protected QuestEditorControls.IconButton createEntryButton;
   protected QuestEditorScreen.TreeToolButton treeMoveButton;
   protected QuestEditorScreen.TreeToolButton treeDeleteButton;
   protected QuestEditorScreen.TreeToolButton treeConnectorButton;
   protected QuestPanelExpandButton treeExpandButton;
   protected QuestEditorControls.IconButton importQuestPackButton;
   protected QuestEditorRowControls.EditorTabButton categoriesTabButton;
   protected QuestEditorRowControls.EditorTabButton subCategoriesTabButton;
   protected QuestEditorRowControls.EditorTabButton questsTabButton;
   protected QuestEditorModels.Mode mode = QuestEditorModels.Mode.PACK_LIST;
   protected QuestEditorModels.EditorType editorType = QuestEditorModels.EditorType.NONE;
   protected QuestEditorModels.QuestPack currentPack;
   protected String selectedEntryId = "";
   protected QuestEditorControls.EditorListWidget leftList;
   protected QuestEditorTreeWidget questTree;
   protected QuestEditorTreeWidget.Tool treeTool = QuestEditorTreeWidget.Tool.NONE;
   protected final List<QuestEditorScreen.CategoryWorkspaceTab> categoryWorkspaceTabs = new ArrayList<>();
   protected QuestEditorScreen.CategoryScrollButton categoryWorkspaceUpButton;
   protected QuestEditorScreen.CategoryScrollButton categoryWorkspaceDownButton;
   protected int categoryWorkspaceFirstVisibleIndex;
   protected String treeCategoryId = "";
   protected QuestEditorControls.ActionButton saveButton;
   protected Button exportPackButton;
   protected QuestEditorControls.IconButton duplicateButton;
   protected QuestEditorControls.IconButton deleteQuestButton;
   protected QuestEditorScreen.ScaledIconButton originButton;
   protected List<QuestPackStorage.Snapshot> packBackups = List.of();
   protected final List<QuestEditor.BackupRowHitbox> backupRowHitboxes = new ArrayList<>();
   protected float editorScroll = 0.0F;
   protected String statusMessage = "";
   protected int statusColor = -6250336;
   protected boolean deleteConfirmArmed = false;
   protected boolean deleteHoldActive = false;
   protected long deleteHoldStartMs = 0L;
   protected QuestEditorModels.ScreenState pendingState;
   protected final List<QuestEditorModels.FormField> activeFields = new ArrayList<>();
   protected final List<QuestEditorModels.FormField> allFields = new ArrayList<>();
   protected EditBox packNameBox;
   protected EditBox packNamespaceBox;
   protected EditBox packIconPathBox;
   protected ScaledMultiLineEditBox packDescriptionBox;
   protected QuestEditorScreen.FtbImportSection ftbImportSection;
   protected boolean ftbImportRunning;
   protected EditBox catIdBox;
   protected EditBox catNameBox;
   protected EditBox catIconBox;
   protected EditBox catBackgroundBox;
   protected Button catBackgroundModeButton;
   protected Button catBackgroundAssetButton;
   protected QuestEditorScreen.CategoryBackgroundMode catBackgroundMode = QuestEditorScreen.CategoryBackgroundMode.TILEABLE;
   protected QuestEditorControls.ToggleButton catBackgroundDarkeningToggle;
   protected QuestEditorScreen.BackgroundScaleSlider catBackgroundScaleSlider;
   protected QuestEditorScreen.BackgroundOpacitySlider catBackgroundOpacitySlider;
   protected String observedCategoryBackgroundState = "";
   protected String persistedCategoryBackgroundState = "";
   protected long categoryBackgroundSaveAt;
   protected EditBox catDependencyBox;
   protected QuestEditorControls.ToggleButton catAutoCompleteToggle;
   protected QuestEditorScreen.CategoryLayoutSelector catLayoutSelector;
   protected QuestEditorScreen.CategorySubCategorySection categorySubCategorySection;
   protected EditBox subIdBox;
   protected EditBox subCategoryBox;
   protected EditBox subNameBox;
   protected EditBox subIconBox;
   protected QuestEditorControls.ToggleButton subDefaultOpenToggle;
   protected EditBox questIdBox;
   protected EditBox questNameBox;
   protected QuestEditorScreen.LanguageToggleButton questNameLanguageButton;
   protected EditBox questIconBox;
   protected ScaledMultiLineEditBox questDescriptionBox;
   protected QuestEditorScreen.LanguageToggleButton questDescriptionLanguageButton;
   protected final List<QuestEditorScreen.TranslationRow> questNameTranslationRows = new ArrayList<>();
   protected final List<QuestEditorScreen.TranslationRow> questDescriptionTranslationRows = new ArrayList<>();
   protected boolean questNameTranslationsOpen;
   protected boolean questDescriptionTranslationsOpen;
   protected boolean syncingTranslationRows;
   protected QuestEditorScreen.MediaSelector questMediaSelector;
   protected EditBox stickerIconPickerTarget;
   protected int pendingStickerIconX;
   protected int pendingStickerIconY;
   protected EditBox questCategoryBox;
   protected EditBox questSubCategoryBox;
   protected ScaledMultiLineEditBox questDependenciesBox;
   protected QuestEditorControls.LockToggleButton questDependencyLockToggle;
   protected QuestEditorControls.ToggleButton questOptionalToggle;
   protected QuestEditorControls.ToggleButton questRepeatableToggle;
   protected QuestEditorControls.ToggleButton questAutoCompleteToggle;
   protected QuestEditorControls.ToggleButton questHiddenUnderDependencyToggle;
   protected QuestEditorScreen.TreeBackgroundSelector questTreeBackgroundSelector;
   protected int questTreeX = -1;
   protected int questTreeY = -1;
   protected String questIncompatibleDependencies = "";
   protected boolean questTreeOrigin;
   protected ScaledMultiLineEditBox questCompletionBox;
   protected ScaledMultiLineEditBox questRewardBox;
   protected final List<ScaledMultiLineEditBox> dependencyEntryBoxes = new ArrayList<>();
   protected final List<ScaledMultiLineEditBox> completionEntryBoxes = new ArrayList<>();
   protected final List<ScaledMultiLineEditBox> rewardEntryBoxes = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryRemoveButton> dependencyEntryRemoveButtons = new ArrayList<>();
   protected final List<QuestEditorControls.LockToggleButton> dependencyEntryLockButtons = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryRemoveButton> completionEntryRemoveButtons = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryRemoveButton> rewardEntryRemoveButtons = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryTypeButton> completionEntryTypeButtons = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryTypeButton> rewardEntryTypeButtons = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryItemPickerButton> completionEntryItemPickerButtons = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryItemPickerButton> rewardEntryItemPickerButtons = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryCountBox> completionEntryCountBoxes = new ArrayList<>();
   protected final List<QuestEditorRowControls.EntryCountBox> rewardEntryCountBoxes = new ArrayList<>();
   protected final Map<ScaledMultiLineEditBox, String> entryTypeByBox = new HashMap<>();
   protected final Map<ScaledMultiLineEditBox, String> selectedItemIdByBox = new HashMap<>();
   protected final Map<ScaledMultiLineEditBox, List<String>> selectedItemIdsByBox = new HashMap<>();
   protected final Map<ScaledMultiLineEditBox, String> selectedItemComponentsByBox = new HashMap<>();
   protected final Map<ScaledMultiLineEditBox, Integer> entryCountByBox = new HashMap<>();
   protected boolean syncingEntryRows = false;
   protected boolean entryRowsDirty = false;
   protected final List<QuestEditorControls.TextInsertButton> descriptionFormatButtons = new ArrayList<>();
   protected String questOrderToken = "";
   protected Path editingPath;
   protected String loadedQuestType = "";
   protected List<String> questImportWarnings = List.of();
   protected final Set<String> categoryIdCache = new HashSet<>();
   protected final Set<String> subCategoryIdCache = new HashSet<>();
   protected final Set<String> questIdCache = new HashSet<>();
   protected final Map<String, Integer> questIdCountCache = new HashMap<>();
   protected final Map<String, Set<Path>> questPathsByIdCache = new HashMap<>();
   protected boolean localQuestIdCacheReady;
   protected Path idCachePackRoot;
   protected final Map<String, String> questIconByIdCache = new HashMap<>();
   protected final List<String> categorySuggestionCache = new ArrayList<>();
   protected final List<String> subCategorySuggestionCache = new ArrayList<>();
   protected final List<String> questSuggestionCache = new ArrayList<>();
   protected final List<String> questPackDependencySuggestionCache = new ArrayList<>();
   protected final Map<String, List<String>> subCategoryByCategorySuggestion = new HashMap<>();
   protected final Map<String, QuestEditorModels.QuestPack> stagedPacks = new LinkedHashMap<>();
   protected final Set<String> stagedDeletedPackNames = new LinkedHashSet<>();
   protected final Set<String> collapsedQuestCategories = new HashSet<>();
   protected final Set<String> collapsedQuestSubCategories = new HashSet<>();
   protected static final Map<String, Set<String>> QUEST_CATEGORY_COLLAPSE_STATES = new HashMap<>();
   protected static final Map<String, Set<String>> QUEST_SUBCATEGORY_COLLAPSE_STATES = new HashMap<>();
   protected QuestEditorModels.QuestListIndex questListIndexCache;
   protected Path questListIndexPackRoot;
   protected Path categoryDataCachePackRoot;
   protected List<QuestEditorModels.NamedEntry> categoryEntryCache = List.of();
   protected final Map<String, QuestEditorModels.CategoryData> categoryDataCache = new HashMap<>();
   protected final List<String> activeIdSuggestions = new ArrayList<>();
   protected EditBox idSuggestionField;
   protected ScaledMultiLineEditBox idSuggestionMultiLineField;
   protected int idSuggestionScroll = 0;
   protected Object lastIdSuggestionSource;
   protected String lastIdSuggestionPrefix = "";
   protected boolean emojiPickerOpen;
   protected int emojiPickerPage;
   protected static final Identifier EMOJI_BUTTON_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/icon/emoji/emojis.png");
   protected static final Identifier EMOJI_GUI_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/emoji-gui.png");
   protected static final int EMOJI_PICKER_COLS = 4;
   protected static final int EMOJI_PICKER_ROWS = 5;
   protected boolean idSuggestionsDirty = true;
   protected boolean suppressIdSuggestions = false;
   protected boolean suppressIdSanitizer = false;
   protected boolean closingEditor = false;
   protected String savedEditorState;
   protected String pendingDiscardEntryId = "";
   protected QuestEditorModels.Mode pendingDiscardMode;
   protected QuestEditorModels.EditorEntry pendingDiscardEntry;
   protected boolean pendingEditorExit;
   protected boolean pendingBackNavigation;
   protected Runnable pendingTreeDeleteAction;
   protected String pendingTreeDeleteMessage = "";
   protected static final Map<String, QuestEditor.QuestCategorySelection> LAST_QUEST_CATEGORY_SELECTIONS = new HashMap<>();
   protected String questSearchQuery = "";
   protected String categorySearchQuery = "";
   protected String subCategorySearchQuery = "";
   protected boolean updatingListSearchBox;
   protected final QuestEditorPopupMenus popupMenus = new QuestEditorPopupMenus();
   protected QuestEditorScreen.TranslationRow openTranslationLanguageRow;
   protected ScaledMultiLineEditBox openDependencyDropdownRow;
   protected QuestEditorModels.EntryRowKind itemPickerKind;
   protected int itemPickerRow = -1;
   protected EditBox itemPickerIconTarget;
   protected QuestEditorModels.ItemPickerTab itemPickerTab = QuestEditorModels.ItemPickerTab.CREATIVE;
   protected QuestEditorModels.ValidationSnapshot validationSnapshot;
   protected final QuestEditorItemPickerData itemPickerData = new QuestEditorItemPickerData();
   protected QuestEditorModels.PickerMode pickerMode = QuestEditorModels.PickerMode.ITEMS;
   protected int itemPickerPage = 0;
   protected EditBox itemPickerSearchBox;
   protected boolean itemPickerMultiSelect = false;
   protected final LinkedHashSet<String> itemPickerPendingSelection = new LinkedHashSet<>();
   protected final LinkedHashSet<String> itemPickerOriginalSelection = new LinkedHashSet<>();
   protected String itemPickerSearchQuery = "";
   protected List<Component> pendingEditorTooltip = List.of();
   protected int pendingEditorTooltipX;
   protected int pendingEditorTooltipY;
   protected float uiScale = 1.0F;

   protected QuestEditor(Screen parent) {
      super(tr("title"));
      this.parent = parent;
      this.returnToParentOnBack = false;
   }

   protected QuestEditor(Screen parent, QuestData.Quest quest) {
      this(parent);
      this.initialQuestId = quest == null ? "" : this.safe(quest.id);
      this.returnToParentOnBack = true;
   }

   protected void init() {
      Minecraft minecraft = Minecraft.getInstance();
      if (!BoundlessPermissions.canManageQuests()) {
         minecraft.gui.setScreen(this.parent);
      } else {
         this.uiScale = 1.0F;
         this.width = Math.max(1, Math.round(this.width / this.uiScale));
         this.height = Math.max(1, Math.round(this.height / this.uiScale));
         this.closeTransientMenus();
         int availableWidth = Math.max(202, this.width - 35 - 12);
         this.editorPanelWidth = Math.min(147, Math.max(100, availableWidth / 2));
         int maxTreePanelWidth = Math.max(100, availableWidth - this.editorPanelWidth - 2);
         if (!Config.expandTreeToggle()) {
            this.treePanelExpanded = false;
         }

         this.panelWidth = Math.min(this.treePanelExpanded ? 220 : 147, maxTreePanelWidth);
         this.panelHeight = Math.min(166, Math.max(120, this.height - 26));
         int sideTabSpace = 31;
         int fullLayoutWidth = sideTabSpace + this.panelWidth + 2 + this.editorPanelWidth;
         this.leftX = Math.max(sideTabSpace + 2, (this.width - fullLayoutWidth) / 2 + sideTabSpace);
         this.rightX = this.leftX + this.panelWidth + 2;
         this.topY = this.height / 2 - this.panelHeight / 2;
         this.pxLeft = this.leftX + 10;
         this.pxRight = this.rightX + 10;
         this.py = this.topY + 10;
         this.leftPw = this.panelWidth - 20;
         this.pw = this.editorPanelWidth - 20;
         int interiorH = this.panelHeight - 20;
         this.listH = interiorH - 24;
         this.ph = this.listH;
         this.leftList = new QuestEditorControls.EditorListWidget(
            this.pxLeft,
            this.py,
            this.leftPw,
            this.listH,
            this::handleLeftClick,
            this::handleLeftAction,
            this::handleLeftSecondaryClick,
            this::handleEntryMoveAction,
            this::openCurrentCategorySettings,
            QuestEditorItemIcons::iconStackFromId
         );
         this.addRenderableWidget(this.leftList);
         this.questTree = new QuestEditorTreeWidget(
            this.pxLeft,
            this.py,
            this.leftPw,
            this.listH,
            this::openTreeQuest,
            this::placeTreeQuest,
            this::saveTreePosition,
            this::requestDeleteTreeNode,
            this::requestTreeDependencyChange,
            this::toggleTreeIncompatibility,
            this::saveTreeStickers,
            this::requestStickerIcon,
            this::requestStickerTextEdit
         );
         this.questTree.visible = false;
         this.questTree.active = false;
         this.addRenderableWidget(this.questTree);
         this.initFormFields();
         this.stickerIconPickerTarget = new EditBox(this.font, 0, 0, 1, 1, Component.empty());
         int barY = this.py + this.ph + 2;
         int saveX = this.pxRight + this.pw - 68;
         this.saveButton = new QuestEditorControls.ActionButton(saveX, barY, 68, 20, tr("save"), this::saveCurrent);
         this.addRenderableWidget(this.saveButton);
         this.exportPackButton = Button.builder(tr("export"), button -> this.exportCurrentPack()).bounds(saveX - 70, barY, 68, 20).build();
         this.exportPackButton.visible = false;
         this.exportPackButton.active = false;
         this.addRenderableWidget(this.exportPackButton);
         int deleteQuestX = saveX - 4 - 20;
         int duplicateX = deleteQuestX - 4 - 20;
         this.duplicateButton = new QuestEditorControls.IconButton(duplicateX, barY, 20, DUPLICATE_TEX, DUPLICATE_TEX_HOVER, this::duplicateCurrent);
         this.deleteQuestButton = new QuestEditorControls.IconButton(
            deleteQuestX, barY, 20, DELETE_TEX, DELETE_CONFIRM_TEX_HOVER, this::handleDeleteButtonPress
         );
         this.addRenderableWidget(this.duplicateButton);
         this.addRenderableWidget(this.deleteQuestButton);
         this.backButton = new QuestEditorControls.BackButton(this.leftX - 35 + 10, this.topY + this.panelHeight - 17 - 6, this::goBack);
         this.addRenderableWidget(this.backButton);
         this.createPackButton = Button.builder(tr("create_new"), button -> this.openPackCreate())
            .bounds(this.pxLeft + 2, barY, this.leftPw - 20 - 4 - 4, 20)
            .build();
         this.addRenderableWidget(this.createPackButton);
         this.createEntryButton = new QuestEditorControls.IconButton(
            this.pxLeft + 2, barY, 20, PLUS_BUTTON_TEX, PLUS_BUTTON_HOVER_TEX, this::requestCreateEntryForCurrentMode
         );
         this.createEntryButton.visible = false;
         this.createEntryButton.active = false;
         this.addRenderableWidget(this.createEntryButton);
         this.treeMoveButton = new QuestEditorScreen.TreeToolButton(QuestEditorTreeWidget.Tool.MOVE, this::toggleTreeMoveMode, 20, MOVE_NODE_TEX, MOVE_NODE_TEX);
         this.treeMoveButton.visible = false;
         this.treeMoveButton.active = false;
         this.addRenderableWidget(this.treeMoveButton);
         this.treeDeleteButton = new QuestEditorScreen.TreeToolButton(
            QuestEditorTreeWidget.Tool.DELETE, this::toggleTreeDeleteMode, 20, DELETE_TEX, DELETE_ENABLED_TEX
         );
         this.treeDeleteButton.visible = false;
         this.treeDeleteButton.active = false;
         this.addRenderableWidget(this.treeDeleteButton);
         this.treeConnectorButton = new QuestEditorScreen.TreeToolButton(
            QuestEditorTreeWidget.Tool.CONNECT, this::toggleTreeConnectorMode, 20, CONNECT_NODE_TEX, CONNECT_NODE_TEX
         );
         this.treeConnectorButton.visible = false;
         this.treeConnectorButton.active = false;
         this.addRenderableWidget(this.treeConnectorButton);
         this.treeExpandButton = new QuestPanelExpandButton(0, 0, () -> this.treePanelExpanded, () -> {
            this.treePanelExpanded = !this.treePanelExpanded;
            this.resize(Math.round(this.width * this.uiScale), Math.round(this.height * this.uiScale));
         });
         this.treeExpandButton.visible = false;
         this.treeExpandButton.active = false;
         this.addRenderableWidget(this.treeExpandButton);
         this.originButton = new QuestEditorScreen.ScaledIconButton(
            this.pxRight + this.pw - 10, this.py, 10, ORIGIN_TEX, ORIGIN_HOVER_TEX, this::makeCurrentQuestOrigin
         );
         this.originButton.visible = false;
         this.originButton.active = false;
         this.addRenderableWidget(this.originButton);
         this.setTreeTool(this.treeTool);
         this.importQuestPackButton = new QuestEditorControls.IconButton(
            this.createPackButton.getX() + this.createPackButton.getWidth() + 2,
            barY,
            20,
            IMPORT_PACK_BUTTON_TEX,
            IMPORT_PACK_BUTTON_TEX_HOVER,
            this::openImportQuestPackDirectory
         );
         this.addRenderableWidget(this.importQuestPackButton);
         this.questSearchBox = new EditBox(this.font, this.pxLeft + 2, barY, this.leftPw - 4, 20, tr("search"));
         this.questSearchBox.setMaxLength(128);
         this.questSearchBox.setHint(tr("search"));
         this.questSearchBox.setValue(this.searchQueryForMode());
         this.questSearchBox.setResponder(value -> {
            if (!this.updatingListSearchBox) {
               this.setSearchQueryForMode(this.safe(value));
               if (this.isListSearchMode()) {
                  this.refreshLeftList();
               }
            }
         });
         this.questSearchBox.visible = false;
         this.questSearchBox.active = false;
         this.addRenderableWidget(this.questSearchBox);
         if (this.pendingState != null) {
            QuestEditorModels.ScreenState state = this.pendingState;
            this.pendingState = null;
            this.restoreState(state);
         } else {
            QuestEditorModels.ScreenState initState = takePendingInitState();
            if (initState != null) {
               this.restoreState(initState);
            } else if (this.initialQuestId.isBlank() || !this.openInitialQuest()) {
               this.setMode(QuestEditorModels.Mode.PACK_LIST);
            }
         }
      }
   }

   protected boolean openInitialQuest() {
      String questId = this.initialQuestId;
      this.initialQuestId = "";

      for (QuestEditorModels.QuestPack pack : QuestEditorPackFiles.listPacks()) {
         QuestEditorModels.QuestListIndex index = QuestEditorQuestOrdering.buildQuestListIndex(pack);
         QuestEditorModels.QuestEntryData data = index.questDataByEntryId.get(questId);
         if (data != null) {
            this.currentPack = pack;
            this.questListIndexCache = index;
            this.questListIndexPackRoot = pack.root;
            this.selectedEntryId = questId;
            this.treeCategoryId = this.safe(data.category).trim();
            this.setMode(QuestEditorModels.Mode.QUEST_LIST);
            this.showQuestEditor(data, data.path);
            if (this.leftList != null) {
               this.leftList.setSelectedId(questId);
            }

            return true;
         }
      }

      return false;
   }

   protected void initFormFields() {
      this.packNameBox = this.createBox(trs("field.pack_name"), 20);
      this.packNamespaceBox = this.createBox(trs("field.namespace"), 20);
      this.packIconPathBox = this.createIconPickerBox(trs("field.pack_icon_path"));
      this.packDescriptionBox = this.makeMultiBox(trs("field.pack_description"), 30, false);
      this.ftbImportSection = new QuestEditorScreen.FtbImportSection(this.font, this::selectFtbQuestImportFolder, () -> this.ftbImportRunning);
      this.addRenderableWidget(this.ftbImportSection);
      this.catIdBox = this.createBox(trs("field.category_id"), 20);
      this.catNameBox = this.makeTitleBox(trs("field.category_name"));
      this.catIconBox = this.createIconPickerBox(trs("field.category_icon"));
      this.catBackgroundBox = this.createIconPickerBox(trs("field.category_background"));
      this.catBackgroundModeButton = Button.builder(Component.empty(), button -> this.cycleCategoryBackgroundMode()).bounds(0, 0, 40, 20).build();
      this.catBackgroundModeButton.visible = false;
      this.catBackgroundModeButton.active = false;
      this.addRenderableWidget(this.catBackgroundModeButton);
      this.catBackgroundAssetButton = Button.builder(tr("browse"), button -> this.openCategoryBackgroundPicker()).bounds(0, 0, 38, 20).build();
      this.catBackgroundAssetButton.visible = false;
      this.catBackgroundAssetButton.active = false;
      this.addRenderableWidget(this.catBackgroundAssetButton);
      this.catBackgroundDarkeningToggle = this.createToggle(false);
      this.catBackgroundScaleSlider = new QuestEditorScreen.BackgroundScaleSlider(0, 0, 100, 20, 0.5F, () -> this.queueCategoryBackgroundAutosave(false));
      this.addRenderableWidget(this.catBackgroundScaleSlider);
      this.catBackgroundOpacitySlider = new QuestEditorScreen.BackgroundOpacitySlider(0, 0, 100, 20, 0.45F, () -> this.queueCategoryBackgroundAutosave(false));
      this.addRenderableWidget(this.catBackgroundOpacitySlider);
      this.catDependencyBox = this.createBox(trs("field.unlock_quest"), 20);
      this.catAutoCompleteToggle = this.createToggle(false);
      this.catLayoutSelector = new QuestEditorScreen.CategoryLayoutSelector(this.font, this::applyCategoryEditorFields);
      this.catLayoutSelector.visible = false;
      this.catLayoutSelector.active = false;
      this.addRenderableWidget(this.catLayoutSelector);
      this.categorySubCategorySection = new QuestEditorScreen.CategorySubCategorySection(
         this.font, this::saveCategorySubCategory, this::deleteCategorySubCategory, this::moveCategorySubCategory
      );
      this.categorySubCategorySection.visible = false;
      this.categorySubCategorySection.active = false;
      this.addRenderableWidget(this.categorySubCategorySection);
      this.subIdBox = this.createBox(trs("field.subcategory_id"), 20);
      this.subCategoryBox = this.createBox(trs("field.parent_category_id"), 20);
      this.subNameBox = this.makeTitleBox(trs("field.subcategory_name"));
      this.subIconBox = this.createIconPickerBox(trs("field.subcategory_icon"));
      this.subDefaultOpenToggle = this.createToggle(false);
      this.questIdBox = this.createBox(trs("field.quest_id"), 20);
      this.questNameBox = this.createBox(trs("field.quest_name"), 20);
      this.questNameLanguageButton = (QuestEditorScreen.LanguageToggleButton)this.addRenderableWidget(this.createLanguageToggleButton(false));
      this.questIconBox = this.createIconPickerBox(trs("field.quest_icon"));
      this.questDescriptionBox = this.makeMultiBox(trs("field.quest_description"), 30, true);
      this.questDescriptionLanguageButton = (QuestEditorScreen.LanguageToggleButton)this.addRenderableWidget(this.createLanguageToggleButton(true));
      this.questMediaSelector = new QuestEditorScreen.MediaSelector(this.font, this::selectQuestMediaFile, this::markCurrentEditorUnsaved);
      this.addRenderableWidget(this.questMediaSelector);
      this.questCategoryBox = this.createBox(trs("field.quest_category"), 20);
      this.questSubCategoryBox = this.createBox(trs("field.quest_subcategory"), 20);
      this.questDependenciesBox = this.makeMultiBox(trs("field.dependencies"), 30, false);
      this.questDependencyLockToggle = this.makeDepLock(false);
      this.questOptionalToggle = this.createToggle(false);
      this.questRepeatableToggle = this.createToggle(false);
      this.questAutoCompleteToggle = this.createToggle(false);
      this.questHiddenUnderDependencyToggle = this.createToggle(false);
      this.questTreeBackgroundSelector = new QuestEditorScreen.TreeBackgroundSelector(this::hasUnsavedEditorChanges, this::autosaveTreeBackground);
      this.addRenderableWidget(this.questTreeBackgroundSelector);
      this.questCompletionBox = this.makeMultiBox(trs("field.completion_entries"), 30, false);
      this.questRewardBox = this.makeMultiBox(trs("field.reward_entries"), 30, false);
      this.initEntryRowBoxes();
      this.initFormatBtns();
      this.attachPackNameSanitizer(this.packNameBox);
      this.attachIdSanitizer(this.packNamespaceBox, false);
      this.attachIdSanitizer(this.packIconPathBox, false);
      this.attachIdSanitizer(this.catIdBox, false);
      this.attachIdSanitizer(this.catDependencyBox, false);
      this.attachIdSanitizer(this.subIdBox, false);
      this.subCategoryBox.setEditable(false);
      this.attachIdSanitizer(this.questIdBox, false);
      this.questCategoryBox.setEditable(false);
      this.questSubCategoryBox.setEditable(false);
      this.applyDropdownTextColor(this.subCategoryBox, false);
      this.applyDropdownTextColor(this.questCategoryBox, false);
      this.applyDropdownTextColor(this.questSubCategoryBox, false);
   }

   protected void initFormatBtns() {
      this.descriptionFormatButtons.clear();
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "__emoji__", -11908534, 12));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("<", "__undo__", -11908534, 9, 0.75F));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton(">", "__redo__", -11908534, 9, 0.75F));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("X", "/x", -11908534, 9, 0.75F));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/r", -43691, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/g", -11141291, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/b", -11184641, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/w", -11141121, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/y", -171, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/o", -22016, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/a", -5592406, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("", "/p", -5614081, 8));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("B", "/l", -11184811, 9, 0.75F));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("I", "/i", -11184811, 9, 0.75F));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("E", "/e", -11184811, 9, 0.75F));
      this.descriptionFormatButtons.add(this.createDescriptionInsertButton("H", "/h", -8947917, 9, 0.75F));
   }

   protected QuestEditorControls.TextInsertButton createDescriptionInsertButton(String label, String insertText, int fillColor, int width) {
      return this.createDescriptionInsertButton(label, insertText, fillColor, width, 1.0F);
   }

   protected QuestEditorControls.TextInsertButton createDescriptionInsertButton(String label, String insertText, int fillColor, int width, float textScale) {
      QuestEditorControls.TextInsertButton button = new QuestEditorControls.TextInsertButton(
         0, 0, width, label, insertText, fillColor, textScale, this::applyDescriptionFormat
      );
      button.visible = false;
      button.active = false;
      this.addRenderableWidget(button);
      return button;
   }

   protected EditBox createBox(String hint, int height) {
      EditBox box = new EditBox(this.font, 0, 0, this.pw - 4, height, Component.literal(hint));
      box.setMaxLength(1024);
      box.visible = false;
      box.active = false;
      this.addRenderableWidget(box);
      return box;
   }

   protected EditBox makeTitleBox(String hint) {
      EditBox box = new EditBox(this.font, 0, 0, this.pw - 4, 20, Component.literal(hint));
      box.setMaxLength(128);
      box.visible = false;
      box.active = false;
      this.addRenderableWidget(box);
      return box;
   }

   protected EditBox createIconPickerBox(String hint) {
      EditBox box = new QuestEditorRowControls.IconPickerBox(this.font, Component.literal(hint));
      box.setMaxLength(1024);
      box.visible = false;
      box.active = false;
      this.addRenderableWidget(box);
      return box;
   }

   protected ScaledMultiLineEditBox makeMultiBox(String hint, int height) {
      return this.makeMultiBox(hint, height, false);
   }

   protected ScaledMultiLineEditBox makeMultiBox(String hint, int height, boolean allowColorFormatting) {
      ScaledMultiLineEditBox box = new ScaledMultiLineEditBox(
         this.font, 0, 0, this.pw - 4, height, Component.literal(hint), Component.empty(), 0.5F, allowColorFormatting
      );
      box.setCharacterLimit(32768);
      box.visible = false;
      box.active = false;
      this.addRenderableWidget(box);
      return box;
   }

   protected QuestEditorControls.ToggleButton createToggle(boolean initial) {
      QuestEditorControls.ToggleButton button = new QuestEditorControls.ToggleButton(0, 0, 20, 20, initial);
      button.visible = false;
      button.active = false;
      this.addRenderableWidget(button);
      return button;
   }

   protected QuestEditorControls.LockToggleButton makeDepLock(boolean initial) {
      QuestEditorControls.LockToggleButton button = new QuestEditorControls.LockToggleButton(0, 0, 13, 13, initial);
      button.visible = false;
      button.active = false;
      this.addRenderableWidget(button);
      return button;
   }

   protected void setMode(QuestEditorModels.Mode next) {
      if (next != this.mode) {
         this.flushCategoryBackgroundAutosave();
      }

      if (next != QuestEditorModels.Mode.QUEST_LIST) {
         this.setTreeTool(QuestEditorTreeWidget.Tool.NONE);
      }

      if (next == QuestEditorModels.Mode.QUEST_LIST && this.mode != QuestEditorModels.Mode.QUEST_LIST) {
         this.restoreQuestListCollapseState();
      }

      this.closeTransientMenus();
      this.mode = next;
      if (next == QuestEditorModels.Mode.QUEST_LIST && this.currentPack != null) {
         List<QuestEditorModels.NamedEntry> categories = this.categoryEntries();
         boolean categoryExists = categories.stream().anyMatch(categoryx -> categoryx.id.equals(this.treeCategoryId));
         if (!categoryExists) {
            this.treeCategoryId = categories.isEmpty() ? "" : categories.getFirst().id;
         }
      }

      this.syncListSearchBox();
      this.statusMessage = "";
      this.editorScroll = 0.0F;
      this.disarmDeleteConfirm();
      this.refreshLeftList(false);
      this.clearEditor();
      if (next == QuestEditorModels.Mode.QUEST_LIST && this.currentPack != null && !this.treeCategoryId.isBlank()) {
         QuestEditorModels.CategoryData category = this.categoryData(this.treeCategoryId);
         if (category != null) {
            this.showCategoryEditor(category, category.path);
         }
      }

      this.updateLeftPaneLayout();
      this.updateBackButtonVisibility();
      if (this.treePanelExpanded && (next != QuestEditorModels.Mode.QUEST_LIST || !this.isTreePack())) {
         this.treePanelExpanded = false;
         if (this.minecraft != null) {
            this.minecraft.execute(() -> this.resize(Math.round(this.width * this.uiScale), Math.round(this.height * this.uiScale)));
         }
      }
   }

   protected void refreshLeftList() {
      this.refreshLeftList(true);
   }

   protected void refreshLeftList(boolean preserveScroll) {
      this.refreshLeftList(preserveScroll, true);
   }

   protected void refreshLeftList(boolean preserveScroll, boolean refreshTree) {
      float previousScroll = 0.0F;
      if (preserveScroll && this.leftList != null) {
         previousScroll = this.leftList.getScrollY();
      }
      List<QuestEditorModels.EditorEntry> entries = switch (this.mode) {
         case PACK_LIST, PACK_CREATE -> this.buildPackEntries();
         case PACK_MENU -> this.buildPackMenuEntries();
         case CATEGORY_LIST -> this.buildCategoryEntries();
         case SUBCATEGORY_LIST -> this.buildSubCategoryEntries();
         case QUEST_LIST -> this.buildQuestEntries();
      };
      this.leftList.setEntries(entries);
      if (preserveScroll) {
         this.leftList.setScrollY(previousScroll);
      }

      this.leftList.setSelectedId(this.selectedEntryId);
      QuestEditorModels.QuestListIndex index = this.mode == QuestEditorModels.Mode.QUEST_LIST ? this.questListIndex() : null;
      if (!this.localQuestIdCacheReady || this.currentPack == null || !Objects.equals(this.idCachePackRoot, this.currentPack.root)) {
         this.refreshPackIdCaches(index);
         this.idCachePackRoot = this.currentPack == null ? null : this.currentPack.root;
      }

      if (refreshTree) {
         this.refreshQuestTree();
      }

      this.refreshCategoryWorkspaceTabs();
   }

   protected boolean isTreePack() {
      return this.isTreeCategory(this.treeCategoryId);
   }

   protected boolean isTreeCategory(String categoryId) {
      QuestEditorModels.CategoryData category = this.categoryData(categoryId);
      return category != null && "tree".equalsIgnoreCase(category.layout);
   }

   protected void refreshQuestTree() {
      if (this.questTree != null) {
         if (this.mode == QuestEditorModels.Mode.QUEST_LIST && this.isTreePack()) {
            List<QuestEditorModels.QuestEntryData> quests = new ArrayList<>();

            for (QuestEditorModels.QuestListItem item : this.questListIndex().questsByCategory.getOrDefault(this.treeCategoryId, List.of())) {
               if (item.data != null) {
                  quests.add(item.data);
               }
            }

            this.questTree.setQuests(quests);
            QuestEditorModels.CategoryData category = this.categoryData(this.treeCategoryId);
            this.questTree
               .setBackground(
                  category == null ? "" : category.background,
                  category != null && this.parseBool(category.backgroundDarkening, false),
                  category == null ? 0.45F : this.parseFloat(category.backgroundDarkeningOpacity, 0.45F),
                  category == null ? 0.5F : this.parseFloat(category.backgroundTileScale, 0.5F)
               );
            this.questTree.setStickers(this.readCategoryStickers(category == null ? null : category.path));
         } else {
            this.questTree.setQuests(List.of());
            this.questTree.setBackground("", false, 0.45F);
         }
      }
   }

   protected void refreshCategoryWorkspaceTabs() {
      this.refreshCategoryWorkspaceTabs(true);
   }

   protected void refreshCategoryWorkspaceTabs(boolean revealSelected) {
      for (QuestEditorScreen.CategoryWorkspaceTab tab : this.categoryWorkspaceTabs) {
         this.removeWidget(tab);
      }

      if (this.categoryWorkspaceUpButton != null) {
         this.removeWidget(this.categoryWorkspaceUpButton);
         this.categoryWorkspaceUpButton = null;
      }

      if (this.categoryWorkspaceDownButton != null) {
         this.removeWidget(this.categoryWorkspaceDownButton);
         this.categoryWorkspaceDownButton = null;
      }

      this.categoryWorkspaceTabs.clear();
      if (this.mode == QuestEditorModels.Mode.QUEST_LIST && this.currentPack != null) {
         List<QuestEditorModels.NamedEntry> categories = this.categoryEntries();
         boolean currentExists = categories.stream().anyMatch(category -> category.id.equals(this.treeCategoryId));
         if (!currentExists && !categories.isEmpty()) {
            this.treeCategoryId = categories.getFirst().id;
         }

         int totalTabs = categories.size() + 1;
         int maxFirst = Math.max(0, totalTabs - 4);
         this.categoryWorkspaceFirstVisibleIndex = Math.min(this.categoryWorkspaceFirstVisibleIndex, maxFirst);
         if (revealSelected && !this.treeCategoryId.isBlank()) {
            int selectedIndex = -1;

            for (int index = 0; index < categories.size(); index++) {
               if (this.treeCategoryId.equals(categories.get(index).id)) {
                  selectedIndex = index;
                  break;
               }
            }

            if (selectedIndex >= 0) {
               if (selectedIndex < this.categoryWorkspaceFirstVisibleIndex) {
                  this.categoryWorkspaceFirstVisibleIndex = selectedIndex;
               } else if (selectedIndex >= this.categoryWorkspaceFirstVisibleIndex + 4) {
                  this.categoryWorkspaceFirstVisibleIndex = selectedIndex - 4 + 1;
               }
            }
         }

         this.categoryWorkspaceFirstVisibleIndex = Math.max(0, Math.min(this.categoryWorkspaceFirstVisibleIndex, maxFirst));
         int tabY = this.py;
         int end = Math.min(categories.size(), this.categoryWorkspaceFirstVisibleIndex + 4);

         for (int index = this.categoryWorkspaceFirstVisibleIndex; index < end; index++) {
            QuestEditorModels.NamedEntry category = categories.get(index);
            QuestEditorScreen.CategoryWorkspaceTab tab = this.createCategoryWorkspaceTab(category, tabY);
            this.categoryWorkspaceTabs.add(tab);
            this.addRenderableWidget(tab);
            tabY += 30;
         }

         int visibleCategoryCount = end - this.categoryWorkspaceFirstVisibleIndex;
         if (end == categories.size() && visibleCategoryCount < 4) {
            QuestEditorScreen.CategoryWorkspaceTab createTab = this.createCategoryWorkspaceTab(null, tabY);
            this.categoryWorkspaceTabs.add(createTab);
            this.addRenderableWidget(createTab);
         }

         int scrollX = this.leftX - 35 + 4 + 9;
         if (this.categoryWorkspaceFirstVisibleIndex > 0) {
            this.categoryWorkspaceUpButton = (QuestEditorScreen.CategoryScrollButton)this.addRenderableWidget(
               new QuestEditorScreen.CategoryScrollButton(
                  scrollX,
                  this.py - 16 - 3,
                  true,
                  16,
                  this::scrollCategoryWorkspace,
                  CATEGORY_SCROLL_UP_TEX,
                  CATEGORY_SCROLL_UP_HOVER_TEX,
                  CATEGORY_SCROLL_DOWN_TEX,
                  CATEGORY_SCROLL_DOWN_HOVER_TEX
               )
            );
         }

         if (this.categoryWorkspaceFirstVisibleIndex + 4 < totalTabs) {
            this.categoryWorkspaceDownButton = (QuestEditorScreen.CategoryScrollButton)this.addRenderableWidget(
               new QuestEditorScreen.CategoryScrollButton(
                  scrollX,
                  tabY + 1,
                  false,
                  16,
                  this::scrollCategoryWorkspace,
                  CATEGORY_SCROLL_UP_TEX,
                  CATEGORY_SCROLL_UP_HOVER_TEX,
                  CATEGORY_SCROLL_DOWN_TEX,
                  CATEGORY_SCROLL_DOWN_HOVER_TEX
               )
            );
         }
      }
   }

   protected void scrollCategoryWorkspace(int direction) {
      if (this.currentPack != null && direction != 0) {
         int categoryCount = this.categoryEntries().size();
         int maxFirst = Math.max(0, categoryCount + 1 - 4);
         int next = Math.max(0, Math.min(maxFirst, this.categoryWorkspaceFirstVisibleIndex + direction));
         if (next != this.categoryWorkspaceFirstVisibleIndex) {
            this.categoryWorkspaceFirstVisibleIndex = next;
            this.refreshCategoryWorkspaceTabs(false);
         }
      }
   }

   protected void selectTreeCategory(QuestEditorModels.NamedEntry entry) {
      if (entry != null && this.currentPack != null) {
         if (this.hasUnsavedEditorChanges()) {
            this.setError(trs("error.save_before_navigation"));
         } else {
            this.treeCategoryId = entry.id;
            this.selectedEntryId = "";
            this.refreshLeftList(false);
            QuestEditorModels.CategoryData category = this.categoryData(entry.id);
            if (category != null) {
               this.showCategoryEditor(category, category.path);
            }
         }
      }
   }

   protected void openCurrentCategorySettings() {
      if (this.currentPack != null && !this.treeCategoryId.isBlank()) {
         if (this.hasUnsavedEditorChanges() && this.editorType != QuestEditorModels.EditorType.CATEGORY) {
            this.setError(trs("error.save_before_navigation"));
         } else {
            QuestEditorModels.CategoryData category = this.categoryData(this.treeCategoryId);
            if (category != null) {
               this.selectedEntryId = "";
               if (this.leftList != null) {
                  this.leftList.setSelectedId("");
               }

               this.showCategoryEditor(category, category.path);
            }
         }
      }
   }

   protected List<QuestEditorModels.SubCategoryData> categorySubCategories(String categoryId) {
      return this.currentPack != null && !this.safe(categoryId).isBlank()
         ? this.questListIndex().subCategoriesByCategory.getOrDefault(this.safe(categoryId).trim(), List.of())
         : List.of();
   }

   protected void saveCategorySubCategory(QuestEditorModels.SubCategoryData subCategory) {
      if (this.ensureEditorAccess() && this.currentPack != null && subCategory != null) {
         String categoryId = this.safe(this.catIdBox.getValue()).trim();
         if (this.editingPath != null && !categoryId.isBlank()) {
            String id = this.safe(subCategory.id).trim();
            if (id.isBlank()) {
               id = QuestEditorNaming.idFromDisplayName(subCategory.name);
               if (id.isBlank()) {
                  this.setError(trs("error.subcategory_name_required"));
                  return;
               }

               id = this.nextAvailableSubCategoryId(id);
            }

            int order = subCategory.path == null ? this.nextSubCategoryOrder(categoryId) : QuestEditorJsonFiles.readOrderFromPath(subCategory.path, 0);
            JsonObject json = QuestEditorJsonBuilder.buildSubCategory(
               id,
               categoryId,
               subCategory.name,
               subCategory.nameTranslations,
               subCategory.icon,
               order,
               this.parseBool(subCategory.defaultOpen, true),
               this::setError
            );
            if (json != null) {
               Path target = this.currentPack.subCategoriesDir.resolve(id + ".json");

               try {
                  QuestPackStorage.writeJsonAtomically(this.gson, json, target);
                  subCategory.id = id;
                  subCategory.path = target;
                  this.stageCurrentPackChange(trs("status.saved_to_staging"));
                  QuestEditorPackFiles.queueBackupPack(this.currentPack, "saved");
                  this.invalidateQuestListIndex();
                  this.categorySubCategorySection.setEntries(this.categorySubCategories(categoryId));
                  this.refreshLeftList(true, false);
               } catch (IOException exception) {
                  this.setError(trs("error.save_failed", this.safe(exception.getMessage())));
               }
            }
         } else {
            this.setError(trs("error.save_category_before_subcategories"));
         }
      }
   }

   protected void deleteCategorySubCategory(QuestEditorModels.SubCategoryData subCategory) {
      if (this.ensureEditorAccess() && this.currentPack != null && subCategory != null && subCategory.path != null) {
         try {
            if (Files.deleteIfExists(subCategory.path)) {
               this.stageCurrentPackChange(trs("status.deletion_staged"));
               this.invalidateQuestListIndex();
               this.categorySubCategorySection.setEntries(this.categorySubCategories(this.catIdBox.getValue()));
               this.refreshLeftList(true, false);
            }
         } catch (IOException exception) {
            this.setError(trs("error.delete_failed"));
         }
      }
   }

   protected void moveCategorySubCategory(QuestEditorModels.SubCategoryData subCategory, QuestEditorModels.MoveDirection direction) {
      if (this.ensureEditorAccess() && this.currentPack != null && subCategory != null && direction != null) {
         try {
            QuestEditorQuestOrdering.moveSubCategoryByOrder(this.currentPack, this.gson, subCategory.id, direction);
            this.invalidateQuestListIndex();
            this.categorySubCategorySection.setEntries(this.categorySubCategories(this.catIdBox.getValue()));
            this.statusMessage = trs(direction == QuestEditorModels.MoveDirection.UP ? "status.subcategory_moved_up" : "status.subcategory_moved_down");
            this.statusColor = 10551200;
         } catch (IOException exception) {
            this.setError(trs("error.reorder_subcategory_failed"));
         }
      }
   }

   protected int nextSubCategoryOrder(String categoryId) {
      int max = -1;

      for (QuestEditorModels.SubCategoryData entry : this.categorySubCategories(categoryId)) {
         max = Math.max(max, parseInt(entry.order, -1));
      }

      return max + 1;
   }

   protected List<QuestEditorModels.EditorEntry> buildPackEntries() {
      List<QuestEditorModels.EditorEntry> out = new ArrayList<>();
      boolean builtinEnabled = Config.enableBuiltinQuestPack();
      out.add(
         new QuestEditorModels.EditorEntry(
            "__builtin_pack__",
            trs("builtin_pack"),
            builtinEnabled ? trs("builtin_pack_enabled_subtitle") : trs("builtin_pack_disabled_subtitle"),
            "",
            builtinEnabled ? BUILTIN_PACK_ENABLED_TEX : BUILTIN_PACK_DISABLED_TEX,
            builtinEnabled ? trs("enabled") : trs("disabled")
         )
      );

      for (QuestEditorModels.QuestPack pack : QuestEditorPackFiles.listPacks()) {
         if (!QuestEditorPackFiles.isBuiltinPack(pack)) {
            QuestEditorModels.PackMeta meta = QuestEditorPackFiles.readPackMeta(pack.root, pack.name);
            String packIconId = QuestEditorPackFiles.cleanIconId(meta.iconPath);
            boolean legacy = pack.legacy;
            boolean changed = this.stagedPacks.containsKey(pack.name);
            boolean enabled = !legacy && pack.enabled;
            Identifier actionIcon = enabled ? BUILTIN_PACK_ENABLED_TEX : BUILTIN_PACK_DISABLED_TEX;
            String actionTooltip = legacy ? trs("legacy_pack") : (enabled ? trs("enabled") : trs("disabled"));
            Identifier rowTexture = legacy ? PACK_ACTION_NEEDED_TEX : (changed ? PACK_CHANGED_TEX : ROW_TEX);
            out.add(
               QuestEditorModels.EditorEntry.pack(
                  pack.name,
                  pack.name,
                  packIconId,
                  null,
                  actionIcon,
                  actionTooltip,
                  legacy ? trs("tooltip.incompatible_pack") : trs("tooltip.right_click_options"),
                  rowTexture
               )
            );
         }
      }

      return out;
   }

   protected List<QuestEditorModels.EditorEntry> buildPackMenuEntries() {
      List<QuestEditorModels.EditorEntry> out = new ArrayList<>();
      out.add(new QuestEditorModels.EditorEntry("__categories__", trs("categories"), "", ""));
      out.add(new QuestEditorModels.EditorEntry("__quests__", trs("quests"), "", ""));
      return out;
   }

   protected List<QuestEditorModels.EditorEntry> buildCategoryEntries() {
      List<QuestEditorModels.EditorEntry> out = new ArrayList<>();
      if (this.currentPack == null) {
         return out;
      }

      for (QuestEditorModels.NamedEntry entry : this.categoryEntries()) {
         if (this.matchesListSearch(entry, this.categorySearchQuery)) {
            out.add(QuestEditorModels.EditorEntry.movable(entry.id, entry.name, entry.id, entry.icon));
         }
      }

      return out;
   }

   protected List<QuestEditorModels.EditorEntry> buildSubCategoryEntries() {
      List<QuestEditorModels.EditorEntry> out = new ArrayList<>();
      if (this.currentPack == null) {
         return out;
      }

      for (QuestEditorModels.NamedEntry entry : QuestEditorJsonFiles.listSubCategoryEntries(this.currentPack)) {
         if (this.matchesListSearch(entry, this.subCategorySearchQuery)) {
            out.add(QuestEditorModels.EditorEntry.movable(entry.id, entry.name, entry.id, entry.icon));
         }
      }

      return out;
   }

   protected List<QuestEditorModels.EditorEntry> buildQuestEntries() {
      List<QuestEditorModels.EditorEntry> out = new ArrayList<>();
      if (this.currentPack == null) {
         return out;
      }

      QuestEditorModels.QuestListIndex index = this.questListIndex();
      Map<String, List<QuestEditorModels.NamedEntry>> grouped = new LinkedHashMap<>();

      for (QuestEditorModels.QuestListItem item : index.questsByCategory.getOrDefault(this.safe(this.treeCategoryId).trim(), List.of())) {
         if (this.matchesQuestSearch(item.entry)) {
            QuestEditorModels.QuestEntryData data = item.data;
            String subCategoryId = data == null ? "" : this.safe(data.subCategory);
            grouped.computeIfAbsent(subCategoryId, ignored -> new ArrayList<>()).add(item.entry);
         }
      }

      for (Entry<String, List<QuestEditorModels.NamedEntry>> subEntry : grouped.entrySet()) {
         String subId = this.safe(subEntry.getKey()).trim();
         String subKey = this.treeCategoryId + "::" + subId;
         String subName = index.subCategoryNames.getOrDefault(subKey, subId.isBlank() ? trs("no_subcategory") : subId);
         boolean subCollapsed = this.collapsedQuestSubCategories.contains(subKey);
         if (!subId.isBlank()) {
            out.add(QuestEditorModels.EditorEntry.subCategoryHeader(subKey, subName, subCollapsed));
         }

         if (!subCollapsed) {
            for (QuestEditorModels.NamedEntry quest : subEntry.getValue()) {
               QuestEditorModels.QuestEntryData questData = index.questDataByEntryId.get(this.safe(quest.id));
               String invalidReason = this.questEntryInvalidReason(questData, index.categoryIds, index.subCategoryIds, index.questIds, index.duplicateQuestIds);
               boolean invalid = invalidReason != null;
               String importWarning = questData == null ? "" : String.join(" | ", questData.importWarnings);
               if (!importWarning.isBlank()) {
                  out.add(
                     QuestEditorModels.EditorEntry.questWarning(
                        quest.id,
                        quest.name,
                        quest.id,
                        quest.icon,
                        FTB_IMPORT_WARNING_TEX,
                        importWarning,
                        invalid ? PACK_ACTION_NEEDED_TEX : ROW_TEX,
                        invalid ? invalidReason : ""
                     )
                  );
               } else {
                  out.add(
                     invalid
                        ? QuestEditorModels.EditorEntry.quest(quest.id, quest.name, quest.id, quest.icon, PACK_ACTION_NEEDED_TEX, invalidReason)
                        : QuestEditorModels.EditorEntry.quest(quest.id, quest.name, quest.id, quest.icon)
                  );
               }
            }
         }
      }

      return out;
   }

   protected QuestEditorModels.QuestListIndex questListIndex() {
      if (this.currentPack == null) {
         return QuestEditorModels.QuestListIndex.EMPTY;
      }

      if (this.questListIndexCache != null && Objects.equals(this.questListIndexPackRoot, this.currentPack.root)) {
         return this.questListIndexCache;
      }

      this.questListIndexCache = QuestEditorQuestOrdering.buildQuestListIndex(this.currentPack);
      this.questListIndexPackRoot = this.currentPack.root;
      return this.questListIndexCache;
   }

   protected void invalidateQuestListIndex() {
      this.questListIndexCache = null;
      this.questListIndexPackRoot = null;
      this.localQuestIdCacheReady = false;
      this.idCachePackRoot = null;
      this.invalidateCategoryDataCache();
   }

   protected void invalidateCategoryDataCache() {
      this.categoryDataCachePackRoot = null;
      this.categoryEntryCache = List.of();
      this.categoryDataCache.clear();
      if (this.questListIndexCache != null) {
         this.questListIndexCache.categoryDataById.clear();
      }
   }

   protected List<QuestEditorModels.NamedEntry> categoryEntries() {
      if (this.currentPack != null && this.currentPack.root != null) {
         if (!Objects.equals(this.categoryDataCachePackRoot, this.currentPack.root)) {
            this.categoryDataCachePackRoot = this.currentPack.root;
            this.categoryEntryCache = List.copyOf(QuestEditorJsonFiles.listCategoryEntries(this.currentPack));
            this.categoryDataCache.clear();
         }

         return this.categoryEntryCache;
      } else {
         return List.of();
      }
   }

   protected QuestEditorModels.CategoryData categoryData(String id) {
      String normalized = this.safe(id).trim();
      if (this.currentPack != null && !normalized.isBlank()) {
         this.categoryEntries();
         QuestEditorModels.CategoryData cached = this.categoryDataCache.get(normalized);
         if (cached != null) {
            return cached;
         }

         if (this.questListIndexCache != null && Objects.equals(this.questListIndexPackRoot, this.currentPack.root)) {
            QuestEditorModels.CategoryData indexed = this.questListIndexCache.categoryDataById.get(normalized);
            if (indexed != null) {
               this.categoryDataCache.put(normalized, indexed);
               return indexed;
            }
         }

         Path path = null;

         for (QuestEditorModels.NamedEntry entry : this.categoryEntryCache) {
            if (entry != null && normalized.equals(entry.id)) {
               path = entry.path;
               break;
            }
         }

         QuestEditorModels.CategoryData loaded = path == null
            ? QuestEditorJsonFiles.loadCategory(this.currentPack, normalized)
            : QuestEditorJsonFiles.loadCategory(path, normalized);
         if (loaded != null) {
            this.categoryDataCache.put(normalized, loaded);
         }

         return loaded;
      } else {
         return null;
      }
   }

   protected boolean isQuestEntryInvalid(QuestEditorModels.QuestEntryData data) {
      return this.questEntryInvalidReason(data) != null;
   }

   protected String questEntryInvalidReason(QuestEditorModels.QuestEntryData data) {
      return this.questEntryInvalidReason(data, this.categoryIdCache, this.subCategoryIdCache, this.questIdCache, Set.of());
   }

   protected String questEntryInvalidReason(
      QuestEditorModels.QuestEntryData data, Set<String> categoryIds, Set<String> subCategoryIds, Set<String> questIds, Set<String> duplicateQuestIds
   ) {
      if (data == null) {
         return null;
      }

      String id = this.safe(data.id).trim();
      if (id.isBlank()) {
         return trs("validation.missing_quest_id");
      }

      if (duplicateQuestIds != null && duplicateQuestIds.contains(id)) {
         return trs("validation.duplicate_quest_id");
      }

      String name = this.safe(data.name).trim();
      if (name.isBlank()) {
         return trs("validation.missing_quest_name");
      }

      String category = this.safe(data.category).trim();
      if (category.isBlank()) {
         return trs("validation.missing_quest_category");
      }

      boolean categoryKnown = categoryIds != null && categoryIds.contains(category);
      boolean categoryKnownGlobally = this.categoryIdCache.contains(category) || QuestData.categoryById(category).isPresent();
      if (!categoryKnown && !categoryKnownGlobally) {
         return trs("validation.invalid_quest_category");
      }

      String subCategory = this.safe(data.subCategory).trim();
      if (!subCategory.isBlank()) {
         boolean hasExact = subCategoryIds != null && subCategoryIds.contains(category + "::" + subCategory);
         boolean hasWildcard = subCategoryIds != null && subCategoryIds.contains("::" + subCategory);
         if (!hasExact && !hasWildcard) {
            return trs("validation.invalid_quest_subcategory");
         }
      }

      for (String dep : QuestEditorEntryCodec.extractEntryLines(this.safe(data.dependencies))) {
         if (questIds == null || !questIds.contains(dep)) {
            return trs("validation.invalid_quest_dependency");
         }
      }

      return null;
   }

   protected boolean matchesQuestSearch(QuestEditorModels.NamedEntry entry) {
      return this.matchesListSearch(entry, this.questSearchQuery);
   }

   protected boolean matchesListSearch(QuestEditorModels.NamedEntry entry, String rawQuery) {
      String query = this.safe(rawQuery).trim().toLowerCase(Locale.ROOT);
      return !query.isBlank() && entry != null
         ? this.safe(entry.id).toLowerCase(Locale.ROOT).contains(query)
            || this.safe(entry.name).toLowerCase(Locale.ROOT).contains(query)
            || this.safe(entry.sortKey).toLowerCase(Locale.ROOT).contains(query)
         : true;
   }

   protected boolean isListSearchMode() {
      return this.mode == QuestEditorModels.Mode.CATEGORY_LIST
         || this.mode == QuestEditorModels.Mode.SUBCATEGORY_LIST
         || this.mode == QuestEditorModels.Mode.QUEST_LIST;
   }

   protected String searchQueryForMode() {
      return switch (this.mode) {
         case CATEGORY_LIST -> this.categorySearchQuery;
         case SUBCATEGORY_LIST -> this.subCategorySearchQuery;
         case QUEST_LIST -> this.questSearchQuery;
         default -> "";
      };
   }

   protected void setSearchQueryForMode(String query) {
      switch (this.mode) {
         case CATEGORY_LIST:
            this.categorySearchQuery = query;
            break;
         case SUBCATEGORY_LIST:
            this.subCategorySearchQuery = query;
            break;
         case QUEST_LIST:
            this.questSearchQuery = query;
      }
   }

   protected void syncListSearchBox() {
      if (this.questSearchBox != null) {
         this.updatingListSearchBox = true;
         this.questSearchBox.setValue(this.searchQueryForMode());
         this.questSearchBox.setHint(tr("search"));
         this.updatingListSearchBox = false;
      }
   }

   protected void handleLeftClick(QuestEditorModels.EditorEntry entry) {
      if (entry != null) {
         if (!"__new__".equals(entry.id) && Objects.equals(this.selectedEntryId, entry.id) && this.hasUnsavedEditorChanges()) {
            this.leftList.setSelectedId(this.selectedEntryId);
         } else if (!this.shouldWarnForUnsavedChanges(entry)) {
            this.clearPendingDiscardState();
            this.selectedEntryId = entry.id;
            this.statusMessage = "";
            this.leftList.setSelectedId(this.selectedEntryId);
            switch (this.mode) {
               case PACK_LIST:
               case PACK_CREATE:
                  this.handlePackEntry(entry);
                  break;
               case PACK_MENU:
                  this.handlePackMenuEntry(entry);
                  break;
               case CATEGORY_LIST:
                  this.handleCategoryEntry(entry);
                  break;
               case SUBCATEGORY_LIST:
                  this.handleSubCategoryEntry(entry);
                  break;
               case QUEST_LIST:
                  this.handleQuestEntry(entry);
            }
         }
      }
   }

   protected void handleLeftSecondaryClick(QuestEditorModels.EditorEntry entry) {
      if (entry != null && this.mode == QuestEditorModels.Mode.PACK_LIST && !"__builtin_pack__".equals(entry.id)) {
         if (!this.shouldWarnForUnsavedChanges(entry)) {
            this.clearPendingDiscardState();
            QuestEditorModels.QuestPack pack = QuestEditorPackFiles.findPackByName(entry.id);
            if (pack == null) {
               this.statusMessage = trs("status.pack_not_found");
               this.statusColor = 16744576;
            } else {
               this.currentPack = pack;
               this.invalidateQuestListIndex();
               this.selectedEntryId = pack.name;
               this.leftList.setSelectedId(this.selectedEntryId);
               this.showPackOptions(pack);
            }
         }
      }
   }

   protected void handleLeftAction(QuestEditorModels.EditorEntry entry) {
      if (this.ensureEditorAccess()) {
         if (entry != null && this.mode == QuestEditorModels.Mode.PACK_LIST) {
            if ("__builtin_pack__".equals(entry.id)) {
               boolean next = !Config.enableBuiltinQuestPack();
               if (this.isSingleplayerAuthoritySession()) {
                  Config.ENABLE_BUILTIN_QUEST_PACK.set(next);
                  Config.saveLater();
                  QuestEditorPackFiles.reloadLater();
               } else if (!QuestEditorPackFiles.sendPackEnabled("", next, true)) {
                  this.setError(trs("error.update_questpack_failed"));
                  return;
               }

               this.statusMessage = next ? trs("status.builtin_enabled") : trs("status.builtin_disabled");
               this.statusColor = 10551200;
               this.refreshLeftList();
            } else {
               QuestEditorModels.QuestPack pack = QuestEditorPackFiles.findPackByName(entry.id);
               if (pack != null) {
                  if (!pack.legacy) {
                     boolean next = !pack.enabled;
                     if (this.isSingleplayerAuthoritySession()) {
                        if (!QuestEditorPackFiles.setQuestPackEnabled(pack, next)) {
                           this.setError(trs("error.update_questpack_failed"));
                           return;
                        }

                        QuestEditorPackFiles.reloadLater();
                     } else if (!QuestEditorPackFiles.sendPackEnabled(pack.name, next, false)) {
                        this.setError(trs("error.update_questpack_failed"));
                        return;
                     }

                     if (this.isSingleplayerAuthoritySession()) {
                        Config.setQuestPackApplied(pack.name, next);
                        QuestEditorPackFiles.reloadLater();
                     } else {
                        Config.setSyncedQuestPackApplied(pack.name, next);
                        if (!QuestEditorPackFiles.sendPack(pack, next) && !QuestEditorPackFiles.sendPackEnabled(pack.name, next, false)) {
                           Config.setSyncedQuestPackApplied(pack.name, !next);
                           QuestEditorPackFiles.setQuestPackEnabled(pack, !next);
                           this.setError(trs("error.update_questpack_failed"));
                           return;
                        }
                     }

                     this.statusMessage = trs(next ? "status.questpack_enabled" : "status.questpack_disabled", pack.name);
                     this.statusColor = 10551200;
                     this.refreshLeftList();
                  }
               }
            }
         }
      }
   }

   protected void handleEntryMoveAction(QuestEditorModels.EditorEntry entry, QuestEditorModels.MoveDirection direction) {
      if (this.ensureEditorAccess()) {
         if (entry != null && direction != null && this.currentPack != null) {
            if (entry.kind != QuestEditorModels.EditorEntryKind.CATEGORY_HEADER && entry.kind != QuestEditorModels.EditorEntryKind.SUBCATEGORY_HEADER) {
               try {
                  String successMessageKey = null;
                  if (this.mode == QuestEditorModels.Mode.QUEST_LIST && entry.kind == QuestEditorModels.EditorEntryKind.QUEST) {
                     this.invalidateQuestListIndex();
                     QuestEditorQuestOrdering.QuestOrderResult result = QuestEditorQuestOrdering.moveQuestWithinGroup(
                        this.currentPack, entry.id, direction, this.editingPath
                     );
                     this.editingPath = result.editingPath();
                     if (!result.questOrderToken().isBlank()) {
                        this.questOrderToken = result.questOrderToken();
                     }

                     successMessageKey = direction == QuestEditorModels.MoveDirection.UP ? "status.quest_moved_up" : "status.quest_moved_down";
                  } else if (this.mode == QuestEditorModels.Mode.CATEGORY_LIST
                     && entry.kind == QuestEditorModels.EditorEntryKind.NORMAL
                     && !"__new__".equals(entry.id)) {
                     this.invalidateQuestListIndex();
                     QuestEditorQuestOrdering.moveCategoryByOrder(this.currentPack, this.gson, entry.id, direction);
                     successMessageKey = direction == QuestEditorModels.MoveDirection.UP ? "status.category_moved_up" : "status.category_moved_down";
                  } else {
                     if (this.mode != QuestEditorModels.Mode.SUBCATEGORY_LIST
                        || entry.kind != QuestEditorModels.EditorEntryKind.NORMAL
                        || "__new__".equals(entry.id)) {
                        return;
                     }

                     this.invalidateQuestListIndex();
                     QuestEditorQuestOrdering.moveSubCategoryByOrder(this.currentPack, this.gson, entry.id, direction);
                     successMessageKey = direction == QuestEditorModels.MoveDirection.UP ? "status.subcategory_moved_up" : "status.subcategory_moved_down";
                  }

                  this.selectedEntryId = entry.id;
                  if (this.leftList != null) {
                     this.leftList.setSelectedId(this.selectedEntryId);
                  }

                  this.refreshLeftList();
                  this.statusMessage = trs(successMessageKey);
                  this.statusColor = 10551200;
               } catch (IOException e) {
                  if (this.mode == QuestEditorModels.Mode.CATEGORY_LIST) {
                     this.setError(trs("error.reorder_category_failed"));
                  } else if (this.mode == QuestEditorModels.Mode.SUBCATEGORY_LIST) {
                     this.setError(trs("error.reorder_subcategory_failed"));
                  } else {
                     this.setError(trs("error.reorder_quest_failed"));
                  }
               }
            }
         }
      }
   }

   protected void openPackCreate() {
      this.setMode(QuestEditorModels.Mode.PACK_CREATE);
      this.showPackCreate();
   }

   protected void requestCreateEntryForCurrentMode() {
      if (this.mode == QuestEditorModels.Mode.QUEST_LIST && this.isTreePack()) {
         this.setTreeTool(this.treeTool == QuestEditorTreeWidget.Tool.CREATE ? QuestEditorTreeWidget.Tool.NONE : QuestEditorTreeWidget.Tool.CREATE);
      } else {
         QuestEditorModels.EditorEntry entry = switch (this.mode) {
            case CATEGORY_LIST -> new QuestEditorModels.EditorEntry("__new__", trs("create_new_category"), "", "");
            case SUBCATEGORY_LIST -> new QuestEditorModels.EditorEntry("__new__", trs("create_new_subcategory"), "", "");
            case QUEST_LIST -> new QuestEditorModels.EditorEntry("__new__", trs("create_new_quest"), "", "");
            default -> null;
         };
         if (entry != null) {
            this.handleLeftClick(entry);
         }
      }
   }

   protected Component createEntryTooltip() {
      if (this.mode == QuestEditorModels.Mode.QUEST_LIST && this.isTreePack()) {
         return Component.literal(
            "Create nodes: click empty space to place a blank quest. Creation stays active until you select a node or toggle this button."
         );
      }

      return switch (this.mode) {
         case CATEGORY_LIST -> tr("tooltip.create_category");
         case SUBCATEGORY_LIST -> tr("tooltip.create_subcategory");
         case QUEST_LIST -> tr("tooltip.create_quest");
         default -> tr("tooltip.create_entry");
      };
   }

   protected void openTreeQuest(QuestEditorModels.QuestEntryData treeQuest) {
      if (treeQuest != null && this.currentPack != null) {
         this.setTreeTool(QuestEditorTreeWidget.Tool.NONE);
         QuestEditorModels.QuestEntryData data = this.questListIndex().questDataByEntryId.get(treeQuest.id);
         if (data != null) {
            this.selectedEntryId = data.id;
            if (this.leftList != null) {
               this.leftList.setSelectedId(data.id);
            }

            this.showQuestEditor(data, data.path);
         }
      }
   }

   protected void placeTreeQuest(Integer x, Integer y) {
      if (this.ensureEditorAccess()) {
         if (this.questTree != null && this.currentPack != null && !this.treeCategoryId.isBlank()) {
            int number = this.nextTreeQuestNumber();
            String name = String.format(Locale.ROOT, "New Quest %02d", number);
            String id = questIdFromName(name);
            QuestEditorJsonBuilder.QuestBuildFields fields = new QuestEditorJsonBuilder.QuestBuildFields();
            fields.id = id;
            fields.name = name;
            fields.category = this.treeCategoryId;
            fields.treeX = x == null ? 0 : x;
            fields.treeY = y == null ? 0 : y;
            fields.treeBackground = "square";
            fields.treeOrigin = !this.categoryHasTreeNodes(this.treeCategoryId);
            JsonObject obj = QuestEditorJsonBuilder.buildQuest(fields, this::setError);
            if (obj != null) {
               Path target = this.currentPack.questsDir.resolve(id + ".json");

               try {
                  QuestPackStorage.writeJsonAtomically(this.gson, obj, target);
                  this.stageCurrentPackChange(trs("status.quest_node_created"));
                  QuestEditorPackFiles.queueBackupPack(this.currentPack, "created");
                  this.refreshLeftList();
                  this.statusMessage = trs("status.quest_created", name);
                  this.statusColor = 10551200;
               } catch (IOException e) {
                  this.setError(trs("error.create_quest_node_failed"));
               }
            }
         }
      }
   }

   protected int nextTreeQuestNumber() {
      Set<String> ids = new HashSet<>();

      for (QuestEditorModels.QuestListItem item : this.questListIndex().items) {
         if (item != null && item.data != null) {
            ids.add(this.safe(item.data.id));
         }
      }

      int number = 1;

      while (ids.contains(String.format(Locale.ROOT, "new-quest-%02d", number))) {
         number++;
      }

      return number;
   }

   protected void toggleTreeDeleteMode() {
      this.setTreeTool(this.treeTool == QuestEditorTreeWidget.Tool.DELETE ? QuestEditorTreeWidget.Tool.NONE : QuestEditorTreeWidget.Tool.DELETE);
   }

   protected void toggleTreeMoveMode() {
      this.setTreeTool(this.treeTool == QuestEditorTreeWidget.Tool.MOVE ? QuestEditorTreeWidget.Tool.NONE : QuestEditorTreeWidget.Tool.MOVE);
   }

   protected void toggleTreeConnectorMode() {
      this.setTreeTool(this.treeTool == QuestEditorTreeWidget.Tool.CONNECT ? QuestEditorTreeWidget.Tool.NONE : QuestEditorTreeWidget.Tool.CONNECT);
   }

   protected void setTreeTool(QuestEditorTreeWidget.Tool tool) {
      this.treeTool = tool == null ? QuestEditorTreeWidget.Tool.NONE : tool;
      if (this.questTree != null) {
         this.questTree.setTool(this.treeTool);
      }

      if (this.createEntryButton != null) {
         boolean selected = this.treeTool == QuestEditorTreeWidget.Tool.CREATE;
         this.createEntryButton.setTextures(selected ? PLUS_BUTTON_HOVER_TEX : PLUS_BUTTON_TEX, PLUS_BUTTON_HOVER_TEX);
      }

      if (this.treeDeleteButton != null) {
         this.treeDeleteButton.setSelected(this.treeTool == QuestEditorTreeWidget.Tool.DELETE);
      }

      if (this.treeConnectorButton != null) {
         this.treeConnectorButton.setSelected(this.treeTool == QuestEditorTreeWidget.Tool.CONNECT);
      }

      if (this.treeMoveButton != null) {
         this.treeMoveButton.setSelected(this.treeTool == QuestEditorTreeWidget.Tool.MOVE);
      }
   }

   protected boolean categoryHasTreeNodes(String categoryId) {
      return !this.questListIndex().questsByCategory.getOrDefault(this.safe(categoryId).trim(), List.of()).isEmpty();
   }

   protected void makeCurrentQuestOrigin() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && this.editorType == QuestEditorModels.EditorType.QUEST && this.editingPath != null) {
            String questId = this.safe(this.questIdBox.getValue()).trim();
            String categoryId = this.dropdownBoxValue(this.questCategoryBox);
            if (!questId.isBlank() && !categoryId.isBlank()) {
               try {
                  for (QuestEditorModels.QuestListItem item : this.questListIndex().items) {
                     QuestEditorModels.QuestEntryData data = item == null ? null : item.data;
                     if (data != null && data.path != null && categoryId.equals(data.category)) {
                        JsonObject obj = QuestEditorJsonFiles.readJson(data.path);
                        if (obj != null) {
                           if (questId.equals(data.id)) {
                              obj.addProperty("tree_origin", true);
                           } else {
                              obj.remove("tree_origin");
                           }

                           QuestPackStorage.writeJsonAtomically(this.gson, obj, data.path);
                        }
                     }
                  }

                  this.questTreeOrigin = true;
                  this.stageCurrentPackChange(trs("status.tree_origin_changed"));
                  QuestEditorPackFiles.queueBackupPack(this.currentPack, "origin");
                  this.refreshLeftList();
                  this.statusMessage = trs("status.tree_origin_set");
                  this.statusColor = 10551200;
               } catch (IOException e) {
                  this.setError(trs("error.set_tree_origin_failed"));
               }
            }
         }
      }
   }

   protected void saveTreePosition(QuestEditorModels.QuestEntryData quest, int x, int y) {
      if (this.ensureEditorAccess()) {
         if (quest != null && quest.path != null) {
            JsonObject obj = QuestEditorJsonFiles.readJson(quest.path);
            if (obj != null) {
               obj.addProperty("tree_x", x);
               obj.addProperty("tree_y", y);

               try {
                  QuestPackStorage.writeJsonAtomically(this.gson, obj, quest.path);
                  quest.treeX = Integer.toString(x);
                  quest.treeY = Integer.toString(y);
                  this.stageCurrentPackChange(trs("status.quest_position_staged"), false);
               } catch (IOException e) {
                  this.setError(trs("error.save_quest_position_failed"));
               }
            }
         }
      }
   }

   protected List<QuestData.Sticker> readCategoryStickers(Path categoryPath) {
      if (categoryPath == null) {
         return List.of();
      }

      JsonObject object = QuestEditorJsonFiles.readJson(categoryPath);
      if (object != null && object.has("stickers") && object.get("stickers").isJsonArray()) {
         List<QuestData.Sticker> stickers = new ArrayList<>();

         for (JsonElement element : object.getAsJsonArray("stickers")) {
            if (element.isJsonObject()) {
               JsonObject sticker = element.getAsJsonObject();
               String value = this.optStringFlexible(sticker, "value", "");
               if (!value.isBlank()) {
                  stickers.add(
                     new QuestData.Sticker(
                        this.optStringFlexible(sticker, "type", "text"),
                        value,
                        parseInt(this.optStringFlexible(sticker, "x", "0"), 0),
                        parseInt(this.optStringFlexible(sticker, "y", "0"), 0),
                        this.parseFloat(this.optStringFlexible(sticker, "scale", "1"), 1.0F)
                     )
                  );
               }
            }
         }

         return List.copyOf(stickers);
      } else {
         return List.of();
      }
   }

   protected void saveTreeStickers(List<QuestData.Sticker> stickers) {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && !this.treeCategoryId.isBlank()) {
            QuestEditorModels.CategoryData category = this.categoryData(this.treeCategoryId);
            if (category != null && category.path != null) {
               JsonObject object = QuestEditorJsonFiles.readJson(category.path);
               if (object != null) {
                  JsonArray array = new JsonArray();

                  for (QuestData.Sticker sticker : stickers) {
                     JsonObject entry = new JsonObject();
                     entry.addProperty("type", sticker.type());
                     entry.addProperty("value", sticker.value());
                     entry.addProperty("x", sticker.x());
                     entry.addProperty("y", sticker.y());
                     entry.addProperty("scale", sticker.scale());
                     array.add(entry);
                  }

                  object.add("stickers", array);

                  try {
                     QuestPackStorage.writeJsonAtomically(this.gson, object, category.path);
                     this.stageCurrentPackChange(trs("status.tree_sticker_saved"), false);
                     QuestEditorPackFiles.queueBackupPack(this.currentPack, "stickers");
                     QuestEditorPackFiles.mirrorPackDirectorySafe(this.currentPack, this.isSingleplayerAuthoritySession());
                     this.statusMessage = trs("status.tree_sticker_saved");
                     this.statusColor = 10551200;
                  } catch (IOException exception) {
                     this.setError(trs("error.save_tree_sticker_failed"));
                  }
               }
            }
         }
      }
   }

   protected void requestStickerIcon(Integer x, Integer y) {
      this.pendingStickerIconX = x == null ? 0 : x;
      this.pendingStickerIconY = y == null ? 0 : y;
      this.openIconItemPicker(this.stickerIconPickerTarget);
   }

   protected void requestStickerTextEdit(Integer index, QuestData.Sticker sticker) {
      if (index != null && sticker != null && !"icon".equals(sticker.type())) {
         this.pendingState = this.captureState();
         Minecraft.getInstance().gui.setScreen(new StickerTextEditorScreen(this, sticker.value(), updatedText -> {
            if (this.currentPack != null && !this.treeCategoryId.isBlank()) {
               QuestEditorModels.CategoryData category = this.categoryData(this.treeCategoryId);
               List<QuestData.Sticker> updated = new ArrayList<>(this.readCategoryStickers(category == null ? null : category.path));
               if (index < 0) {
                  if (updatedText != null && !updatedText.isBlank()) {
                     updated.add(new QuestData.Sticker("text", updatedText, sticker.x(), sticker.y(), sticker.scale()));
                     this.saveTreeStickers(updated);
                  }
               } else if (index < updated.size()) {
                  QuestData.Sticker current = updated.get(index);
                  if (!"icon".equals(current.type())) {
                     if (updatedText != null && !updatedText.isBlank()) {
                        updated.set(index, new QuestData.Sticker("text", updatedText, current.x(), current.y(), current.scale()));
                     } else {
                        updated.remove(index.intValue());
                     }

                     this.saveTreeStickers(updated);
                  }
               }
            }
         }));
      }
   }

   protected void autosaveTreeBackground(String background, boolean alreadyUnsaved) {
      if (this.ensureEditorAccess()) {
         if (this.editorType == QuestEditorModels.EditorType.QUEST && this.editingPath != null && this.currentPack != null) {
            JsonObject obj = QuestEditorJsonFiles.readJson(this.editingPath);
            if (obj != null) {
               obj.addProperty("tree_background", background);

               try {
                  QuestPackStorage.writeJsonAtomically(this.gson, obj, this.editingPath);
                  boolean indexed = this.questListIndexCache != null && Objects.equals(this.questListIndexPackRoot, this.currentPack.root);
                  if (indexed) {
                     QuestEditorQuestOrdering.upsertQuestListIndex(this.questListIndexCache, obj, this.editingPath, this.editingPath);
                  }

                  this.stagePackChange(this.currentPack, trs("status.quest_node_style_saved"), !indexed);
                  QuestEditorPackFiles.queueBackupPack(this.currentPack, "node-style");
                  this.refreshQuestTree();
                  if (!alreadyUnsaved) {
                     this.markCurrentEditorSaved();
                  }

                  this.statusMessage = trs("status.quest_node_style_saved");
                  this.statusColor = 10551200;
               } catch (IOException e) {
                  this.setError(trs("error.save_quest_node_style_failed"));
               }
            }
         } else {
            this.markCurrentEditorUnsaved();
         }
      }
   }

   protected void resetCategoryBackgroundAutosaveState() {
      String state = this.categoryBackgroundAutosaveState();
      this.observedCategoryBackgroundState = state;
      this.persistedCategoryBackgroundState = state;
      this.categoryBackgroundSaveAt = 0L;
   }

   protected String categoryBackgroundAutosaveState() {
      return this.encodedCategoryBackground()
         + "\n"
         + (this.catBackgroundScaleSlider == null ? 0.5F : this.catBackgroundScaleSlider.getScale())
         + "\n"
         + this.categoryBackgroundDarkeningEnabled()
         + "\n"
         + (this.catBackgroundOpacitySlider == null ? 0.45F : this.catBackgroundOpacitySlider.getOpacity());
   }

   protected boolean categoryBackgroundDarkeningEnabled() {
      return this.catBackgroundOpacitySlider != null && this.catBackgroundOpacitySlider.getOpacity() > 0.001F;
   }

   protected void tickCategoryBackgroundAutosave() {
      if (this.editorType == QuestEditorModels.EditorType.CATEGORY && this.editingPath != null && this.currentPack != null) {
         String current = this.categoryBackgroundAutosaveState();
         long now = Util.getMillis();
         if (!current.equals(this.observedCategoryBackgroundState)) {
            this.queueCategoryBackgroundAutosave(false);
         }

         if (this.categoryBackgroundSaveAt > 0L && now >= this.categoryBackgroundSaveAt && !current.equals(this.persistedCategoryBackgroundState)) {
            this.autosaveCategoryBackground(current);
         }
      }
   }

   protected void queueCategoryBackgroundAutosave(boolean immediate) {
      this.observedCategoryBackgroundState = this.categoryBackgroundAutosaveState();
      this.categoryBackgroundSaveAt = Util.getMillis() + (immediate ? 0L : 500L);
      this.applyCategoryBackgroundPreview();
   }

   protected void flushCategoryBackgroundAutosave() {
      if (this.editorType == QuestEditorModels.EditorType.CATEGORY && this.editingPath != null && this.currentPack != null) {
         String current = this.categoryBackgroundAutosaveState();
         if (!current.equals(this.persistedCategoryBackgroundState)) {
            this.autosaveCategoryBackground(current);
         }
      }
   }

   protected void applyCategoryBackgroundPreview() {
      if (this.questTree != null && this.catIdBox != null && this.treeCategoryId.equals(this.catIdBox.getValue().trim())) {
         this.questTree
            .setBackground(
               this.encodedCategoryBackground(),
               this.categoryBackgroundDarkeningEnabled(),
               this.catBackgroundOpacitySlider.getOpacity(),
               this.catBackgroundScaleSlider.getScale()
            );
      }
   }

   protected void autosaveCategoryBackground(String state) {
      if (this.ensureEditorAccess()) {
         JsonObject obj = QuestEditorJsonFiles.readJson(this.editingPath);
         if (obj != null) {
            String background = this.encodedCategoryBackground();
            if (background.isBlank()) {
               obj.remove("background");
            } else {
               obj.addProperty("background", background);
            }

            obj.addProperty("background_tile_scale", this.catBackgroundScaleSlider.getScale());
            obj.addProperty("background_darkening", this.categoryBackgroundDarkeningEnabled());
            obj.addProperty("background_darkening_opacity", this.catBackgroundOpacitySlider.getOpacity());

            try {
               QuestPackStorage.writeJsonAtomically(this.gson, obj, this.editingPath);
               this.persistedCategoryBackgroundState = state;
               this.categoryBackgroundSaveAt = 0L;
               this.stagePackChange(this.currentPack, trs("status.category_background_saved"), false);
               QuestEditorPackFiles.queueBackupPack(this.currentPack, "category-background");
               this.invalidateCategoryDataCache();
               this.statusMessage = trs("status.category_background_saved");
               this.statusColor = 10551200;
            } catch (IOException e) {
               this.categoryBackgroundSaveAt = Util.getMillis() + 1000L;
               this.setError(trs("error.save_category_background_failed"));
            }
         }
      }
   }

   protected void requestDeleteTreeNode(QuestEditorModels.QuestEntryData quest, boolean bypassConfirmation) {
      if (quest != null && quest.path != null) {
         Runnable delete = () -> this.deleteTreeNode(quest);
         if (bypassConfirmation) {
            delete.run();
         } else {
            this.confirmTreeAction(trs("confirm.delete_quest_node_title"), trs("confirm.delete_quest_node_message", this.safe(quest.name)), delete);
         }
      }
   }

   protected void requestTreeDependencyChange(QuestEditorModels.QuestEntryData quest, String dependencyId, boolean add, boolean bypassConfirmation) {
      if (quest != null && quest.path != null && dependencyId != null && !dependencyId.isBlank()) {
         Runnable change = () -> this.changeTreeDependency(quest, dependencyId, add);
         if (!add && !bypassConfirmation) {
            QuestEditorModels.QuestEntryData dependency = this.questListIndex().questDataByEntryId.get(dependencyId);
            String dependencyName = dependency == null ? dependencyId : this.safe(dependency.name);
            this.confirmTreeAction(
               trs("confirm.delete_dependency_title"), trs("confirm.delete_dependency_message", dependencyName, this.safe(quest.name)), change
            );
         } else {
            change.run();
         }
      }
   }

   protected void confirmTreeAction(String title, String message, Runnable action) {
      this.pendingTreeDeleteMessage = message != null && !message.isBlank() ? message : title;
      this.pendingTreeDeleteAction = action;
   }

   protected void toggleTreeIncompatibility(QuestEditorModels.QuestEntryData quest, String dependencyId) {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && quest != null && quest.path != null && dependencyId != null && !dependencyId.isBlank()) {
            JsonObject obj = QuestEditorJsonFiles.readJson(quest.path);
            if (obj != null) {
               LinkedHashSet<String> incompatibleDependencies = new LinkedHashSet<>(QuestEditorEntryCodec.extractEntryLines(quest.incompatibleDependencies));
               if (incompatibleDependencies.isEmpty() && this.parseBool(quest.lockAfterDependency, false)) {
                  incompatibleDependencies.addAll(QuestEditorEntryCodec.extractEntryLines(quest.dependencies));
               }

               boolean incompatible = incompatibleDependencies.add(dependencyId);
               if (!incompatible) {
                  incompatibleDependencies.remove(dependencyId);
               }

               writeStringArray(obj, "incompatible_dependencies", incompatibleDependencies);
               obj.remove("lock_after_dependency");
               obj.remove("lockAfterDependency");

               try {
                  QuestPackStorage.writeJsonAtomically(this.gson, obj, quest.path);
                  quest.incompatibleDependencies = String.join("\n", incompatibleDependencies);
                  quest.lockAfterDependency = "false";
                  this.stageCurrentPackChange(trs(incompatible ? "status.incompatibility_added" : "status.incompatibility_removed"), false);
                  QuestEditorPackFiles.queueBackupPack(this.currentPack, incompatible ? "incompatible" : "compatible");
                  this.refreshLeftList();
                  this.statusMessage = trs(incompatible ? "status.incompatibility_created" : "status.dependency_restored");
                  this.statusColor = incompatible ? -40864 : 10551200;
               } catch (IOException e) {
                  this.setError(trs("error.update_incompatibility_failed"));
               }
            }
         }
      }
   }

   protected void deleteTreeNode(QuestEditorModels.QuestEntryData quest) {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && quest != null && quest.path != null) {
            try {
               for (QuestEditorModels.QuestListItem item : QuestEditorQuestOrdering.listQuestListItems(this.currentPack)) {
                  QuestEditorModels.QuestEntryData dependent = item == null ? null : item.data;
                  if (dependent != null && dependent.path != null && !dependent.id.equals(quest.id)) {
                     List<String> dependencies = new ArrayList<>(QuestEditorEntryCodec.extractEntryLines(dependent.dependencies));
                     if (dependencies.removeIf(quest.id::equals)) {
                        JsonObject obj = QuestEditorJsonFiles.readJson(dependent.path);
                        if (obj != null) {
                           writeDependencies(obj, dependencies);
                           LinkedHashSet<String> incompatibleDependencies = new LinkedHashSet<>(
                              QuestEditorEntryCodec.extractEntryLines(dependent.incompatibleDependencies)
                           );
                           if (incompatibleDependencies.remove(quest.id)) {
                              writeStringArray(obj, "incompatible_dependencies", incompatibleDependencies);
                           }

                           QuestPackStorage.writeJsonAtomically(this.gson, obj, dependent.path);
                        }
                     }
                  }
               }

               Files.deleteIfExists(quest.path);
               boolean deletedOpenQuest = this.editingPath != null && this.editingPath.equals(quest.path);
               if (deletedOpenQuest) {
                  this.clearEditor();
               }

               this.selectedEntryId = "";
               this.stageCurrentPackChange(trs("status.quest_node_deleted"));
               QuestEditorPackFiles.queueBackupPack(this.currentPack, "deleted");
               this.refreshLeftList();
               if (deletedOpenQuest) {
                  this.openCurrentCategorySettings();
               }

               this.statusMessage = trs("status.quest_node_deleted");
               this.statusColor = 10551200;
            } catch (IOException e) {
               this.setError(trs("error.delete_quest_node_failed"));
            }
         }
      }
   }

   protected void changeTreeDependency(QuestEditorModels.QuestEntryData quest, String dependencyId, boolean add) {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && quest != null && quest.path != null && !quest.id.equals(dependencyId)) {
            JsonObject obj = QuestEditorJsonFiles.readJson(quest.path);
            if (obj != null) {
               List<String> dependencies = new ArrayList<>(QuestEditorEntryCodec.extractEntryLines(quest.dependencies));
               boolean changed = add ? !dependencies.contains(dependencyId) && dependencies.add(dependencyId) : dependencies.removeIf(dependencyId::equals);
               if (changed) {
                  writeDependencies(obj, dependencies);
                  if (!add) {
                     LinkedHashSet<String> incompatibleDependencies = new LinkedHashSet<>(
                        QuestEditorEntryCodec.extractEntryLines(quest.incompatibleDependencies)
                     );
                     if (incompatibleDependencies.remove(dependencyId)) {
                        writeStringArray(obj, "incompatible_dependencies", incompatibleDependencies);
                        quest.incompatibleDependencies = String.join("\n", incompatibleDependencies);
                     }
                  }

                  try {
                     QuestPackStorage.writeJsonAtomically(this.gson, obj, quest.path);
                     quest.dependencies = String.join("\n", dependencies);
                     this.stageCurrentPackChange(trs(add ? "status.dependency_connected" : "status.dependency_removed"), false);
                     QuestEditorPackFiles.queueBackupPack(this.currentPack, add ? "connected" : "disconnected");
                     this.refreshLeftList();
                     this.statusMessage = trs(add ? "status.dependency_connected" : "status.dependency_removed");
                     this.statusColor = 10551200;
                  } catch (IOException e) {
                     this.setError(trs(add ? "error.connect_quests_failed" : "error.remove_dependency_failed"));
                  }
               }
            }
         }
      }
   }

   protected static void writeDependencies(JsonObject obj, List<String> dependencies) {
      obj.remove("dependencies");
      if (dependencies != null && !dependencies.isEmpty()) {
         if (dependencies.size() == 1) {
            obj.addProperty("dependencies", dependencies.getFirst());
         } else {
            JsonArray array = new JsonArray();

            for (String dependency : dependencies) {
               array.add(dependency);
            }

            obj.add("dependencies", array);
         }
      }
   }

   protected static void writeStringArray(JsonObject obj, String key, Iterable<String> values) {
      JsonArray array = new JsonArray();
      if (values != null) {
         for (String value : values) {
            if (value != null && !value.isBlank()) {
               array.add(value);
            }
         }
      }

      if (array.isEmpty()) {
         obj.remove(key);
      } else {
         obj.add(key, array);
      }
   }

   protected void handlePackEntry(QuestEditorModels.EditorEntry entry) {
      if ("__builtin_pack__".equals(entry.id)) {
         this.currentPack = QuestEditorPackFiles.builtinPack();
         this.invalidateQuestListIndex();
         this.selectedEntryId = "__builtin_pack__";
         if (!QuestEditorPackFiles.ensurePack(this.currentPack)) {
            this.setError(trs("error.open_pack_failed"));
         } else {
            this.setMode(QuestEditorModels.Mode.QUEST_LIST);
         }
      } else {
         this.currentPack = QuestEditorPackFiles.findPackByName(entry.id);
         this.invalidateQuestListIndex();
         if (this.currentPack == null) {
            this.statusMessage = trs("status.pack_not_found");
            this.statusColor = 16744576;
         } else if (!this.currentPack.legacy) {
            if (!QuestEditorPackFiles.ensurePack(this.currentPack)) {
               this.setError(trs("error.open_pack_failed"));
            } else {
               String refreshedNamespace = QuestEditorPackFiles.findNamespace(this.currentPack.root);
               if (refreshedNamespace != null && !refreshedNamespace.isBlank() && !refreshedNamespace.equals(this.currentPack.namespace)) {
                  this.currentPack = new QuestEditorModels.QuestPack(
                     this.currentPack.name, refreshedNamespace, this.currentPack.root, this.currentPack.legacy, this.currentPack.enabled
                  );
                  this.invalidateQuestListIndex();
               }

               this.setMode(QuestEditorModels.Mode.QUEST_LIST);
            }
         }
      }
   }

   protected void handlePackMenuEntry(QuestEditorModels.EditorEntry entry) {
      if ("__categories__".equals(entry.id)) {
         this.setMode(QuestEditorModels.Mode.CATEGORY_LIST);
      } else if ("__subcategories__".equals(entry.id)) {
         this.setMode(QuestEditorModels.Mode.SUBCATEGORY_LIST);
      } else {
         if ("__quests__".equals(entry.id)) {
            this.setMode(QuestEditorModels.Mode.QUEST_LIST);
         }
      }
   }

   protected void handleCategoryEntry(QuestEditorModels.EditorEntry entry) {
      if ("__new__".equals(entry.id)) {
         this.showCategoryEditor(new QuestEditorModels.CategoryData(), null);
      } else if (this.currentPack != null) {
         QuestEditorModels.CategoryData data = this.categoryData(entry.id);
         if (data == null) {
            this.statusMessage = trs("status.category_load_failed");
            this.statusColor = 16744576;
         } else {
            this.showCategoryEditor(data, data.path);
         }
      }
   }

   protected void handleSubCategoryEntry(QuestEditorModels.EditorEntry entry) {
      if ("__new__".equals(entry.id)) {
         this.showSubCategoryEditor(new QuestEditorModels.SubCategoryData(), null);
      } else if (this.currentPack != null) {
         QuestEditorModels.SubCategoryData data = QuestEditorJsonFiles.loadSubCategory(this.currentPack, entry.id);
         if (data == null) {
            this.statusMessage = trs("status.subcategory_load_failed");
            this.statusColor = 16744576;
         } else {
            this.showSubCategoryEditor(data, data.path);
         }
      }
   }

   protected void handleQuestEntry(QuestEditorModels.EditorEntry entry) {
      if (entry.kind == QuestEditorModels.EditorEntryKind.CATEGORY_HEADER) {
         if (!this.collapsedQuestCategories.add(entry.id)) {
            this.collapsedQuestCategories.remove(entry.id);
         }

         this.rememberQuestListCollapseState();
         this.refreshLeftList();
      } else if (entry.kind == QuestEditorModels.EditorEntryKind.SUBCATEGORY_HEADER) {
         if (!this.collapsedQuestSubCategories.add(entry.id)) {
            this.collapsedQuestSubCategories.remove(entry.id);
         }

         this.rememberQuestListCollapseState();
         this.refreshLeftList();
      } else if ("__new__".equals(entry.id)) {
         QuestEditorModels.QuestEntryData data = new QuestEditorModels.QuestEntryData();
         data.category = this.treeCategoryId;
         this.showQuestEditor(data, null);
      } else if (this.currentPack != null) {
         QuestEditorModels.QuestEntryData data = this.questListIndex().questDataByEntryId.get(entry.id);
         if (data == null) {
            this.statusMessage = trs("status.quest_load_failed");
            this.statusColor = 16744576;
         } else {
            this.showQuestEditor(data, data.path);
         }
      }
   }

   protected void showPackCreate() {
      this.editorType = QuestEditorModels.EditorType.PACK_CREATE;
      this.editingPath = null;
      this.packNameBox.setValue("");
      this.packIconPathBox.setValue("");
      this.setActiveFields(
         List.of(this.field(trs("field.display"), this.packNameBox), this.field(trs("field.import_existing_questline"), this.ftbImportSection))
      );
      this.saveButton.setMessage(tr("create"));
      this.saveButton.visible = true;
      this.saveButton.active = true;
      this.markCurrentEditorUnsaved();
      this.updateBackButtonVisibility();
   }

   protected void showPackOptions(QuestEditorModels.QuestPack pack) {
      if (pack != null) {
         this.editorType = QuestEditorModels.EditorType.PACK_OPTIONS;
         this.editingPath = null;
         QuestEditorModels.PackMeta meta = QuestEditorPackFiles.readPackMeta(pack.root, pack.name);
         this.packNameBox.setValue(this.safe(pack.name));
         this.packIconPathBox.setValue(this.safe(meta.iconPath));
         this.refreshPackBackups(pack);
         List<QuestEditorModels.FormField> fields = new ArrayList<>();
         fields.add(this.field(trs("field.display"), this.packNameBox));
         this.setActiveFields(fields);
         this.saveButton.setMessage(tr("save"));
         this.saveButton.visible = true;
         this.saveButton.active = true;
         if (this.exportPackButton != null) {
            this.exportPackButton.visible = true;
            this.exportPackButton.active = true;
         }

         this.markCurrentEditorLoaded(true);
         this.updateBackButtonVisibility();
      }
   }

   protected String questListCollapseStateKey() {
      return this.currentPack != null && this.currentPack.root != null ? this.currentPack.root.toAbsolutePath().normalize().toString() : "";
   }

   protected void restoreQuestListCollapseState() {
      String key = this.questListCollapseStateKey();
      this.collapsedQuestCategories.clear();
      this.collapsedQuestSubCategories.clear();
      if (!key.isBlank()) {
         this.collapsedQuestCategories.addAll(QUEST_CATEGORY_COLLAPSE_STATES.getOrDefault(key, Set.of()));
         this.collapsedQuestSubCategories.addAll(QUEST_SUBCATEGORY_COLLAPSE_STATES.getOrDefault(key, Set.of()));
      }
   }

   protected void rememberQuestListCollapseState() {
      String key = this.questListCollapseStateKey();
      if (!key.isBlank()) {
         QUEST_CATEGORY_COLLAPSE_STATES.put(key, new HashSet<>(this.collapsedQuestCategories));
         QUEST_SUBCATEGORY_COLLAPSE_STATES.put(key, new HashSet<>(this.collapsedQuestSubCategories));
      }
   }

   protected void showCategoryEditor(QuestEditorModels.CategoryData data, Path sourcePath) {
      this.editorType = QuestEditorModels.EditorType.CATEGORY;
      this.editingPath = sourcePath;
      this.catIdBox.setValue(this.safe(data.id));
      this.catIdBox.setEditable(sourcePath == null);
      this.catNameBox.setValue(this.safe(data.name));
      this.resetTranslationRows(false, data.nameTranslations);
      this.catIconBox.setValue(this.safe(data.icon));
      this.setCategoryBackgroundValue(data.background);
      this.catBackgroundScaleSlider.setScale(this.parseFloat(data.backgroundTileScale, 0.5F));
      boolean darkeningEnabled = this.parseBool(data.backgroundDarkening, false);
      this.catBackgroundDarkeningToggle.setState(darkeningEnabled);
      this.catBackgroundOpacitySlider.setOpacity(darkeningEnabled ? this.parseFloat(data.backgroundDarkeningOpacity, 0.45F) : 0.0F);
      this.resetCategoryBackgroundAutosaveState();
      this.catDependencyBox.setValue(this.safe(data.dependency));
      this.catAutoCompleteToggle.setState(this.parseBool(data.autoComplete, false));
      this.catLayoutSelector.setTreeLayout("tree".equalsIgnoreCase(data.layout));
      this.categorySubCategorySection.setEntries(this.categorySubCategories(data.id));
      this.applyCategoryEditorFields();
      this.saveButton.setMessage(tr("save"));
      this.saveButton.visible = true;
      this.saveButton.active = true;
      this.markCurrentEditorLoaded(sourcePath != null);
      this.updateBackButtonVisibility();
   }

   protected void applyCategoryEditorFields() {
      if (this.editorType == QuestEditorModels.EditorType.CATEGORY) {
         float previousScroll = this.editorScroll;
         List<QuestEditorModels.FormField> fields = new ArrayList<>();
         if (Config.showIdField()) {
            fields.add(this.field(trs("field.id"), this.catIdBox));
         }

         fields.add(this.field(trs("field.display"), this.catNameBox));
         fields.add(this.field(trs("field.category_type"), this.catLayoutSelector));
         fields.add(this.field(trs("field.category_background_help"), this.catBackgroundBox));
         if (!this.encodedCategoryBackground().isBlank() && this.catBackgroundMode != QuestEditorScreen.CategoryBackgroundMode.FULL_IMAGE) {
            fields.add(this.field(trs("field.background_tile_scale"), this.catBackgroundScaleSlider));
         }

         fields.add(this.field(trs("field.background_darkening"), this.catBackgroundOpacitySlider));
         if (!this.catLayoutSelector.isTreeLayout()) {
            fields.add(this.field(trs("field.unlock_quest"), this.catDependencyBox));
            fields.add(this.field(trs("field.auto_complete") + " (" + trs("tooltip.auto_complete_category") + ")", this.catAutoCompleteToggle));
            fields.add(this.field(trs("field.subcategories"), this.categorySubCategorySection));
         }

         this.setActiveFields(fields);
         this.editorScroll = previousScroll;
      }
   }

   protected void setCategoryBackgroundValue(String encoded) {
      String value = this.safe(encoded).trim();
      if (value.startsWith("custom_tile:")) {
         this.catBackgroundMode = QuestEditorScreen.CategoryBackgroundMode.CUSTOM_TILEABLE;
         value = value.substring("custom_tile:".length());
      } else if (value.startsWith("full:")) {
         this.catBackgroundMode = QuestEditorScreen.CategoryBackgroundMode.FULL_IMAGE;
         value = value.substring("full:".length());
      } else {
         this.catBackgroundMode = QuestEditorScreen.CategoryBackgroundMode.TILEABLE;
         if (value.startsWith("tile:")) {
            value = value.substring("tile:".length());
         }
      }

      if (this.catBackgroundBox != null) {
         this.catBackgroundBox.setValue(value);
      }
   }

   protected String encodedCategoryBackground() {
      String value = this.safe(this.catBackgroundBox == null ? "" : this.catBackgroundBox.getValue()).trim();
      if (value.isBlank()) {
         return "";
      }

      return switch (this.catBackgroundMode) {
         case TILEABLE -> value;
         case CUSTOM_TILEABLE -> "custom_tile:" + value;
         case FULL_IMAGE -> "full:" + value;
      };
   }

   protected void cycleCategoryBackgroundMode() {
      this.catBackgroundMode = switch (this.catBackgroundMode) {
         case TILEABLE -> QuestEditorScreen.CategoryBackgroundMode.CUSTOM_TILEABLE;
         case CUSTOM_TILEABLE -> QuestEditorScreen.CategoryBackgroundMode.FULL_IMAGE;
         case FULL_IMAGE -> QuestEditorScreen.CategoryBackgroundMode.TILEABLE;
      };
      if (this.catBackgroundBox != null) {
         this.catBackgroundBox.setValue("");
      }

      if (this.catBackgroundScaleSlider != null) {
         this.catBackgroundScaleSlider.active = this.catBackgroundMode != QuestEditorScreen.CategoryBackgroundMode.FULL_IMAGE;
      }

      this.applyCategoryEditorFields();
      this.queueCategoryBackgroundAutosave(true);
   }

   protected void openCategoryBackgroundPicker() {
      if (this.catBackgroundMode != QuestEditorScreen.CategoryBackgroundMode.TILEABLE) {
         QuestEditorCustomIcons.reload();
      }

      this.openIconItemPicker(this.catBackgroundBox);
      this.itemPickerTab = this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.TILEABLE
         ? QuestEditorModels.ItemPickerTab.CREATIVE
         : QuestEditorModels.ItemPickerTab.CUSTOM;
      if (this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.FULL_IMAGE) {
         this.statusMessage = trs("status.full_image_background_help");
         this.statusColor = -1;
      } else if (this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.CUSTOM_TILEABLE) {
         this.statusMessage = trs("status.tile_background_help");
         this.statusColor = -1;
      }
   }

   protected void showSubCategoryEditor(QuestEditorModels.SubCategoryData data, Path sourcePath) {
      this.editorType = QuestEditorModels.EditorType.SUBCATEGORY;
      this.editingPath = sourcePath;
      this.subIdBox.setValue(this.safe(data.id));
      this.subIdBox.setEditable(sourcePath == null);
      this.setDropdownBoxValue(this.subCategoryBox, this.safe(data.category));
      this.subNameBox.setValue(this.safe(data.name));
      this.resetTranslationRows(false, data.nameTranslations);
      this.subIconBox.setValue(this.safe(data.icon));
      this.subDefaultOpenToggle.setState(this.parseBool(data.defaultOpen, true));
      List<QuestEditorModels.FormField> fields = new ArrayList<>();
      fields.add(this.field(trs("field.category_id"), this.subCategoryBox));
      fields.add(this.field(trs("field.display"), this.subNameBox));
      fields.add(this.field(trs("field.default_open") + " (" + trs("tooltip.default_open") + ")", this.subDefaultOpenToggle));
      this.setActiveFields(fields);
      this.saveButton.setMessage(tr("save"));
      this.saveButton.visible = true;
      this.saveButton.active = true;
      this.markCurrentEditorLoaded(sourcePath != null);
      this.updateBackButtonVisibility();
   }

   protected void showQuestEditor(QuestEditorModels.QuestEntryData data, Path sourcePath) {
      this.editorType = QuestEditorModels.EditorType.QUEST;
      this.editingPath = sourcePath;
      this.disarmDeleteConfirm();
      this.questIdBox.setValue(this.safe(data.id));
      this.questIdBox.setEditable(sourcePath == null);
      this.questNameBox.setValue(this.safe(data.name));
      this.resetTranslationRows(false, data.nameTranslations);
      this.questIconBox.setValue(this.safe(data.icon).isBlank() ? "boundless:quest_book" : this.safe(data.icon));
      this.questDescriptionBox.setValue(this.safe(data.description));
      this.resetTranslationRows(true, data.descriptionTranslations);
      this.questMediaSelector.setValue(this.safe(data.media));
      QuestEditor.QuestCategorySelection previousSelection = sourcePath == null && this.safe(data.category).isBlank() && this.currentPack != null
         ? LAST_QUEST_CATEGORY_SELECTIONS.get(this.currentPack.name)
         : null;
      this.setDropdownBoxValue(this.questCategoryBox, previousSelection == null ? this.safe(data.category) : previousSelection.category());
      this.setDropdownBoxValue(this.questSubCategoryBox, previousSelection == null ? this.safe(data.subCategory) : previousSelection.subCategory());
      this.setEntryRowsFromRaw(QuestEditorModels.EntryRowKind.DEPENDENCY, this.safe(data.dependencies));
      this.questIncompatibleDependencies = this.safe(data.incompatibleDependencies);
      this.setDependencyLockState(this.parseBool(data.lockAfterDependency, false));
      this.questOptionalToggle.setState(this.parseBool(data.optional, false));
      this.questRepeatableToggle.setState(this.parseBool(data.repeatable, false));
      this.questAutoCompleteToggle.setState(this.parseBool(data.autoComplete, false));
      this.questHiddenUnderDependencyToggle.setState(this.parseBool(data.hiddenUnderDependency, false));
      this.questTreeX = parseInt(data.treeX, -1);
      this.questTreeY = parseInt(data.treeY, -1);
      this.questTreeBackgroundSelector.setBackground(data.treeBackground);
      this.questTreeOrigin = this.parseBool(data.treeOrigin, false);
      this.questImportWarnings = data.importWarnings == null ? List.of() : List.copyOf(data.importWarnings);
      this.setEntryRowsFromRaw(QuestEditorModels.EntryRowKind.COMPLETION, QuestEditorEntryCodec.completionJsonToEntries(this.safe(data.completionJson)));
      this.setEntryRowsFromRaw(QuestEditorModels.EntryRowKind.REWARD, QuestEditorEntryCodec.rewardJsonToEntries(this.safe(data.rewardJson)));
      this.loadedQuestType = this.safe(data.type);
      this.questDescriptionBox.scrollToTop();
      this.questCompletionBox.scrollToTop();
      this.questRewardBox.scrollToTop();
      this.questOrderToken = QuestEditorNaming.orderFromPath(sourcePath);
      this.applyQuestEditorFields();
      this.saveButton.setMessage(tr("save"));
      this.saveButton.visible = true;
      this.saveButton.active = true;
      this.markCurrentEditorLoaded(sourcePath != null);
      this.updateBackButtonVisibility();
   }

   protected void applyQuestEditorFields() {
      float previousScroll = this.editorScroll;
      List<QuestEditorModels.FormField> fields = new ArrayList<>();
      if (Config.showIdField()) {
         fields.add(this.field(trs("field.id"), this.questIdBox));
      }

      fields.add(this.field(trs("field.display"), this.questNameBox));
      fields.add(this.field(trs("field.description"), this.questDescriptionBox));
      fields.add(this.field(trs("field.image_or_media"), this.questMediaSelector));
      fields.add(this.field(trs("field.category_required"), this.questCategoryBox));
      if (!this.dropdownBoxValue(this.questCategoryBox).isBlank()) {
         fields.add(this.field(trs("field.subcategory"), this.questSubCategoryBox));
      } else if (this.questSubCategoryBox != null) {
         this.setDropdownBoxValue(this.questSubCategoryBox, "");
      }

      fields.add(this.field(trs("field.dependencies"), this.questDependenciesBox));
      if (this.isTreePack()) {
         fields.add(this.field(trs("field.quest_node_background"), this.questTreeBackgroundSelector));
      }

      fields.add(this.field(trs("field.flags"), this.questOptionalToggle));
      fields.add(this.field(trs("field.completion"), this.questCompletionBox));
      fields.add(this.field(trs("field.reward"), this.questRewardBox));
      this.setActiveFields(fields);
      this.editorScroll = previousScroll;
   }

   protected void saveCurrent() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null || this.editorType == QuestEditorModels.EditorType.PACK_CREATE) {
            this.statusMessage = "";
            this.statusColor = 10526880;
            if (this.editorType == QuestEditorModels.EditorType.PACK_CREATE) {
               this.savePackCreate();
            } else if (this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS) {
               this.savePackOptions();
            } else if (this.editorType == QuestEditorModels.EditorType.CATEGORY) {
               this.saveCategory();
            } else if (this.editorType == QuestEditorModels.EditorType.SUBCATEGORY) {
               this.saveSubCategory();
            } else {
               if (this.editorType == QuestEditorModels.EditorType.QUEST) {
                  this.saveQuest();
               }
            }
         }
      }
   }

   protected void savePackCreate() {
      if (this.ensureEditorAccess()) {
         String name = QuestEditorNaming.cleanPackName(this.packNameBox.getValue());
         if (!Objects.equals(name, this.safe(this.packNameBox.getValue()))) {
            this.packNameBox.setValue(name);
         }

         String namespace = QuestEditorPackFiles.namespaceFromPackName(name);
         if (!QuestEditorPackFiles.hasPackNameContent(name)) {
            this.setError(trs("error.pack_name_required"));
         } else if (QuestEditorPackFiles.isInvalidPackFolderName(name)) {
            this.setError(trs("error.invalid_pack_name"));
         } else if (QuestEditorPackFiles.isInvalidNamespace(namespace)) {
            this.setError(trs("error.invalid_namespace"));
         } else {
            Path root = QuestEditorPackFiles.packsRoot().resolve(name);
            if (Files.exists(root)) {
               this.setError(trs("error.pack_exists"));
            } else {
               try {
                  Files.createDirectories(root.getParent());
                  Files.createDirectories(root);
                  String iconPath = QuestEditorPackFiles.cleanIconId(this.packIconPathBox.getValue());
                  QuestEditorPackFiles.writePackMeta(root, name, "Boundless Quest Pack: " + name, iconPath, true);
                  QuestEditorModels.QuestPack pack = new QuestEditorModels.QuestPack(name, namespace, root, false, true);
                  pack.ensureDirs();
                  this.currentPack = pack;
                  QuestEditorPackFiles.backupPack(this.currentPack, "created");
                  this.treeCategoryId = "";
                  this.setMode(QuestEditorModels.Mode.QUEST_LIST);
                  this.stagePackChange(pack, trs("status.pack_staged"));
               } catch (Exception e) {
                  this.setError(trs("error.create_pack_failed"));
               }
            }
         }
      }
   }

   protected void selectFtbQuestImportFolder() {
      if (!this.ftbImportRunning) {
         Path defaultFolder = this.minecraft.gameDirectory.toPath().resolve("config").resolve("ftbquests").resolve("quests");
         if (!Files.isDirectory(defaultFolder)) {
            defaultFolder = this.minecraft.gameDirectory.toPath().resolve("config");
         }

         String selected = QuestNativeDialogs.openFile("Select any FTB Quests data or chapter file", defaultFolder, List.of("*.snbt", "*.json5", "*.json"));
         if (selected != null && !selected.isBlank()) {
            this.beginFtbQuestImport(Path.of(selected));
         }
      }
   }

   protected void beginFtbQuestImport(Path sourceFolder) {
      if (this.ensureEditorAccess()) {
         String requestedName = QuestEditorNaming.cleanPackName(this.packNameBox.getValue());
         if (requestedName.isBlank()) {
            requestedName = QuestEditorNaming.nextCopyPack("ftb-quests-import");
            this.packNameBox.setValue(requestedName);
         }

         if (QuestEditorPackFiles.isInvalidPackFolderName(requestedName)) {
            this.setError(trs("error.valid_pack_name_before_import"));
         } else if (Files.exists(QuestEditorPackFiles.packsRoot().resolve(requestedName))) {
            this.setError(trs("error.pack_exists"));
         } else {
            this.ftbImportRunning = true;
            this.statusMessage = trs("status.importing_ftb");
            this.statusColor = -1;
            String packName = requestedName;
            CompletableFuture.<FtbQuestImporter.ImportResult>supplyAsync(() -> {
               try {
                  return FtbQuestImporter.importPack(sourceFolder, QuestEditorPackFiles.packsRoot(), packName);
               } catch (IOException exception) {
                  throw new CompletionException(exception);
               }
            }, Util.ioPool()).whenComplete((result, error) -> this.minecraft.execute(() -> this.finishFtbQuestImport(result, error)));
         }
      }
   }

   protected void finishFtbQuestImport(FtbQuestImporter.ImportResult result, Throwable error) {
      this.ftbImportRunning = false;
      if (!BoundlessPermissions.canManageQuests()) {
         if (result != null && result.pack() != null) {
            try {
               QuestEditorPackFiles.deleteDirectory(result.pack().root);
            } catch (IOException var5) {
            }
         }

         this.ensureEditorAccess();
      } else if (error == null && result != null) {
         try {
            this.currentPack = result.pack();
            this.currentPack.ensureDirs();
            this.selectedEntryId = this.currentPack.name;
            String importStatus = "Imported "
               + result.quests()
               + " quests from "
               + result.chapters()
               + " chapters ("
               + result.warnings().size()
               + " warning"
               + (result.warnings().size() == 1 ? "" : "s")
               + ")";
            this.stagePackChange(this.currentPack, importStatus);
            this.questListIndexCache = result.questIndex();
            this.questListIndexPackRoot = this.currentPack.root;
            QuestEditorPackFiles.queueBackupPack(this.currentPack, "ftb-imported");
            this.setMode(QuestEditorModels.Mode.QUEST_LIST);
            this.statusMessage = importStatus;
            this.statusColor = 10551200;
         } catch (IOException exception) {
            this.setError(trs("error.ftb_pack_open_failed", this.safe(exception.getMessage())));
         }
      } else {
         Throwable cause = error;

         while (cause != null && cause.getCause() != null && (cause instanceof CompletionException || cause.getMessage() == null)) {
            cause = cause.getCause();
         }

         String message = cause != null && cause.getMessage() != null ? cause.getMessage() : "Unknown error";
         BoundlessMod.LOGGER.error("Failed to import FTB Quests: {}", message, cause);
         this.setError(trs("error.ftb_import_failed", message));
      }
   }

   protected void savePackOptions() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null) {
            String requestedName = QuestEditorNaming.cleanPackName(this.packNameBox.getValue());
            if (!Objects.equals(requestedName, this.safe(this.packNameBox.getValue()))) {
               this.packNameBox.setValue(requestedName);
            }

            String requestedNamespace = QuestEditorPackFiles.namespaceFromPackName(requestedName);
            if (!QuestEditorPackFiles.hasPackNameContent(requestedName)) {
               this.setError(trs("error.pack_name_required"));
            } else if (QuestEditorPackFiles.isInvalidPackFolderName(requestedName)) {
               this.setError(trs("error.invalid_pack_name"));
            } else {
               Path oldRoot = this.currentPack.root;
               String oldName = this.currentPack.name;
               String oldNamespace = this.currentPack.namespace;
               Path newRoot = oldRoot;
               if (!requestedName.equals(oldName)) {
                  newRoot = QuestEditorPackFiles.packsRoot().resolve(requestedName);
                  if (Files.exists(newRoot)) {
                     this.setError(trs("error.pack_exists"));
                     return;
                  }
               }

               try {
                  if (!requestedName.equals(oldName)) {
                     Files.move(oldRoot, newRoot);
                  }

                  if (!Objects.equals(this.currentPack.namespace, requestedNamespace) && !this.currentPack.namespace.isBlank()) {
                     Path dataRoot = newRoot.resolve("data");
                     Path oldNamespaceDir = dataRoot.resolve(this.currentPack.namespace);
                     Path newNamespaceDir = dataRoot.resolve(requestedNamespace);
                     if (Files.exists(oldNamespaceDir) && Files.exists(newNamespaceDir)) {
                        this.setError(trs("error.namespace_exists"));
                        return;
                     }

                     if (Files.exists(oldNamespaceDir) && !Files.exists(newNamespaceDir)) {
                        Files.createDirectories(dataRoot);
                        Files.move(oldNamespaceDir, newNamespaceDir);
                     }
                  }

                  String description = "Boundless Quest Pack: " + requestedName;
                  String iconPath = QuestEditorPackFiles.cleanIconId(this.packIconPathBox.getValue());
                  QuestEditorModels.PackMeta meta = QuestEditorPackFiles.readPackMeta(newRoot, requestedName);
                  QuestEditorPackFiles.writePackMeta(newRoot, requestedName, description, iconPath, this.currentPack.enabled);
                  this.currentPack = new QuestEditorModels.QuestPack(
                     requestedName, requestedNamespace, newRoot, this.currentPack.legacy, this.currentPack.enabled
                  );
                  this.invalidateQuestListIndex();
                  this.currentPack.ensureDirs();
                  this.selectedEntryId = this.currentPack.name;
                  this.leftList.setSelectedId(this.selectedEntryId);
                  if (!requestedName.equals(oldName)) {
                     this.stagedPacks.remove(oldName);
                     this.stagedDeletedPackNames.remove(oldName);
                     QuestEditorPackFiles.deleteAppliedPackArtifactsSafe(oldName);
                  }

                  this.stagePackChange(this.currentPack, trs("status.pack_options_saved"));
                  QuestEditorPackFiles.backupPack(this.currentPack, "saved");
                  this.refreshLeftList();
                  this.showPackOptions(this.currentPack);
                  this.markCurrentEditorSaved();
               } catch (IOException e) {
                  this.setError(trs("error.save_pack_options_failed"));
               }
            }
         }
      }
   }

   protected void saveCategory() {
      if (this.ensureEditorAccess()) {
         String id = savedEntryId(this.editingPath, this.catIdBox, this.catNameBox);
         this.catIdBox.setValue(id);
         if (id.isBlank()) {
            this.setError(trs("error.category_id_required"));
         } else {
            this.selectedEntryId = id;
            this.treeCategoryId = id;
            JsonObject obj = this.buildCategoryJson(id);
            if (obj != null) {
               Path target = this.currentPack.categoriesDir.resolve(id + ".json");
               this.saveJson(obj, target, this.editingPath);
               if (this.editingPath != null) {
                  QuestEditorPackFiles.mirrorPackDirectorySafe(this.currentPack, this.isSingleplayerAuthoritySession());
                  Minecraft.getInstance().execute(() -> {
                     QuestData.loadClient(true);
                     QuestPanelClient.applyConfigChanges();
                  });
               }
            }
         }
      }
   }

   protected void saveSubCategory() {
      if (this.ensureEditorAccess()) {
         String id = this.editingPath == null
            ? this.nextAvailableSubCategoryId(QuestEditorNaming.idFromDisplayName(this.subNameBox.getValue()))
            : this.safe(this.subIdBox.getValue()).trim();
         this.subIdBox.setValue(id);
         if (id.isBlank()) {
            this.setError(trs("error.subcategory_id_required"));
         } else {
            this.selectedEntryId = id;
            JsonObject obj = this.buildSubCategoryJson(id);
            if (obj != null) {
               Path target = this.currentPack.subCategoriesDir.resolve(id + ".json");
               this.saveJson(obj, target, this.editingPath);
            }
         }
      }
   }

   protected JsonObject buildCategoryJson(String id) {
      JsonObject category = QuestEditorJsonBuilder.buildCategory(
         id,
         this.catNameBox.getValue(),
         this.translationValues(false),
         this.catIconBox.getValue(),
         this.resolveCategoryOrder(id),
         this.catDependencyBox.getValue(),
         this.catAutoCompleteToggle.isOn(),
         this.encodedCategoryBackground(),
         this.catBackgroundScaleSlider.getScale(),
         this.categoryBackgroundDarkeningEnabled(),
         this.catBackgroundOpacitySlider.getOpacity(),
         this::setError
      );
      if (category != null) {
         QuestEditorJsonBuilder.preserveCategoryStickers(category, QuestEditorJsonFiles.readJson(this.editingPath));
         if (this.catLayoutSelector.isTreeLayout()) {
            category.addProperty("layout", "tree");
         }
      }

      return category;
   }

   protected JsonObject buildSubCategoryJson(String id) {
      return QuestEditorJsonBuilder.buildSubCategory(
         id,
         this.dropdownBoxValue(this.subCategoryBox),
         this.subNameBox.getValue(),
         this.translationValues(false),
         this.subIconBox.getValue(),
         this.resolveSubCategoryOrder(id),
         this.subDefaultOpenToggle.isOn(),
         this::setError
      );
   }

   protected int resolveCategoryOrder(String categoryId) {
      int existing = QuestEditorJsonFiles.readOrderFromPath(this.editingPath, -1);
      if (existing >= 0) {
         return existing;
      }

      if (this.currentPack == null) {
         return 0;
      }

      int max = -1;

      for (QuestEditorModels.NamedEntry entry : QuestEditorJsonFiles.listCategoryEntries(this.currentPack)) {
         if (entry != null && entry.id != null && !entry.id.equals(categoryId)) {
            int order = QuestEditorJsonFiles.readOrderFromPath(entry.path, -1);
            if (order > max) {
               max = order;
            }
         }
      }

      return Math.max(0, max + 1);
   }

   protected int resolveSubCategoryOrder(String subCategoryId) {
      int existing = QuestEditorJsonFiles.readOrderFromPath(this.editingPath, -1);
      if (existing >= 0) {
         return existing;
      }

      if (this.currentPack == null) {
         return 0;
      }

      int max = -1;

      for (QuestEditorModels.NamedEntry entry : QuestEditorJsonFiles.listSubCategoryEntries(this.currentPack)) {
         if (entry != null && entry.id != null && !entry.id.equals(subCategoryId)) {
            int order = QuestEditorJsonFiles.readOrderFromPath(entry.path, -1);
            if (order > max) {
               max = order;
            }
         }
      }

      return Math.max(0, max + 1);
   }

   protected void saveQuest() {
      if (this.ensureEditorAccess()) {
         String id = savedEntryId(this.editingPath, this.questIdBox, this.questNameBox);
         this.questIdBox.setValue(id);
         this.selectedEntryId = id;
         JsonObject obj = this.buildQuestJson(id);
         if (obj != null) {
            String orderToken = this.questOrderTokenForSave(id);
            Path target = this.currentPack.questsDir.resolve(QuestEditorQuestOrdering.questFileBaseName(id, orderToken) + ".json");
            this.questOrderToken = orderToken;
            this.saveJson(obj, target, this.editingPath);
            if (this.editingPath != null) {
               this.rememberQuestCategorySelection();
            }
         }
      }
   }

   protected static String questIdFromName(String name) {
      return QuestEditorNaming.idFromDisplayName(name);
   }

   protected static String savedEntryId(Path existingPath, EditBox idBox, EditBox nameBox) {
      String currentValue = idBox == null ? "" : idBox.getValue();
      String currentId = currentValue == null ? "" : currentValue.trim();
      return existingPath == null && !Config.showIdField() ? questIdFromName(nameBox == null ? "" : nameBox.getValue()) : currentId;
   }

   protected static String savedEntryId(Path existingPath, EditBox idBox, ScaledMultiLineEditBox nameBox) {
      String currentValue = idBox == null ? "" : idBox.getValue();
      String currentId = currentValue == null ? "" : currentValue.trim();
      return existingPath == null && !Config.showIdField() ? questIdFromName(nameBox == null ? "" : nameBox.getValue()) : currentId;
   }

   protected void rememberQuestCategorySelection() {
      if (this.currentPack != null) {
         LAST_QUEST_CATEGORY_SELECTIONS.put(
            this.currentPack.name,
            new QuestEditor.QuestCategorySelection(this.dropdownBoxValue(this.questCategoryBox), this.dropdownBoxValue(this.questSubCategoryBox))
         );
      }
   }

   protected JsonObject buildQuestJson(String id) {
      this.syncEntryBackingValues();
      QuestEditorJsonBuilder.QuestBuildFields fields = new QuestEditorJsonBuilder.QuestBuildFields();
      fields.id = id;
      fields.duplicateQuestId = this.isDuplicateQuestId(this.safe(id).trim());
      fields.name = this.questNameBox.getValue();
      fields.nameTranslations = this.translationValues(false);
      fields.icon = this.questIconBox.getValue();
      fields.description = this.questDescriptionBox.getValue();
      fields.descriptionTranslations = this.translationValues(true);
      fields.media = this.questMediaSelector.value();
      fields.category = this.dropdownBoxValue(this.questCategoryBox);
      fields.subCategory = this.dropdownBoxValue(this.questSubCategoryBox);
      fields.optional = this.questOptionalToggle.isOn();
      fields.repeatable = this.questRepeatableToggle.isOn();
      fields.autoComplete = this.questAutoCompleteToggle.isOn();
      fields.hiddenUnderDependency = this.questHiddenUnderDependencyToggle.isOn();
      fields.lockAfterDependency = this.dependencyLockState();
      fields.loadedQuestType = this.loadedQuestType;
      fields.dependencies = this.collectDependencyEntries();
      fields.incompatibleDependencies = QuestEditorEntryCodec.extractEntryLines(this.questIncompatibleDependencies);
      fields.completionRaw = this.questCompletionBox.getValue();
      fields.rewardRaw = this.questRewardBox.getValue();
      fields.treeX = this.questTreeX;
      fields.treeY = this.questTreeY;
      fields.treeBackground = this.questTreeBackgroundSelector.background();
      fields.treeOrigin = this.questTreeOrigin;
      fields.importWarnings = this.questImportWarnings;
      return QuestEditorJsonBuilder.buildQuest(fields, this::setError);
   }

   protected void saveJson(JsonObject obj, Path target, Path original) {
      if (this.ensureEditorAccess()) {
         try {
            QuestEditorModels.QuestEntryData previousQuest = this.editorType == QuestEditorModels.EditorType.QUEST && this.questListIndexCache != null
               ? this.questListIndexCache.questDataByEntryId.get(this.selectedEntryId)
               : null;
            String previousTreeSignature = this.treeQuestSignature(previousQuest);
            QuestPackStorage.writeJsonAtomically(this.gson, obj, target);
            if (original != null && !original.equals(target)) {
               QuestPackStorage.archiveReplacedFile(
                  this.currentPack == null ? null : this.currentPack.root, this.currentPack == null ? null : this.currentPack.name, original, "renamed"
               );
               Files.deleteIfExists(original);
            }

            this.editingPath = target;
            this.markCurrentEditorSaved();
            boolean questSave = this.editorType == QuestEditorModels.EditorType.QUEST
               && this.questListIndexCache != null
               && Objects.equals(this.questListIndexPackRoot, this.currentPack.root);
            if (questSave) {
               QuestEditorQuestOrdering.upsertQuestListIndex(this.questListIndexCache, obj, target, original);
            }

            this.stagePackChange(this.currentPack, trs("status.saved_to_staging"), !questSave);
            QuestEditorPackFiles.queueBackupPack(this.currentPack, "saved");
            QuestEditorModels.QuestEntryData updatedQuest = questSave ? this.questListIndexCache.questDataByEntryId.get(this.selectedEntryId) : null;
            this.refreshLeftList(true, !questSave || !Objects.equals(previousTreeSignature, this.treeQuestSignature(updatedQuest)));
         } catch (IOException e) {
            this.setError(trs("error.save_failed", this.safe(e.getMessage())));
         }
      }
   }

   protected void duplicateCurrentPackAsIs() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null) {
            try {
               if (!QuestEditorPackFiles.ensurePack(this.currentPack)) {
                  this.setError(trs("error.open_pack_failed"));
                  return;
               }

               QuestEditorModels.PackMeta meta = QuestEditorPackFiles.readPackMeta(this.currentPack.root, this.currentPack.name);
               String duplicateName = this.nextAvailablePackName(this.currentPack.name);
               Path target = QuestEditorPackFiles.packsRoot().resolve(duplicateName);
               QuestEditorPackFiles.mirrorDirectory(this.currentPack.root, target);
               QuestEditorPackFiles.writePackMeta(target, duplicateName, this.safe(meta.description), this.safe(meta.iconPath), meta.enabled);
               QuestEditorModels.QuestPack duplicated = new QuestEditorModels.QuestPack(
                  duplicateName, this.currentPack.namespace, target, false, this.currentPack.enabled
               );
               duplicated.ensureDirs();
               this.currentPack = duplicated;
               QuestEditorPackFiles.backupPack(this.currentPack, "duplicated");
               this.invalidateQuestListIndex();
               this.selectedEntryId = duplicated.name;
               this.stagePackChange(duplicated, trs("status.pack_duplicated"));
               this.refreshLeftList();
               this.leftList.setSelectedId(this.selectedEntryId);
               this.showPackOptions(duplicated);
               this.markCurrentEditorSaved();
            } catch (IOException e) {
               this.setError(trs("error.duplicate_pack_failed"));
            }
         }
      }
   }

   protected void openPackDirectory() {
      if (this.ensureEditorAccess()) {
         try {
            if (this.currentPack == null || !QuestEditorPackFiles.ensurePack(this.currentPack)) {
               this.setError(trs("error.open_pack_failed"));
               return;
            }

            Path folder = this.currentPack.root;
            Files.createDirectories(folder);
            Blaze3D.openPath(folder);
         } catch (Exception e) {
            this.setError(trs("error.open_folder_failed"));
         }
      }
   }

   protected void openImportQuestPackDirectory() {
      if (this.ensureEditorAccess()) {
         Path importRoot = Config.boundlessConfigRoot();

         try {
            Files.createDirectories(importRoot);
            Blaze3D.openPath(importRoot);
            this.statusMessage = trs("status.place_questpacks");
            this.statusColor = 10526880;
         } catch (Exception e) {
            this.setError(trs("error.open_import_directory_failed"));
         }
      }
   }

   protected void duplicateQuest() {
      if (this.currentPack != null && this.editorType == QuestEditorModels.EditorType.QUEST) {
         String baseId = this.safe(this.questIdBox.getValue()).trim();
         if (baseId.isBlank()) {
            this.setError(trs("error.quest_id_required"));
         } else {
            String newId = this.nextAvailableQuestId(baseId);
            JsonObject obj = this.buildQuestJson(newId);
            if (obj != null) {
               this.selectedEntryId = newId;
               String orderToken = QuestEditorNaming.nextOrder(this.currentPack);
               Path target = this.currentPack.questsDir.resolve(QuestEditorQuestOrdering.questFileBaseName(newId, orderToken) + ".json");
               this.saveJson(obj, target, null);
               QuestEditorModels.QuestEntryData data = this.questListIndex().questDataByEntryId.get(newId);
               if (data != null) {
                  this.showQuestEditor(data, data.path);
               }
            }
         }
      }
   }

   protected void duplicateCategory() {
      if (this.currentPack != null && this.editorType == QuestEditorModels.EditorType.CATEGORY) {
         String baseId = this.safe(this.catIdBox.getValue()).trim();
         if (baseId.isBlank()) {
            this.setError(trs("error.category_id_required"));
         } else {
            String newId = this.nextAvailableCategoryId(baseId);
            JsonObject obj = this.buildCategoryJson(newId);
            if (obj != null) {
               this.selectedEntryId = newId;
               this.saveJson(obj, this.currentPack.categoriesDir.resolve(newId + ".json"), null);
               QuestEditorModels.CategoryData data = this.categoryData(newId);
               if (data != null) {
                  this.showCategoryEditor(data, data.path);
               }
            }
         }
      }
   }

   protected void duplicateSubCategory() {
      if (this.currentPack != null && this.editorType == QuestEditorModels.EditorType.SUBCATEGORY) {
         String baseId = this.safe(this.subIdBox.getValue()).trim();
         if (baseId.isBlank()) {
            this.setError(trs("error.subcategory_id_required"));
         } else {
            String newId = this.nextAvailableSubCategoryId(baseId);
            JsonObject obj = this.buildSubCategoryJson(newId);
            if (obj != null) {
               this.selectedEntryId = newId;
               this.saveJson(obj, this.currentPack.subCategoriesDir.resolve(newId + ".json"), null);
               QuestEditorModels.SubCategoryData data = QuestEditorJsonFiles.loadSubCategory(this.currentPack, newId);
               if (data != null) {
                  this.showSubCategoryEditor(data, data.path);
               }
            }
         }
      }
   }

   protected void duplicateCurrent() {
      if (this.ensureEditorAccess()) {
         if (this.mode == QuestEditorModels.Mode.PACK_MENU && this.currentPack != null) {
            this.duplicateCurrentPackAsIs();
         } else {
            switch (this.editorType) {
               case QUEST:
                  this.duplicateQuest();
                  break;
               case CATEGORY:
                  this.duplicateCategory();
                  break;
               case SUBCATEGORY:
                  this.duplicateSubCategory();
                  break;
               case PACK_OPTIONS:
                  this.duplicateCurrentPackAsIs();
            }
         }
      }
   }

   protected void deleteQuest() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && this.editorType == QuestEditorModels.EditorType.QUEST) {
            String id = this.safe(this.questIdBox.getValue()).trim();
            if (id.isBlank()) {
               this.setError(trs("error.quest_id_required"));
            } else {
               Path target = this.editingPath != null ? this.editingPath : this.currentPack.questsDir.resolve(id + ".json");

               try {
                  boolean deleted = Files.deleteIfExists(target);
                  this.disarmDeleteConfirm();
                  this.selectedEntryId = "";
                  this.clearEditor();
                  if (deleted) {
                     this.stageCurrentPackChange(trs("status.deletion_staged"));
                     this.refreshLeftList();
                     this.openCurrentCategorySettings();
                  } else {
                     this.statusMessage = trs("status.nothing_to_delete");
                     this.statusColor = 10526880;
                  }
               } catch (IOException e) {
                  this.setError(trs("error.delete_failed"));
               }
            }
         }
      }
   }

   protected void deleteCategory() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && this.editorType == QuestEditorModels.EditorType.CATEGORY) {
            String id = this.safe(this.catIdBox.getValue()).trim();
            if (id.isBlank()) {
               this.setError(trs("error.category_id_required"));
            } else {
               Path target = this.editingPath != null ? this.editingPath : this.currentPack.categoriesDir.resolve(id + ".json");

               try {
                  boolean deleted = Files.deleteIfExists(target);
                  this.disarmDeleteConfirm();
                  this.selectedEntryId = "";
                  this.clearEditor();
                  if (deleted) {
                     this.stageCurrentPackChange(trs("status.deletion_staged"));
                     List<QuestEditorModels.NamedEntry> categories = this.categoryEntries();
                     this.treeCategoryId = categories.isEmpty() ? "" : categories.getFirst().id;
                     this.refreshLeftList();
                     this.openCurrentCategorySettings();
                  } else {
                     this.statusMessage = trs("status.nothing_to_delete");
                     this.statusColor = 10526880;
                  }
               } catch (IOException e) {
                  this.setError(trs("error.delete_failed"));
               }
            }
         }
      }
   }

   protected void deleteSubCategory() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && this.editorType == QuestEditorModels.EditorType.SUBCATEGORY) {
            String id = this.safe(this.subIdBox.getValue()).trim();
            if (id.isBlank()) {
               this.setError(trs("error.subcategory_id_required"));
            } else {
               Path target = this.editingPath != null ? this.editingPath : this.currentPack.subCategoriesDir.resolve(id + ".json");

               try {
                  boolean deleted = Files.deleteIfExists(target);
                  this.disarmDeleteConfirm();
                  this.selectedEntryId = "";
                  this.clearEditor();
                  if (deleted) {
                     this.stageCurrentPackChange(trs("status.deletion_staged"));
                     this.refreshLeftList();
                     this.openCurrentCategorySettings();
                  } else {
                     this.statusMessage = trs("status.nothing_to_delete");
                     this.statusColor = 10526880;
                  }
               } catch (IOException e) {
                  this.setError(trs("error.delete_failed"));
               }
            }
         }
      }
   }

   protected void deleteCurrent() {
      if (this.mode == QuestEditorModels.Mode.PACK_MENU && this.currentPack != null) {
         this.deletePack(this.currentPack);
      } else {
         switch (this.editorType) {
            case QUEST:
               this.deleteQuest();
               break;
            case CATEGORY:
               this.deleteCategory();
               break;
            case SUBCATEGORY:
               this.deleteSubCategory();
               break;
            case PACK_OPTIONS:
               this.deletePack(this.resolveCurrentPackForDelete());
         }
      }
   }

   protected QuestEditorModels.QuestPack resolveCurrentPackForDelete() {
      if (this.currentPack != null) {
         return this.currentPack;
      }

      String selected = this.safe(this.selectedEntryId).trim();
      if (!selected.isBlank()) {
         QuestEditorModels.QuestPack bySelected = QuestEditorPackFiles.findPackByName(selected);
         if (bySelected != null) {
            return bySelected;
         }
      }

      if (this.packNameBox != null) {
         String byName = this.safe(this.packNameBox.getValue()).trim();
         if (!byName.isBlank()) {
            return QuestEditorPackFiles.findPackByName(byName);
         }
      }

      return null;
   }

   protected void handleDeleteButtonPress() {
      if (this.mode != QuestEditorModels.Mode.PACK_MENU
         && this.editorType != QuestEditorModels.EditorType.QUEST
         && this.editorType != QuestEditorModels.EditorType.CATEGORY
         && this.editorType != QuestEditorModels.EditorType.SUBCATEGORY
         && this.editorType != QuestEditorModels.EditorType.PACK_OPTIONS) {
         this.disarmDeleteConfirm();
      } else if (!this.deleteConfirmArmed) {
         this.deleteConfirmArmed = true;
         this.deleteHoldActive = false;
         this.updateDeleteButtonTexture();
         this.statusMessage = trs("status.hold_delete_confirm");
         this.statusColor = 16765056;
      } else {
         this.deleteHoldActive = true;
         this.deleteHoldStartMs = Util.getMillis();
      }
   }

   protected void disarmDeleteConfirm() {
      this.deleteHoldActive = false;
      if (this.deleteConfirmArmed) {
         this.deleteConfirmArmed = false;
         this.updateDeleteButtonTexture();
      }
   }

   protected void updateDeleteButtonTexture() {
      if (this.deleteQuestButton != null) {
         if (this.deleteConfirmArmed) {
            this.deleteQuestButton.setTextures(DELETE_CONFIRM_TEX, DELETE_CONFIRM_TEX_HOVER);
         } else {
            this.deleteQuestButton.setTextures(DELETE_TEX, DELETE_CONFIRM_TEX_HOVER);
         }
      }
   }

   protected void updateDeleteHold(double mouseX, double mouseY) {
      if (this.deleteHoldActive) {
         if (this.deleteQuestButton != null
            && this.deleteQuestButton.visible
            && this.deleteQuestButton.active
            && this.deleteQuestButton.isMouseOver(mouseX, mouseY)) {
            if (Util.getMillis() - this.deleteHoldStartMs >= 2000L) {
               this.disarmDeleteConfirm();
               this.deleteCurrent();
            }
         } else {
            this.deleteHoldActive = false;
         }
      }
   }

   protected float deleteHoldProgress() {
      return !this.deleteHoldActive ? 0.0F : Math.min(1.0F, (float)(Util.getMillis() - this.deleteHoldStartMs) / 2000.0F);
   }

   protected void renderDeleteHoldProgress(GuiGraphicsExtractor gg) {
      float progress = this.deleteHoldProgress();
      if (!(progress <= 0.0F) && this.deleteQuestButton != null && this.deleteQuestButton.visible) {
         int x0 = this.deleteQuestButton.getX() + 2;
         int y0 = this.deleteQuestButton.getY() + this.deleteQuestButton.getHeight() - 4;
         int w = Math.round((this.deleteQuestButton.getWidth() - 4) * progress);
         gg.fill(x0, y0, x0 + w, y0 + 2, -53200);
      }
   }

   protected String nextAvailableQuestId(String baseId) {
      if (this.currentPack == null) {
         return baseId;
      }

      String base = this.safe(baseId).trim();
      return base.isBlank() ? baseId : QuestEditorNaming.nextCopyId(base, this.currentPack.questsDir);
   }

   protected String nextAvailableCategoryId(String baseId) {
      if (this.currentPack == null) {
         return baseId;
      }

      String base = this.safe(baseId).trim();
      return base.isBlank() ? baseId : QuestEditorNaming.nextCopyId(base, this.currentPack.categoriesDir);
   }

   protected String nextAvailableSubCategoryId(String baseId) {
      if (this.currentPack == null) {
         return baseId;
      }

      String base = this.safe(baseId).trim();
      return base.isBlank() ? baseId : QuestEditorNaming.nextCopyId(base, this.currentPack.subCategoriesDir);
   }

   protected String nextAvailablePackName(String baseName) {
      return QuestEditorNaming.nextCopyPack(baseName);
   }

   protected void deletePack(QuestEditorModels.QuestPack pack) {
      if (this.ensureEditorAccess()) {
         if (pack != null) {
            if (QuestEditorPackFiles.isBuiltinPack(pack)) {
               this.setError(trs("error.builtin_pack_delete"));
            } else {
               try {
                  if (Files.exists(pack.root)) {
                     QuestEditorPackFiles.deleteDirectory(pack.root);
                  }

                  try {
                     QuestPackStorage.deleteQuestPackBackups(pack.name);
                  } catch (IOException var3) {
                  }

                  this.currentPack = null;
                  this.invalidateQuestListIndex();
                  this.selectedEntryId = "";
                  this.setMode(QuestEditorModels.Mode.PACK_LIST);
                  this.stagePackDeletion(pack, trs("status.pack_deletion_staged"));
               } catch (IOException e) {
                  this.setError(trs("error.delete_failed"));
               }
            }
         }
      }
   }

   protected int componentStart(String raw) {
      String value = this.safe(raw);
      int brace = value.indexOf(123);
      int bracket = value.indexOf(91);
      if (brace < 0) {
         return bracket;
      } else {
         return bracket < 0 ? brace : Math.min(brace, bracket);
      }
   }

   protected boolean applyChanges() {
      if (!this.ensureEditorAccess()) {
         return false;
      }

      QuestEditorModels.ScreenState state = this.captureState();
      if (state != null) {
         this.pendingState = state;
         stashPendingInitState(state);
      }

      boolean mirrored = QuestEditorPackFiles.mirrorPackDirectorySafe(this.currentPack, this.isSingleplayerAuthoritySession());
      Minecraft.getInstance().execute(() -> {
         if (this.pendingState != null) {
            QuestEditorModels.ScreenState restore = this.pendingState;
            this.pendingState = null;
            this.restoreState(restore);
         }

         QuestData.loadClient(true);
      });
      return mirrored;
   }

   protected void stageCurrentPackChange(String message) {
      this.stagePackChange(this.currentPack, message);
   }

   protected void stageCurrentPackChange(String message, boolean invalidateIndex) {
      this.stagePackChange(this.currentPack, message, invalidateIndex);
   }

   protected void stagePackChange(QuestEditorModels.QuestPack pack, String message) {
      this.stagePackChange(pack, message, true);
   }

   protected void stagePackChange(QuestEditorModels.QuestPack pack, String message, boolean invalidateIndex) {
      if (pack != null && pack.name != null && !pack.name.isBlank()) {
         if (invalidateIndex) {
            this.invalidateQuestListIndex();
         }

         this.stagedDeletedPackNames.remove(pack.name);
         this.stagedPacks.put(pack.name, pack);
         this.statusMessage = message;
         this.statusColor = 10551200;
      }
   }

   protected String treeQuestSignature(QuestEditorModels.QuestEntryData quest) {
      return quest == null
         ? ""
         : this.safe(quest.id)
            + "\n"
            + this.safe(quest.icon)
            + "\n"
            + this.safe(quest.category)
            + "\n"
            + this.safe(quest.dependencies)
            + "\n"
            + this.safe(quest.treeX)
            + "\n"
            + this.safe(quest.treeY)
            + "\n"
            + this.safe(quest.treeBackground)
            + "\n"
            + this.safe(quest.treeOrigin);
   }

   protected void stagePackDeletion(QuestEditorModels.QuestPack pack, String message) {
      if (pack != null && pack.name != null && !pack.name.isBlank()) {
         this.invalidateQuestListIndex();
         this.stagedPacks.remove(pack.name);
         this.stagedDeletedPackNames.add(pack.name);
         this.statusMessage = message;
         this.statusColor = 10551200;
      }
   }

   protected boolean hasStagedChanges() {
      return !this.stagedPacks.isEmpty() || !this.stagedDeletedPackNames.isEmpty();
   }

   protected void applyStagedChangesOnClose() {
      if (!BoundlessPermissions.canManageQuests()) {
         this.stagedPacks.clear();
         this.stagedDeletedPackNames.clear();
      } else if (this.hasStagedChanges()) {
         Minecraft mc = Minecraft.getInstance();
         QuestEditorModels.QuestPack selectedPack = this.currentPack;
         boolean singleplayerAuthority = this.isSingleplayerAuthoritySession();

         for (String packName : new ArrayList<>(this.stagedDeletedPackNames)) {
            if (!singleplayerAuthority) {
               QuestEditorPackFiles.sendDeleteQuestPackToServer(packName);
            }

            QuestEditorPackFiles.deleteAppliedPackArtifactsSafe(packName);
         }

         for (QuestEditorModels.QuestPack pack : new ArrayList<>(this.stagedPacks.values())) {
            if (pack != null) {
               this.currentPack = pack;
               QuestEditorPackFiles.mirrorPackDirectorySafe(this.currentPack, singleplayerAuthority);
               if (!singleplayerAuthority) {
                  QuestEditorPackFiles.sendPack(this.currentPack, this.currentPack.enabled);
               }

               if (selectedPack == null) {
                  selectedPack = pack;
               }
            }
         }

         this.currentPack = selectedPack;
         this.stagedPacks.clear();
         this.stagedDeletedPackNames.clear();
         if (singleplayerAuthority) {
            QuestEditorPackFiles.reloadLater();
         }

         mc.execute(() -> QuestData.loadClient(true));
      }
   }

   protected boolean isSingleplayerAuthoritySession() {
      Minecraft mc = Minecraft.getInstance();
      return BoundlessPermissions.canManageQuests() && mc != null && mc.getSingleplayerServer() != null;
   }

   protected boolean ensureEditorAccess() {
      if (BoundlessPermissions.canManageQuests()) {
         return true;
      }

      this.stagedPacks.clear();
      this.stagedDeletedPackNames.clear();
      this.closingEditor = true;
      Minecraft.getInstance().gui.setScreen(this.parent);
      return false;
   }

   public void refreshSyncedData() {
      if (this.mode == QuestEditorModels.Mode.PACK_LIST) {
         this.refreshLeftList();
      }
   }

   protected void exportCurrentPack() {
      if (this.ensureEditorAccess()) {
         if (this.currentPack != null && this.currentPack.root != null && Files.isDirectory(this.currentPack.root)) {
            try {
               Path zipPath = QuestEditorPackFiles.nextZipPath(this.currentPack);
               QuestEditorPackFiles.zipDirectory(this.currentPack.root, zipPath);
               this.statusMessage = trs("status.exported", zipPath.getFileName());
               this.statusColor = 10551200;
               QuestEditorPackFiles.openParentFolder(zipPath);
            } catch (Exception e) {
               this.setError(trs("error.export_pack_failed"));
            }
         } else {
            this.setError(trs("error.no_pack_to_export"));
         }
      }
   }

   protected void refreshPackBackups(QuestEditorModels.QuestPack pack) {
      if (pack != null && pack.name != null && !pack.name.isBlank()) {
         try {
            this.packBackups = QuestPackStorage.listSnapshotDetails(pack.name);
         } catch (IOException ignored) {
            this.packBackups = List.of();
         }
      } else {
         this.packBackups = List.of();
      }
   }

   protected void confirmRestoreBackup(QuestPackStorage.Snapshot snapshot) {
      if (snapshot != null && this.currentPack != null) {
         QuestEditorModels.ScreenState returnState = this.captureState();
         String timestamp = BACKUP_DISPLAY_TIME.format(snapshot.createdAt());
         Minecraft minecraft = Minecraft.getInstance();
         minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            this.pendingState = returnState;
            minecraft.gui.setScreen(this);
            if (confirmed) {
               this.restoreBackup(snapshot);
            }
         }, Component.literal(trs("backup.restore_confirm_title")), Component.literal(trs("backup.restore_confirm_message", timestamp))));
      }
   }

   protected void restoreBackup(QuestPackStorage.Snapshot snapshot) {
      if (this.ensureEditorAccess()) {
         QuestEditorModels.QuestPack pack = this.currentPack;
         if (pack != null && snapshot != null) {
            boolean previousEnabled = pack.enabled;

            try {
               QuestPackStorage.restoreSnapshot(pack.root, pack.name, snapshot.path());
               QuestEditorModels.PackMeta restoredMeta = QuestEditorPackFiles.readPackMeta(pack.root, pack.name);
               if (this.isSingleplayerAuthoritySession()) {
                  Config.setQuestPackApplied(pack.name, restoredMeta.enabled);
                  QuestEditorPackFiles.reloadLater();
               } else {
                  Config.setSyncedQuestPackApplied(pack.name, restoredMeta.enabled);
                  if (!QuestEditorPackFiles.sendPack(pack, restoredMeta.enabled)) {
                     Config.setSyncedQuestPackApplied(pack.name, previousEnabled);
                     throw new IOException("Failed to upload restored questpack");
                  }
               }

               this.currentPack = QuestEditorPackFiles.findPackByName(pack.name);
               if (this.currentPack == null) {
                  this.currentPack = pack;
               }

               this.invalidateQuestListIndex();
               QuestData.loadClient(true);
               QuestPanelClient.applyConfigChanges();
               this.showPackOptions(this.currentPack);
               this.refreshLeftList();
               this.statusMessage = trs("status.backup_restored", BACKUP_DISPLAY_TIME.format(snapshot.createdAt()));
               this.statusColor = 10551200;
            } catch (Exception ignored) {
               this.setError(trs("error.restore_backup_failed"));
            }
         }
      }
   }

   protected void clearEditor() {
      this.closeTransientMenus();
      this.editorType = QuestEditorModels.EditorType.NONE;
      this.editingPath = null;
      this.loadedQuestType = "";
      this.questImportWarnings = List.of();
      this.questIncompatibleDependencies = "";
      this.questTreeOrigin = false;
      this.disarmDeleteConfirm();
      this.clearPendingDiscardState();
      this.savedEditorState = null;
      this.packBackups = List.of();
      this.backupRowHitboxes.clear();
      this.setActiveFields(List.of());
      this.saveButton.visible = false;
      this.saveButton.active = false;
      if (this.exportPackButton != null) {
         this.exportPackButton.visible = false;
         this.exportPackButton.active = false;
      }

      this.updateBackButtonVisibility();
   }

   protected void closeTransientMenus() {
      this.popupMenus.close();
      this.openTranslationLanguageRow = null;
      this.openDependencyDropdownRow = null;
      this.emojiPickerOpen = false;
      if (this.isItemPickerOpen()) {
         this.closeItemPicker();
      }
   }

   protected void setActiveFields(List<QuestEditorModels.FormField> fields) {
      for (QuestEditorModels.FormField f : this.allFields) {
         f.widget.visible = false;
         f.widget.active = false;
      }

      if (this.questRepeatableToggle != null) {
         this.questRepeatableToggle.visible = false;
         this.questRepeatableToggle.active = false;
      }

      if (this.questAutoCompleteToggle != null) {
         this.questAutoCompleteToggle.visible = false;
         this.questAutoCompleteToggle.active = false;
      }

      if (this.questHiddenUnderDependencyToggle != null) {
         this.questHiddenUnderDependencyToggle.visible = false;
         this.questHiddenUnderDependencyToggle.active = false;
      }

      if (this.questDependencyLockToggle != null) {
         this.questDependencyLockToggle.visible = false;
         this.questDependencyLockToggle.active = false;
      }

      if (this.packIconPathBox != null) {
         this.packIconPathBox.visible = false;
         this.packIconPathBox.active = false;
      }

      if (this.catIconBox != null) {
         this.catIconBox.visible = false;
         this.catIconBox.active = false;
      }

      if (this.subIconBox != null) {
         this.subIconBox.visible = false;
         this.subIconBox.active = false;
      }

      if (this.questIconBox != null) {
         this.questIconBox.visible = false;
         this.questIconBox.active = false;
      }

      for (QuestEditorControls.LockToggleButton button : this.dependencyEntryLockButtons) {
         button.visible = false;
         button.active = false;
      }

      for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
         box.visible = false;
         box.active = false;
      }

      for (ScaledMultiLineEditBox box : this.completionEntryBoxes) {
         box.visible = false;
         box.active = false;
      }

      for (ScaledMultiLineEditBox box : this.rewardEntryBoxes) {
         box.visible = false;
         box.active = false;
      }

      for (QuestEditorRowControls.EntryRemoveButton button : this.completionEntryRemoveButtons) {
         button.visible = false;
         button.active = false;
      }

      for (QuestEditorRowControls.EntryRemoveButton button : this.dependencyEntryRemoveButtons) {
         button.visible = false;
         button.active = false;
      }

      for (QuestEditorRowControls.EntryRemoveButton button : this.rewardEntryRemoveButtons) {
         button.visible = false;
         button.active = false;
      }

      for (QuestEditorRowControls.EntryTypeButton button : this.completionEntryTypeButtons) {
         button.visible = false;
         button.active = false;
      }

      for (QuestEditorRowControls.EntryTypeButton button : this.rewardEntryTypeButtons) {
         button.visible = false;
         button.active = false;
      }

      for (QuestEditorRowControls.EntryItemPickerButton button : this.completionEntryItemPickerButtons) {
         button.visible = false;
         button.active = false;
      }

      for (QuestEditorRowControls.EntryItemPickerButton button : this.rewardEntryItemPickerButtons) {
         button.visible = false;
         button.active = false;
      }

      for (QuestEditorRowControls.EntryCountBox box : this.completionEntryCountBoxes) {
         box.visible = false;
         box.active = false;
      }

      for (QuestEditorRowControls.EntryCountBox box : this.rewardEntryCountBoxes) {
         box.visible = false;
         box.active = false;
      }

      if (this.questNameLanguageButton != null) {
         this.questNameLanguageButton.setVisible(false);
      }

      if (this.questDescriptionLanguageButton != null) {
         this.questDescriptionLanguageButton.setVisible(false);
      }

      for (QuestEditorScreen.TranslationRow row : this.questNameTranslationRows) {
         row.setVisible(false);
      }

      for (QuestEditorScreen.TranslationRow row : this.questDescriptionTranslationRows) {
         row.setVisible(false);
      }

      this.hideDescriptionFormatterButtons();
      this.activeFields.clear();
      this.activeFields.addAll(fields);

      for (QuestEditorModels.FormField f : this.activeFields) {
         if (!this.allFields.contains(f)) {
            this.allFields.add(f);
         }

         f.widget.visible = true;
         f.widget.active = true;
      }

      this.entryRowsDirty = true;
      this.editorScroll = 0.0F;
   }

   protected void hideDescriptionFormatterButtons() {
      for (QuestEditorControls.TextInsertButton button : this.descriptionFormatButtons) {
         button.visible = false;
         button.active = false;
      }
   }

   protected void initEntryRowBoxes() {
      this.resetEntryRows(QuestEditorModels.EntryRowKind.DEPENDENCY, List.of());
      this.resetEntryRows(QuestEditorModels.EntryRowKind.COMPLETION, List.of());
      this.resetEntryRows(QuestEditorModels.EntryRowKind.REWARD, List.of());
      this.syncEntryBackingValues();
   }

   protected static List<String> buildQuestLanguageCodes() {
      Set<String> codes = new LinkedHashSet<>(List.of("en_us", "en", "es_es", "es", "pl_pl", "pl"));

      for (Locale locale : Locale.getAvailableLocales()) {
         String tag = locale.toLanguageTag();
         if (tag != null && !tag.isBlank() && !"und".equalsIgnoreCase(tag)) {
            codes.add(tag.toLowerCase(Locale.ROOT).replace('-', '_'));
            if (!locale.getLanguage().isBlank()) {
               codes.add(locale.getLanguage().toLowerCase(Locale.ROOT));
            }
         }
      }

      return codes.stream().sorted().toList();
   }

   protected void resetTranslationRows(boolean description, Map<String, String> values) {
      List<QuestEditorScreen.TranslationRow> rows = this.translationRows(description);
      this.syncingTranslationRows = true;

      try {
         for (QuestEditorScreen.TranslationRow row : rows) {
            row.removeWidgets();
         }

         rows.clear();
         if (values != null) {
            values.forEach((locale, value) -> this.addTranslationRow(description, locale, value));
         }

         this.addTranslationRow(description, this.nextTranslationLocale(rows), "");
         if (description) {
            this.questDescriptionTranslationsOpen = values != null && !values.isEmpty();
         } else {
            this.questNameTranslationsOpen = values != null && !values.isEmpty();
         }
      } finally {
         this.syncingTranslationRows = false;
      }
   }

   protected List<QuestEditorScreen.TranslationRow> translationRows(boolean description) {
      return description ? this.questDescriptionTranslationRows : this.questNameTranslationRows;
   }

   protected void addTranslationRow(boolean description, String locale, String value) {
      QuestEditorScreen.TranslationRow row = this.createTranslationRow(description, this.normalizeLanguageCode(locale));
      this.translationRows(description).add(row);
      row.box.setValue(value == null ? "" : value);
   }

   protected String normalizeLanguageCode(String locale) {
      String normalized = this.safe(locale).trim().toLowerCase(Locale.ROOT).replace('-', '_');
      return normalized.isBlank() ? "en_us" : normalized;
   }

   protected String nextTranslationLocale(List<QuestEditorScreen.TranslationRow> rows) {
      Set<String> used = new HashSet<>();

      for (QuestEditorScreen.TranslationRow row : rows) {
         used.add(row.locale);
      }

      String preferred = this.preferredTranslationLocale();
      if (!used.contains(preferred)) {
         return preferred;
      }

      if (!used.contains("en_us")) {
         return "en_us";
      }

      if (!used.contains("en")) {
         return "en";
      }

      for (String locale : QUEST_LANGUAGE_CODES) {
         if (!used.contains(locale)) {
            return locale;
         }
      }

      return "en_us";
   }

   protected String preferredTranslationLocale() {
      String preferred = this.normalizeLanguageCode(Config.preferredLanguage());
      if (!"client".equals(preferred)) {
         return preferred;
      }

      try {
         return this.normalizeLanguageCode(Minecraft.getInstance().getLanguageManager().getSelected());
      } catch (Throwable ignored) {
         return "en_us";
      }
   }

   protected void ensureTrailingTranslationRow(boolean description) {
      if (!this.syncingTranslationRows) {
         List<QuestEditorScreen.TranslationRow> rows = this.translationRows(description);
         if (rows.isEmpty() || !this.safe(rows.getLast().box.getValue()).isBlank()) {
            this.syncingTranslationRows = true;

            try {
               this.addTranslationRow(description, this.nextTranslationLocale(rows), "");
            } finally {
               this.syncingTranslationRows = false;
            }
         }
      }
   }

   protected Map<String, String> translationValues(boolean description) {
      Map<String, String> values = new LinkedHashMap<>();

      for (QuestEditorScreen.TranslationRow row : this.translationRows(description)) {
         String value = this.safe(row.box.getValue()).trim();
         if (!value.isBlank()) {
            values.put(this.normalizeLanguageCode(row.locale), value);
         }
      }

      return values.isEmpty() ? Map.of() : Map.copyOf(values);
   }

   protected void removeTranslationRow(QuestEditorScreen.TranslationRow row) {
      if (row != null) {
         List<QuestEditorScreen.TranslationRow> rows = this.translationRows(row.description);
         row.setVisible(false);
         row.box.mouseReleased(new MouseButtonEvent(0.0, 0.0, new MouseButtonInfo(1, 0)));
         row.box.setFocused(false);
         if (this.getFocused() == row.box) {
            this.setFocused(null);
         }

         row.removeWidgets();
         rows.remove(row);
         this.ensureTrailingTranslationRow(row.description);
      }
   }

   protected int translationRowsHeight(boolean description) {
      if (description ? this.questDescriptionTranslationsOpen : this.questNameTranslationsOpen) {
         int height = 0;

         for (QuestEditorScreen.TranslationRow row : this.translationRows(description)) {
            if (height > 0) {
               height += 2;
            }

            height += row.height();
         }

         return height + 2;
      } else {
         return 0;
      }
   }

   protected int layoutTranslationRows(boolean description, int x, int y, int width, int clipTop, int clipBottom) {
      boolean open = description ? this.questDescriptionTranslationsOpen : this.questNameTranslationsOpen;
      List<QuestEditorScreen.TranslationRow> rows = this.translationRows(description);

      for (QuestEditorScreen.TranslationRow row : rows) {
         row.setVisible(false);
      }

      if (!open) {
         return 0;
      }

      int cursorY = y + 2;

      for (QuestEditorScreen.TranslationRow row : rows) {
         int height = row.height();
         boolean visible = cursorY + height > clipTop && cursorY < clipBottom;
         int languageWidth = 14;
         int removeWidth = 10;
         int inputX = x + languageWidth;
         int removeX = x + width - removeWidth;
         row.language.setPosition(x, cursorY);
         row.language.setWidth(languageWidth);
         row.language.setHeight(height);
         row.box.setX(inputX);
         row.box.setY(cursorY);
         row.box.setWidth(Math.max(10, removeX - inputX));
         row.box.setHeight(height);
         row.remove.setPosition(removeX, cursorY);
         row.remove.setWidth(removeWidth);
         row.remove.setHeight(height);
         row.setVisible(visible);
         cursorY += height + 2;
      }

      return cursorY - y - 2;
   }

   protected ScaledMultiLineEditBox createEntryRowBox(QuestEditorModels.EntryRowKind kind) {
      String hint = switch (kind) {
         case DEPENDENCY -> "boundless:quest_id";
         case REWARD, COMPLETION -> "";
      };
      ScaledMultiLineEditBox box = new ScaledMultiLineEditBox(this.font, 0, 0, this.pw - 4, 14, Component.literal(hint), Component.empty(), 0.5F, false);
      box.setCharacterLimit(4096);
      box.setValueListener(v -> {
         if (!this.syncingEntryRows) {
            this.entryRowsDirty = true;
            this.syncEntryBackingValues();
         }
      });
      box.visible = false;
      box.active = false;
      this.addRenderableWidget(box);
      return box;
   }

   protected List<ScaledMultiLineEditBox> entryRows(QuestEditorModels.EntryRowKind kind) {
      return switch (kind) {
         case DEPENDENCY -> this.dependencyEntryBoxes;
         case REWARD -> this.rewardEntryBoxes;
         case COMPLETION -> this.completionEntryBoxes;
      };
   }

   protected List<QuestEditorRowControls.EntryRemoveButton> entryRemoveButtons(QuestEditorModels.EntryRowKind kind) {
      return switch (kind) {
         case DEPENDENCY -> this.dependencyEntryRemoveButtons;
         case REWARD -> this.rewardEntryRemoveButtons;
         case COMPLETION -> this.completionEntryRemoveButtons;
      };
   }

   protected List<QuestEditorRowControls.EntryTypeButton> entryTypeButtons(QuestEditorModels.EntryRowKind kind) {
      return switch (kind) {
         case DEPENDENCY -> List.of();
         case REWARD -> this.rewardEntryTypeButtons;
         case COMPLETION -> this.completionEntryTypeButtons;
      };
   }

   protected List<QuestEditorRowControls.EntryItemPickerButton> entryItemPickerButtons(QuestEditorModels.EntryRowKind kind) {
      return switch (kind) {
         case DEPENDENCY -> List.of();
         case REWARD -> this.rewardEntryItemPickerButtons;
         case COMPLETION -> this.completionEntryItemPickerButtons;
      };
   }

   protected List<QuestEditorRowControls.EntryCountBox> entryCountBoxes(QuestEditorModels.EntryRowKind kind) {
      return switch (kind) {
         case DEPENDENCY -> List.of();
         case REWARD -> this.rewardEntryCountBoxes;
         case COMPLETION -> this.completionEntryCountBoxes;
      };
   }

   protected void resetEntryRows(QuestEditorModels.EntryRowKind kind, List<String> lines) {
      List<ScaledMultiLineEditBox> target = this.entryRows(kind);
      List<QuestEditorRowControls.EntryRemoveButton> removeButtons = this.entryRemoveButtons(kind);
      this.syncingEntryRows = true;

      try {
         for (ScaledMultiLineEditBox box : target) {
            this.selectedItemIdByBox.remove(box);
            this.selectedItemIdsByBox.remove(box);
            this.selectedItemComponentsByBox.remove(box);
            this.entryCountByBox.remove(box);
            this.entryTypeByBox.remove(box);
            this.removeWidget(box);
         }

         target.clear();

         for (QuestEditorRowControls.EntryRemoveButton button : removeButtons) {
            this.removeWidget(button);
         }

         removeButtons.clear();
         if (kind == QuestEditorModels.EntryRowKind.DEPENDENCY) {
            for (QuestEditorControls.LockToggleButton button : this.dependencyEntryLockButtons) {
               this.removeWidget(button);
            }

            this.dependencyEntryLockButtons.clear();
         } else {
            for (QuestEditorRowControls.EntryTypeButton button : this.entryTypeButtons(kind)) {
               this.removeWidget(button);
            }

            this.entryTypeButtons(kind).clear();

            for (QuestEditorRowControls.EntryItemPickerButton button : this.entryItemPickerButtons(kind)) {
               this.removeWidget(button);
            }

            this.entryItemPickerButtons(kind).clear();

            for (QuestEditorRowControls.EntryCountBox box : this.entryCountBoxes(kind)) {
               this.removeWidget(box);
            }

            this.entryCountBoxes(kind).clear();
         }

         List<String> normalized = new ArrayList<>();
         if (lines != null) {
            for (String line : lines) {
               String v = this.safe(line).trim();
               if (!v.isBlank()) {
                  normalized.add(v);
               }
            }
         }

         if (normalized.isEmpty()) {
            normalized.add("");
         }

         for (String line : normalized) {
            ScaledMultiLineEditBox box = this.createEntryRowBox(kind);
            if (kind != QuestEditorModels.EntryRowKind.DEPENDENCY) {
               QuestEditorModels.ParsedEntry parsed = QuestEditorEntryCodec.parseEntry(line);
               String normalizedType = QuestEditorEntryTypes.normalize(kind, parsed == null ? "" : parsed.type);
               this.entryTypeByBox.put(box, normalizedType);
               this.entryCountByBox.put(box, parsed == null ? 1 : Math.max(1, parsed.count));
               if (parsed != null && QuestEditorEntryTypes.hasRowBrowser(kind, normalizedType)) {
                  List<String> normalizedAcceptedIds = new ArrayList<>();
                  boolean itemSelection = "collect".equals(normalizedType) || "submit".equals(normalizedType) || "item".equals(normalizedType);
                  String components = "";

                  for (String parsedId : parsed.acceptedIds) {
                     String itemId = itemSelection
                        ? QuestEditorEntryCodec.normalizeItemIdWithComponents(parsedId, true)
                        : QuestEditorEntryCodec.normalizeNamespacedId(parsedId, false);
                     if (!itemId.isBlank() && !normalizedAcceptedIds.contains(itemId)) {
                        if (itemSelection && parsed.acceptedIds.size() == 1) {
                           int compStart = this.componentStart(itemId);
                           if (compStart > 0) {
                              components = itemId.substring(compStart).trim();
                           }
                        }

                        normalizedAcceptedIds.add(itemId);
                     }
                  }

                  String itemId = normalizedAcceptedIds.isEmpty() ? "" : QuestItemSpec.stripComponents(normalizedAcceptedIds.get(0));
                  this.selectedItemIdByBox.put(box, itemId);
                  this.selectedItemIdsByBox.put(box, List.copyOf(normalizedAcceptedIds));
                  if (!components.isBlank()) {
                     this.selectedItemComponentsByBox.put(box, components);
                  } else {
                     this.selectedItemComponentsByBox.remove(box);
                  }

                  box.setValue(this.displayNameForEntrySelection(kind, box, normalizedAcceptedIds));
               } else {
                  this.selectedItemComponentsByBox.remove(box);
                  box.setValue(this.entryRowDisplayValue(kind, normalizedType, parsed, line));
               }
            } else {
               box.setValue(line);
            }

            target.add(box);
         }

         this.ensureTrailingEmptyRow(kind);
         this.syncEntryRemoveButtons(kind);
         if (kind == QuestEditorModels.EntryRowKind.DEPENDENCY) {
            this.syncDependencyEntryLockButtons();
         }
      } finally {
         this.syncingEntryRows = false;
      }
   }

   protected void normalizeEntryRows(QuestEditorModels.EntryRowKind kind) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      this.syncingEntryRows = true;

      try {
         for (int i = rows.size() - 1; i >= 0; i--) {
            ScaledMultiLineEditBox box = rows.get(i);
            boolean blank = this.safe(box.getValue()).trim().isBlank();
            if (blank) {
               boolean isLast = i == rows.size() - 1;
               if (!isLast && !box.isFocused()) {
                  this.removeWidget(box);
                  rows.remove(i);
               }
            }
         }

         this.ensureTrailingEmptyRow(kind);
      } finally {
         this.syncingEntryRows = false;
      }
   }

   protected void ensureTrailingEmptyRow(QuestEditorModels.EntryRowKind kind) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      if (rows.isEmpty()) {
         rows.add(this.createEntryRowBox(kind));
         this.syncEntryRemoveButtons(kind);
      } else {
         ScaledMultiLineEditBox last = rows.get(rows.size() - 1);
         if (!this.safe(last.getValue()).trim().isBlank()) {
            rows.add(this.createEntryRowBox(kind));
         }

         while (rows.size() > 1) {
            ScaledMultiLineEditBox prev = rows.get(rows.size() - 2);
            if (!this.safe(prev.getValue()).trim().isBlank() || prev.isFocused()) {
               break;
            }

            this.removeWidget(prev);
            rows.remove(rows.size() - 2);
         }

         this.syncEntryRemoveButtons(kind);
         if (kind == QuestEditorModels.EntryRowKind.DEPENDENCY) {
            this.syncDependencyEntryLockButtons();
         }
      }
   }

   protected String entryRowDisplayValue(QuestEditorModels.EntryRowKind kind, String type, QuestEditorModels.ParsedEntry parsed, String rawLine) {
      return QuestEditorEntryRows.displayValue(kind, type, parsed, rawLine);
   }

   protected boolean usesCompactEntryBody(QuestEditorModels.EntryRowKind kind, String type) {
      return QuestEditorEntryRows.usesCompactBody(kind, type);
   }

   protected void syncEntryRemoveButtons(QuestEditorModels.EntryRowKind kind) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      List<QuestEditorRowControls.EntryRemoveButton> buttons = this.entryRemoveButtons(kind);

      while (buttons.size() < rows.size()) {
         QuestEditorRowControls.EntryRemoveButton button = new QuestEditorRowControls.EntryRemoveButton(kind, this::removeEntryRow);
         button.visible = false;
         button.active = false;
         buttons.add(button);
         this.addRenderableWidget(button);
      }

      while (buttons.size() > rows.size()) {
         QuestEditorRowControls.EntryRemoveButton last = buttons.remove(buttons.size() - 1);
         this.removeWidget(last);
      }

      if (kind != QuestEditorModels.EntryRowKind.DEPENDENCY) {
         List<QuestEditorRowControls.EntryTypeButton> typeButtons = this.entryTypeButtons(kind);

         while (typeButtons.size() < rows.size()) {
            int rowIndex = typeButtons.size();
            QuestEditorRowControls.EntryTypeButton button = new QuestEditorRowControls.EntryTypeButton(
               kind, rowIndex, this::openTypeMenu, this::entryTypeButtonLabel
            );
            button.visible = false;
            button.active = false;
            typeButtons.add(button);
            this.addRenderableWidget(button);
         }

         while (typeButtons.size() > rows.size()) {
            this.removeWidget((GuiEventListener)typeButtons.remove(typeButtons.size() - 1));
         }

         for (int i = 0; i < typeButtons.size(); i++) {
            typeButtons.get(i).setRow(i);
         }

         List<QuestEditorRowControls.EntryItemPickerButton> pickerButtons = this.entryItemPickerButtons(kind);

         for (QuestEditorRowControls.EntryItemPickerButton button : pickerButtons) {
            this.removeWidget(button);
         }

         pickerButtons.clear();

         for (int i = 0; i < rows.size(); i++) {
            QuestEditorRowControls.EntryItemPickerButton button = new QuestEditorRowControls.EntryItemPickerButton(kind, i, (entryKind, row) -> {
               this.openItemPicker(entryKind, row);
               return true;
            }, this::selectedItemForRow, this::entryPickerButtonType);
            button.visible = false;
            button.active = false;
            pickerButtons.add(button);
            this.addRenderableWidget(button);
         }

         List<QuestEditorRowControls.EntryCountBox> countBoxes = this.entryCountBoxes(kind);

         while (countBoxes.size() < rows.size()) {
            int rowIndex = countBoxes.size();
            QuestEditorRowControls.EntryCountBox box = new QuestEditorRowControls.EntryCountBox(this.font, kind, rowIndex, this::handleEntryCountChanged);
            box.visible = false;
            box.active = false;
            countBoxes.add(box);
            this.addRenderableWidget(box);
         }

         while (countBoxes.size() > rows.size()) {
            this.removeWidget((GuiEventListener)countBoxes.remove(countBoxes.size() - 1));
         }

         this.syncEntryCountBoxes(kind);
      }
   }

   protected String entryTypeButtonLabel(QuestEditorModels.EntryRowKind kind, int row) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      return row >= 0 && row < rows.size() ? QuestEditorEntryTypes.label(this.effectiveRowType(kind, rows.get(row))) : "";
   }

   protected String entryPickerButtonType(QuestEditorModels.EntryRowKind kind, int row) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      return row >= 0 && row < rows.size() ? this.effectiveRowType(kind, rows.get(row)) : "";
   }

   protected void handleEntryCountChanged(QuestEditorModels.EntryRowKind kind, int row, int count) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      if (row >= 0 && row < rows.size()) {
         this.entryCountByBox.put(rows.get(row), count);
         this.entryRowsDirty = true;
         this.syncEntryBackingValues();
      }
   }

   protected void syncEntryCountBoxes(QuestEditorModels.EntryRowKind kind) {
      if (kind != QuestEditorModels.EntryRowKind.DEPENDENCY) {
         List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
         List<QuestEditorRowControls.EntryCountBox> countBoxes = this.entryCountBoxes(kind);
         int limit = Math.min(rows.size(), countBoxes.size());

         for (int i = 0; i < limit; i++) {
            QuestEditorRowControls.EntryCountBox countBox = countBoxes.get(i);
            ScaledMultiLineEditBox row = rows.get(i);
            countBox.setRow(i);
            int count = this.entryCount(row);
            this.entryCountByBox.put(row, count);
            if (!countBox.isFocused()) {
               countBox.setValueSilently(Integer.toString(count));
            }
         }
      }
   }

   protected void syncDependencyEntryLockButtons() {
      while (this.dependencyEntryLockButtons.size() < this.dependencyEntryBoxes.size()) {
         QuestEditorControls.LockToggleButton button = this.makeDepLock(this.dependencyLockState());
         this.dependencyEntryLockButtons.add(button);
      }

      while (this.dependencyEntryLockButtons.size() > this.dependencyEntryBoxes.size()) {
         QuestEditorControls.LockToggleButton last = this.dependencyEntryLockButtons.remove(this.dependencyEntryLockButtons.size() - 1);
         this.removeWidget(last);
      }

      boolean state = this.dependencyLockState();

      for (QuestEditorControls.LockToggleButton button : this.dependencyEntryLockButtons) {
         button.setState(state);
      }
   }

   protected boolean dependencyLockState() {
      return !this.dependencyEntryLockButtons.isEmpty()
         ? this.dependencyEntryLockButtons.get(0).isOn()
         : this.questDependencyLockToggle != null && this.questDependencyLockToggle.isOn();
   }

   protected void setDependencyLockState(boolean state) {
      if (this.questDependencyLockToggle != null) {
         this.questDependencyLockToggle.setState(state);
      }

      for (QuestEditorControls.LockToggleButton button : this.dependencyEntryLockButtons) {
         button.setState(state);
      }
   }

   protected void removeEntryRow(QuestEditorModels.EntryRowKind kind, QuestEditorRowControls.EntryRemoveButton button) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      List<QuestEditorRowControls.EntryRemoveButton> buttons = this.entryRemoveButtons(kind);
      int idx = buttons.indexOf(button);
      if (idx >= 0 && idx < rows.size()) {
         if (rows.size() <= 1) {
            rows.get(0).setValue("");
            rows.get(0).setCursorPosition(0);
            rows.get(0).setFocused(true);
            this.entryRowsDirty = true;
            this.syncEntryBackingValues();
         } else {
            ScaledMultiLineEditBox removed = rows.remove(idx);
            this.selectedItemIdByBox.remove(removed);
            this.selectedItemIdsByBox.remove(removed);
            this.selectedItemComponentsByBox.remove(removed);
            this.entryCountByBox.remove(removed);
            this.entryTypeByBox.remove(removed);
            this.removeWidget(removed);
            QuestEditorRowControls.EntryRemoveButton removedButton = buttons.remove(idx);
            this.removeWidget(removedButton);
            if (kind != QuestEditorModels.EntryRowKind.DEPENDENCY) {
               List<QuestEditorRowControls.EntryTypeButton> typeButtons = this.entryTypeButtons(kind);
               if (idx < typeButtons.size()) {
                  this.removeWidget((GuiEventListener)typeButtons.remove(idx));
               }

               List<QuestEditorRowControls.EntryItemPickerButton> pickerButtons = this.entryItemPickerButtons(kind);
               if (idx < pickerButtons.size()) {
                  this.removeWidget((GuiEventListener)pickerButtons.remove(idx));
               }

               List<QuestEditorRowControls.EntryCountBox> countBoxes = this.entryCountBoxes(kind);
               if (idx < countBoxes.size()) {
                  this.removeWidget((GuiEventListener)countBoxes.remove(idx));
               }
            }

            this.ensureTrailingEmptyRow(kind);
            if (!rows.isEmpty()) {
               int next = Math.min(idx, rows.size() - 1);
               rows.get(next).setFocused(true);
            }

            this.entryRowsDirty = true;
            this.syncEntryBackingValues();
         }
      }
   }

   protected void setEntryRowsFromRaw(QuestEditorModels.EntryRowKind kind, String raw) {
      this.resetEntryRows(kind, QuestEditorEntryCodec.extractEntryLines(raw));
      this.syncEntryBackingValues();
   }

   protected String entryRowsToRaw(QuestEditorModels.EntryRowKind kind) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      List<String> out = new ArrayList<>();

      for (ScaledMultiLineEditBox box : rows) {
         String v = this.composeEntryRowLine(kind, box).trim();
         if (!v.isBlank()) {
            out.add(v);
         }
      }

      return String.join("\n", out);
   }

   protected String composeEntryRowLine(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box) {
      return QuestEditorEntryRows.composeLine(kind, box, this.rowMaps());
   }

   protected QuestEditorModels.ParsedEntry rowParsedBody(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, String raw) {
      return QuestEditorEntryRows.parsedBody(kind, box, raw, this.rowMaps());
   }

   protected boolean rowContainsExplicitType(QuestEditorModels.EntryRowKind kind, String raw) {
      return QuestEditorEntryRows.containsExplicitType(kind, raw);
   }

   protected String bodyWithEntryCount(String body, int count) {
      return QuestEditorEntryRows.bodyWithCount(body, count);
   }

   protected String entryBodyWithoutType(String raw) {
      return QuestEditorEntryRows.bodyWithoutType(raw);
   }

   protected String effectiveRowType(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box) {
      return QuestEditorEntryRows.effectiveType(kind, box, this.rowMaps());
   }

   protected int entryCount(ScaledMultiLineEditBox box) {
      return QuestEditorEntryRows.count(box, this.rowMaps());
   }

   protected List<String> collectDependencyEntries() {
      List<String> out = new ArrayList<>();

      for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
         String value = this.safe(box.getValue()).trim();
         if (!value.isBlank()) {
            out.add(value);
         }
      }

      return out;
   }

   protected int entryRowsHeight(QuestEditorModels.EntryRowKind kind) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      if (rows.isEmpty()) {
         return 14;
      }

      int total = 0;

      for (ScaledMultiLineEditBox row : rows) {
         if (total > 0) {
            total += 2;
         }

         total += this.entryRowHeight(kind, row);
      }

      return Math.max(14, total);
   }

   protected int entryRowHeight(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box) {
      if (kind != QuestEditorModels.EntryRowKind.DEPENDENCY && box != null) {
         int content = (int)Math.ceil(Math.max(1, box.getLineCount()) * Math.max(1.0, box.getLineHeight())) + 4;
         int maxHeight = Math.max(14, this.ph - (9 + 2 + 6 + 6));
         return Math.max(14, Math.min(maxHeight, content));
      } else {
         return 14;
      }
   }

   protected void updateEntryRowFocusDisplays(QuestEditorModels.EntryRowKind kind) {
      if (kind != QuestEditorModels.EntryRowKind.DEPENDENCY) {
         boolean wasSyncing = this.syncingEntryRows;
         this.syncingEntryRows = true;

         try {
            for (ScaledMultiLineEditBox box : this.entryRows(kind)) {
               if (box != null) {
                  String itemId = this.safe(this.selectedItemIdByBox.get(box)).trim();
                  if (!itemId.isBlank()) {
                     List<String> acceptedIds = this.selectedIdsForRow(box);
                     String next = box.isFocused()
                        ? (
                           acceptedIds.size() > 1
                              ? "[" + String.join(" | ", acceptedIds) + "]"
                              : itemId + this.safe(this.selectedItemComponentsByBox.get(box)).trim()
                        )
                        : this.displayNameForEntrySelection(kind, box, acceptedIds);
                     if (!this.safe(box.getValue()).equals(next)) {
                        int cursor = box.getCursorPosition();
                        box.setValue(next);
                        box.setCursorPosition(Math.min(cursor, next.length()));
                     }
                  }
               }
            }
         } finally {
            this.syncingEntryRows = wasSyncing;
         }
      }
   }

   protected String displayNameForEntryRow(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, String itemId) {
      return QuestEditorEntryRows.displayNameForRow(kind, box, itemId, this.rowMaps());
   }

   protected String displayNameForEntrySelection(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, List<String> ids) {
      return QuestEditorEntryRows.displayNameForSelection(kind, box, ids, this.rowMaps());
   }

   protected List<String> selectedIdsForRow(ScaledMultiLineEditBox box) {
      return QuestEditorEntryRows.selectedIds(box, this.rowMaps());
   }

   protected boolean shouldExpandFocusedEntryRow(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box) {
      return QuestEditorEntryRows.shouldExpandFocused(kind, box);
   }

   protected QuestEditorEntryRows.RowMaps rowMaps() {
      return new QuestEditorEntryRows.RowMaps(
         this.entryTypeByBox, this.entryCountByBox, this.selectedItemIdByBox, this.selectedItemIdsByBox, this.selectedItemComponentsByBox
      );
   }

   protected int layoutEntryRows(QuestEditorModels.EntryRowKind kind, int x, int y, int width, int clipTop, int clipBottom) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      List<QuestEditorRowControls.EntryRemoveButton> removeButtons = this.entryRemoveButtons(kind);
      boolean dependency = kind == QuestEditorModels.EntryRowKind.DEPENDENCY;
      boolean typed = kind == QuestEditorModels.EntryRowKind.COMPLETION || kind == QuestEditorModels.EntryRowKind.REWARD;
      int iconSpace = dependency ? 12 : 0;
      int typeSpace = typed ? 26 : 0;
      int lockSpace = dependency ? 15 : 0;
      int cursorY = y;
      List<QuestEditorControls.LockToggleButton> lockButtons = dependency ? this.dependencyEntryLockButtons : List.of();
      List<QuestEditorRowControls.EntryTypeButton> typeButtons = typed ? this.entryTypeButtons(kind) : List.of();
      List<QuestEditorRowControls.EntryItemPickerButton> pickerButtons = typed ? this.entryItemPickerButtons(kind) : List.of();
      List<QuestEditorRowControls.EntryCountBox> countBoxes = typed ? this.entryCountBoxes(kind) : List.of();

      for (int i = 0; i < rows.size(); i++) {
         ScaledMultiLineEditBox box = rows.get(i);
         QuestEditorRowControls.EntryRemoveButton removeButton = i < removeButtons.size() ? removeButtons.get(i) : null;
         QuestEditorControls.LockToggleButton lockButton = dependency && i < lockButtons.size() ? lockButtons.get(i) : null;
         QuestEditorRowControls.EntryTypeButton typeButton = typed && i < typeButtons.size() ? typeButtons.get(i) : null;
         QuestEditorRowControls.EntryItemPickerButton pickerButton = typed && i < pickerButtons.size() ? pickerButtons.get(i) : null;
         QuestEditorRowControls.EntryCountBox countBox = typed && i < countBoxes.size() ? countBoxes.get(i) : null;
         String rowType = this.effectiveRowType(kind, box);
         box.setPlaceholder(Component.literal(QuestEditorEntryTypes.placeholder(kind, rowType)));
         boolean canPickItem = typed && QuestEditorEntryTypes.hasRowBrowser(kind, rowType);
         boolean hasCount = typed && QuestEditorEntryTypes.rowHasCount(kind, rowType);
         boolean expanded = this.shouldExpandFocusedEntryRow(kind, box);
         int pickerSpace = canPickItem ? 14 : 0;
         int countSpace = hasCount ? 14 : 0;
         int effectiveTypeSpace = expanded ? 0 : typeSpace;
         int effectivePickerSpace = expanded ? 0 : pickerSpace;
         int effectiveCountSpace = expanded ? 0 : countSpace;
         int effectiveRemoveSpace = expanded ? 0 : 10;
         box.setX(x + iconSpace + effectiveTypeSpace + effectivePickerSpace);
         box.setY(cursorY);
         box.setWidth(Math.max(10, width - effectiveRemoveSpace - 2 - lockSpace - iconSpace - effectiveTypeSpace - effectivePickerSpace - effectiveCountSpace));
         int rowHeight = this.entryRowHeight(kind, box);
         box.setHeight(rowHeight);
         boolean inside = cursorY + rowHeight > clipTop && cursorY < clipBottom;
         box.visible = inside;
         box.active = inside;
         if (typeButton != null) {
            typeButton.setPosition(x + iconSpace, cursorY);
            typeButton.setWidth(24);
            typeButton.setHeight(14);
            typeButton.visible = inside && !expanded;
            typeButton.active = inside && !expanded;
         }

         if (pickerButton != null) {
            pickerButton.setRow(i);
            int pickerX = x + iconSpace + typeSpace;
            pickerButton.setPosition(pickerX, cursorY);
            pickerButton.setWidth(12);
            pickerButton.setHeight(14);
            pickerButton.visible = inside && canPickItem && !expanded;
            pickerButton.active = inside && canPickItem && !expanded;
         }

         if (countBox != null) {
            countBox.setRow(i);
            int countX = x + width - 10 - 2 - lockSpace - 12;
            countBox.setPosition(countX, cursorY);
            countBox.setWidth(12);
            countBox.setHeight(14);
            if (!countBox.isFocused()) {
               countBox.setValueSilently(Integer.toString(this.entryCount(box)));
            }

            countBox.visible = inside && hasCount && !expanded;
            countBox.active = inside && hasCount && !expanded;
         }

         if (removeButton != null) {
            removeButton.setPosition(x + width - 10 - lockSpace, cursorY);
            removeButton.setWidth(10);
            removeButton.setHeight(14);
            removeButton.visible = inside && !expanded;
            removeButton.active = inside && !expanded;
         }

         if (dependency && lockButton != null) {
            int lockX = x + width - 13;
            int lockY = cursorY;
            lockButton.setX(lockX);
            lockButton.setY(lockY);
            lockButton.setSize(13, rowHeight);
            lockButton.visible = inside;
            lockButton.active = inside;
         }

         cursorY += rowHeight + 2;
      }

      if (dependency) {
         for (int i = rows.size(); i < lockButtons.size(); i++) {
            QuestEditorControls.LockToggleButton lockButton = lockButtons.get(i);
            lockButton.visible = false;
            lockButton.active = false;
         }
      }

      return Math.max(14, cursorY - y - 2);
   }

   protected void renderDependencyRowIcons(GuiGraphicsExtractor gg) {
      if (!this.dependencyEntryBoxes.isEmpty()) {
         int clipLeft = this.pxRight + 2;
         int clipRight = this.pxRight + this.pw - 2;
         int clipTop = this.py;
         int clipBottom = this.py + this.ph;
         gg.enableScissor(clipLeft, clipTop, clipRight, clipBottom);

         for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
            if (box != null && box.visible) {
               int backgroundX = box.getX() - 12;
               int backgroundY = box.getY();
               int backgroundWidth = 10;
               int backgroundHeight = Math.min(14, box.getHeight());
               gg.fill(backgroundX, backgroundY, backgroundX + backgroundWidth, backgroundY + backgroundHeight, -16777216);
               gg.fill(backgroundX, backgroundY, backgroundX + backgroundWidth, backgroundY + 1, -7697782);
               gg.fill(backgroundX, backgroundY + backgroundHeight - 1, backgroundX + backgroundWidth, backgroundY + backgroundHeight, -7697782);
               gg.fill(backgroundX, backgroundY, backgroundX + 1, backgroundY + backgroundHeight, -7697782);
               gg.fill(backgroundX + backgroundWidth - 1, backgroundY, backgroundX + backgroundWidth, backgroundY + backgroundHeight, -7697782);
               String dependencyId = this.safe(box.getValue()).trim();
               if (!dependencyId.isBlank()) {
                  ItemStack icon = this.dependencyIconStack(dependencyId);
                  if (!icon.isEmpty()) {
                     int iconX = box.getX() - 12 + 1;
                     int iconY = box.getY() + Math.max(0, (box.getHeight() - Math.round(10.0F)) / 2);
                     gg.pose().pushMatrix();
                     gg.pose().translate(iconX, iconY);
                     gg.pose().scale(0.625F, 0.625F);
                     gg.item(icon, 0, 0);
                     gg.pose().popMatrix();
                  }
               }
            }
         }

         gg.disableScissor();
      }
   }

   protected void setEntryRowsColor(QuestEditorModels.EntryRowKind kind, boolean invalid) {
      for (ScaledMultiLineEditBox box : this.entryRows(kind)) {
         box.setTextColor(invalid ? -49088 : -2039584);
      }
   }

   protected void syncEntryBackingValues() {
      this.normalizeCommandRewardRows();
      if (this.questDependenciesBox != null) {
         this.questDependenciesBox.setValue(this.entryRowsToRaw(QuestEditorModels.EntryRowKind.DEPENDENCY));
      }

      if (this.questCompletionBox != null) {
         this.questCompletionBox.setValue(this.entryRowsToRaw(QuestEditorModels.EntryRowKind.COMPLETION));
      }

      if (this.questRewardBox != null) {
         this.questRewardBox.setValue(this.entryRowsToRaw(QuestEditorModels.EntryRowKind.REWARD));
      }

      this.validationSnapshot = null;
      this.invalidateIdSuggestions();
   }

   protected void normalizeCommandRewardRows() {
      if (!this.rewardEntryBoxes.isEmpty()) {
         boolean wasSyncing = this.syncingEntryRows;
         this.syncingEntryRows = true;

         try {
            for (ScaledMultiLineEditBox box : this.rewardEntryBoxes) {
               if (box != null) {
                  String raw = this.safe(box.getValue());
                  String normalized = this.ensureCommandRewardMetadata(raw);
                  if (!normalized.equals(raw)) {
                     int cursor = box.getCursorPosition();
                     box.setValue(normalized);
                     box.setCursorPosition(Math.min(cursor, normalized.length()));
                  }
               }
            }
         } finally {
            this.syncingEntryRows = wasSyncing;
         }
      }
   }

   protected String ensureCommandRewardMetadata(String raw) {
      String line = this.safe(raw).trim();
      if (line.isBlank()) {
         return raw;
      }

      int colon = line.indexOf(58);
      if (colon <= 0) {
         return raw;
      }

      String type = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
      if (!"command".equals(type)) {
         return raw;
      }

      String payload = line.substring(colon + 1).trim();
      QuestEditorModels.CommandReward parsed = QuestEditorEntryCodec.parseCommandReward(payload);
      if (parsed.command.isBlank()) {
         return raw;
      }

      boolean hasTitle = this.hasCommandRewardKey(payload, "title");
      boolean hasIcon = this.hasCommandRewardKey(payload, "icon");
      if (hasTitle && hasIcon) {
         return raw;
      }

      StringBuilder out = new StringBuilder(line);
      if (!hasTitle) {
         out.append(" | title: \"\"");
      }

      if (!hasIcon) {
         out.append(" | icon: \"\"");
      }

      return out.toString();
   }

   protected boolean hasCommandRewardKey(String payload, String key) {
      if (payload != null && !payload.isBlank() && key != null && !key.isBlank()) {
         String keyPrefix = key.toLowerCase(Locale.ROOT) + ":";
         String[] segments = payload.split("\\|");

         for (String segment : segments) {
            String trimmed = this.safe(segment).trim().toLowerCase(Locale.ROOT);
            if (trimmed.startsWith(keyPrefix)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   protected QuestEditorModels.FormField field(String label, AbstractWidget widget) {
      QuestEditorModels.FormField field = new QuestEditorModels.FormField(label, widget);
      if (!this.allFields.contains(field)) {
         this.allFields.add(field);
      }

      return field;
   }

   protected static Component tr(String key, Object... args) {
      return Component.translatable("ui.boundless.editor." + key, args);
   }

   protected static String trs(String key, Object... args) {
      return tr(key, args).getString();
   }

   protected void setError(String msg) {
      this.statusMessage = msg;
      this.statusColor = 16744576;
   }

   protected void applyDescriptionFormat(String formatCode) {
      EditBox titleBox = this.focusedTitleFormatBox();
      if (titleBox != null) {
         if (!formatCode.startsWith("__")) {
            this.wrapTitleSelection(titleBox, formatCode);
         }
      } else if (this.questDescriptionBox != null) {
         if ("__emoji__".equals(formatCode)) {
            this.emojiPickerOpen = !this.emojiPickerOpen;
            this.emojiPickerPage = 0;
         } else if ("__undo__".equals(formatCode)) {
            this.questDescriptionBox.undo();
            this.setFocused(this.questDescriptionBox);
            this.markCurrentEditorUnsaved();
         } else if ("__redo__".equals(formatCode)) {
            this.questDescriptionBox.redo();
            this.setFocused(this.questDescriptionBox);
            this.markCurrentEditorUnsaved();
         } else {
            this.questDescriptionBox.wrapSelection(formatCode, "/x");
            this.setFocused(this.questDescriptionBox);
            this.markCurrentEditorUnsaved();
         }
      }
   }

   protected EditBox focusedTitleFormatBox() {
      if (this.editorType == QuestEditorModels.EditorType.CATEGORY && this.catNameBox != null && this.catNameBox.isFocused()) {
         return this.catNameBox;
      } else {
         return this.editorType == QuestEditorModels.EditorType.SUBCATEGORY && this.subNameBox != null && this.subNameBox.isFocused() ? this.subNameBox : null;
      }
   }

   protected void wrapTitleSelection(EditBox box, String formatCode) {
      String selected = box.getHighlighted();
      int cursor = box.getCursorPosition();
      box.insertText(formatCode + selected + "/x");
      if (selected.isEmpty()) {
         box.setCursorPosition(cursor + formatCode.length());
      }

      box.setHighlightPos(box.getCursorPosition());
      this.setFocused(box);
      this.markCurrentEditorUnsaved();
   }

   protected boolean shouldWarnForUnsavedChanges(QuestEditorModels.EditorEntry entry) {
      if (entry != null && this.hasUnsavedEditorChanges()) {
         if ((this.mode != QuestEditorModels.Mode.PACK_LIST || this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS)
            && this.mode != QuestEditorModels.Mode.PACK_MENU) {
            if (!"__new__".equals(entry.id) && Objects.equals(this.selectedEntryId, entry.id)) {
               return false;
            }

            if (this.pendingDiscardMode == this.mode && Objects.equals(this.pendingDiscardEntryId, entry.id)) {
               return false;
            }

            this.pendingDiscardMode = this.mode;
            this.pendingDiscardEntryId = entry.id;
            this.pendingDiscardEntry = entry;
            this.statusMessage = "";
            this.statusColor = 16765056;
            this.leftList.setSelectedId(this.selectedEntryId);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   protected void clearPendingDiscardState() {
      this.pendingDiscardEntryId = "";
      this.pendingDiscardMode = null;
      this.pendingDiscardEntry = null;
   }

   protected void markCurrentEditorLoaded(boolean existingEntry) {
      this.clearPendingDiscardState();
      this.savedEditorState = this.currentEditorStateSignature();
   }

   protected void markCurrentEditorUnsaved() {
      this.clearPendingDiscardState();
      this.savedEditorState = null;
   }

   protected void markCurrentEditorSaved() {
      this.clearPendingDiscardState();
      this.savedEditorState = this.currentEditorStateSignature();
   }

   protected boolean hasUnsavedEditorChanges() {
      if (this.editorType == QuestEditorModels.EditorType.NONE) {
         return false;
      }

      String current = this.currentEditorStateSignature();
      return this.savedEditorState == null || !this.savedEditorState.equals(current);
   }

   protected String currentEditorStateSignature() {
      QuestEditorStateSignatures.SignatureFields fields = new QuestEditorStateSignatures.SignatureFields();
      fields.packName = this.safe(this.packNameBox == null ? "" : this.packNameBox.getValue());
      fields.packNamespace = this.safe(this.packNamespaceBox == null ? "" : this.packNamespaceBox.getValue());
      fields.packIconPath = this.safe(this.packIconPathBox == null ? "" : this.packIconPathBox.getValue());
      fields.packDescription = this.safe(this.packDescriptionBox == null ? "" : this.packDescriptionBox.getValue());
      fields.categoryId = this.safe(this.catIdBox == null ? "" : this.catIdBox.getValue());
      fields.categoryName = this.safe(this.catNameBox == null ? "" : this.catNameBox.getValue());
      fields.categoryNameTranslations = this.editorType == QuestEditorModels.EditorType.CATEGORY ? this.translationValues(false).toString() : "";
      fields.categoryIcon = this.safe(this.catIconBox == null ? "" : this.catIconBox.getValue());
      fields.categoryBackground = this.encodedCategoryBackground();
      fields.categoryBackgroundTileScale = this.catBackgroundScaleSlider == null ? 0.5F : this.catBackgroundScaleSlider.getScale();
      fields.categoryBackgroundDarkening = this.categoryBackgroundDarkeningEnabled();
      fields.categoryBackgroundDarkeningOpacity = this.catBackgroundOpacitySlider == null ? 0.45F : this.catBackgroundOpacitySlider.getOpacity();
      fields.categoryDependency = this.safe(this.catDependencyBox == null ? "" : this.catDependencyBox.getValue());
      fields.categoryAutoComplete = this.catAutoCompleteToggle != null && this.catAutoCompleteToggle.isOn();
      fields.categoryTreeLayout = this.catLayoutSelector != null && this.catLayoutSelector.isTreeLayout();
      fields.subCategoryId = this.safe(this.subIdBox == null ? "" : this.subIdBox.getValue());
      fields.subCategoryParent = this.safe(this.subCategoryBox == null ? "" : this.subCategoryBox.getValue());
      fields.subCategoryName = this.safe(this.subNameBox == null ? "" : this.subNameBox.getValue());
      fields.subCategoryNameTranslations = this.editorType == QuestEditorModels.EditorType.SUBCATEGORY ? this.translationValues(false).toString() : "";
      fields.subCategoryIcon = this.safe(this.subIconBox == null ? "" : this.subIconBox.getValue());
      fields.subCategoryDefaultOpen = this.subDefaultOpenToggle != null && this.subDefaultOpenToggle.isOn();
      fields.questId = this.safe(this.questIdBox == null ? "" : this.questIdBox.getValue());
      fields.questOrderToken = this.safe(this.questOrderToken);
      fields.questName = this.safe(this.questNameBox == null ? "" : this.questNameBox.getValue());
      fields.questNameTranslations = this.translationValues(false).toString();
      fields.questIcon = this.safe(this.questIconBox == null ? "" : this.questIconBox.getValue());
      fields.questDescription = this.safe(this.questDescriptionBox == null ? "" : this.questDescriptionBox.getValue());
      fields.questDescriptionTranslations = this.translationValues(true).toString();
      fields.questMedia = this.questMediaSelector == null ? "" : this.questMediaSelector.value();
      fields.questCategory = this.safe(this.questCategoryBox == null ? "" : this.questCategoryBox.getValue());
      fields.questSubCategory = this.safe(this.questSubCategoryBox == null ? "" : this.questSubCategoryBox.getValue());
      fields.questDependencies = this.safe(this.questDependenciesBox == null ? "" : this.questDependenciesBox.getValue());
      fields.questDependencyLock = this.dependencyLockState();
      fields.questOptional = this.questOptionalToggle != null && this.questOptionalToggle.isOn();
      fields.questRepeatable = this.questRepeatableToggle != null && this.questRepeatableToggle.isOn();
      fields.questAutoComplete = this.questAutoCompleteToggle != null && this.questAutoCompleteToggle.isOn();
      fields.questHiddenUnderDependency = this.questHiddenUnderDependencyToggle != null && this.questHiddenUnderDependencyToggle.isOn();
      fields.questCompletion = this.safe(this.questCompletionBox == null ? "" : this.questCompletionBox.getValue());
      fields.questReward = this.safe(this.questRewardBox == null ? "" : this.questRewardBox.getValue());
      fields.loadedQuestType = this.safe(this.loadedQuestType);
      return QuestEditorStateSignatures.signature(this.editorType, fields);
   }

   protected String safe(String v) {
      return v == null ? "" : v;
   }

   protected void attachIdSanitizer(EditBox box, boolean commaSeparated) {
      if (box != null) {
         box.setResponder(value -> {
            if (!this.suppressIdSanitizer) {
               String normalized = QuestEditorNaming.cleanId(value, commaSeparated);
               if (!normalized.equals(value)) {
                  int cursor = box.getCursorPosition();
                  this.suppressIdSanitizer = true;
                  box.setValue(normalized);
                  box.setCursorPosition(Math.min(cursor, normalized.length()));
                  box.setHighlightPos(box.getCursorPosition());
                  this.suppressIdSanitizer = false;
               }
            }
         });
      }
   }

   protected void attachPackNameSanitizer(EditBox box) {
      if (box != null) {
         box.setResponder(value -> {
            if (!this.suppressIdSanitizer) {
               String normalized = QuestEditorNaming.cleanPackName(value);
               if (!normalized.equals(value)) {
                  int cursor = box.getCursorPosition();
                  this.suppressIdSanitizer = true;
                  box.setValue(normalized);
                  box.setCursorPosition(Math.min(cursor, normalized.length()));
                  box.setHighlightPos(box.getCursorPosition());
                  this.suppressIdSanitizer = false;
               }
            }
         });
      }
   }

   protected boolean parseBool(String raw, boolean def) {
      if (raw == null) {
         return def;
      } else {
         String v = raw.trim().toLowerCase(Locale.ROOT);
         if (v.isBlank()) {
            return def;
         } else if (v.equals("true")) {
            return true;
         } else {
            return v.equals("false") ? false : def;
         }
      }
   }

   protected float parseFloat(String raw, float fallback) {
      if (raw != null && !raw.isBlank()) {
         try {
            return Float.parseFloat(raw.trim());
         } catch (NumberFormatException ignored) {
            return fallback;
         }
      } else {
         return fallback;
      }
   }

   protected ItemStack dependencyIconStack(String dependencyId) {
      String id = this.safe(dependencyId).trim();
      if (id.isBlank()) {
         return ItemStack.EMPTY;
      }

      String iconId = this.safe(this.questIconByIdCache.get(id)).trim();
      if (!iconId.isBlank()) {
         ItemStack stack = QuestEditorItemIcons.iconStackFromId(iconId);
         if (!stack.isEmpty()) {
            return stack;
         }
      }

      return ItemStack.EMPTY;
   }

   protected String questOrderTokenForSave(String questId) {
      String token = this.safe(this.questOrderToken).trim();
      if (!token.isBlank()) {
         return token;
      }

      String id = this.safe(questId).trim();
      if (id.isBlank()) {
         return "";
      }

      if (this.editingPath != null) {
         String fromPath = QuestEditorNaming.orderFromPath(this.editingPath);
         if (!fromPath.isBlank()) {
            return fromPath;
         }
      }

      return QuestEditorNaming.nextOrder(this.currentPack);
   }

   protected QuestEditorModels.ScreenState captureState() {
      if (this.leftList == null) {
         return null;
      }

      this.syncEntryBackingValues();
      QuestEditorModels.ScreenState state = new QuestEditorModels.ScreenState();
      state.mode = this.mode;
      state.editorType = this.editorType;
      state.currentPack = this.currentPack;
      state.selectedEntryId = this.selectedEntryId;
      state.editingPath = this.editingPath;
      state.loadedQuestType = this.loadedQuestType;
      state.questImportWarnings = this.questImportWarnings;
      state.questOrderToken = this.questOrderToken;
      state.editorScroll = this.editorScroll;
      state.leftScroll = this.leftList.getScrollY();
      state.treeView = this.questTree == null ? null : this.questTree.viewState();
      state.statusMessage = this.statusMessage;
      state.statusColor = this.statusColor;
      state.deleteConfirmArmed = this.deleteConfirmArmed;
      state.savedEditorState = this.savedEditorState;
      state.pendingDiscardEntryId = this.pendingDiscardEntryId;
      state.pendingDiscardMode = this.pendingDiscardMode;
      state.questSearchQuery = this.questSearchQuery;
      state.categorySearchQuery = this.categorySearchQuery;
      state.subCategorySearchQuery = this.subCategorySearchQuery;
      state.packName = this.safe(this.packNameBox == null ? "" : this.packNameBox.getValue());
      state.packNamespace = this.safe(this.packNamespaceBox == null ? "" : this.packNamespaceBox.getValue());
      state.packIconPath = this.safe(this.packIconPathBox == null ? "" : this.packIconPathBox.getValue());
      state.packDescription = this.safe(this.packDescriptionBox == null ? "" : this.packDescriptionBox.getValue());
      state.catId = this.safe(this.catIdBox == null ? "" : this.catIdBox.getValue());
      state.catName = this.safe(this.catNameBox == null ? "" : this.catNameBox.getValue());
      state.catNameTranslations = this.editorType == QuestEditorModels.EditorType.CATEGORY ? this.translationValues(false) : Map.of();
      state.catIcon = this.safe(this.catIconBox == null ? "" : this.catIconBox.getValue());
      state.catBackground = this.encodedCategoryBackground();
      state.catBackgroundTileScale = this.catBackgroundScaleSlider == null ? 0.5F : this.catBackgroundScaleSlider.getScale();
      state.catBackgroundDarkening = this.categoryBackgroundDarkeningEnabled();
      state.catBackgroundDarkeningOpacity = this.catBackgroundOpacitySlider == null ? 0.45F : this.catBackgroundOpacitySlider.getOpacity();
      state.catDependency = this.safe(this.catDependencyBox == null ? "" : this.catDependencyBox.getValue());
      state.catAutoComplete = this.catAutoCompleteToggle != null && this.catAutoCompleteToggle.isOn();
      state.categoryTreeLayout = this.catLayoutSelector != null && this.catLayoutSelector.isTreeLayout();
      state.subId = this.safe(this.subIdBox == null ? "" : this.subIdBox.getValue());
      state.subCategory = this.safe(this.subCategoryBox == null ? "" : this.subCategoryBox.getValue());
      state.subName = this.safe(this.subNameBox == null ? "" : this.subNameBox.getValue());
      state.subNameTranslations = this.editorType == QuestEditorModels.EditorType.SUBCATEGORY ? this.translationValues(false) : Map.of();
      state.subIcon = this.safe(this.subIconBox == null ? "" : this.subIconBox.getValue());
      state.subDefaultOpen = this.subDefaultOpenToggle != null && this.subDefaultOpenToggle.isOn();
      state.questId = this.safe(this.questIdBox == null ? "" : this.questIdBox.getValue());
      state.questName = this.safe(this.questNameBox == null ? "" : this.questNameBox.getValue());
      state.questNameTranslations = this.translationValues(false);
      state.questIcon = this.safe(this.questIconBox == null ? "" : this.questIconBox.getValue());
      state.questDescription = this.safe(this.questDescriptionBox == null ? "" : this.questDescriptionBox.getValue());
      state.questDescriptionTranslations = this.translationValues(true);
      state.questMedia = this.questMediaSelector == null ? "" : this.questMediaSelector.value();
      state.questCategory = this.safe(this.questCategoryBox == null ? "" : this.questCategoryBox.getValue());
      state.questSubCategory = this.safe(this.questSubCategoryBox == null ? "" : this.questSubCategoryBox.getValue());
      state.questDependencies = this.safe(this.questDependenciesBox == null ? "" : this.questDependenciesBox.getValue());
      state.questLockAfterDependency = this.dependencyLockState();
      state.questIncompatibleDependencies = this.questIncompatibleDependencies;
      state.questTreeOrigin = this.questTreeOrigin;
      state.questOptional = this.questOptionalToggle != null && this.questOptionalToggle.isOn();
      state.questRepeatable = this.questRepeatableToggle != null && this.questRepeatableToggle.isOn();
      state.questAutoComplete = this.questAutoCompleteToggle != null && this.questAutoCompleteToggle.isOn();
      state.questHiddenUnderDependency = this.questHiddenUnderDependencyToggle != null && this.questHiddenUnderDependencyToggle.isOn();
      state.questCompletion = this.safe(this.questCompletionBox == null ? "" : this.questCompletionBox.getValue());
      state.questReward = this.safe(this.questRewardBox == null ? "" : this.questRewardBox.getValue());
      return state;
   }

   protected void restoreState(QuestEditorModels.ScreenState state) {
      if (state == null) {
         this.setMode(QuestEditorModels.Mode.PACK_LIST);
      } else {
         String preservedStatusMessage = this.statusMessage;
         int preservedStatusColor = this.statusColor;
         this.currentPack = state.currentPack;
         this.selectedEntryId = state.selectedEntryId == null ? "" : state.selectedEntryId;
         this.mode = state.mode == null ? QuestEditorModels.Mode.PACK_LIST : state.mode;
         this.questOrderToken = state.questOrderToken == null ? "" : state.questOrderToken;
         if (preservedStatusMessage != null && !preservedStatusMessage.isBlank()) {
            this.statusMessage = preservedStatusMessage;
            this.statusColor = preservedStatusColor;
         } else {
            this.statusMessage = state.statusMessage == null ? "" : state.statusMessage;
            this.statusColor = state.statusColor;
         }

         this.deleteConfirmArmed = state.deleteConfirmArmed;
         this.savedEditorState = state.savedEditorState;
         this.pendingDiscardEntryId = state.pendingDiscardEntryId == null ? "" : state.pendingDiscardEntryId;
         this.pendingDiscardMode = state.pendingDiscardMode;
         this.questSearchQuery = state.questSearchQuery == null ? "" : state.questSearchQuery;
         this.categorySearchQuery = state.categorySearchQuery == null ? "" : state.categorySearchQuery;
         this.subCategorySearchQuery = state.subCategorySearchQuery == null ? "" : state.subCategorySearchQuery;
         this.syncListSearchBox();
         this.updateDeleteButtonTexture();
         this.refreshLeftList();
         this.leftList.setScrollY(state.leftScroll);
         switch (state.editorType) {
            case QUEST: {
               QuestEditorModels.QuestEntryData data = new QuestEditorModels.QuestEntryData();
               data.id = state.questId;
               data.name = state.questName;
               data.nameTranslations = state.questNameTranslations;
               data.icon = state.questIcon;
               data.description = state.questDescription;
               data.descriptionTranslations = state.questDescriptionTranslations;
               data.media = state.questMedia;
               data.category = state.questCategory;
               data.subCategory = state.questSubCategory;
               data.dependencies = state.questDependencies;
               data.lockAfterDependency = state.questLockAfterDependency ? "true" : "false";
               data.incompatibleDependencies = state.questIncompatibleDependencies;
               data.treeOrigin = state.questTreeOrigin ? "true" : "false";
               data.optional = state.questOptional ? "true" : "false";
               data.repeatable = state.questRepeatable ? "true" : "false";
               data.autoComplete = state.questAutoComplete ? "true" : "false";
               data.hiddenUnderDependency = state.questHiddenUnderDependency ? "true" : "false";
               data.type = state.loadedQuestType;
               data.importWarnings = state.questImportWarnings == null ? List.of() : state.questImportWarnings;
               data.completionJson = state.questCompletion;
               data.rewardJson = state.questReward;
               this.showQuestEditor(data, state.editingPath);
               this.setEntryRowsFromRaw(QuestEditorModels.EntryRowKind.COMPLETION, this.safe(state.questCompletion));
               this.setEntryRowsFromRaw(QuestEditorModels.EntryRowKind.REWARD, this.safe(state.questReward));
               break;
            }
            case CATEGORY: {
               QuestEditorModels.CategoryData data = new QuestEditorModels.CategoryData();
               data.id = state.catId;
               data.name = state.catName;
               data.nameTranslations = state.catNameTranslations;
               data.icon = state.catIcon;
               data.background = state.catBackground;
               data.backgroundTileScale = Float.toString(state.catBackgroundTileScale);
               data.backgroundDarkening = state.catBackgroundDarkening ? "true" : "false";
               data.backgroundDarkeningOpacity = Float.toString(state.catBackgroundDarkeningOpacity);
               data.dependency = state.catDependency;
               data.autoComplete = state.catAutoComplete ? "true" : "false";
               data.layout = state.categoryTreeLayout ? "tree" : "list";
               this.showCategoryEditor(data, state.editingPath);
               break;
            }
            case SUBCATEGORY: {
               QuestEditorModels.SubCategoryData data = new QuestEditorModels.SubCategoryData();
               data.id = state.subId;
               data.category = state.subCategory;
               data.name = state.subName;
               data.nameTranslations = state.subNameTranslations;
               data.icon = state.subIcon;
               data.defaultOpen = state.subDefaultOpen ? "true" : "false";
               this.showSubCategoryEditor(data, state.editingPath);
               break;
            }
            case PACK_OPTIONS:
               if (this.currentPack != null) {
                  this.showPackOptions(this.currentPack);
                  this.packNameBox.setValue(state.packName);
                  this.packIconPathBox.setValue(state.packIconPath);
                  this.packDescriptionBox.setValue(state.packDescription);
               } else {
                  this.clearEditor();
               }
               break;
            case PACK_CREATE:
               this.showPackCreate();
               this.packNameBox.setValue(state.packName);
               this.packNamespaceBox.setValue(state.packNamespace);
               break;
            case NONE:
               this.clearEditor();
         }

         this.loadedQuestType = state.loadedQuestType == null ? "" : state.loadedQuestType;
         this.editingPath = state.editingPath;
         this.editorScroll = state.editorScroll;
         if (this.questTree != null) {
            this.questTree.restoreView(state.treeView);
         }

         this.updateBackButtonVisibility();
      }
   }

   protected String optString(JsonObject obj, String key, String def) {
      return obj != null && obj.has(key) && obj.get(key).isJsonPrimitive() ? obj.get(key).getAsString() : def;
   }

   protected String optStringFlexible(JsonObject obj, String key, String def) {
      if (obj != null && obj.has(key)) {
         JsonElement el = obj.get(key);
         if (el == null || el.isJsonNull()) {
            return def;
         } else {
            return el.isJsonPrimitive() ? el.getAsString() : def;
         }
      } else {
         return def;
      }
   }

   protected static void stashPendingInitState(QuestEditorModels.ScreenState state) {
      pendingInitState = state;
      pendingInitUntil = Util.getMillis() + 15000L;
   }

   protected static QuestEditorModels.ScreenState takePendingInitState() {
      if (pendingInitState == null) {
         return null;
      } else {
         long now = Util.getMillis();
         if (now > pendingInitUntil) {
            pendingInitState = null;
            pendingInitUntil = 0L;
            return null;
         } else {
            QuestEditorModels.ScreenState state = pendingInitState;
            pendingInitState = null;
            pendingInitUntil = 0L;
            return state;
         }
      }
   }

   protected static void clearPendingInitState() {
      pendingInitState = null;
      pendingInitUntil = 0L;
   }

   protected abstract QuestEditorScreen.CategoryWorkspaceTab createCategoryWorkspaceTab(QuestEditorModels.NamedEntry var1, int var2);

   protected abstract QuestEditorScreen.LanguageToggleButton createLanguageToggleButton(boolean var1);

   protected abstract QuestEditorScreen.TranslationRow createTranslationRow(boolean var1, String var2);

   protected abstract void applyDropdownTextColor(EditBox var1, boolean var2);

   protected abstract void updateLeftPaneLayout();

   protected abstract void updateBackButtonVisibility();

   protected abstract void refreshPackIdCaches(QuestEditorModels.QuestListIndex var1);

   protected abstract String dropdownBoxValue(EditBox var1);

   protected abstract void setDropdownBoxValue(EditBox var1, String var2);

   protected static int parseInt(String raw, int fallback) {
      try {
         return Integer.parseInt((raw == null ? "" : raw).trim());
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   protected abstract void openIconItemPicker(EditBox var1);

   protected abstract boolean isDuplicateQuestId(String var1);

   protected abstract void goBack();

   protected abstract boolean isItemPickerOpen();

   protected abstract void closeItemPicker();

   protected abstract void openTypeMenu(QuestEditorModels.EntryRowKind var1, int var2, int var3, int var4, int var5);

   protected abstract void openItemPicker(QuestEditorModels.EntryRowKind var1, int var2);

   protected abstract ItemStack selectedItemForRow(QuestEditorModels.EntryRowKind var1, int var2);

   protected abstract void invalidateIdSuggestions();

   protected abstract void queueEditorTooltip(Component var1, int var2, int var3);

   protected abstract void openDropdownMenu(QuestEditorModels.DropdownMenuTarget var1, AbstractWidget var2);

   protected abstract void selectQuestMediaFile();

   protected record BackupRowHitbox(QuestPackStorage.Snapshot snapshot, int x, int y, int width, int height) {
      boolean contains(double mouseX, double mouseY) {
         return mouseX >= this.x && mouseX <= this.x + this.width && mouseY >= this.y && mouseY <= this.y + this.height;
      }
   }

   protected record QuestCategorySelection(String category, String subCategory) {
   }
}
