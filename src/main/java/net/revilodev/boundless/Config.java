package net.revilodev.boundless;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.event.config.ModConfigEvent.Loading;
import net.neoforged.fml.event.config.ModConfigEvent.Reloading;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;

public final class Config {
   private static final int QUEST_PACK_BACKUP_LIMIT = 5;
   private static final long CONFIG_SAVE_DELAY_MILLIS = 250L;
   private static final AtomicLong CONFIG_SAVE_GENERATION = new AtomicLong();
   private static final ScheduledExecutorService CONFIG_WRITER = Executors.newSingleThreadScheduledExecutor(runnable -> {
      Thread thread = new Thread(runnable, "Boundless Config Writer");
      thread.setDaemon(true);
      return thread;
   });
   private static final Builder BUILDER = new Builder();
   public static final ConfigValue<List<? extends String>> DISABLED_CATEGORIES = BUILDER.comment("A list of quest category IDs to completely disable.")
      .defineListAllowEmpty(List.of("disabledQuestCategories"), List::of, o -> o instanceof String);
   public static final ConfigValue<List<? extends String>> APPLIED_QUEST_PACKS = BUILDER.comment("Instance questpack IDs explicitly enabled by the server.")
      .defineListAllowEmpty(List.of("appliedQuestPacks"), List::of, o -> o instanceof String);
   public static final ConfigValue<List<? extends String>> DISABLED_QUEST_PACKS = BUILDER.comment("Instance questpack IDs explicitly disabled by the server.")
      .defineListAllowEmpty(List.of("disabledQuestPacks"), List::of, o -> o instanceof String);
   public static final ConfigValue<String> PINNED_QUEST_HUD_POSITION = BUILDER.comment("Legacy pinned quest HUD position.")
      .define("pinnedQuestHudPosition", "bottom_left", o -> {
         if (!(o instanceof String s)) {
            return false;
         } else {
            String var2 = s.trim().toLowerCase();
            return var2.equals("top_left") || var2.equals("top_right") || var2.equals("bottom_left") || var2.equals("bottom_right");
         }
      });
   public static final ModConfigSpec.IntValue PINNED_QUEST_HUD_X = BUILDER.comment("Pinned quest HUD horizontal position as a screen percentage from 0 to 10000.")
      .defineInRange("pinnedQuestHudX", 0, 0, 10000);
   public static final ModConfigSpec.IntValue PINNED_QUEST_HUD_Y = BUILDER.comment("Pinned quest HUD vertical position as a screen percentage from 0 to 10000.")
      .defineInRange("pinnedQuestHudY", 10000, 0, 10000);
   public static final ConfigValue<Boolean> HIDE_QUEST_BOOK_IN_INVENTORY = BUILDER.comment("If true, hides the quest book button in the inventory screen.")
      .define("hideQuestBookInInventory", false);
   public static final ConfigValue<String> QUEST_BOOK_INVENTORY_BUTTON_POSITION = BUILDER.comment(
         "Quest book button position in inventory: beside_recipe_book or above_offhand_slot"
      )
      .define("questBookInventoryButtonPosition", "beside_recipe_book", o -> {
         if (!(o instanceof String s)) {
            return false;
         } else {
            String var2 = s.trim().toLowerCase();
            return var2.equals("beside_recipe_book") || var2.equals("above_offhand_slot");
         }
      });
   public static final ModConfigSpec.IntValue QUEST_BOOK_INVENTORY_BUTTON_X = BUILDER.comment(
         "Custom quest book button X position relative to the inventory GUI."
      )
      .defineInRange("questBookInventoryButtonX", 125, -512, 512);
   public static final ModConfigSpec.IntValue QUEST_BOOK_INVENTORY_BUTTON_Y = BUILDER.comment(
         "Custom quest book button Y position relative to the inventory GUI."
      )
      .defineInRange("questBookInventoryButtonY", 61, -512, 512);
   public static final ModConfigSpec.IntValue QUEST_TOAST_X = BUILDER.comment("Quest toast horizontal position as a screen percentage from 0 to 10000.")
      .defineInRange("questToastX", 10000, 0, 10000);
   public static final ModConfigSpec.IntValue QUEST_TOAST_Y = BUILDER.comment("Quest toast vertical position as a screen percentage from 0 to 10000.")
      .defineInRange("questToastY", 1000, 0, 10000);
   public static final ConfigValue<String> QUEST_BOOK_SIDE = BUILDER.comment("Side of the inventory GUI for the questbook: left or right.")
      .define("questBookSide", "left", o -> o instanceof String s && (s.trim().equalsIgnoreCase("left") || s.trim().equalsIgnoreCase("right")));
   public static final ConfigValue<String> SLIDER_STYLE = BUILDER.comment("Settings scrollbar style: new or classic.")
      .define("sliderStyle", "new", o -> o instanceof String s && (s.trim().equalsIgnoreCase("new") || s.trim().equalsIgnoreCase("classic")));
   public static final ConfigValue<Boolean> CENTER_INVENTORY_WITH_QUEST_PANEL = BUILDER.comment(
         "If true, centers inventory and quest panel together when the quest panel is open."
      )
      .define("centerInventoryWithQuestPanel", true);
   public static final ConfigValue<Boolean> HIDE_CATEGORY_HEADER = BUILDER.comment("If true, hides the category header bar.")
      .define("hideCategoryHeader", false);
   public static final ConfigValue<String> FILTER_DISPLAY_MODE = BUILDER.comment("How quest filters are displayed: tabs, buttons, hidden.")
      .define("filterDisplayMode", "tabs", o -> {
         if (!(o instanceof String s)) {
            return false;
         } else {
            String var2 = s.trim().toLowerCase();
            return var2.equals("tabs") || var2.equals("buttons") || var2.equals("hidden");
         }
      });
   public static final ConfigValue<Boolean> DISABLE_CATEGORIES = BUILDER.comment("If true, disables category tabs and category-based filtering.")
      .define("disableCategories", false);
   public static final ConfigValue<Boolean> SHOW_ID_FIELD = BUILDER.comment("show the id field for elements in the editor, instead of auto generating")
      .define("showIdField", false);
   public static final ConfigValue<Boolean> ENABLE_BUILTIN_QUEST_PACK = BUILDER.comment("If false, disables the built-in Boundless quest pack.")
      .define("enableBuiltinQuestPack", true);
   public static final ConfigValue<Boolean> HIDE_QUEST_WIDGET_ICONS = BUILDER.comment("If true, hides icons in quest list widgets.")
      .define("hideQuestWidgetIcons", false);
   public static final DoubleValue QUEST_TEXT_SCALE = BUILDER.comment(
         "Scales quest list widget titles and quest detail description, task, and reward text. Range: 0.5 to 1.0."
      )
      .defineInRange("questTextScale", 1.0, 0.5, 1.0);
   public static final DoubleValue QUEST_ICON_SCALE = BUILDER.comment("Scales quest widget icons and quest detail panel icons. Range: 0.5 to 1.0.")
      .defineInRange("questIconScale", 1.0, 0.5, 1.0);
   public static final ConfigValue<Boolean> ENABLE_QUEST_SEARCH_BOX = BUILDER.comment("If true, shows the quest search box above the quest list.")
      .define("enableQuestSearchBox", false);
   public static final ConfigValue<Boolean> EXPAND_TREE_TOGGLE = BUILDER.comment("If true, shows the expand panel button on tree quest views.")
      .define("expandTreeToggle", true);
   public static final ConfigValue<Boolean> CUSTOM_BACKGROUNDS = BUILDER.comment("If true, renders custom category backgrounds in quest lists and trees.")
      .define("customBackgrounds", true);
   public static final ConfigValue<Boolean> ENABLE_BACKGROUND_THEMES = BUILDER.comment("If true, allows category background themes on this client.")
      .define("enableBackgroundThemes", true);
   public static final ConfigValue<Boolean> STICKY_SUBCATEGORY_HEADERS = BUILDER.comment(
         "If true, keeps the current sub-category header visible while scrolling quest lists."
      )
      .define("stickySubCategoryHeaders", true);
   public static final ConfigValue<Boolean> STICKY_DESCRIPTION_HEADERS = BUILDER.comment("If true, keeps the quest details header fixed above the description.")
      .define("stickyDescriptionHeaders", true);
   public static final ConfigValue<Boolean> ENABLE_DESCRIPTION_COLORS = BUILDER.comment(
         "If true, allows colored quest descriptions to render with Boundless color tokens."
      )
      .define("enableDescriptionColors", true);
   public static final ConfigValue<String> QUEST_WIDGET_TEXT_COLOR = BUILDER.comment("Hex color used for quest widget titles. Example: FFFFFF")
      .define("questWidgetTextColor", "FFFFFF", Config::isHexColor);
   public static final ConfigValue<String> DESCRIPTION_TEXT_COLOR = BUILDER.comment(
         "Hex color used for quest description text when no inline color token overrides it. Example: CFCFCF"
      )
      .define("descriptionTextColor", "CFCFCF", Config::isHexColor);
   public static final ConfigValue<String> HEADER_TEXT_COLOR = colorConfig("headerTextColor", "555555", "category and settings header text");
   public static final ConfigValue<String> SUBCATEGORY_TEXT_COLOR = colorConfig("subCategoryTextColor", "D0D0D0", "sub-category header text");
   public static final ConfigValue<String> READ_MORE_TEXT_COLOR = colorConfig("readMoreTextColor", "55AAFF", "read more and read less text");
   public static final ConfigValue<String> PINNED_QUEST_TEXT_COLOR = colorConfig("pinnedQuestTextColor", "FFFFFF", "pinned quest HUD text");
   public static final ConfigValue<String> QUEST_TOAST_TEXT_COLOR = colorConfig("toastTextColor", "555555", "quest toast text");
   public static final ConfigValue<String> DESCRIPTION_TITLE_COLOR = colorConfig("descriptionTitleColor", "FFFFFF", "quest description titles");
   public static final ConfigValue<String> REQUIRES_TEXT_COLOR = colorConfig("requiresTextColor", "FF9F0F", "requirement headings");
   public static final ConfigValue<String> SUBMIT_TEXT_COLOR = colorConfig("submitTextColor", "1D9633", "submit and input headings");
   public static final ConfigValue<String> COLLECT_TEXT_COLOR = colorConfig("collectTextColor", "1D9633", "collect headings");
   public static final ConfigValue<String> KILL_TEXT_COLOR = colorConfig("killTextColor", "FF5555", "kill headings");
   public static final ConfigValue<String> EFFECT_TEXT_COLOR = colorConfig("effectTextColor", "55FFFF", "effect headings");
   public static final ConfigValue<String> ACHIEVE_TEXT_COLOR = colorConfig("achieveTextColor", "55FFFF", "advancement headings");
   public static final ConfigValue<String> OBSERVE_TEXT_COLOR = colorConfig("observeTextColor", "B46CFF", "observation headings");
   public static final ConfigValue<String> BIOME_TEXT_COLOR = colorConfig("biomeTextColor", "55CC55", "biome headings");
   public static final ConfigValue<String> DIMENSION_TEXT_COLOR = colorConfig("dimensionTextColor", "FF5555", "dimension headings");
   public static final ConfigValue<String> REWARD_TEXT_COLOR = colorConfig("rewardTextColor", "A8FFA8", "reward headings and entries");
   public static final ConfigValue<String> COMPLETED_TEXT_COLOR = colorConfig("completedTextColor", "55FF55", "completed objective text");
   public static final ConfigValue<String> INCOMPLETE_TEXT_COLOR = colorConfig("incompleteTextColor", "FF5555", "incomplete and invalid objective text");
   public static final ConfigValue<String> UNLOCK_TEXT_COLOR = colorConfig("unlockTextColor", "FFD700", "category unlock text");
   public static final ConfigValue<String> COLOR_CODE_A = colorConfig("colorCodeA", "AAAAAA", "the /a text token");
   public static final ConfigValue<String> COLOR_CODE_B = colorConfig("colorCodeB", "55AAFF", "the /b text token");
   public static final ConfigValue<String> COLOR_CODE_G = colorConfig("colorCodeG", "55FF55", "the /g text token");
   public static final ConfigValue<String> COLOR_CODE_O = colorConfig("colorCodeO", "FFAA00", "the /o text token");
   public static final ConfigValue<String> COLOR_CODE_P = colorConfig("colorCodeP", "AA00AA", "the /p text token");
   public static final ConfigValue<String> COLOR_CODE_R = colorConfig("colorCodeR", "FF5555", "the /r text token");
   public static final ConfigValue<String> COLOR_CODE_W = colorConfig("colorCodeW", "55FFFF", "the /w text token");
   public static final ConfigValue<String> COLOR_CODE_Y = colorConfig("colorCodeY", "FFFF55", "the /y text token");
   public static final ConfigValue<Boolean> ENABLE_DESCRIPTION_READ_MORE = BUILDER.comment(
         "If true, long quest descriptions collapse behind a read-more toggle."
      )
      .define("enableDescriptionReadMore", true);
   public static final ConfigValue<Boolean> ENABLE_DESCRIPTION_TEXT_WRAPPING = BUILDER.comment(
         "If true, quest descriptions wrap to fit the detail panel width."
      )
      .define("enableDescriptionTextWrapping", true);
   public static final ConfigValue<String> DESCRIPTION_TEXT_ALIGNMENT = BUILDER.comment("Quest description text alignment: left, center, right, adjust.")
      .define("descriptionTextAlignment", "left", o -> {
         if (!(o instanceof String s)) {
            return false;
         } else {
            String var2 = s.trim().toLowerCase();
            return var2.equals("left") || var2.equals("center") || var2.equals("right") || var2.equals("adjust");
         }
      });
   public static final ConfigValue<Boolean> ENABLE_QUEST_TOASTS = BUILDER.comment("If true, shows quest unlocked toasts.").define("enableQuestToasts", true);
   public static final ConfigValue<Boolean> DISABLE_QUEST_PINNING = BUILDER.comment("If true, quest pinning and pinned HUD are disabled.")
      .define("disableQuestPinning", false);
   public static final ConfigValue<Boolean> AUTO_CLAIM_QUEST_REWARDS = BUILDER.comment(
         "If true, quest rewards are automatically claimed when a quest becomes complete."
      )
      .define("autoClaimQuestRewards", false);
   public static final ConfigValue<Boolean> ENABLE_QUEST_REJECTING = BUILDER.comment("If true, optional quests can be rejected from the quest book.")
      .define("enableQuestRejecting", true);
   public static final ConfigValue<Boolean> ENABLE_QUEST_SCROLLS = BUILDER.comment("If true, quest completion scrolls can be created and used.")
      .define("enableQuestScrolls", true);
   public static final ConfigValue<Boolean> QUICK_EDIT = BUILDER.comment("If true, operators can open a quest directly in the editor from its quest-book page.")
      .define("quickEdit", false);
   public static final ConfigValue<Boolean> MULTI_LANGUAGE_QUESTS = BUILDER.comment(
         "If true, quest titles and descriptions use the translation matching the client's language when available."
      )
      .define("multiLanguageQuests", true);
   public static final ConfigValue<String> PREFERRED_LANGUAGE = BUILDER.comment(
         "Preferred quest translation language. Use client to follow the client's selected language."
      )
      .define("preferredLanguage", "client", Config::isPreferredLanguage);
   public static final ConfigValue<String> QUEST_PACK_BACKUP_INTERVAL = BUILDER.comment("Automatic questpack backup interval: 1m, 5m, 10m, 30m, off.")
      .define("questPackBackupInterval", "5m", Config::isQuestPackBackupInterval);
   public static final ConfigValue<Boolean> DISABLE_QUEST_BOOK = BUILDER.comment("If true, quest book opening is disabled.").define("disableQuestBook", false);
   public static final ConfigValue<Boolean> SPAWN_WITH_QUEST_BOOK = BUILDER.comment("If true, players spawn with the quest book.")
      .define("spawnWithQuestBook", false);
   public static final ConfigValue<Boolean> DEV_MODE = BUILDER.comment("Enables Boundless development performance diagnostics. Keep false during normal play.")
      .define("devMode", false);
   public static final ConfigValue<Boolean> DEBUG_QUEST_LOADING = BUILDER.comment(
         "Logs questpack discovery, parsing, reload, and evaluation timings while devMode is enabled."
      )
      .define("debugQuestLoading", false);
   public static final ConfigValue<Boolean> DEBUG_UI_PERFORMANCE = BUILDER.comment("Logs slow quest book and editor UI frames while devMode is enabled.")
      .define("debugUiPerformance", false);
   public static final ConfigValue<Boolean> DEBUG_NETWORK_TRANSFERS = BUILDER.comment(
         "Logs questpack upload, download, and synchronization diagnostics while devMode is enabled."
      )
      .define("debugNetworkTransfers", false);
   public static final ModConfigSpec SPEC = BUILDER.build();

