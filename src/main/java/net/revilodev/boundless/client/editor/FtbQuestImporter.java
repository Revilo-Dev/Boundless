package net.revilodev.boundless.client.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.revilodev.boundless.quest.QuestPackStorage;

public final class FtbQuestImporter {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final int POSITION_SCALE = 48;
   private static final int DEFAULT_OPACITY_PERCENT = 45;
   private static final Pattern RESOURCE_ID = Pattern.compile("#?[a-z0-9_.-]+:[a-z0-9_./-]+");
   private static final Pattern FILTER_ITEM = Pattern.compile("(?:item|item_tag)\\((#?[a-z0-9_.-]+:[a-z0-9_./-]+)\\)", 2);
   private static final Pattern FORMAT_CODE = Pattern.compile("&([0-9a-fk-or])", 2);
   private static final Pattern IMAGE_MARKUP = Pattern.compile("\\{image:([^ }]+)[^}]*}", 2);

   private FtbQuestImporter() {
   }

   public static FtbQuestImporter.ImportResult importPack(Path selectedPath, Path packsRoot, String requestedName) throws IOException {
      Path sourceRoot = resolveQuestRoot(selectedPath);
      Path normalizedPacksRoot = packsRoot.toAbsolutePath().normalize();
      String packName = QuestEditorNaming.cleanPackName(requestedName);
      if (QuestEditorPackFiles.hasPackNameContent(packName) && !QuestEditorPackFiles.isInvalidPackFolderName(packName)) {
         String namespace = QuestEditorPackFiles.namespaceFromPackName(packName);
         Path target = normalizedPacksRoot.resolve(packName).normalize();
         Path staging = normalizedPacksRoot.resolve("." + packName + ".ftb-import.tmp").normalize();
         if (!target.startsWith(normalizedPacksRoot) || !staging.startsWith(normalizedPacksRoot)) {
            throw new IOException("Invalid import destination");
         }

         if (Files.exists(target)) {
            throw new IOException("Pack already exists: " + packName);
         }

         Files.createDirectories(normalizedPacksRoot);
         deleteStagingDirectory(staging, normalizedPacksRoot);
         FtbQuestImporter.ImportContext context = new FtbQuestImporter.ImportContext(sourceRoot, packName, namespace, staging);

         try {
            context.read();
            context.write();
            moveStaging(staging, target);
         } catch (Exception exception) {
            deleteStagingDirectory(staging, normalizedPacksRoot);
            if (exception instanceof IOException ioException) {
               throw ioException;
            }

            throw new IOException("FTB Quests import failed: " + exception.getMessage(), exception);
         }

         QuestEditorModels.QuestPack pack = new QuestEditorModels.QuestPack(packName, namespace, target, false, true);
         Path report = target.resolve("ftb-import-report.txt");
         QuestEditorModels.QuestListIndex questIndex = QuestEditorQuestOrdering.buildQuestListIndex(pack);
         return new FtbQuestImporter.ImportResult(
            pack,
            context.chapters.size(),
            context.questCount,
            context.taskCount,
            context.rewardCount,
            context.unsupportedEntries,
            report,
            List.copyOf(context.warnings),
            questIndex
         );
      } else {
         throw new IOException("Enter a valid pack name before importing");
      }
   }

   static Path resolveQuestRoot(Path selectedPath) throws IOException {
      if (selectedPath == null) {
         throw new IOException("No FTB Quests folder selected");
      }

      Path selected = selectedPath.toAbsolutePath().normalize();
      if (Files.isRegularFile(selected)) {
         selected = selected.getParent();
      }

      if (selected != null && Files.isDirectory(selected)) {
         for (Path candidate : List.of(
            selected,
            selected.resolve("quests"),
            selected.resolve("ftbquests").resolve("quests"),
            selected.resolve("config").resolve("ftbquests").resolve("quests"),
            selected.getFileName() != null && selected.getFileName().toString().equalsIgnoreCase("chapters") ? selected.getParent() : selected
         )) {
            if (hasChapterFiles(candidate)) {
               return candidate.toAbsolutePath().normalize();
            }
         }

         try (Stream<Path> paths = Files.find(
               selected,
               6,
               (path, attributes) -> attributes.isDirectory()
                  && path.getFileName() != null
                  && path.getFileName().toString().equalsIgnoreCase("chapters")
                  && hasChapterFiles(path.getParent())
            )) {
            return paths.map(Path::getParent)
               .findFirst()
               .orElseThrow(() -> new IOException("No FTB Quests chapters were found. Select config/ftbquests/quests."));
         }
      } else {
         throw new IOException("Selected folder does not exist");
      }
   }

