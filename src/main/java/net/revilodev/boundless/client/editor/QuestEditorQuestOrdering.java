package net.revilodev.boundless.client.editor;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.revilodev.boundless.quest.QuestPackStorage;

public final class QuestEditorQuestOrdering {
   private QuestEditorQuestOrdering() {
   }

   public static QuestEditorModels.QuestListIndex buildQuestListIndex(QuestEditorModels.QuestPack pack) {
      if (pack == null) {
         return QuestEditorModels.QuestListIndex.EMPTY;
      }

      QuestEditorModels.QuestListIndex index = new QuestEditorModels.QuestListIndex();

      for (QuestEditorModels.NamedEntry category : QuestEditorJsonFiles.listCategoryEntries(pack)) {
         String id = safe(category.id);
         index.categoryNames.put(id, safe(category.name));
         QuestEditorModels.CategoryData data = QuestEditorJsonFiles.loadCategory(category.path, id);
         if (data != null) {
            index.categoryDataById.put(id, data);
         }

         if (!id.isBlank() && !"all".equalsIgnoreCase(id)) {
            index.categoryIds.add(id);
         }
      }

      for (QuestEditorModels.NamedEntry subCategory : QuestEditorJsonFiles.listSubCategoryEntries(pack)) {
         QuestEditorModels.SubCategoryData data = QuestEditorJsonFiles.loadSubCategory(subCategory.path, subCategory.id);
         String parent = data == null ? "" : safe(data.category);
         String id = safe(subCategory.id);
         index.subCategoryNames.put(parent + "::" + id, safe(subCategory.name));
         if (data != null) {
            index.subCategoryDataById.put(id, data);
            index.subCategoriesByCategory.computeIfAbsent(parent, ignored -> new ArrayList<>()).add(data);
         }

         if (!id.isBlank()) {
            index.subCategoryIds.add(id);
            if (!parent.isBlank()) {
               index.subCategoryIds.add(parent + "::" + id);
            }
         }
      }

      for (QuestEditorModels.QuestListItem item : listQuestListItems(pack)) {
         QuestEditorModels.QuestEntryData data = item.data;
         if (data != null) {
            String id = safe(data.id).trim();
            if (!id.isBlank() && !index.questIds.add(id)) {
               index.duplicateQuestIds.add(id);
            }

            index.questDataByEntryId.put(safe(item.entry.id), data);
            index.items.add(item);
            index.questsByCategory.computeIfAbsent(safe(data.category).trim(), ignored -> new ArrayList<>()).add(item);
         }
      }

      return index;
   }

   public static List<QuestEditorModels.QuestListItem> listQuestListItems(QuestEditorModels.QuestPack pack) {
      List<QuestEditorModels.QuestListItem> items = new ArrayList<>();
      if (pack != null && pack.questsDir != null && Files.isDirectory(pack.questsDir)) {
         try (DirectoryStream<Path> stream = Files.newDirectoryStream(pack.questsDir, "*.json")) {
            for (Path path : stream) {
               JsonObject obj = QuestEditorJsonFiles.readJson(path);
               if (obj != null) {
                  String fallbackId = QuestEditorJsonFiles.fileId(path);
                  QuestEditorModels.QuestEntryData data = QuestEditorJsonFiles.loadQuest(path, fallbackId, obj);
                  if (data != null) {
                     int order = QuestEditorEntryCodec.parseIntFlexible(obj, "order", 0);
                     String sortKey = String.format(Locale.ROOT, "%06d_%s", order, fallbackId);
                     QuestEditorModels.NamedEntry entry = new QuestEditorModels.NamedEntry(data.id, data.name, data.icon, path, sortKey);
                     items.add(new QuestEditorModels.QuestListItem(entry, data));
                  }
               }
            }
         } catch (IOException var13) {
         }

         items.sort(Comparator.comparing(item -> safe(item.entry.sortKey).toLowerCase(Locale.ROOT)));
         return items;
      } else {
         return items;
      }
   }