   public static Path boundlessConfigRoot() {
      return FMLPaths.GAMEDIR.get().resolve("config").resolve("boundless").normalize();
   }

   public static Path questPacksRoot() {
      return boundlessConfigRoot().resolve("questpacks").normalize();
   }

   public static Path questPackBackupsRoot() {
      return boundlessConfigRoot().resolve("backups").resolve("questpacks").normalize();
   }

   public static int questPackBackupLimit() {
      return 5;
   }

   public static long questPackBackupIntervalMillis() {
      return switch (((String)QUEST_PACK_BACKUP_INTERVAL.get()).trim().toLowerCase(Locale.ROOT)) {
         case "1m" -> 60000L;
         case "5m" -> 300000L;
         case "10m" -> 600000L;
         case "30m" -> 1800000L;
         default -> 0L;
      };
   }

   public static boolean devMode() {
      return (Boolean)DEV_MODE.get();
   }

   public static boolean debugQuestLoading() {
      return (Boolean)DEBUG_QUEST_LOADING.get();
   }

   public static boolean debugUiPerformance() {
      return (Boolean)DEBUG_UI_PERFORMANCE.get();
   }

   public static boolean debugNetworkTransfers() {
      return (Boolean)DEBUG_NETWORK_TRANSFERS.get();
   }