   private static boolean hasChapterFiles(Path root) {
      if (root != null && Files.isDirectory(root.resolve("chapters"))) {
         try (Stream<Path> files = Files.list(root.resolve("chapters"))) {
            return files.anyMatch(FtbQuestImporter::isQuestDataFile);
         } catch (IOException ignored) {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean isQuestDataFile(Path path) {
      if (path != null && Files.isRegularFile(path)) {
         String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
         return name.endsWith(".snbt") || name.endsWith(".json5") || name.endsWith(".json");
      } else {
         return false;
      }
   }

   private static void moveStaging(Path staging, Path target) throws IOException {
      try {
         Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
      } catch (AtomicMoveNotSupportedException ignored) {
         Files.move(staging, target);
      }
   }

   private static void deleteStagingDirectory(Path staging, Path packsRoot) throws IOException {
      if (Files.exists(staging)) {
         Path normalized = staging.toAbsolutePath().normalize();
         if (normalized.startsWith(packsRoot) && normalized.getFileName().toString().endsWith(".ftb-import.tmp")) {
            try (Stream<Path> walk = Files.walk(normalized)) {
               for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                  Files.deleteIfExists(path);
               }
            }
         } else {
            throw new IOException("Refusing to remove unsafe staging path");
         }
      }
   }

   private static CompoundTag readCompound(Path file) throws IOException {
      String source = Files.readString(file, StandardCharsets.UTF_8);

      try {
         return FtbSnbtParser.parse(source);
      } catch (IllegalArgumentException exception) {
         throw new IOException("Invalid quest data in " + file.getFileName() + ": " + exception.getMessage(), exception);
      }
   }

   private static Path firstExisting(Path... paths) {
      for (Path path : paths) {
         if (Files.isRegularFile(path)) {
            return path;
         }
      }

      return null;
   }

   private static List<CompoundTag> compoundList(CompoundTag parent, String key) {
      if (parent == null) {
         return List.of();
      }

      ListTag list = parent.getListOrEmpty(key);
      List<CompoundTag> out = new ArrayList<>(list.size());

      for (Tag value : list) {
         if (value instanceof CompoundTag compound) {
            out.add(compound);
         }
      }

      return out;
   }

   private static List<String> stringList(CompoundTag parent, String key) {
      if (parent == null) {
         return List.of();
      }

      ListTag list = parent.getListOrEmpty(key);
      List<String> out = new ArrayList<>(list.size());

      for (Tag value : list) {
         out.add(normalizedFtbId(value.asString().orElse("")));
      }

      return out;
   }

   private static List<String> textLines(Tag tag) {
      if (tag instanceof StringTag stringTag) {
         return List.of(stringTag.value());
      } else if (tag instanceof ListTag list) {
         List<String> lines = new ArrayList<>();

         for (Tag value : list) {
            if (value instanceof StringTag stringTag) {
               lines.add(stringTag.value());
            } else {
               String component = flattenTextTag(value);
               if (!component.isBlank()) {
                  lines.add(component);
               }
            }
         }

         return lines;
      } else {
         String component = flattenTextTag(tag);
         return !component.isBlank() ? List.of(component) : List.of();
      }
   }

   private static List<String> firstTextLines(CompoundTag tag, String... keys) {
      for (String key : keys) {
         List<String> lines = textLines(tag.get(key));
         if (!lines.isEmpty()) {
            return lines;
         }
      }

      return List.of();
   }

   private static String flattenTextTag(Tag tag) {
      if (tag instanceof StringTag stringTag) {
         return stringTag.value();
      } else if (!(tag instanceof ListTag list)) {
         if (tag instanceof CompoundTag compound) {
            StringBuilder var7 = new StringBuilder();
            if (compound.contains("text")) {
               var7.append(tagValue(compound.get("text")));
            } else if (compound.contains("translate")) {
               var7.append(tagValue(compound.get("translate")));
            }

            if (compound.contains("with")) {
               var7.append(flattenTextTag(compound.get("with")));
            }

            if (compound.contains("extra")) {
               var7.append(flattenTextTag(compound.get("extra")));
            }

            return var7.toString();
         } else {
            return "";
         }
      } else {
         StringBuilder out = new StringBuilder();

         for (Tag child : list) {
            out.append(flattenTextTag(child));
         }

         return out.toString();
      }
   }

   private static String stringValue(CompoundTag tag, String key) {
      if (tag != null && tag.contains(key)) {
         Tag value = tag.get(key);
         return value == null ? "" : tagValue(value);
      } else {
         return "";
      }
   }

   private static String tagValue(Tag tag) {
      if (tag == null) {
         return "";
      } else if (tag instanceof StringTag stringTag) {
         return stringTag.value();
      } else {
         return tag instanceof NumericTag numericTag ? numericTag.toString() : tag.asString().orElse("");
      }
   }

   private static int positiveInt(CompoundTag tag, String key, int fallback) {
      if (tag != null && tag.contains(key)) {
         long value = tag.getLongOr(key, 0L);
         return (int)Math.max(1L, Math.min(2147483647L, value));
      } else {
         return Math.max(1, fallback);
      }
   }

   private static boolean booleanValue(CompoundTag tag, String key, boolean fallback) {
      if (tag != null && tag.contains(key)) {
         Tag value = tag.get(key);
         if (value instanceof NumericTag numeric) {
            return numeric.byteValue() != 0;
         } else {
            String text = tagValue(value).trim().toLowerCase(Locale.ROOT);
            if (text.equals("true") || text.equals("enabled") || text.equals("yes")) {
               return true;
            } else {
               return !text.equals("false") && !text.equals("disabled") && !text.equals("no") ? fallback : false;
            }
         }
      } else {
         return fallback;
      }
   }

   private static String normalizedFtbId(String value) {
      if (value == null) {
         return "";
      }

      String normalized = value.trim();
      if (normalized.matches("[-+]?\\d+[lL]")) {
         normalized = normalized.substring(0, normalized.length() - 1);
      }

      return normalized.toUpperCase(Locale.ROOT);
   }

   private static String resourceId(String value) {
      if (value == null) {
         return "";
      }

      String candidate = value.trim().toLowerCase(Locale.ROOT);
      return RESOURCE_ID.matcher(candidate).matches() ? candidate : "";
   }

   private static String resourcePath(String value) {
      int separator = value == null ? -1 : value.indexOf(58);
      return separator < 0 ? value : value.substring(separator + 1);
   }

   private static String treeShape(String shape) {
      return switch (shape == null ? "" : shape.trim().toLowerCase(Locale.ROOT)) {
         case "circle" -> "circle";
         case "diamond" -> "diamond";
         case "rsquare", "rounded_square", "hexagon", "octagon" -> "rounded_square";
         default -> "square";
      };
   }

   private static String uniqueId(String preferred, String fallback, String ftbId, Set<String> used) {
      String base = preferred.isBlank() ? slug(fallback) : preferred;
      if (base.isBlank()) {
         base = "quest";
      }

      if (base.length() > 63) {
         base = base.substring(0, 48) + "_" + slug(ftbId);
      }

      String candidate = base;
      int suffix = 2;

      while (!used.add(candidate)) {
         candidate = base + "_" + suffix++;
      }

      return candidate;
   }

   private static String slug(String value) {
      if (value == null) {
         return "";
      }

      String stripped = value.replaceAll("§[0-9a-fk-or]", "").replaceAll("&[0-9a-fk-or]", "");
      stripped = Normalizer.normalize(stripped, Form.NFKD).replaceAll("\\p{M}+", "");
      return stripped.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
   }

   private static String humanize(String value) {
      if (value != null && !value.isBlank()) {
         String clean = resourcePath(value).replace('_', ' ').replace('-', ' ').trim();
         StringBuilder out = new StringBuilder(clean.length());
         boolean upper = true;

         for (int index = 0; index < clean.length(); index++) {
            char character = clean.charAt(index);
            out.append(upper ? Character.toUpperCase(character) : character);
            upper = Character.isWhitespace(character);
         }

         return out.toString();
      } else {
         return "";
      }
   }

   private static String stripExtension(String name) {
      int dot = name.lastIndexOf(46);
      return dot <= 0 ? name : name.substring(0, dot);
   }

   private static String flattenJsonText(JsonElement element) {
      if (element == null || element.isJsonNull()) {
         return "";
      }

      if (element.isJsonPrimitive()) {
         return element.getAsString();
      }

      if (!element.isJsonArray()) {
         JsonObject object = element.getAsJsonObject();
         StringBuilder out = new StringBuilder();
         if (object.has("text")) {
            out.append(flattenJsonText(object.get("text")));
         } else if (object.has("translate")) {
            out.append(flattenJsonText(object.get("translate")));
         }

         if (object.has("with")) {
            out.append(flattenJsonText(object.get("with")));
         }

         if (object.has("extra")) {
            out.append(flattenJsonText(object.get("extra")));
         }

         return out.toString();
      } else {
         StringBuilder out = new StringBuilder();

         for (JsonElement child : element.getAsJsonArray()) {
            out.append(flattenJsonText(child));
         }

         return out.toString();
      }
   }

   private static final class ChapterDraft {
      private final Path source;
      private final CompoundTag tag;
      private final String ftbId;
      private final String categoryId;
      private final String title;
      private String icon;
      private final int order;
      private final int groupOrder;
      private final int sourceIndex;
      private final List<FtbQuestImporter.QuestDraft> quests = new ArrayList<>();

      private ChapterDraft(Path source, CompoundTag tag, String ftbId, String categoryId, String title, String icon, int order, int groupOrder, int sourceIndex) {
         this.source = source;
         this.tag = tag;
         this.ftbId = ftbId;
         this.categoryId = categoryId;
         this.title = title;
         this.icon = icon;
         this.order = order;
         this.groupOrder = groupOrder;
         this.sourceIndex = sourceIndex;
      }
   }

   private static final class ImportContext {
      private final Path sourceRoot;
      private final String packName;
      private final String namespace;
      private final Path stagingRoot;
      private final List<FtbQuestImporter.ChapterDraft> chapters = new ArrayList<>();
      private final Map<String, FtbQuestImporter.QuestDraft> questsByFtbId = new LinkedHashMap<>();
      private final Map<String, Map<String, List<String>>> languages = new LinkedHashMap<>();
      private final Map<String, Map<String, List<String>>> lowercaseLanguages = new HashMap<>();
      private final Map<String, CompoundTag> rewardTables = new HashMap<>();
      private final Map<String, Integer> chapterGroupOrder = new HashMap<>();
      private final LinkedHashSet<String> warnings = new LinkedHashSet<>();
      private final Set<String> usedCategoryIds = new HashSet<>();
      private final Set<String> usedQuestIds = new HashSet<>();
      private CompoundTag bookData = new CompoundTag();
      private int questCount;
      private int taskCount;
      private int rewardCount;
      private int unsupportedEntries;

      private ImportContext(Path sourceRoot, String packName, String namespace, Path stagingRoot) {
         this.sourceRoot = sourceRoot;
         this.packName = packName;
         this.namespace = namespace;
         this.stagingRoot = stagingRoot;
      }

      private void read() throws IOException {
         Path dataFile = FtbQuestImporter.firstExisting(
            this.sourceRoot.resolve("data.snbt"), this.sourceRoot.resolve("data.json5"), this.sourceRoot.resolve("data.json")
         );
         if (dataFile != null) {
            this.bookData = FtbQuestImporter.readCompound(dataFile);
         }

         this.readLanguageFiles();
         this.readChapterGroups();
         this.readRewardTables();

         List<Path> chapterFiles;
         try (Stream<Path> files = Files.list(this.sourceRoot.resolve("chapters"))) {
            chapterFiles = files.filter(FtbQuestImporter::isQuestDataFile)
               .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
               .toList();
         }

         if (chapterFiles.isEmpty()) {
            throw new IOException("The selected FTB Quests folder has no chapters");
         }

         int sourceIndex = 0;

         for (Path chapterFile : chapterFiles) {
            CompoundTag chapterTag = FtbQuestImporter.readCompound(chapterFile);
            String stem = FtbQuestImporter.stripExtension(chapterFile.getFileName().toString());
            String ftbId = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(chapterTag, "id"));
            if (ftbId.isBlank()) {
               ftbId = String.format(Locale.ROOT, "SYNTHETIC_CHAPTER_%04d", sourceIndex);
            }

            String title = this.localized("chapter." + ftbId + ".title", FtbQuestImporter.stringValue(chapterTag, "title"));
            if (title.isBlank()) {
               title = FtbQuestImporter.humanize(stem);
            }

            String categoryIdTitle = this.localizedIdTitle(List.of("chapter." + ftbId + ".title", FtbQuestImporter.stringValue(chapterTag, "title")), title);
            String categoryId = FtbQuestImporter.uniqueId(FtbQuestImporter.slug(categoryIdTitle), stem, ftbId, this.usedCategoryIds);
            int order = chapterTag.getIntOr("order_index", sourceIndex);
            String icon = this.extractFirstItemId(chapterTag.get("icon"));
            String groupId = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(chapterTag, "group"));
            FtbQuestImporter.ChapterDraft chapter = new FtbQuestImporter.ChapterDraft(
               chapterFile, chapterTag, ftbId, categoryId, title, icon, order, this.chapterGroupOrder.getOrDefault(groupId, -1), sourceIndex++
            );
            this.chapters.add(chapter);
            this.readQuests(chapter);
            if (!chapterTag.getListOrEmpty("quest_links").isEmpty()) {
               this.unsupported("Quest links in chapter " + title + " cannot be represented and were omitted.");
            }

            if (!chapterTag.getListOrEmpty("images").isEmpty()) {
               this.unsupported("Decorative images in chapter " + title + " cannot be represented and were omitted.");
            }
         }

         this.chapters
            .sort(
               Comparator.<FtbQuestImporter.ChapterDraft>comparingInt(chapterx -> chapterx.groupOrder)
                  .thenComparingInt(chapterx -> chapterx.order)
                  .thenComparingInt(chapterx -> chapterx.sourceIndex)
            );
         this.resolveExclusiveDependencies();
      }

      private void readLanguageFiles() throws IOException {
         Path languageRoot = this.sourceRoot.resolve("lang");
         if (Files.isDirectory(languageRoot)) {
            List<Path> files;
            try (Stream<Path> walk = Files.walk(languageRoot, 8)) {
               files = walk.filter(FtbQuestImporter::isQuestDataFile).sorted().toList();
            }

            for (Path file : files) {
               try {
                  String locale = this.languageLocale(languageRoot, file);
                  Map<String, List<String>> language = this.languages.computeIfAbsent(locale, ignored -> new LinkedHashMap<>());
                  Map<String, List<String>> lowercaseLanguage = this.lowercaseLanguages.computeIfAbsent(locale, ignored -> new HashMap<>());
                  this.flattenLanguage(FtbQuestImporter.readCompound(file), "", language, lowercaseLanguage);
               } catch (IOException exception) {
                  this.warn("Language file " + this.sourceRoot.relativize(file) + " could not be read: " + exception.getMessage());
               }
            }
         }
      }

      private void flattenLanguage(CompoundTag tag, String prefix, Map<String, List<String>> language, Map<String, List<String>> lowercaseLanguage) {
         for (String key : tag.keySet()) {
            Tag value = tag.get(key);
            String path = prefix.isBlank() ? key : prefix + "." + key;
            List<String> lines = FtbQuestImporter.textLines(value);
            if (!lines.isEmpty()) {
               language.put(path, lines);
               language.putIfAbsent(key, lines);
               lowercaseLanguage.put(path.toLowerCase(Locale.ROOT), lines);
               lowercaseLanguage.putIfAbsent(key.toLowerCase(Locale.ROOT), lines);
            } else if (value instanceof CompoundTag compound) {
               this.flattenLanguage(compound, path, language, lowercaseLanguage);
            }
         }
      }

      private String languageLocale(Path languageRoot, Path file) {
         Path relative = languageRoot.relativize(file);
         String locale = relative.getNameCount() > 1 ? relative.getName(0).toString() : FtbQuestImporter.stripExtension(relative.getFileName().toString());
         return locale.trim().toLowerCase(Locale.ROOT).replace('-', '_');
      }

      private void readRewardTables() throws IOException {
         Path tablesRoot = this.sourceRoot.resolve("reward_tables");
         if (Files.isDirectory(tablesRoot)) {
            try (Stream<Path> files = Files.list(tablesRoot)) {
               for (Path file : files.filter(FtbQuestImporter::isQuestDataFile).sorted().toList()) {
                  try {
                     CompoundTag table = FtbQuestImporter.readCompound(file);
                     String id = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(table, "id"));
                     if (id.isBlank()) {
                        id = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stripExtension(file.getFileName().toString()));
                     }

                     this.putRewardTableIds(id, table);
                  } catch (IOException exception) {
                     this.warn("Reward table " + this.sourceRoot.relativize(file) + " could not be read: " + exception.getMessage());
                  }
               }
            }
         }
      }

      private void readChapterGroups() throws IOException {
         Path groupsFile = FtbQuestImporter.firstExisting(
            this.sourceRoot.resolve("chapter_groups.snbt"), this.sourceRoot.resolve("chapter_groups.json5"), this.sourceRoot.resolve("chapter_groups.json")
         );
         if (groupsFile != null) {
            CompoundTag groups = FtbQuestImporter.readCompound(groupsFile);
            int order = 0;

            for (CompoundTag group : FtbQuestImporter.compoundList(groups, "chapter_groups")) {
               String id = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(group, "id"));
               if (!id.isBlank()) {
                  this.chapterGroupOrder.put(id, order++);
               }
            }

            if (!this.chapterGroupOrder.isEmpty()) {
               this.warn("FTB chapter groups were flattened into ordered Boundless category tabs.");
            }
         }
      }

      private void putRewardTableIds(String id, CompoundTag table) {
         if (id != null && !id.isBlank()) {
            this.rewardTables.put(id.toUpperCase(Locale.ROOT), table);

            try {
               long value = Long.parseUnsignedLong(id, 16);
               this.rewardTables.put(Long.toUnsignedString(value), table);
               this.rewardTables.put(String.format(Locale.ROOT, "%016X", value), table);
            } catch (NumberFormatException var5) {
            }
         }
      }

      private void readQuests(FtbQuestImporter.ChapterDraft chapter) {
         ListTag questTags = chapter.tag.getListOrEmpty("quests");
         int index = 0;

         for (Tag element : questTags) {
            if (element instanceof CompoundTag questTag) {
               String ftbId = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(questTag, "id"));
               if (ftbId.isBlank()) {
                  ftbId = chapter.ftbId + "_QUEST_" + index;
               }

               String title = this.localized("quest." + ftbId + ".title", FtbQuestImporter.stringValue(questTag, "title"));
               if (title.isBlank()) {
                  title = this.taskDerivedTitle(questTag, index + 1);
               }

               String questIdTitle = this.localizedIdTitle(List.of("quest." + ftbId + ".title", FtbQuestImporter.stringValue(questTag, "title")), title);
               String questId = FtbQuestImporter.uniqueId(FtbQuestImporter.slug(questIdTitle), chapter.categoryId + "_quest", ftbId, this.usedQuestIds);
               String icon = this.extractFirstItemId(questTag.get("icon"));
               if (icon.isBlank()) {
                  icon = this.firstTaskIcon(questTag);
               }

               if (icon.isBlank()) {
                  icon = chapter.icon.isBlank() ? "minecraft:paper" : chapter.icon;
               }

               FtbQuestImporter.QuestDraft quest = new FtbQuestImporter.QuestDraft(
                  chapter, questTag, ftbId, questId, title, icon, questTag.getDoubleOr("x", 0.0), questTag.getDoubleOr("y", 0.0), index++
               );
               chapter.quests.add(quest);
               this.questsByFtbId.put(ftbId, quest);
               this.questCount++;
            }
         }

         if (chapter.icon.isBlank() && !chapter.quests.isEmpty()) {
            chapter.icon = chapter.quests.getFirst().icon;
         }
      }

      private String taskDerivedTitle(CompoundTag questTag, int number) {
         ListTag tasks = questTag.getListOrEmpty("tasks");
         if (!tasks.isEmpty()) {
            CompoundTag task = (CompoundTag)tasks.getCompound(0).orElseGet(CompoundTag::new);
            String taskId = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(task, "id"));
            String title = this.localized("task." + taskId + ".title", FtbQuestImporter.stringValue(task, "title"));
            if (!title.isBlank()) {
               return title;
            }

            String item = this.extractFirstItemId(task.get("item"));
            if (!item.isBlank()) {
               return "Obtain " + FtbQuestImporter.humanize(FtbQuestImporter.resourcePath(item));
            }

            String type = FtbQuestImporter.stringValue(task, "type");
            if (!type.isBlank()) {
               return FtbQuestImporter.humanize(type) + " Quest";
            }
         }

         return "Quest " + number;
      }

      private void resolveExclusiveDependencies() {
         Map<String, List<FtbQuestImporter.QuestDraft>> dependentsByFtbId = new HashMap<>();

         for (FtbQuestImporter.QuestDraft quest : this.questsByFtbId.values()) {
            for (String dependency : FtbQuestImporter.stringList(quest.tag, "dependencies")) {
               dependentsByFtbId.computeIfAbsent(FtbQuestImporter.normalizedFtbId(dependency), ignored -> new ArrayList<>()).add(quest);
            }
         }

         for (FtbQuestImporter.QuestDraft parent : this.questsByFtbId.values()) {
            if (parent.tag.getIntOr("max_completable_dependents", 0) == 1) {
               List<FtbQuestImporter.QuestDraft> dependents = dependentsByFtbId.getOrDefault(parent.ftbId, List.of());

               for (int left = 0; left < dependents.size(); left++) {
                  for (int right = left + 1; right < dependents.size(); right++) {
                     dependents.get(left).incompatible.add(dependents.get(right).id);
                     dependents.get(right).incompatible.add(dependents.get(left).id);
                  }
               }
            }
         }
      }

      private void write() throws IOException {
         Files.createDirectories(this.stagingRoot);
         QuestEditorPackFiles.writePackMeta(this.stagingRoot, this.packName, "Imported from FTB Quests: " + this.packName, this.firstPackIcon(), true);
         QuestEditorModels.QuestPack stagingPack = new QuestEditorModels.QuestPack(this.packName, this.namespace, this.stagingRoot, false, true);
         stagingPack.ensureDirs();
         int categoryOrder = 0;
         int questOrder = 1;

         for (FtbQuestImporter.ChapterDraft chapter : this.chapters) {
            this.writeCategory(stagingPack, chapter, categoryOrder++);
            this.centerChapter(chapter);
            FtbQuestImporter.QuestDraft origin = chapter.quests
               .stream()
               .filter(questx -> this.resolvedDependencies(questx).isEmpty())
               .findFirst()
               .orElse(chapter.quests.isEmpty() ? null : chapter.quests.getFirst());

            for (FtbQuestImporter.QuestDraft quest : chapter.quests) {
               this.writeQuest(stagingPack, quest, quest == origin, questOrder++);
            }
         }

         this.writeReport();
      }

      private String firstPackIcon() {
         return this.chapters.stream().map(chapter -> chapter.icon).filter(icon -> !icon.isBlank()).findFirst().orElse("minecraft:book");
      }

      private void writeCategory(QuestEditorModels.QuestPack pack, FtbQuestImporter.ChapterDraft chapter, int order) throws IOException {
         JsonObject category = new JsonObject();
         category.addProperty("id", chapter.categoryId);
         category.addProperty("name", chapter.title);
         category.addProperty("icon", chapter.icon.isBlank() ? "minecraft:book" : chapter.icon);
         category.addProperty("order", order);
         category.addProperty("auto_complete", false);
         category.addProperty("layout", "tree");
         category.addProperty("background_darkening", false);
         category.addProperty("background_darkening_opacity", 0.45F);
         JsonObject translations = this.categoryTranslations(chapter);
         if (!translations.isEmpty()) {
            category.add("translations", translations);
         }

         QuestPackStorage.writeJsonAtomically(FtbQuestImporter.GSON, category, pack.categoriesDir.resolve(chapter.categoryId + ".json"));
      }

      private void centerChapter(FtbQuestImporter.ChapterDraft chapter) {
         if (!chapter.quests.isEmpty()) {
            double minX = Double.POSITIVE_INFINITY;
            double maxX = Double.NEGATIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY;
            double maxY = Double.NEGATIVE_INFINITY;

            for (FtbQuestImporter.QuestDraft quest : chapter.quests) {
               minX = Math.min(minX, quest.x);
               maxX = Math.max(maxX, quest.x);
               minY = Math.min(minY, quest.y);
               maxY = Math.max(maxY, quest.y);
            }

            double centerX = (minX + maxX) / 2.0;
            double centerY = (minY + maxY) / 2.0;

            for (FtbQuestImporter.QuestDraft quest : chapter.quests) {
               quest.treeX = (int)Math.round((quest.x - centerX) * 48.0);
               quest.treeY = (int)Math.round((quest.y - centerY) * 48.0);
            }
         }
      }

      private void writeQuest(QuestEditorModels.QuestPack pack, FtbQuestImporter.QuestDraft quest, boolean origin, int order) throws IOException {
         JsonObject json = new JsonObject();
         json.addProperty("id", quest.id);
         json.addProperty("name", quest.title);
         json.addProperty("icon", quest.icon);
         String description = this.questDescription(quest);
         if (!description.isBlank()) {
            json.addProperty("description", description);
         }

         JsonObject translations = this.questTranslations(quest);
         if (!translations.isEmpty()) {
            json.add("translations", translations);
         }

         json.addProperty("category", quest.chapter.categoryId);
         json.addProperty("optional", quest.tag.getBooleanOr("optional", false));
         json.addProperty(
            "repeatable",
            FtbQuestImporter.booleanValue(quest.tag, "can_repeat", false)
               || quest.tag.getLongOr("repeat_time", 0L) > 0L
               || quest.tag.getLongOr("repeat_cooldown", 0L) > 0L
         );
         json.addProperty("auto_complete", false);
         json.addProperty(
            "hiddenUnderDependency",
            FtbQuestImporter.booleanValue(quest.tag, "hide_until_deps_visible", false)
               || FtbQuestImporter.booleanValue(quest.tag, "hide_until_deps_complete", false)
               || FtbQuestImporter.booleanValue(quest.tag, "invisible", false)
         );
         json.addProperty("lock_after_dependency", false);
         json.addProperty("tree_x", quest.treeX);
         json.addProperty("tree_y", quest.treeY);
         json.addProperty("tree_background", this.questShape(quest));
         if (origin) {
            json.addProperty("tree_origin", true);
         }

         List<String> dependencies = this.resolvedDependencies(quest);
         if (dependencies.size() == 1) {
            json.addProperty("dependencies", dependencies.getFirst());
         } else if (!dependencies.isEmpty()) {
            JsonArray array = new JsonArray();
            dependencies.forEach(array::add);
            json.add("dependencies", array);
         }

         if (!quest.incompatible.isEmpty()) {
            JsonArray array = new JsonArray();
            quest.incompatible.forEach(array::add);
            json.add("incompatible_dependencies", array);
         }

         JsonObject completion = this.convertTasks(quest);
         if (completion != null) {
            json.add("completion", completion);
         }

         if (!quest.importWarnings.isEmpty()) {
            JsonArray warnings = new JsonArray();
            quest.importWarnings.forEach(warnings::add);
            json.add("import_warnings", warnings);
         }

         JsonObject reward = this.convertRewards(quest);
         if (reward != null) {
            json.add("reward", reward);
         }

         Path target = pack.questsDir.resolve(String.format(Locale.ROOT, "%04d-%s.json", order, quest.id));
         QuestPackStorage.writeJsonAtomically(FtbQuestImporter.GSON, json, target);
      }

      private List<String> resolvedDependencies(FtbQuestImporter.QuestDraft quest) {
         if (quest.resolvedDependencies != null) {
            return quest.resolvedDependencies;
         }

         List<String> out = new ArrayList<>();

         for (String ftbDependency : FtbQuestImporter.stringList(quest.tag, "dependencies")) {
            FtbQuestImporter.QuestDraft dependency = this.questsByFtbId.get(FtbQuestImporter.normalizedFtbId(ftbDependency));
            if (dependency == null) {
               this.warnQuest(quest, "Quest " + quest.title + " references missing dependency " + ftbDependency + ".");
            } else if (!out.contains(dependency.id)) {
               out.add(dependency.id);
            }
         }

         String requirement = FtbQuestImporter.stringValue(quest.tag, "dependency_requirement").toLowerCase(Locale.ROOT);
         int minimum = quest.tag.getIntOr("min_required_dependencies", 0);
         if (!requirement.isBlank() && !requirement.equals("all_completed") && !requirement.equals("default") || minimum > 0 && minimum < out.size()) {
            this.warnQuest(quest, "Quest " + quest.title + " uses partial/OR dependencies; Boundless imports all dependencies as required.");
         }

         quest.resolvedDependencies = List.copyOf(out);
         return quest.resolvedDependencies;
      }

      private JsonObject convertTasks(FtbQuestImporter.QuestDraft quest) {
         List<CompoundTag> tasks = FtbQuestImporter.compoundList(quest.tag, "tasks");
         List<CompoundTag> required = tasks.stream().filter(taskx -> !taskx.getBooleanOr("optional_task", false)).toList();
         if (!required.isEmpty() && required.size() < tasks.size()) {
            this.warnQuest(quest, "Quest " + quest.title + " has optional tasks; optional tasks were omitted.");
            tasks = required;
         } else if (!tasks.isEmpty() && required.isEmpty()) {
            this.warnQuest(quest, "Every task in " + quest.title + " is optional; all were imported as required.");
         }

         String requirement = FtbQuestImporter.stringValue(quest.tag, "task_requirement").toLowerCase(Locale.ROOT);
         int minimum = quest.tag.getIntOr("min_required_tasks", 0);
         if ((requirement.contains("one") || minimum > 0 && minimum < tasks.size()) && tasks.size() > 1) {
            this.warnQuest(quest, "Quest " + quest.title + " uses partial/OR task completion; only the first required task was imported.");
            tasks = List.of(tasks.getFirst());
         }

         JsonArray converted = new JsonArray();

         for (CompoundTag task : tasks) {
            converted.add(this.convertTask(quest, task));
            this.taskCount++;
         }

         if (converted.isEmpty()) {
            JsonObject check = new JsonObject();
            check.addProperty("check", "Complete quest");
            converted.add(check);
            if (tasks.isEmpty()) {
               this.warnQuest(quest, "Quest " + quest.title + " had no tasks and was imported as a checkmark quest.");
            }
         }

         JsonObject completion = new JsonObject();
         completion.add("complete", converted);
         return completion;
      }

      private JsonObject convertTask(FtbQuestImporter.QuestDraft quest, CompoundTag task) {
         String type = FtbQuestImporter.stringValue(task, "type").toLowerCase(Locale.ROOT);
         if (type.isBlank() && task.contains("item")) {
            type = "item";
         }

         int count = FtbQuestImporter.positiveInt(task, "count", FtbQuestImporter.positiveInt(task, "value", 1));
         JsonObject target = new JsonObject();
         switch (type) {
            case "item":
               if (this.hasMeaningfulComponents(task.get("item"))) {
                  this.warnQuest(quest, "Component/NBT matching in item task for " + quest.title + " was simplified to an item ID.");
               }

               if (task.getBooleanOr("only_from_crafting", false)) {
                  this.warnQuest(quest, "Crafting-only detection in item task for " + quest.title + " is not available in Boundless.");
               }

               List<String> items = this.extractItemIds(task.get("item"));
               if (!items.isEmpty()) {
                  boolean consume = this.inheritedBoolean(quest, "consume_items", false);
                  target.addProperty(consume ? "submit" : "collect", items.getFirst());
                  if (items.size() > 1) {
                     JsonArray accepted = new JsonArray();
                     items.forEach(accepted::add);
                     target.add("acceptedItems", accepted);
                  }

                  target.addProperty("count", count);
                  return target;
               }
               break;
            case "kill":
            case "entity":
               String entity = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(task, "entity"));
               if (!entity.isBlank()) {
                  target.addProperty("kill", entity);
                  target.addProperty("count", count);
                  if (!FtbQuestImporter.stringValue(task, "entityTypeTag").isBlank()) {
                     this.warnQuest(quest, "Kill task in " + quest.title + " used an entity tag; its displayed entity was imported.");
                  }

                  return target;
               }
               break;
            case "advancement":
               String advancement = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(task, "advancement"));
               if (!advancement.isBlank()) {
                  target.addProperty("advancement", advancement);
                  return target;
               }
               break;
            case "dimension":
               String dimension = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(task, "dimension"));
               if (!dimension.isBlank()) {
                  target.addProperty("dimension", dimension);
                  return target;
               }
               break;
            case "biome":
               String biome = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(task, "biome"));
               if (!biome.isBlank()) {
                  target.addProperty("biome", biome);
                  return target;
               }
               break;
            case "observation":
            case "observe":
               String observed = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(task, "to_observe"));
               if (!observed.isBlank()) {
                  target.addProperty("observe", observed);
                  return target;
               }
               break;
            case "xp":
            case "experience":
               target.addProperty("xp", task.getBooleanOr("points", false) ? "points" : "levels");
               target.addProperty("count", count);
               return target;
            case "checkmark":
            case "check":
               target.addProperty("check", this.taskTitle(task, "Understand"));
               return target;
            case "fluid":
               CompoundTag fluid = task.getCompoundOrEmpty("fluid");
               String fluidId = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(fluid, "id"));
               int amount = FtbQuestImporter.positiveInt(fluid, "amount", count);
               target.addProperty("check", "Obtain " + amount + " mB of " + (fluidId.isBlank() ? "fluid" : fluidId));
               this.unsupportedQuest(quest, "Fluid task in " + quest.title + " requires manual confirmation after import.");
               return target;
            case "structure":
               target.addProperty("check", "Visit " + FtbQuestImporter.stringValue(task, "structure"));
               this.unsupportedQuest(quest, "Structure task in " + quest.title + " requires manual confirmation after import.");
               return target;
            case "location":
               target.addProperty("check", "Visit the requested location");
               this.unsupportedQuest(quest, "Location task in " + quest.title + " requires manual confirmation after import.");
               return target;
            case "stat":
               target.addProperty("check", "Reach " + count + " " + FtbQuestImporter.stringValue(task, "stat"));
               this.unsupportedQuest(quest, "Statistic task in " + quest.title + " requires manual confirmation after import.");
               return target;
         }

         target.addProperty("check", this.taskTitle(task, type.isBlank() ? "Complete task" : FtbQuestImporter.humanize(type)));
         this.unsupportedQuest(quest, "Unsupported " + (type.isBlank() ? "unknown" : type) + " task in " + quest.title + " was replaced with a checkmark.");
         return target;
      }

      private boolean inheritedBoolean(FtbQuestImporter.QuestDraft quest, String key, boolean fallback) {
         if (quest.tag.contains(key)) {
            return FtbQuestImporter.booleanValue(quest.tag, key, fallback);
         } else if (quest.chapter.tag.contains(key)) {
            return FtbQuestImporter.booleanValue(quest.chapter.tag, key, fallback);
         } else {
            return this.bookData.contains("default_" + key) ? FtbQuestImporter.booleanValue(this.bookData, "default_" + key, fallback) : fallback;
         }
      }

      private JsonObject convertRewards(FtbQuestImporter.QuestDraft quest) {
         FtbQuestImporter.RewardBundle bundle = new FtbQuestImporter.RewardBundle();

         for (CompoundTag reward : FtbQuestImporter.compoundList(quest.tag, "rewards")) {
            int added = this.convertReward(quest, reward, bundle, 0);
            if (added > 0) {
               this.rewardCount += added;
            }
         }

         return bundle.toJson();
      }

      private int convertReward(FtbQuestImporter.QuestDraft quest, CompoundTag reward, FtbQuestImporter.RewardBundle bundle, int depth) {
         if (depth > 5) {
            this.unsupported("Reward table nesting was too deep in " + quest.title + ".");
            return 0;
         }

         String type = FtbQuestImporter.stringValue(reward, "type").toLowerCase(Locale.ROOT);
         if (type.isBlank() && reward.contains("item")) {
            type = "item";
         }

         switch (type) {
            case "item":
               if (this.hasMeaningfulComponents(reward.get("item"))) {
                  this.warn("Components on an item reward in " + quest.title + " were simplified to an item ID.");
               }

               List<String> items = this.extractItemIds(reward.get("item"));
               if (!items.isEmpty()) {
                  JsonObject item = new JsonObject();
                  item.addProperty("item", items.getFirst());
                  if (items.size() > 1) {
                     JsonArray accepted = new JsonArray();
                     items.forEach(accepted::add);
                     item.add("acceptedItems", accepted);
                  }

                  int embeddedCount = reward.get("item") instanceof CompoundTag stack ? FtbQuestImporter.positiveInt(stack, "count", 1) : 1;
                  item.addProperty("count", FtbQuestImporter.positiveInt(reward, "count", embeddedCount));
                  bundle.items.add(item);
                  if (reward.getIntOr("random_bonus", 0) > 0) {
                     this.warn("Item reward in " + quest.title + " has a random bonus; only its base count was imported.");
                  }

                  return 1;
               }
               break;
            case "xp":
            case "experience":
               bundle.addExperience(
                  "points", FtbQuestImporter.positiveInt(reward, "xp", FtbQuestImporter.positiveInt(reward, "value", 1)), quest.title, this.warnings
               );
               return 1;
            case "xp_levels":
            case "levels":
               bundle.addExperience(
                  "levels", FtbQuestImporter.positiveInt(reward, "xp_levels", FtbQuestImporter.positiveInt(reward, "value", 1)), quest.title, this.warnings
               );
               return 1;
            case "command":
               String command = FtbQuestImporter.stringValue(reward, "command").trim();
               if (command.startsWith("/")) {
                  command = command.substring(1).trim();
               }

               command = command.replace("{p}", "@s").replace("{player}", "@s").replace("{team}", "");
               if (!command.isBlank()) {
                  JsonObject object = new JsonObject();
                  object.addProperty("command", command);
                  String icon = this.extractFirstItemId(reward.get("icon"));
                  if (!icon.isBlank()) {
                     object.addProperty("icon", icon);
                  }

                  object.addProperty("title", this.rewardTitle(reward, "Command reward"));
                  bundle.commands.add(object);
                  return 1;
               }
               break;
            case "advancement":
               String advancementId = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(reward, "advancement"));
               if (!advancementId.isBlank()) {
                  JsonObject object = new JsonObject();
                  object.addProperty("advancement", advancementId);
                  bundle.advancements.add(object);
                  return 1;
               }
               break;
            case "toast":
               JsonObject object = new JsonObject();
               object.addProperty("title", this.rewardTitle(reward, "Quest complete"));
               object.addProperty("description", this.formatText(FtbQuestImporter.stringValue(reward, "description")));
               String icon = this.extractFirstItemId(reward.get("icon"));
               if (!icon.isBlank()) {
                  object.addProperty("icon", icon);
               }

               bundle.toasts.add(object);
               return 1;
            case "all_table":
            case "choice":
            case "random":
            case "loot":
               CompoundTag table = this.rewardTable(reward.get("table_id"));
               List<CompoundTag> entries = table == null ? FtbQuestImporter.compoundList(reward, "rewards") : FtbQuestImporter.compoundList(table, "rewards");
               if (entries.isEmpty()) {
                  this.unsupported("Reward table " + FtbQuestImporter.tagValue(reward.get("table_id")) + " used by " + quest.title + " was not found.");
                  return 0;
               }

               int added = 0;
               if (type.equals("all_table")) {
                  for (CompoundTag entry : entries) {
                     added += this.convertReward(quest, entry, bundle, depth + 1);
                  }
               } else {
                  for (CompoundTag entry : entries) {
                     int converted = this.convertReward(quest, entry, bundle, depth + 1);
                     if (converted > 0) {
                        added += converted;
                        break;
                     }
                  }

                  this.warn("Random/choice reward table in " + quest.title + " was reduced to its first supported reward.");
               }

               return added;
         }

         this.unsupported("Unsupported " + (type.isBlank() ? "unknown" : type) + " reward in " + quest.title + " was omitted.");
         return 0;
      }

      private CompoundTag rewardTable(Tag idTag) {
         String raw = FtbQuestImporter.tagValue(idTag).replace("L", "").trim();
         if (raw.isBlank()) {
            return null;
         }

         CompoundTag direct = this.rewardTables.get(raw.toUpperCase(Locale.ROOT));
         if (direct != null) {
            return direct;
         }

         try {
            long value = idTag instanceof NumericTag numeric ? numeric.longValue() : Long.parseLong(raw);
            direct = this.rewardTables.get(String.format(Locale.ROOT, "%016X", value));
            return direct != null ? direct : this.rewardTables.get(Long.toUnsignedString(value));
         } catch (NumberFormatException ignored) {
            return null;
         }
      }

      private String rewardTitle(CompoundTag reward, String fallback) {
         String id = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(reward, "id"));
         return this.localized("reward." + id + ".title", FtbQuestImporter.stringValue(reward, "title"), fallback);
      }

      private String taskTitle(CompoundTag task, String fallback) {
         String id = FtbQuestImporter.normalizedFtbId(FtbQuestImporter.stringValue(task, "id"));
         return this.localized("task." + id + ".title", FtbQuestImporter.stringValue(task, "title"), fallback);
      }

      private String questDescription(FtbQuestImporter.QuestDraft quest) {
         return this.questDescription(quest, "en_us");
      }

      private String questDescription(FtbQuestImporter.QuestDraft quest, String locale) {
         List<String> lines = new ArrayList<>();
         String subtitle = this.localized(
            locale,
            List.of("quest." + quest.ftbId + ".quest_subtitle", "quest." + quest.ftbId + ".subtitle"),
            FtbQuestImporter.stringValue(quest.tag, "quest_subtitle"),
            FtbQuestImporter.stringValue(quest.tag, "subtitle")
         );
         if (!subtitle.isBlank()) {
            lines.add(subtitle);
         }

         List<String> description = this.resolveLocalizedDescriptionLines(
            locale,
            this.localizedLinesForLocale(
               locale, "quest." + quest.ftbId + ".quest_desc", "quest." + quest.ftbId + ".description", "quest." + quest.ftbId + ".desc"
            )
         );
         if (description.isEmpty()) {
            description = this.resolveLocalizedDescriptionLines(locale, FtbQuestImporter.firstTextLines(quest.tag, "quest_desc", "description", "desc"));
         }

         if (!description.isEmpty() && !lines.isEmpty()) {
            lines.add("");
         }

         lines.addAll(description.stream().map(this::formatText).toList());
         return String.join("\n", lines).trim();
      }

      private List<String> resolveLocalizedDescriptionLines(String locale, List<String> rawLines) {
         if (rawLines != null && !rawLines.isEmpty()) {
            List<String> resolved = new ArrayList<>();

            for (String rawLine : rawLines) {
               String line = rawLine == null ? "" : rawLine.trim();
               List<String> translated = line.isBlank() ? List.of() : this.localizedLinesForLocale(locale, line);
               if (translated.isEmpty() || translated.size() == 1 && line.equals(translated.getFirst())) {
                  resolved.add(this.formatText(rawLine));
               } else {
                  resolved.addAll(translated.stream().map(this::formatText).toList());
               }
            }

            return resolved;
         } else {
            return List.of();
         }
      }

      private JsonObject questTranslations(FtbQuestImporter.QuestDraft quest) {
         JsonObject translations = new JsonObject();
         String fallbackDescription = this.questDescription(quest);
         String directTitleKey = FtbQuestImporter.stringValue(quest.tag, "title");

         for (String locale : this.languages.keySet()) {
            String translatedName = this.localized(locale, List.of("quest." + quest.ftbId + ".title", directTitleKey));
            String translatedDescription = this.questDescription(quest, locale);
            JsonObject translation = new JsonObject();
            if (!translatedName.isBlank() && !translatedName.equals(quest.title)) {
               translation.addProperty("name", translatedName);
            }

            if (!translatedDescription.isBlank() && !translatedDescription.equals(fallbackDescription)) {
               translation.addProperty("description", translatedDescription);
            }

            if (!translation.isEmpty()) {
               translations.add(locale, translation);
            }
         }

         return translations;
      }

      private JsonObject categoryTranslations(FtbQuestImporter.ChapterDraft chapter) {
         JsonObject translations = new JsonObject();
         String directTitleKey = FtbQuestImporter.stringValue(chapter.tag, "title");

         for (String locale : this.languages.keySet()) {
            String translatedName = this.localized(locale, List.of("chapter." + chapter.ftbId + ".title", directTitleKey));
            if (!translatedName.isBlank() && !translatedName.equals(chapter.title)) {
               JsonObject translation = new JsonObject();
               translation.addProperty("name", translatedName);
               translations.add(locale, translation);
            }
         }

         return translations;
      }

      private String localized(List<String> keys, String... fallbacks) {
         return this.localized("en_us", keys, fallbacks);
      }

      private String localized(String locale, List<String> keys, String... fallbacks) {
         for (String key : keys) {
            List<String> lines = this.localizedLinesForLocale(locale, key);
            if (!lines.isEmpty()) {
               return this.formatText(String.join("\n", lines));
            }
         }

         for (String fallback : fallbacks) {
            List<String> translatedFallback = this.localizedLinesForLocale(locale, fallback);
            if (!translatedFallback.isEmpty()) {
               return this.formatText(String.join("\n", translatedFallback));
            }

            String formatted = this.formatText(fallback);
            if (!formatted.isBlank()) {
               return formatted;
            }
         }

         return "";
      }

      private String localized(String key, String... fallbacks) {
         return this.localized("en_us", List.of(key), fallbacks);
      }

      private String localizedIdTitle(List<String> keys, String fallback) {
         LinkedHashSet<String> locales = new LinkedHashSet<>();
         locales.add("en_us");
         locales.add("en");
         this.languages.keySet().stream().sorted().forEach(locales::add);

         for (String locale : locales) {
            for (String key : keys) {
               if (key != null && !key.isBlank()) {
                  List<String> translated = this.localizedLinesForLocale(locale, key);
                  if (!translated.isEmpty()) {
                     return this.formatText(String.join(" ", translated));
                  }
               }
            }
         }

         return fallback == null ? "" : fallback;
      }

      private List<String> localizedLines(String... keys) {
         return this.localizedLinesForLocale("en_us", keys);
      }

      private List<String> localizedLinesForLocale(String locale, String... keys) {
         Map<String, List<String>> language = this.languages.getOrDefault(locale, Map.of());
         Map<String, List<String>> lowercaseLanguage = this.lowercaseLanguages.getOrDefault(locale, Map.of());

         for (String rawKey : keys) {
            String key = this.translationKey(rawKey);
            if (!key.isBlank()) {
               List<String> direct = language.get(key);
               if (direct != null) {
                  return direct;
               }

               direct = lowercaseLanguage.get(key.toLowerCase(Locale.ROOT));
               if (direct != null) {
                  return direct;
               }
            }
         }

         return List.of();
      }

      private String translationKey(String raw) {
         if (raw == null) {
            return "";
         }

         String key = raw.trim();
         if (key.length() > 2 && key.charAt(0) == '{' && key.charAt(key.length() - 1) == '}') {
            String inner = key.substring(1, key.length() - 1).trim();
            if (!inner.isBlank()
               && inner.chars()
                  .allMatch(
                     character -> Character.isLetterOrDigit(character)
                        || character == 46
                        || character == 95
                        || character == 45
                        || character == 58
                        || character == 47
                  )) {
               return inner;
            }
         }

         return key;
      }

      private String formatText(String raw) {
         if (raw != null && !raw.isBlank()) {
            String text = raw.trim();
            if ((text.startsWith("{") || text.startsWith("[")) && text.contains("\"")) {
               try {
                  text = FtbQuestImporter.flattenJsonText(JsonParser.parseString(text));
               } catch (RuntimeException var4) {
               }
            }

            text = text.replace("{@pagebreak}", "\n\n");
            Matcher image = FtbQuestImporter.IMAGE_MARKUP.matcher(text);
            text = image.replaceAll("[Image: $1]");
            text = text.replace("\\&", "\u0000");
            text = FtbQuestImporter.FORMAT_CODE.matcher(text).replaceAll("§$1");
            return text.replace('\u0000', '&').trim();
         } else {
            return "";
         }
      }

      private void writeReport() throws IOException {
         StringBuilder report = new StringBuilder();
         report.append("Boundless FTB Quests Import Report\n")
            .append("Source: ")
            .append(this.sourceRoot)
            .append('\n')
            .append("Pack: ")
            .append(this.packName)
            .append('\n')
            .append("Chapters imported: ")
            .append(this.chapters.size())
            .append('\n')
            .append("Quests imported: ")
            .append(this.questCount)
            .append('\n')
            .append("Tasks imported: ")
            .append(this.taskCount)
            .append('\n')
            .append("Rewards imported: ")
            .append(this.rewardCount)
            .append('\n')
            .append("Unsupported/fallback entries: ")
            .append(this.unsupportedEntries)
            .append('\n')
            .append("Warnings: ")
            .append(this.warnings.size())
            .append("\n\n");
         if (this.warnings.isEmpty()) {
            report.append("No conversion warnings.\n");
         } else {
            report.append("Warnings:\n");
            int index = 1;

            for (String warning : this.warnings) {
               report.append(index++).append(". ").append(warning).append('\n');
            }
         }

         Files.writeString(this.stagingRoot.resolve("ftb-import-report.txt"), report.toString(), StandardCharsets.UTF_8);
      }

      private void unsupported(String warning) {
         this.unsupportedEntries++;
         this.warn(warning);
      }

      private void unsupportedQuest(FtbQuestImporter.QuestDraft quest, String warning) {
         this.unsupportedEntries++;
         this.warnQuest(quest, warning);
      }

      private void warnQuest(FtbQuestImporter.QuestDraft quest, String warning) {
         if (warning != null && !warning.isBlank()) {
            quest.importWarnings.add(warning);
            this.warnings.add(warning);
         }
      }

      private void warn(String warning) {
         if (warning != null && !warning.isBlank()) {
            this.warnings.add(warning);
         }
      }

      private String firstTaskIcon(CompoundTag quest) {
         for (CompoundTag task : FtbQuestImporter.compoundList(quest, "tasks")) {
            String item = this.extractFirstItemId(task.get("item"));
            if (!item.isBlank()) {
               return item;
            }

            String observed = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(task, "to_observe"));
            if (!observed.isBlank()) {
               return observed;
            }
         }

         return "";
      }

      private List<String> extractItemIds(Tag itemTag) {
         LinkedHashSet<String> ids = new LinkedHashSet<>();
         this.extractItemIds(itemTag, ids, 0);
         return List.copyOf(ids);
      }

      private void extractItemIds(Tag itemTag, Set<String> ids, int depth) {
         if (itemTag != null && depth <= 6) {
            if (itemTag instanceof StringTag stringTag) {
               String id = FtbQuestImporter.resourceId(stringTag.value());
               if (!id.isBlank()) {
                  ids.add(id);
               }
            } else if (itemTag instanceof ListTag) {
               for (Tag entry : (ListTag)itemTag) {
                  this.extractItemIds(entry, ids, depth + 1);
               }
            } else if (itemTag instanceof CompoundTag item) {
               String id = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(item, "id"));
               CompoundTag components = item.getCompoundOrEmpty("components");
               if (id.equals("ftbquests:missing_item")) {
                  String rawOriginal = FtbQuestImporter.stringValue(components, "ftbquests:missing_item");
                  String original = FtbQuestImporter.resourceId(rawOriginal);
                  if (!original.isBlank()) {
                     ids.add(original);
                  } else if (rawOriginal.trim().startsWith("{")) {
                     try {
                        this.extractItemIds(FtbSnbtParser.parse(rawOriginal), ids, depth + 1);
                     } catch (IllegalArgumentException var10) {
                     }
                  }
               } else if (id.equals("ftbquests:custom_icon")) {
                  this.warn("Custom FTB texture icons were replaced with item fallbacks.");
               } else if (id.endsWith(":smart_filter")) {
                  String filter = FtbQuestImporter.stringValue(components, "ftbfiltersystem:filter");
                  Matcher matcher = FtbQuestImporter.FILTER_ITEM.matcher(filter);

                  while (matcher.find()) {
                     String value = FtbQuestImporter.resourceId(matcher.group(1));
                     if (!value.isBlank()) {
                        ids.add(filter.regionMatches(true, matcher.start(), "item_tag", 0, 8) && !value.startsWith("#") ? "#" + value : value);
                     }
                  }
               } else if (!id.isBlank()) {
                  ids.add(id);
               }

               for (String key : List.of("item", "stack", "items")) {
                  if (item.contains(key)) {
                     this.extractItemIds(item.get(key), ids, depth + 1);
                  }
               }
            }
         }
      }

      private String extractFirstItemId(Tag tag) {
         List<String> ids = this.extractItemIds(tag);
         return !ids.isEmpty() && !ids.getFirst().startsWith("#") ? ids.getFirst() : "";
      }

      private boolean hasMeaningfulComponents(Tag tag) {
         if (tag instanceof CompoundTag stack) {
            String id = FtbQuestImporter.resourceId(FtbQuestImporter.stringValue(stack, "id"));
            return !id.endsWith(":smart_filter") && !id.equals("ftbquests:missing_item") && !id.equals("ftbquests:custom_icon")
               ? !stack.getCompound("components").isEmpty()
               : false;
         } else {
            return false;
         }
      }

      private String questShape(FtbQuestImporter.QuestDraft quest) {
         String shape = FtbQuestImporter.stringValue(quest.tag, "shape");
         if (shape.isBlank() || shape.equalsIgnoreCase("default")) {
            shape = FtbQuestImporter.stringValue(quest.chapter.tag, "default_quest_shape");
         }

         if (shape.isBlank() || shape.equalsIgnoreCase("default")) {
            shape = FtbQuestImporter.stringValue(this.bookData, "default_quest_shape");
         }

         return FtbQuestImporter.treeShape(shape);
      }
   }

   public record ImportResult(
      QuestEditorModels.QuestPack pack,
      int chapters,
      int quests,
      int tasks,
      int rewards,
      int unsupportedEntries,
      Path reportPath,
      List<String> warnings,
      QuestEditorModels.QuestListIndex questIndex
   ) {
   }

   private static final class QuestDraft {
      private final FtbQuestImporter.ChapterDraft chapter;
      private final CompoundTag tag;
      private final String ftbId;
      private final String id;
      private final String title;
      private final String icon;
      private final double x;
      private final double y;
      private final int sourceIndex;
      private final LinkedHashSet<String> incompatible = new LinkedHashSet<>();
      private final LinkedHashSet<String> importWarnings = new LinkedHashSet<>();
      private List<String> resolvedDependencies;
      private int treeX;
      private int treeY;

      private QuestDraft(
         FtbQuestImporter.ChapterDraft chapter, CompoundTag tag, String ftbId, String id, String title, String icon, double x, double y, int sourceIndex
      ) {
         this.chapter = chapter;
         this.tag = tag;
         this.ftbId = ftbId;
         this.id = id;
         this.title = title;
         this.icon = icon;
         this.x = x;
         this.y = y;
         this.sourceIndex = sourceIndex;
      }
   }

   private static final class RewardBundle {
      private final JsonArray items = new JsonArray();
      private final JsonArray commands = new JsonArray();
      private final JsonArray advancements = new JsonArray();
      private final JsonArray toasts = new JsonArray();
      private String experienceMode = "";
      private int experienceAmount;

      private void addExperience(String mode, int amount, String questTitle, Set<String> warnings) {
         if (!this.experienceMode.isBlank() && !this.experienceMode.equals(mode)) {
            JsonObject command = new JsonObject();
            command.addProperty("command", "experience add @s " + amount + " " + mode);
            command.addProperty("title", FtbQuestImporter.humanize(mode) + " reward");
            this.commands.add(command);
            warnings.add("Mixed XP reward types in " + questTitle + " were preserved with an experience command.");
         } else {
            this.experienceMode = mode;
            this.experienceAmount += amount;
         }
      }

      private JsonObject toJson() {
         if (this.items.isEmpty() && this.commands.isEmpty() && this.advancements.isEmpty() && this.toasts.isEmpty() && this.experienceMode.isBlank()) {
            return null;
         }

         JsonObject reward = new JsonObject();
         if (!this.items.isEmpty()) {
            reward.add("items", this.items);
         }

         if (!this.commands.isEmpty()) {
            reward.add("commands", this.commands);
         }

         if (!this.advancements.isEmpty()) {
            reward.add("advancements", this.advancements);
         }

         if (!this.toasts.isEmpty()) {
            reward.add("toasts", this.toasts);
         }

         if (!this.experienceMode.isBlank()) {
            reward.addProperty("exp", this.experienceMode);
            reward.addProperty("count", this.experienceAmount);
         }

         return reward;
      }
   }
}