   public static void upsertQuestListIndex(QuestEditorModels.QuestListIndex index, JsonObject obj, Path target, Path original) {
      if (index != null && obj != null && target != null) {
         String fallbackId = QuestEditorJsonFiles.fileId(target);
         QuestEditorModels.QuestEntryData loaded = QuestEditorJsonFiles.loadQuest(target, fallbackId, obj);
         if (loaded != null) {
            QuestEditorModels.QuestEntryData data = loaded;

            for (QuestEditorModels.QuestListItem item : index.items) {
               if (item != null
                  && item.entry != null
                  && item.data != null
                  && (target.equals(item.entry.path) || original != null && original.equals(item.entry.path) || loaded.id.equals(item.entry.id))) {
                  copyQuestData(item.data, loaded);
                  data = item.data;
                  break;
               }
            }

            int order = QuestEditorEntryCodec.parseIntFlexible(obj, "order", 0);
            String sortKey = String.format(Locale.ROOT, "%06d_%s", order, fallbackId);
            QuestEditorModels.QuestEntryData indexedData = data;
            QuestEditorModels.NamedEntry entry = new QuestEditorModels.NamedEntry(indexedData.id, indexedData.name, indexedData.icon, target, sortKey);
            index.items
               .removeIf(
                  itemx -> itemx != null
                     && itemx.entry != null
                     && (target.equals(itemx.entry.path) || original != null && original.equals(itemx.entry.path) || indexedData.id.equals(itemx.entry.id))
               );
            index.items.add(new QuestEditorModels.QuestListItem(entry, indexedData));
            index.items.sort(Comparator.comparing(itemx -> safe(itemx.entry.sortKey).toLowerCase(Locale.ROOT)));
            index.questIds.clear();
            index.duplicateQuestIds.clear();
            index.questDataByEntryId.clear();
            index.questsByCategory.clear();

            for (QuestEditorModels.QuestListItem item : index.items) {
               String id = safe(item.data == null ? item.entry.id : item.data.id).trim();
               if (!id.isBlank() && !index.questIds.add(id)) {
                  index.duplicateQuestIds.add(id);
               }

               index.questDataByEntryId.put(safe(item.entry.id), item.data);
               if (item.data != null) {
                  index.questsByCategory.computeIfAbsent(safe(item.data.category).trim(), ignored -> new ArrayList<>()).add(item);
               }
            }
         }
      }
   }

   private static void copyQuestData(QuestEditorModels.QuestEntryData target, QuestEditorModels.QuestEntryData source) {
      target.path = source.path;
      target.id = source.id;
      target.name = source.name;
      target.nameTranslations = source.nameTranslations;
      target.icon = source.icon;
      target.description = source.description;
      target.descriptionTranslations = source.descriptionTranslations;
      target.media = source.media;
      target.category = source.category;
      target.subCategory = source.subCategory;
      target.dependencies = source.dependencies;
      target.incompatibleDependencies = source.incompatibleDependencies;
      target.lockAfterDependency = source.lockAfterDependency;
      target.optional = source.optional;
      target.repeatable = source.repeatable;
      target.autoComplete = source.autoComplete;
      target.hiddenUnderDependency = source.hiddenUnderDependency;
      target.type = source.type;
      target.completionJson = source.completionJson;
      target.rewardJson = source.rewardJson;
      target.treeX = source.treeX;
      target.treeY = source.treeY;
      target.treeBackground = source.treeBackground;
      target.treeOrigin = source.treeOrigin;
      target.importWarnings = source.importWarnings;
   }

