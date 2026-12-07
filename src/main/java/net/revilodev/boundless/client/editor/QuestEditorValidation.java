package net.revilodev.boundless.client.editor;

import java.nio.file.Path;
import java.util.Collection;
import java.util.Set;
import java.util.function.Consumer;

public final class QuestEditorValidation {
   private QuestEditorValidation() {
   }

   public static QuestEditorModels.ValidationSnapshot currentSnapshot(QuestEditorValidation.ValidationRequest request) {
      if (request == null) {
         return null;
      } else {
         return request.previousSnapshot != null
               && request.previousSnapshot
                  .matches(
                     request.editorType,
                     request.packName,
                     request.editingPathString,
                     request.questId,
                     request.questName,
                     request.categoryDependency,
                     request.parentCategory,
                     request.questCategory,
                     request.questSubCategory,
                     request.dependencyRaw,
                     request.completionRaw,
                     request.rewardRaw
                  )
            ? request.previousSnapshot
            : new QuestEditorModels.ValidationSnapshot(
               request.editorType,
               request.packName,
               request.editingPathString,
               request.questId,
               request.questName,
               request.categoryDependency,
               request.parentCategory,
               request.questCategory,
               request.questSubCategory,
               request.dependencyRaw,
               request.completionRaw,
               request.rewardRaw,
               request.invalidQuestIdOverride != null
                  ? request.invalidQuestIdOverride
                  : computeInvalidQuestId(request.editorType, request.questId, request.hasCurrentPack, request.questEntries, request.editingPath),
               computeInvalidQuestName(request.editorType, request.questName),
               isMissingQuestId(request.categoryDependency, request.hasCurrentPack, request.questIdCache),
               isMissingCategoryId(request.parentCategory, request.hasCurrentPack, request.categoryIdCache),
               request.questCategory.isBlank() || isMissingCategoryId(request.questCategory, request.hasCurrentPack, request.categoryIdCache),
               isMissingSubCategoryId(request.questSubCategory, request.parentQuestCategory, request.hasCurrentPack, request.subCategoryIdCache),
               computeInvalidQuestDependencies(request.dependencyRaw, request.hasCurrentPack, request.questPackDependencySuggestionCache),
               !request.completionRaw.isBlank() && QuestEditorEntryCodec.parseCompletionEntries(request.completionRaw, false, request.errorHandler) == null,
               !request.rewardRaw.isBlank() && QuestEditorEntryCodec.parseRewardEntries(request.rewardRaw, false, request.errorHandler) == null
            );
      }
   }

   public static boolean computeInvalidQuestId(
      QuestEditorModels.EditorType editorType, String questId, boolean hasCurrentPack, Iterable<QuestEditorModels.NamedEntry> questEntries, Path editingPath
   ) {
      return editorType == QuestEditorModels.EditorType.QUEST
         && (safe(questId).trim().isBlank() || isDuplicateQuestId(questId, hasCurrentPack, questEntries, editingPath));
   }

   public static boolean computeInvalidQuestName(QuestEditorModels.EditorType editorType, String questName) {
      return editorType == QuestEditorModels.EditorType.QUEST && safe(questName).trim().isBlank();
   }

   public static boolean computeInvalidQuestDependencies(String dependencyRaw, boolean hasCurrentPack, Collection<String> dependencyCache) {
      if (hasCurrentPack && !safe(dependencyRaw).trim().isBlank()) {
         for (String dependency : QuestEditorEntryCodec.extractEntryLines(dependencyRaw)) {
            if (!dependency.isBlank() && !dependencyCache.contains(dependency)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean isMissingCategoryId(String raw, boolean hasCurrentPack, Set<String> categoryIdCache) {
      if (!hasCurrentPack) {
         return false;
      }

      String id = safe(raw).trim();
      return id.isBlank() ? false : !categoryIdCache.contains(id);
   }

   public static boolean isMissingQuestId(String raw, boolean hasCurrentPack, Set<String> questIdCache) {
      if (!hasCurrentPack) {
         return false;
      }

      String id = safe(raw).trim();
      return id.isBlank() ? false : !questIdCache.contains(id);
   }

   public static boolean isMissingSubCategoryId(String raw, String category, boolean hasCurrentPack, Set<String> subCategoryIdCache) {
      if (!hasCurrentPack) {
         return false;
      }

      String id = safe(raw).trim();
      if (id.isBlank()) {
         return false;
      }

      String categoryId = safe(category).trim();
      if (!categoryId.isBlank()) {
         boolean hasExact = subCategoryIdCache.contains(categoryId + "::" + id);
         boolean hasWildcard = subCategoryIdCache.contains("::" + id);
         if (hasExact || hasWildcard) {
            return false;
         }
      }

      return !subCategoryIdCache.contains(id);
   }

   public static boolean isDuplicateQuestId(String questIdRaw, boolean hasCurrentPack, Iterable<QuestEditorModels.NamedEntry> questEntries, Path editingPath) {
      if (!hasCurrentPack) {
         return false;
      }

      String questId = safe(questIdRaw).trim();
      if (questId.isBlank()) {
         return false;
      }

      int matches = 0;
      boolean matchedEditingPath = false;

      for (QuestEditorModels.NamedEntry entry : questEntries) {
         if (entry != null && entry.id != null && questId.equals(entry.id)) {
            matches++;
            if (samePath(editingPath, entry.path)) {
               matchedEditingPath = true;
            }
         }
      }

      return editingPath != null && matchedEditingPath ? matches > 1 : matches > 0;
   }

   public static boolean samePath(Path first, Path second) {
      return first != null && second != null ? first.toAbsolutePath().normalize().equals(second.toAbsolutePath().normalize()) : false;
   }

   public static boolean isDuplicateQuestIdAcrossPack(String questIdRaw, boolean hasCurrentPack, Iterable<QuestEditorModels.NamedEntry> questEntries) {
      if (!hasCurrentPack) {
         return false;
      }

      String questId = safe(questIdRaw).trim();
      if (questId.isBlank()) {
         return false;
      }

      int matches = 0;

      for (QuestEditorModels.NamedEntry entry : questEntries) {
         if (entry != null && entry.id != null && questId.equals(entry.id)) {
            if (++matches > 1) {
               return true;
            }
         }
      }

      return false;
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }

   public static final class ValidationRequest {
      public QuestEditorModels.ValidationSnapshot previousSnapshot;
      public QuestEditorModels.EditorType editorType;
      public boolean hasCurrentPack;
      public String packName = "";
      public String editingPathString = "";
      public Path editingPath;
      public String questId = "";
      public String questName = "";
      public String categoryDependency = "";
      public String parentCategory = "";
      public String questCategory = "";
      public String questSubCategory = "";
      public String parentQuestCategory = "";
      public String dependencyRaw = "";
      public String completionRaw = "";
      public String rewardRaw = "";
      public Set<String> categoryIdCache = Set.of();
      public Set<String> subCategoryIdCache = Set.of();
      public Set<String> questIdCache = Set.of();
      public Collection<String> questPackDependencySuggestionCache = Set.of();
      public Iterable<QuestEditorModels.NamedEntry> questEntries = Set.of();
      public Boolean invalidQuestIdOverride;
      public Consumer<String> errorHandler;
   }
}
