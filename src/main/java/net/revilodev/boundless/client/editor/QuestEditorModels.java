package net.revilodev.boundless.client.editor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class QuestEditorModels {
   private static final Identifier ROW_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_widget.png");

   private QuestEditorModels() {
   }

   public static final class CategoryData {
      public Path path;
      public String id = "";
      public String name = "";
      public Map<String, String> nameTranslations = Map.of();
      public String icon = "";
      public String order = "";
      public String dependency = "";
      public String autoComplete = "";
      public String layout = "list";
      public String background = "";
      public String backgroundTileScale = "";
      public String backgroundDarkening = "";
      public String backgroundDarkeningOpacity = "";
   }

   public static final class CommandReward {
      public final String command;
      public final String icon;
      public final String title;

      public CommandReward(String command, String icon, String title) {
         this.command = command == null ? "" : command;
         this.icon = icon == null ? "" : icon;
         this.title = title == null ? "" : title;
      }
   }

   public enum DropdownMenuTarget {
      SUBCATEGORY_PARENT,
      QUEST_CATEGORY,
      QUEST_SUBCATEGORY,
      QUEST_DEPENDENCY,
      QUEST_NAME_LANGUAGE,
      QUEST_DESCRIPTION_LANGUAGE,
      PREFERRED_LANGUAGE,
      SETTINGS_FILTER,
      SETTINGS_BOOK_POSITION,
      SETTINGS_BOOK_SIDE,
      SETTINGS_TEXT_SCALE,
      SETTINGS_ICON_SCALE,
      SETTINGS_SLIDER_STYLE,
      SETTINGS_DESCRIPTION_ALIGNMENT;
   }

   public static final class EditorEntry {
      public final String id;
      public final String label;
      public final String subtitle;
      public final String icon;
      public final Identifier typeIcon;
      public final Identifier actionIcon;
      public final int actionIconWidth;
      public final int actionIconHeight;
      public final Identifier rowTexture;
      public final String actionTooltip;
      public final String rowTooltip;
      public final QuestEditorModels.EditorEntryKind kind;
      public final int indent;
      public final boolean showMoveArrows;

      public EditorEntry(String id, String label, String subtitle, String icon) {
         this(id, label, subtitle, icon, null, "", "", QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.NORMAL, 0);
      }

      public EditorEntry(String id, String label, String subtitle, String icon, Identifier actionIcon, String actionTooltip) {
         this(id, label, subtitle, icon, actionIcon, actionTooltip, "", QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.NORMAL, 0);
      }

      public EditorEntry(String id, String label, String subtitle, String icon, Identifier actionIcon, String actionTooltip, String rowTooltip) {
         this(id, label, subtitle, icon, actionIcon, actionTooltip, rowTooltip, QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.NORMAL, 0);
      }

      public EditorEntry(
         String id, String label, String subtitle, String icon, Identifier actionIcon, String actionTooltip, String rowTooltip, Identifier rowTexture
      ) {
         this(id, label, subtitle, icon, actionIcon, actionTooltip, rowTooltip, rowTexture, QuestEditorModels.EditorEntryKind.NORMAL, 0);
      }

      public EditorEntry(
         String id,
         String label,
         String subtitle,
         String icon,
         Identifier actionIcon,
         String actionTooltip,
         String rowTooltip,
         Identifier rowTexture,
         QuestEditorModels.EditorEntryKind kind,
         int indent
      ) {
         this(id, label, subtitle, icon, actionIcon, actionTooltip, rowTooltip, rowTexture, kind, indent, false);
      }

      public EditorEntry(
         String id,
         String label,
         String subtitle,
         String icon,
         Identifier actionIcon,
         String actionTooltip,
         String rowTooltip,
         Identifier rowTexture,
         QuestEditorModels.EditorEntryKind kind,
         int indent,
         boolean showMoveArrows
      ) {
         this(id, label, subtitle, icon, null, actionIcon, actionTooltip, rowTooltip, rowTexture, kind, indent, showMoveArrows);
      }

      public EditorEntry(
         String id,
         String label,
         String subtitle,
         String icon,
         Identifier typeIcon,
         Identifier actionIcon,
         String actionTooltip,
         String rowTooltip,
         Identifier rowTexture,
         QuestEditorModels.EditorEntryKind kind,
         int indent,
         boolean showMoveArrows
      ) {
         this(id, label, subtitle, icon, typeIcon, actionIcon, 13, 13, actionTooltip, rowTooltip, rowTexture, kind, indent, showMoveArrows);
      }

      public EditorEntry(
         String id,
         String label,
         String subtitle,
         String icon,
         Identifier typeIcon,
         Identifier actionIcon,
         int actionIconWidth,
         int actionIconHeight,
         String actionTooltip,
         String rowTooltip,
         Identifier rowTexture,
         QuestEditorModels.EditorEntryKind kind,
         int indent,
         boolean showMoveArrows
      ) {
         this.id = id;
         this.label = label;
         this.subtitle = subtitle;
         this.icon = icon == null ? "" : icon;
         this.typeIcon = typeIcon;
         this.actionIcon = actionIcon;
         this.actionIconWidth = Math.max(1, actionIconWidth);
         this.actionIconHeight = Math.max(1, actionIconHeight);
         this.rowTexture = rowTexture == null ? QuestEditorModels.ROW_TEX : rowTexture;
         this.actionTooltip = actionTooltip == null ? "" : actionTooltip;
         this.rowTooltip = rowTooltip == null ? "" : rowTooltip;
         this.kind = kind == null ? QuestEditorModels.EditorEntryKind.NORMAL : kind;
         this.indent = Math.max(0, indent);
         this.showMoveArrows = showMoveArrows;
      }

      public static QuestEditorModels.EditorEntry pack(
         String id, String label, String icon, Identifier typeIcon, Identifier actionIcon, String actionTooltip, String rowTooltip, Identifier rowTexture
      ) {
         return new QuestEditorModels.EditorEntry(
            id, label, "", icon, typeIcon, actionIcon, actionTooltip, rowTooltip, rowTexture, QuestEditorModels.EditorEntryKind.NORMAL, 0, false
         );
      }

      public static QuestEditorModels.EditorEntry movable(String id, String label, String subtitle, String icon) {
         return new QuestEditorModels.EditorEntry(
            id, label, subtitle, icon, null, "", "", QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.NORMAL, 0, true
         );
      }

      public static QuestEditorModels.EditorEntry normal(String id, String label, String subtitle, String icon) {
         return new QuestEditorModels.EditorEntry(
            id, label, subtitle, icon, null, "", "", QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.NORMAL, 0, false
         );
      }

      public static QuestEditorModels.EditorEntry quest(String id, String label, String subtitle, String icon) {
         return new QuestEditorModels.EditorEntry(
            id, label, subtitle, icon, null, "", "", QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.QUEST, 0, true
         );
      }

      public static QuestEditorModels.EditorEntry quest(String id, String label, String subtitle, String icon, Identifier rowTexture, String rowTooltip) {
         return new QuestEditorModels.EditorEntry(id, label, subtitle, icon, null, "", rowTooltip, rowTexture, QuestEditorModels.EditorEntryKind.QUEST, 0, true);
      }

      public static QuestEditorModels.EditorEntry questWarning(
         String id, String label, String subtitle, String icon, Identifier warningIcon, String warningTooltip, Identifier rowTexture, String rowTooltip
      ) {
         return new QuestEditorModels.EditorEntry(
            id, label, subtitle, icon, null, warningIcon, 4, 11, warningTooltip, rowTooltip, rowTexture, QuestEditorModels.EditorEntryKind.QUEST, 0, true
         );
      }

      public static QuestEditorModels.EditorEntry categoryHeader(String id, String label, boolean collapsed) {
         return new QuestEditorModels.EditorEntry(
            id, (collapsed ? "+ " : "- ") + label, "", "", null, "", "", QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.CATEGORY_HEADER, 0
         );
      }

      public static QuestEditorModels.EditorEntry subCategoryHeader(String id, String label, boolean collapsed) {
         return new QuestEditorModels.EditorEntry(
            id, (collapsed ? "+ " : "- ") + label, "", "", null, "", "", QuestEditorModels.ROW_TEX, QuestEditorModels.EditorEntryKind.SUBCATEGORY_HEADER, 10
         );
      }
   }

   public enum EditorEntryKind {
      NORMAL,
      QUEST,
      CATEGORY_HEADER,
      SUBCATEGORY_HEADER;
   }

   public enum EditorType {
      NONE,
      PACK_CREATE,
      PACK_OPTIONS,
      CATEGORY,
      SUBCATEGORY,
      QUEST;
   }

   public enum EntryRowKind {
      DEPENDENCY,
      COMPLETION,
      REWARD;
   }

   public static final class FormField {
      public final String displayLabel;
      public final String tooltip;
      public final AbstractWidget widget;

      public FormField(String label, AbstractWidget widget) {
         String raw = label == null ? "" : label;
         String display = raw;
         String tip = "";
         int start = raw.indexOf(40);
         int end = raw.lastIndexOf(41);
         if (start >= 0 && end > start) {
            display = raw.substring(0, start).trim();
            tip = raw.substring(start + 1, end).trim();
         }

         this.displayLabel = display.isBlank() ? raw : display;
         this.tooltip = tip == null ? "" : tip;
         this.widget = widget;
      }

      @Override
      public boolean equals(Object o) {
         if (this == o) {
            return true;
         } else {
            return o instanceof QuestEditorModels.FormField other ? this.widget == other.widget : false;
         }
      }

      @Override
      public int hashCode() {
         return System.identityHashCode(this.widget);
      }
   }

   public static final class IndexName {
      public final String index;
      public final String name;

      public IndexName(String index, String name) {
         this.index = index == null ? "" : index;
         this.name = name == null ? "" : name;
      }
   }

   public enum ItemPickerTab {
      CREATIVE,
      EFFECTS,
      CUSTOM,
      TAGS,
      INVENTORY;
   }

   public enum Mode {
      PACK_LIST,
      PACK_CREATE,
      PACK_MENU,
      CATEGORY_LIST,
      SUBCATEGORY_LIST,
      QUEST_LIST;
   }

   public enum MoveDirection {
      UP,
      DOWN;
   }

   public static final class MultiLineEntryContext {
      public final boolean hasTypeSeparator;
      public final String type;
      public final String typePrefix;
      public final int typeStart;
      public final int typeEnd;
      public final int idStart;
      public final int idEnd;
      public final String idPrefix;

      public MultiLineEntryContext(
         boolean hasTypeSeparator, String type, String typePrefix, int typeStart, int typeEnd, int idStart, int idEnd, String idPrefix
      ) {
         this.hasTypeSeparator = hasTypeSeparator;
         this.type = type == null ? "" : type;
         this.typePrefix = typePrefix == null ? "" : typePrefix;
         this.typeStart = typeStart;
         this.typeEnd = typeEnd;
         this.idStart = idStart;
         this.idEnd = idEnd;
         this.idPrefix = idPrefix == null ? "" : idPrefix;
      }
   }

   public static final class NamedEntry {
      public final String id;
      public final String name;
      public final Path path;
      public final String icon;
      public final String sortKey;

      public NamedEntry(String id, String name, String icon, Path path, String sortKey) {
         this.id = id;
         this.name = name;
         this.path = path;
         this.icon = icon == null ? "" : icon;
         this.sortKey = sortKey == null ? "" : sortKey;
      }
   }

   public static final class PackMeta {
      public String description = "";
      public String iconPath = "";
      public boolean enabled = true;
   }

   public static final class ParsedEntry {
      public final String type;
      public final String id;
      public final List<String> acceptedIds;
      public final int count;
      public final String hint;

      public ParsedEntry(String type, String id, int count) {
         this(type, id, count, "", List.of(id));
      }

      public ParsedEntry(String type, String id, int count, String hint) {
         this(type, id, count, hint, List.of(id));
      }

      public ParsedEntry(String type, String id, int count, String hint, List<String> acceptedIds) {
         this.type = type == null ? "" : type;
         this.id = id == null ? "" : id;
         List<String> normalized = new ArrayList<>();
         if (acceptedIds != null) {
            for (String acceptedId : acceptedIds) {
               String value = acceptedId == null ? "" : acceptedId.trim();
               if (!value.isBlank() && !normalized.contains(value)) {
                  normalized.add(value);
               }
            }
         }

         if (normalized.isEmpty() && !this.id.isBlank()) {
            normalized.add(this.id);
         }

         this.acceptedIds = List.copyOf(normalized);
         this.count = count;
         this.hint = hint == null ? "" : hint;
      }
   }

   public enum PickerMode {
      NONE,
      ITEMS,
      EFFECTS,
      MOBS;
   }

   public record PickerPageData(int totalCount, List<ItemStack> items, List<String> ids) {
   }

   public static final class QuestEntryData {
      public Path path;
      public String id = "";
      public String name = "";
      public Map<String, String> nameTranslations = Map.of();
      public String icon = "";
      public String description = "";
      public Map<String, String> descriptionTranslations = Map.of();
      public String media = "";
      public String category = "";
      public String subCategory = "";
      public String dependencies = "";
      public String incompatibleDependencies = "";
      public String lockAfterDependency = "";
      public String optional = "";
      public String repeatable = "";
      public String autoComplete = "";
      public String hiddenUnderDependency = "";
      public String type = "";
      public String completionJson = "";
      public String rewardJson = "";
      public String treeX = "";
      public String treeY = "";
      public String treeBackground = "square";
      public String treeOrigin = "";
      public List<String> importWarnings = List.of();
   }

   public static final class QuestListIndex {
      public static final QuestEditorModels.QuestListIndex EMPTY = new QuestEditorModels.QuestListIndex();
      public final Map<String, String> categoryNames = new HashMap<>();
      public final Map<String, String> subCategoryNames = new HashMap<>();
      public final Map<String, QuestEditorModels.CategoryData> categoryDataById = new HashMap<>();
      public final Map<String, QuestEditorModels.SubCategoryData> subCategoryDataById = new HashMap<>();
      public final Map<String, List<QuestEditorModels.SubCategoryData>> subCategoriesByCategory = new HashMap<>();
      public final Set<String> categoryIds = new HashSet<>();
      public final Set<String> subCategoryIds = new HashSet<>();
      public final Set<String> questIds = new HashSet<>();
      public final Set<String> duplicateQuestIds = new HashSet<>();
      public final Map<String, QuestEditorModels.QuestEntryData> questDataByEntryId = new HashMap<>();
      public final Map<String, List<QuestEditorModels.QuestListItem>> questsByCategory = new HashMap<>();
      public final List<QuestEditorModels.QuestListItem> items = new ArrayList<>();
   }

   public static final class QuestListItem {
      public final QuestEditorModels.NamedEntry entry;
      public final QuestEditorModels.QuestEntryData data;

      public QuestListItem(QuestEditorModels.NamedEntry entry, QuestEditorModels.QuestEntryData data) {
         this.entry = entry;
         this.data = data;
      }
   }

   public static final class QuestMoveEntry {
      public final String id;
      public final Path path;
      public final String category;
      public final String subCategory;

      public QuestMoveEntry(String id, Path path, String category, String subCategory) {
         this.id = id == null ? "" : id;
         this.path = path;
         this.category = category == null ? "" : category;
         this.subCategory = subCategory == null ? "" : subCategory;
      }
   }

   public static final class QuestPack {
      public final String name;
      public final String namespace;
      public final Path root;
      public final boolean legacy;
      public final boolean enabled;
      public final Path dataDir;
      public final Path questsDir;
      public final Path categoriesDir;
      public final Path subCategoriesDir;

      public QuestPack(String name, String namespace, Path root) {
         this(name, namespace, root, false, true);
      }

      public QuestPack(String name, String namespace, Path root, boolean legacy) {
         this(name, namespace, root, legacy, true);
      }

      public QuestPack(String name, String namespace, Path root, boolean legacy, boolean enabled) {
         this.name = name;
         this.namespace = namespace == null ? "" : namespace;
         this.root = root;
         this.legacy = legacy;
         this.enabled = enabled;
         this.dataDir = root.resolve("data").resolve(this.namespace);
         this.questsDir = this.dataDir.resolve("quests");
         this.categoriesDir = this.questsDir.resolve("categories");
         this.subCategoriesDir = this.questsDir.resolve("sub-category");
      }

      public void ensureDirs() throws IOException {
         Files.createDirectories(this.root);
         Files.createDirectories(this.questsDir);
         Files.createDirectories(this.categoriesDir);
         Files.createDirectories(this.subCategoriesDir);
      }
   }

   public static final class ScreenState {
      public QuestEditorModels.Mode mode = QuestEditorModels.Mode.PACK_LIST;
      public QuestEditorModels.EditorType editorType = QuestEditorModels.EditorType.NONE;
      public QuestEditorModels.QuestPack currentPack;
      public String selectedEntryId = "";
      public Path editingPath;
      public String loadedQuestType = "";
      public String questOrderToken = "";
      public float editorScroll = 0.0F;
      public float leftScroll = 0.0F;
      public QuestEditorTreeWidget.ViewState treeView;
      public String statusMessage = "";
      public int statusColor = -6250336;
      public boolean deleteConfirmArmed = false;
      public String savedEditorState = null;
      public String pendingDiscardEntryId = "";
      public QuestEditorModels.Mode pendingDiscardMode = null;
      public String questSearchQuery = "";
      public String categorySearchQuery = "";
      public String subCategorySearchQuery = "";
      public String packName = "";
      public String packNamespace = "";
      public String packIconPath = "";
      public String packDescription = "";
      public boolean categoryTreeLayout = false;
      public String catId = "";
      public String catName = "";
      public Map<String, String> catNameTranslations = Map.of();
      public SubCategoryEdits subCategoryEdits;
      public String catIcon = "";
      public String catBackground = "";
      public float catBackgroundTileScale = 0.5F;
      public boolean catBackgroundDarkening = false;
      public float catBackgroundDarkeningOpacity = 0.45F;
      public String catDependency = "";
      public boolean catAutoComplete = false;
      public String subId = "";
      public String subCategory = "";
      public String subName = "";
      public Map<String, String> subNameTranslations = Map.of();
      public String subIcon = "";
      public boolean subDefaultOpen = false;
      public String questId = "";
      public String questName = "";
      public Map<String, String> questNameTranslations = Map.of();
      public String questIcon = "";
      public String questDescription = "";
      public Map<String, String> questDescriptionTranslations = Map.of();
      public String questMedia = "";
      public String questCategory = "";
      public String questSubCategory = "";
      public String questDependencies = "";
      public boolean questLockAfterDependency = false;
      public String questIncompatibleDependencies = "";
      public boolean questTreeOrigin = false;
      public boolean questOptional = false;
      public boolean questRepeatable = false;
      public boolean questAutoComplete = false;
      public boolean questHiddenUnderDependency = false;
      public String questCompletion = "";
      public String questReward = "";
      public List<String> questImportWarnings = List.of();
   }

   public record SubCategoryDraft(Path path, String name, String icon, int order, boolean dirty) {
   }

   public record SubCategoryEdits(List<SubCategoryDraft> rows, List<Path> deleted, boolean reordered) {
   }

   public static final class SubCategoryData {
      public Path path;
      public String id = "";
      public String category = "";
      public String name = "";
      public Map<String, String> nameTranslations = Map.of();
      public String icon = "";
      public String order = "";
      public String defaultOpen = "";
   }

   public static final class SuggestionBounds {
      public final int x;
      public final int y;
      public final int w;
      public final int h;

      public SuggestionBounds(int x, int y, int w, int h) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
      }
   }

   public record TagPageData(int totalCount, List<QuestEditorModels.TagPageEntry> entries) {
   }

   public record TagPageEntry(String tagId, ItemStack icon, Component tooltip) {
   }

   public static final class ToastEditorReward {
      public final String title;
      public final String description;
      public final String icon;

      public ToastEditorReward(String title, String description, String icon) {
         this.title = title == null ? "" : title;
         this.description = description == null ? "" : description;
         this.icon = icon == null ? "" : icon;
      }
   }

   public static final class ValidationSnapshot {
      public final QuestEditorModels.EditorType editorType;
      public final String packName;
      public final String editingPath;
      public final String questId;
      public final String questName;
      public final String categoryDependency;
      public final String parentCategory;
      public final String questCategory;
      public final String questSubCategory;
      public final String dependencyRaw;
      public final String completionRaw;
      public final String rewardRaw;
      public final boolean invalidQuestId;
      public final boolean invalidQuestName;
      public final boolean invalidCategoryDependency;
      public final boolean invalidParentCategory;
      public final boolean invalidQuestCategory;
      public final boolean invalidQuestSubCategory;
      public final boolean invalidQuestDependencies;
      public final boolean invalidCompletionEntries;
      public final boolean invalidRewardEntries;

      public ValidationSnapshot(
         QuestEditorModels.EditorType editorType,
         String packName,
         String editingPath,
         String questId,
         String questName,
         String categoryDependency,
         String parentCategory,
         String questCategory,
         String questSubCategory,
         String dependencyRaw,
         String completionRaw,
         String rewardRaw,
         boolean invalidQuestId,
         boolean invalidQuestName,
         boolean invalidCategoryDependency,
         boolean invalidParentCategory,
         boolean invalidQuestCategory,
         boolean invalidQuestSubCategory,
         boolean invalidQuestDependencies,
         boolean invalidCompletionEntries,
         boolean invalidRewardEntries
      ) {
         this.editorType = editorType;
         this.packName = packName;
         this.editingPath = editingPath;
         this.questId = questId;
         this.questName = questName;
         this.categoryDependency = categoryDependency;
         this.parentCategory = parentCategory;
         this.questCategory = questCategory;
         this.questSubCategory = questSubCategory;
         this.dependencyRaw = dependencyRaw;
         this.completionRaw = completionRaw;
         this.rewardRaw = rewardRaw;
         this.invalidQuestId = invalidQuestId;
         this.invalidQuestName = invalidQuestName;
         this.invalidCategoryDependency = invalidCategoryDependency;
         this.invalidParentCategory = invalidParentCategory;
         this.invalidQuestCategory = invalidQuestCategory;
         this.invalidQuestSubCategory = invalidQuestSubCategory;
         this.invalidQuestDependencies = invalidQuestDependencies;
         this.invalidCompletionEntries = invalidCompletionEntries;
         this.invalidRewardEntries = invalidRewardEntries;
      }

      public boolean matches(
         QuestEditorModels.EditorType editorType,
         String packName,
         String editingPath,
         String questId,
         String questName,
         String categoryDependency,
         String parentCategory,
         String questCategory,
         String questSubCategory,
         String dependencyRaw,
         String completionRaw,
         String rewardRaw
      ) {
         return this.editorType == editorType
            && Objects.equals(this.packName, packName)
            && Objects.equals(this.editingPath, editingPath)
            && Objects.equals(this.questId, questId)
            && Objects.equals(this.questName, questName)
            && Objects.equals(this.categoryDependency, categoryDependency)
            && Objects.equals(this.parentCategory, parentCategory)
            && Objects.equals(this.questCategory, questCategory)
            && Objects.equals(this.questSubCategory, questSubCategory)
            && Objects.equals(this.dependencyRaw, dependencyRaw)
            && Objects.equals(this.completionRaw, completionRaw)
            && Objects.equals(this.rewardRaw, rewardRaw);
      }
   }
}