   public static boolean multiLanguageQuests() {
      try {
         return Boolean.TRUE.equals(MULTI_LANGUAGE_QUESTS.get());
      } catch (RuntimeException ignored) {
         return true;
      }
   }

   public static String preferredLanguage() {
      try {
         String value = (String)PREFERRED_LANGUAGE.get();
         return value != null && !value.isBlank() ? value.trim().toLowerCase(Locale.ROOT).replace('-', '_') : "client";
      } catch (RuntimeException ignored) {
         return "client";
      }
   }

   private static boolean isPreferredLanguage(Object value) {
      if (!(value instanceof String language)) {
         return false;
      } else {
         String normalized = language.trim().toLowerCase(Locale.ROOT).replace('-', '_');
         return "client".equals(normalized) || normalized.matches("[a-z]{2,3}(_[a-z0-9]{2,8})*");
      }
   }

   public static List<? extends String> disabledCategories() {
      return (List<? extends String>)DISABLED_CATEGORIES.get();
   }

   public static boolean isCategoryDisabled(String categoryId) {
      if (categoryId != null && !categoryId.isBlank()) {
         for (String disabled : disabledCategories()) {
            if (disabled != null && disabled.trim().equalsIgnoreCase(categoryId.trim())) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static List<? extends String> appliedQuestPacks() {
      return (List<? extends String>)APPLIED_QUEST_PACKS.get();
   }

   public static List<? extends String> disabledQuestPacks() {
      return (List<? extends String>)DISABLED_QUEST_PACKS.get();
   }

   public static boolean isQuestPackApplied(String id, boolean defaultEnabled) {
      String normalized = normalizeQuestPackId(id);
      if (normalized.isBlank()) {
         return false;
      } else if (containsNormalized((List<? extends String>)DISABLED_QUEST_PACKS.get(), normalized)) {
         return false;
      } else {
         return containsNormalized((List<? extends String>)APPLIED_QUEST_PACKS.get(), normalized) ? true : defaultEnabled;
      }
   }

   public static void setQuestPackApplied(String id, boolean enabled) {
      setQuestPackAppliedValue(id, enabled);
      saveLater();
   }

   public static void saveLater() {
      long generation = CONFIG_SAVE_GENERATION.incrementAndGet();
      CONFIG_WRITER.schedule(() -> {
         if (generation == CONFIG_SAVE_GENERATION.get()) {
            try {
               SPEC.save();
            } catch (Throwable error) {
               BoundlessMod.LOGGER.error("could not save boundless config", error);
            }
         }
      }, 250L, TimeUnit.MILLISECONDS);
   }

   public static void setSyncedQuestPackApplied(String id, boolean enabled) {
      setQuestPackAppliedValue(id, enabled);
   }

   private static void setQuestPackAppliedValue(String id, boolean enabled) {
      String normalized = normalizeQuestPackId(id);
      if (!normalized.isBlank()) {
         List<String> applied = normalizedCopy((List<? extends String>)APPLIED_QUEST_PACKS.get());
         List<String> disabled = normalizedCopy((List<? extends String>)DISABLED_QUEST_PACKS.get());
         applied.remove(normalized);
         disabled.remove(normalized);
         if (enabled) {
            applied.add(normalized);
         } else {
            disabled.add(normalized);
         }

         APPLIED_QUEST_PACKS.set(applied);
         DISABLED_QUEST_PACKS.set(disabled);
      }
   }

   public static void applySyncedFromServer(
      List<String> disabledCategories,
      List<String> appliedQuestPacks,
      List<String> disabledQuestPacks,
      String pinnedQuestHudPosition,
      boolean hideQuestBookInInventory,
      String questBookInventoryButtonPosition,
      boolean centerInventoryWithQuestPanel,
      boolean hideCategoryHeader,
      String filterDisplayMode,
      boolean disableCategories,
      boolean enableBuiltinQuestPack,
      boolean hideQuestWidgetIcons,
      double questTextScale,
      double questIconScale,
      boolean enableQuestSearchBox,
      boolean customBackgrounds,
      boolean enableDescriptionColors,
      String questWidgetTextColor,
      String descriptionTextColor,
      boolean enableDescriptionReadMore,
      boolean enableDescriptionTextWrapping,
      String descriptionTextAlignment,
      boolean enableQuestToasts,
      boolean disableQuestPinning,
      boolean autoClaimQuestRewards,
      boolean enableQuestRejecting,
      boolean enableQuestScrolls,
      boolean disableQuestBook,
      boolean spawnWithQuestBook
   ) {
      DISABLED_CATEGORIES.set(disabledCategories == null ? List.of() : List.copyOf(disabledCategories));
      APPLIED_QUEST_PACKS.set(appliedQuestPacks == null ? List.of() : normalizedCopy(appliedQuestPacks));
      DISABLED_QUEST_PACKS.set(disabledQuestPacks == null ? List.of() : normalizedCopy(disabledQuestPacks));
      DISABLE_CATEGORIES.set(disableCategories);
      ENABLE_BUILTIN_QUEST_PACK.set(enableBuiltinQuestPack);
      CUSTOM_BACKGROUNDS.set(customBackgrounds);
      DISABLE_QUEST_PINNING.set(disableQuestPinning);
      AUTO_CLAIM_QUEST_REWARDS.set(autoClaimQuestRewards);
      ENABLE_QUEST_REJECTING.set(enableQuestRejecting);
      ENABLE_QUEST_SCROLLS.set(enableQuestScrolls);
      DISABLE_QUEST_BOOK.set(disableQuestBook);
      SPAWN_WITH_QUEST_BOOK.set(spawnWithQuestBook);
   }

   private static boolean containsNormalized(List<? extends String> values, String id) {
      if (values != null && id != null && !id.isBlank()) {
         for (String value : values) {
            if (id.equals(normalizeQuestPackId(value))) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static List<String> normalizedCopy(List<? extends String> values) {
      LinkedHashSet<String> out = new LinkedHashSet<>();
      if (values != null) {
         for (String value : values) {
            String normalized = normalizeQuestPackId(value);
            if (!normalized.isBlank()) {
               out.add(normalized);
            }
         }
      }

      return new ArrayList<>(out);
   }

   private static String normalizeQuestPackId(String id) {
      return id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
   }

   private static boolean isQuestPackBackupInterval(Object value) {
      if (value instanceof String interval) {
         return switch (interval.trim().toLowerCase(Locale.ROOT)) {
            case "1m", "5m", "10m", "30m", "off" -> true;
            default -> false;
         };
      } else {
         return false;
      }
   }

   public static String pinnedQuestHudPosition() {
      String s = (String)PINNED_QUEST_HUD_POSITION.get();
      if (s == null) {
         return "bottom_left";
      }

      s = s.trim().toLowerCase();
      return s.isBlank() ? "bottom_left" : s;
   }

   public static boolean spawnWithQuestBook() {
      return (Boolean)SPAWN_WITH_QUEST_BOOK.get();
   }

   public static boolean hideQuestBookInInventory() {
      return (Boolean)HIDE_QUEST_BOOK_IN_INVENTORY.get();
   }

   public static String questBookInventoryButtonPosition() {
      String s = (String)QUEST_BOOK_INVENTORY_BUTTON_POSITION.get();
      if (s == null) {
         return "beside_recipe_book";
      }

      s = s.trim().toLowerCase();
      return !s.equals("beside_recipe_book") && !s.equals("above_offhand_slot") ? "beside_recipe_book" : s;
   }

   public static String sliderStyle() {
      Object value = SLIDER_STYLE.get();
      if (value instanceof String s && "classic".equalsIgnoreCase(s.trim())) {
         return "classic";
      }

      return "new";
   }

   public static int questBookInventoryButtonX() {
      return QUEST_BOOK_INVENTORY_BUTTON_X.get();
   }

   public static int questBookInventoryButtonY() {
      return QUEST_BOOK_INVENTORY_BUTTON_Y.get();
   }

   public static boolean questBookOnRight() {
      Object value = QUEST_BOOK_SIDE.get();
      return value instanceof String s && "right".equalsIgnoreCase(s.trim());
   }

   public static boolean centerInventoryWithQuestPanel() {
      return (Boolean)CENTER_INVENTORY_WITH_QUEST_PANEL.get();
   }

   public static boolean hideCategoryHeader() {
      return (Boolean)HIDE_CATEGORY_HEADER.get();
   }

   public static String filterDisplayMode() {
      String s = (String)FILTER_DISPLAY_MODE.get();
      if (s == null) {
         return "tabs";
      }

      s = s.trim().toLowerCase();
      return !s.equals("tabs") && !s.equals("buttons") && !s.equals("hidden") ? "tabs" : s;
   }

   public static boolean displayFiltersAsTabs() {
      return "tabs".equals(filterDisplayMode());
   }

   public static boolean displayFiltersAsButtons() {
      return "buttons".equals(filterDisplayMode());
   }

   public static boolean hideFilters() {
      return "hidden".equals(filterDisplayMode());
   }

   public static boolean disableCategories() {
      return (Boolean)DISABLE_CATEGORIES.get();
   }

   public static boolean hideQuestWidgetIcons() {
      return (Boolean)HIDE_QUEST_WIDGET_ICONS.get();
   }

   public static float questTextScale() {
      Double value = (Double)QUEST_TEXT_SCALE.get();
      return value == null ? 1.0F : (float)Math.max(0.5, Math.min(1.0, value));
   }

   public static float questIconScale() {
      Double value = (Double)QUEST_ICON_SCALE.get();
      return value == null ? 1.0F : (float)Math.max(0.5, Math.min(1.0, value));
   }

   public static Path questMediaRoot() {
      return boundlessConfigRoot().resolve("media").normalize();
   }

   public static Path emojiRoot() {
      return boundlessConfigRoot().resolve("emoji").normalize();
   }

   public static boolean enableBuiltinQuestPack() {
      return (Boolean)ENABLE_BUILTIN_QUEST_PACK.get();
   }

   public static boolean showIdField() {
      return (Boolean)SHOW_ID_FIELD.get();
   }

   public static boolean enableQuestSearchBox() {
      return (Boolean)ENABLE_QUEST_SEARCH_BOX.get();
   }

   public static boolean expandTreeToggle() {
      return (Boolean)EXPAND_TREE_TOGGLE.get();
   }

   public static boolean customBackgrounds() {
      return (Boolean)CUSTOM_BACKGROUNDS.get();
   }

   public static boolean enableBackgroundThemes() {
      return (Boolean)ENABLE_BACKGROUND_THEMES.get();
   }

   public static boolean enableDescriptionColors() {
      return (Boolean)ENABLE_DESCRIPTION_COLORS.get();
   }

   public static boolean stickySubCategoryHeaders() {
      return (Boolean)STICKY_SUBCATEGORY_HEADERS.get();
   }

   public static boolean stickyDescriptionHeaders() {
      return (Boolean)STICKY_DESCRIPTION_HEADERS.get();
   }

   public static int questWidgetTextColor() {
      return parseHexColor((String)QUEST_WIDGET_TEXT_COLOR.get(), 16777215);
   }

   public static int headerTextColor() {
      return parseHexColor((String)HEADER_TEXT_COLOR.get(), 5592405);
   }

   public static int subCategoryTextColor() {
      return parseHexColor((String)SUBCATEGORY_TEXT_COLOR.get(), 13684944);
   }

   public static int readMoreTextColor() {
      return parseHexColor((String)READ_MORE_TEXT_COLOR.get(), 5614335);
   }

   public static int pinnedQuestTextColor() {
      return parseHexColor((String)PINNED_QUEST_TEXT_COLOR.get(), 16777215);
   }

   public static int questToastTextColor() {
      return parseHexColor((String)QUEST_TOAST_TEXT_COLOR.get(), 5592405);
   }

   public static int pinnedQuestHudX() {
      return PINNED_QUEST_HUD_X.get();
   }

   public static int pinnedQuestHudY() {
      return PINNED_QUEST_HUD_Y.get();
   }

   public static int questToastX() {
      return QUEST_TOAST_X.get();
   }

   public static int questToastY() {
      return QUEST_TOAST_Y.get();
   }

   public static int colorCode(char code, int fallback) {
      ConfigValue<String> value = switch (Character.toLowerCase(code)) {
         case 'a' -> COLOR_CODE_A;
         case 'b' -> COLOR_CODE_B;
         case 'g' -> COLOR_CODE_G;
         case 'o' -> COLOR_CODE_O;
         case 'p' -> COLOR_CODE_P;
         case 'r' -> COLOR_CODE_R;
         case 'w' -> COLOR_CODE_W;
         case 'y' -> COLOR_CODE_Y;
         default -> null;
      };
      return value == null ? fallback : parseHexColor(value.get(), fallback);
   }

   public static int descriptionTextColor() {
      return parseHexColor((String)DESCRIPTION_TEXT_COLOR.get(), 13619151);
   }

   public static int descriptionTitleColor() {
      return parseHexColor((String)DESCRIPTION_TITLE_COLOR.get(), 16777215);
   }

   public static int requiresTextColor() {
      return parseHexColor((String)REQUIRES_TEXT_COLOR.get(), 16752399);
   }

   public static int submitTextColor() {
      return parseHexColor((String)SUBMIT_TEXT_COLOR.get(), 1938995);
   }

   public static int collectTextColor() {
      return parseHexColor((String)COLLECT_TEXT_COLOR.get(), 1938995);
   }

   public static int killTextColor() {
      return parseHexColor((String)KILL_TEXT_COLOR.get(), 16733525);
   }

   public static int effectTextColor() {
      return parseHexColor((String)EFFECT_TEXT_COLOR.get(), 5636095);
   }

   public static int achieveTextColor() {
      return parseHexColor((String)ACHIEVE_TEXT_COLOR.get(), 5636095);
   }

   public static int observeTextColor() {
      return parseHexColor((String)OBSERVE_TEXT_COLOR.get(), 11824383);
   }

   public static int biomeTextColor() {
      return parseHexColor((String)BIOME_TEXT_COLOR.get(), 5622869);
   }

   public static int dimensionTextColor() {
      return parseHexColor((String)DIMENSION_TEXT_COLOR.get(), 16733525);
   }

   public static int rewardTextColor() {
      return parseHexColor((String)REWARD_TEXT_COLOR.get(), 11075496);
   }

   public static int completedTextColor() {
      return parseHexColor((String)COMPLETED_TEXT_COLOR.get(), 5635925);
   }

   public static int incompleteTextColor() {
      return parseHexColor((String)INCOMPLETE_TEXT_COLOR.get(), 16733525);
   }

   public static int unlockTextColor() {
      return parseHexColor((String)UNLOCK_TEXT_COLOR.get(), 16766720);
   }

   public static boolean enableDescriptionReadMore() {
      return (Boolean)ENABLE_DESCRIPTION_READ_MORE.get();
   }

   public static boolean enableDescriptionTextWrapping() {
      return (Boolean)ENABLE_DESCRIPTION_TEXT_WRAPPING.get();
   }

   public static String descriptionTextAlignment() {
      String s = (String)DESCRIPTION_TEXT_ALIGNMENT.get();
      if (s == null) {
         return "left";
      }

      s = s.trim().toLowerCase();
      return !s.equals("left") && !s.equals("center") && !s.equals("right") && !s.equals("adjust") ? "left" : s;
   }

   public static boolean enableQuestToasts() {
      return (Boolean)ENABLE_QUEST_TOASTS.get();
   }

   public static boolean disableQuestPinning() {
      return (Boolean)DISABLE_QUEST_PINNING.get();
   }

   public static boolean autoClaimQuestRewards() {
      return (Boolean)AUTO_CLAIM_QUEST_REWARDS.get();
   }

   public static boolean enableQuestRejecting() {
      return (Boolean)ENABLE_QUEST_REJECTING.get();
   }

   public static boolean enableQuestScrolls() {
      return (Boolean)ENABLE_QUEST_SCROLLS.get();
   }

   public static boolean quickEdit() {
      return (Boolean)QUICK_EDIT.get();
   }

   public static boolean disableQuestBook() {
      return (Boolean)DISABLE_QUEST_BOOK.get();
   }

   public static boolean hideQuestBookToggle() {
      return hideQuestBookInInventory();
   }

   @SubscribeEvent
   public static void onLoad(Loading e) {
      if (e.getConfig().getSpec() == SPEC) {
         BoundlessMod.LOGGER
            .info(
               "[Boundless] Config loaded: categories={}, pos={}, hideInvBtn={}, invBtnPos={}, centerInv={}, hideHeader={}, filterMode={}, disableCategories={}, builtinPack={}, hideWidgetIcons={}, textScale={}, iconScale={}, searchBox={}, descColors={}, widgetTextColor=#{}, descriptionTextColor=#{}, descReadMore={}, descWrap={}, descAlign={}, questToasts={}, disablePinning={}, autoClaim={}, questScrolls={}, disableBook={}, spawnBook={}",
               new Object[]{
                  disabledCategories(),
                  pinnedQuestHudPosition(),
                  hideQuestBookInInventory(),
                  questBookInventoryButtonPosition(),
                  centerInventoryWithQuestPanel(),
                  hideCategoryHeader(),
                  filterDisplayMode(),
                  disableCategories(),
                  enableBuiltinQuestPack(),
                  hideQuestWidgetIcons(),
                  questTextScale(),
                  questIconScale(),
                  enableQuestSearchBox(),
                  enableDescriptionColors(),
                  normalizeHexColor((String)QUEST_WIDGET_TEXT_COLOR.get(), "FFFFFF"),
                  normalizeHexColor((String)DESCRIPTION_TEXT_COLOR.get(), "CFCFCF"),
                  enableDescriptionReadMore(),
                  enableDescriptionTextWrapping(),
                  descriptionTextAlignment(),
                  enableQuestToasts(),
                  disableQuestPinning(),
                  autoClaimQuestRewards(),
                  enableQuestScrolls(),
                  disableQuestBook(),
                  spawnWithQuestBook()
               }
            );
      }
   }

   @SubscribeEvent
   public static void onReload(Reloading e) {
      if (e.getConfig().getSpec() == SPEC) {
         BoundlessMod.LOGGER
            .info(
               "[Boundless] Config reloaded: categories={}, pos={}, hideInvBtn={}, invBtnPos={}, centerInv={}, hideHeader={}, filterMode={}, disableCategories={}, builtinPack={}, hideWidgetIcons={}, textScale={}, iconScale={}, searchBox={}, descColors={}, widgetTextColor=#{}, descriptionTextColor=#{}, descReadMore={}, descWrap={}, descAlign={}, questToasts={}, disablePinning={}, autoClaim={}, questScrolls={}, disableBook={}, spawnBook={}",
               new Object[]{
                  disabledCategories(),
                  pinnedQuestHudPosition(),
                  hideQuestBookInInventory(),
                  questBookInventoryButtonPosition(),
                  centerInventoryWithQuestPanel(),
                  hideCategoryHeader(),
                  filterDisplayMode(),
                  disableCategories(),
                  enableBuiltinQuestPack(),
                  hideQuestWidgetIcons(),
                  questTextScale(),
                  questIconScale(),
                  enableQuestSearchBox(),
                  enableDescriptionColors(),
                  normalizeHexColor((String)QUEST_WIDGET_TEXT_COLOR.get(), "FFFFFF"),
                  normalizeHexColor((String)DESCRIPTION_TEXT_COLOR.get(), "CFCFCF"),
                  enableDescriptionReadMore(),
                  enableDescriptionTextWrapping(),
                  descriptionTextAlignment(),
                  enableQuestToasts(),
                  disableQuestPinning(),
                  autoClaimQuestRewards(),
                  enableQuestScrolls(),
                  disableQuestBook(),
                  spawnWithQuestBook()
               }
            );
      }
   }

   private static boolean isHexColor(Object raw) {
      if (raw instanceof String s) {
         String value = s.trim();
         if (value.startsWith("#")) {
            value = value.substring(1);
         }

         return value.matches("(?i)[0-9a-f]{6}");
      } else {
         return false;
      }
   }

   private static ConfigValue<String> colorConfig(String key, String defaultColor, String usage) {
      return BUILDER.comment("Hex color used for " + usage + ". Example: " + defaultColor).define(key, defaultColor, Config::isHexColor);
   }

   private static String normalizeHexColor(String raw, String fallback) {
      String value = raw == null ? "" : raw.trim();
      if (value.startsWith("#")) {
         value = value.substring(1);
      }

      value = value.toUpperCase(Locale.ROOT);
      return value.matches("[0-9A-F]{6}") ? value : fallback;
   }

   private static int parseHexColor(String raw, int fallback) {
      try {
         return Integer.parseInt(normalizeHexColor(raw, String.format(Locale.ROOT, "%06X", fallback)), 16);
      } catch (Exception ignored) {
         return fallback;
      }
   }

   static {
      BUILDER.push("UI");
      BUILDER.pop();
      BUILDER.push("Functionality");
      BUILDER.pop();
      BUILDER.push("Gameplay");
      BUILDER.pop();
      BUILDER.push("Development");
      BUILDER.pop();
   }
}