   public static QuestEditorQuestOrdering.QuestOrderResult moveQuestWithinGroup(
      QuestEditorModels.QuestPack pack, String questId, QuestEditorModels.MoveDirection direction, Path editingPath
   ) throws IOException {
      if (pack != null && questId != null && !questId.isBlank()) {
         List<QuestEditorModels.NamedEntry> all = QuestEditorJsonFiles.listQuestEntries(pack);
         List<QuestEditorModels.QuestMoveEntry> group = new ArrayList<>();

         for (QuestEditorModels.NamedEntry entry : all) {
            QuestEditorModels.QuestEntryData data = QuestEditorJsonFiles.loadQuest(entry.path, entry.id);
            if (data != null) {
               group.add(new QuestEditorModels.QuestMoveEntry(entry.id, entry.path, safe(data.category), safe(data.subCategory)));
            }
         }

         QuestEditorModels.QuestMoveEntry current = null;

         for (QuestEditorModels.QuestMoveEntry entry : group) {
            if (entry.id.equals(questId)) {
               current = entry;
               break;
            }
         }

         if (current == null) {
            return new QuestEditorQuestOrdering.QuestOrderResult(editingPath, "");
         }

         List<QuestEditorModels.QuestMoveEntry> siblings = new ArrayList<>();

         for (QuestEditorModels.QuestMoveEntry entry : group) {
            if (entry.category.equals(current.category) && entry.subCategory.equals(current.subCategory)) {
               siblings.add(entry);
            }
         }

         if (siblings.size() < 2) {
            return new QuestEditorQuestOrdering.QuestOrderResult(editingPath, "");
         }

         int index = -1;

         for (int i = 0; i < siblings.size(); i++) {
            if (siblings.get(i).id.equals(questId)) {
               index = i;
               break;
            }
         }

         if (index < 0) {
            return new QuestEditorQuestOrdering.QuestOrderResult(editingPath, "");
         } else {
            int targetIndex = direction == QuestEditorModels.MoveDirection.UP ? index - 1 : index + 1;
            if (targetIndex >= 0 && targetIndex < siblings.size()) {
               QuestEditorModels.QuestMoveEntry moving = siblings.remove(index);
               siblings.add(targetIndex, moving);
               return applyQuestOrder(pack, siblings, editingPath);
            } else {
               return new QuestEditorQuestOrdering.QuestOrderResult(editingPath, "");
            }
         }
      } else {
         return new QuestEditorQuestOrdering.QuestOrderResult(editingPath, "");
      }
   }

   public static void moveCategoryByOrder(QuestEditorModels.QuestPack pack, Gson gson, String categoryId, QuestEditorModels.MoveDirection direction) throws IOException {
      if (pack != null && categoryId != null && !categoryId.isBlank()) {
         List<QuestEditorModels.NamedEntry> categories = QuestEditorJsonFiles.listCategoryEntries(pack);
         moveOrderedEntry(pack, gson, categories, categoryId, direction, "order");
      }
   }

   public static void moveSubCategoryByOrder(QuestEditorModels.QuestPack pack, Gson gson, String subCategoryId, QuestEditorModels.MoveDirection direction) throws IOException {
      List<QuestEditorModels.NamedEntry> subCategories = reorderedSubCategories(pack, subCategoryId, direction);
      if (!subCategories.isEmpty()) {
         applyExplicitOrder(pack, gson, subCategories, "order");
      }
   }

   static List<QuestEditorModels.NamedEntry> reorderedSubCategories(
      QuestEditorModels.QuestPack pack, String subCategoryId, QuestEditorModels.MoveDirection direction
   ) {
      if (pack != null && subCategoryId != null && !subCategoryId.isBlank()) {
         List<QuestEditorModels.NamedEntry> subCategories = QuestEditorJsonFiles.listSubCategoryEntries(pack);
         QuestEditorModels.SubCategoryData selected = QuestEditorJsonFiles.loadSubCategory(pack, subCategoryId);
         if (selected == null) {
            return List.of();
         }

         subCategories.removeIf(entry -> {
            QuestEditorModels.SubCategoryData data = QuestEditorJsonFiles.loadSubCategory(entry.path, entry.id);
            return data == null || !safe(selected.category).equals(safe(data.category));
         });
         return !moveEntry(subCategories, subCategoryId, direction) ? List.of() : List.copyOf(subCategories);
      } else {
         return List.of();
      }
   }

   public static String questFileBaseName(String questId, String indexRaw) {
      String id = safe(questId).trim();
      if (id.isBlank()) {
         return id;
      }

      String index = safe(indexRaw).trim();
      return index.isBlank() ? id : index + "-" + id;
   }

   private static QuestEditorQuestOrdering.QuestOrderResult applyQuestOrder(
      QuestEditorModels.QuestPack pack, List<QuestEditorModels.QuestMoveEntry> orderedEntries, Path editingPath
   ) throws IOException {
      if (pack != null && orderedEntries != null && !orderedEntries.isEmpty()) {
         Map<Path, Path> stagedMoves = new LinkedHashMap<>();
         Path updatedEditingPath = editingPath;
         String updatedQuestOrderToken = "";

         for (int i = 0; i < orderedEntries.size(); i++) {
            QuestEditorModels.QuestMoveEntry entry = orderedEntries.get(i);
            String orderToken = String.format(Locale.ROOT, "%02d", i + 1);
            Path target = pack.questsDir.resolve(questFileBaseName(entry.id, orderToken) + ".json");
            if (!entry.path.equals(target)) {
               Path temp = entry.path.resolveSibling(entry.path.getFileName().toString() + ".reorder_tmp");
               int guard = 0;

               while (Files.exists(temp) || stagedMoves.containsKey(temp)) {
                  temp = entry.path.resolveSibling(entry.path.getFileName().toString() + ".reorder_tmp_" + ++guard);
               }

               Files.move(entry.path, temp, StandardCopyOption.REPLACE_EXISTING);
               stagedMoves.put(temp, target);
               if (editingPath != null && editingPath.equals(entry.path)) {
                  updatedEditingPath = target;
                  updatedQuestOrderToken = orderToken;
               }
            }
         }

         for (Entry<Path, Path> move : stagedMoves.entrySet()) {
            Files.move(move.getKey(), move.getValue(), StandardCopyOption.REPLACE_EXISTING);
         }

         return new QuestEditorQuestOrdering.QuestOrderResult(updatedEditingPath, updatedQuestOrderToken);
      } else {
         return new QuestEditorQuestOrdering.QuestOrderResult(editingPath, "");
      }
   }

   private static void moveOrderedEntry(
      QuestEditorModels.QuestPack pack, Gson gson, List<QuestEditorModels.NamedEntry> entries, String id, QuestEditorModels.MoveDirection direction, String key
   ) throws IOException {
      if (moveEntry(entries, id, direction)) {
         applyExplicitOrder(pack, gson, entries, key);
      }
   }

   private static boolean moveEntry(List<QuestEditorModels.NamedEntry> entries, String id, QuestEditorModels.MoveDirection direction) {
      if (entries != null && entries.size() >= 2 && id != null && !id.isBlank() && direction != null) {
         int index = -1;

         for (int i = 0; i < entries.size(); i++) {
            if (id.equals(entries.get(i).id)) {
               index = i;
               break;
            }
         }

         if (index < 0) {
            return false;
         } else {
            int targetIndex = direction == QuestEditorModels.MoveDirection.UP ? index - 1 : index + 1;
            if (targetIndex >= 0 && targetIndex < entries.size()) {
               QuestEditorModels.NamedEntry moving = entries.remove(index);
               entries.add(targetIndex, moving);
               return true;
            } else {
               return false;
            }
         }
      } else {
         return false;
      }
   }

   private static void applyExplicitOrder(QuestEditorModels.QuestPack pack, Gson gson, List<QuestEditorModels.NamedEntry> orderedEntries, String key) throws IOException {
      if (pack != null && orderedEntries != null && !orderedEntries.isEmpty() && key != null && !key.isBlank()) {
         for (int i = 0; i < orderedEntries.size(); i++) {
            QuestEditorModels.NamedEntry entry = orderedEntries.get(i);
            if (entry != null && entry.path != null) {
               JsonObject obj = QuestEditorJsonFiles.readJson(entry.path);
               if (obj != null) {
                  obj.addProperty(key, i);
                  QuestPackStorage.writeJsonAtomically(gson, obj, entry.path);
               }
            }
         }

         QuestEditorPackFiles.backupPack(pack, "reordered");
      }
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }

   public record QuestOrderResult(Path editingPath, String questOrderToken) {
   }
}
