package net.revilodev.boundless.client.editor;

public final class QuestEditorStateSignatures {
   private QuestEditorStateSignatures() {
   }

   public static String signature(QuestEditorModels.EditorType editorType, QuestEditorStateSignatures.SignatureFields fields) {
      if (fields == null) {
         fields = new QuestEditorStateSignatures.SignatureFields();
      }
      return switch (editorType) {
         case PACK_CREATE -> "pack|" + safe(fields.packName) + "|" + safe(fields.packNamespace);
         case PACK_OPTIONS -> "pack-options|" + safe(fields.packName) + "|" + safe(fields.packIconPath) + "|" + safe(fields.packDescription);
         case CATEGORY -> "category|"
            + safe(fields.categoryId)
            + "|"
            + safe(fields.categoryName)
            + "|"
            + safe(fields.categoryNameTranslations)
            + "|"
            + safe(fields.categoryIcon)
            + "|"
            + fields.categoryTreeLayout
            + "|"
            + safe(fields.categoryBackground)
            + "|"
            + fields.categoryBackgroundTileScale
            + "|"
            + fields.categoryBackgroundDarkening
            + "|"
            + fields.categoryBackgroundDarkeningOpacity
            + "|"
            + safe(fields.categoryDependency)
            + "|"
            + fields.categoryAutoComplete;
         case SUBCATEGORY -> "subcategory|"
            + safe(fields.subCategoryId)
            + "|"
            + safe(fields.subCategoryParent)
            + "|"
            + safe(fields.subCategoryName)
            + "|"
            + safe(fields.subCategoryNameTranslations)
            + "|"
            + safe(fields.subCategoryIcon)
            + "|"
            + fields.subCategoryDefaultOpen;
         case QUEST -> "quest|"
            + safe(fields.questId)
            + "|"
            + safe(fields.questOrderToken)
            + "|"
            + safe(fields.questName)
            + "|"
            + safe(fields.questNameTranslations)
            + "|"
            + safe(fields.questIcon)
            + "|"
            + safe(fields.questDescription)
            + "|"
            + safe(fields.questDescriptionTranslations)
            + "|"
            + safe(fields.questMedia)
            + "|"
            + safe(fields.questCategory)
            + "|"
            + safe(fields.questSubCategory)
            + "|"
            + safe(fields.questDependencies)
            + "|"
            + fields.questDependencyLock
            + "|"
            + fields.questOptional
            + "|"
            + fields.questRepeatable
            + "|"
            + fields.questAutoComplete
            + "|"
            + fields.questHiddenUnderDependency
            + "|"
            + safe(fields.questCompletion)
            + "|"
            + safe(fields.questReward)
            + "|"
            + safe(fields.loadedQuestType);
         case NONE -> "";
      };
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }

   public static final class SignatureFields {
      public String packName = "";
      public String packNamespace = "";
      public String packIconPath = "";
      public String packDescription = "";
      public String categoryId = "";
      public String categoryName = "";
      public String categoryNameTranslations = "";
      public String categoryIcon = "";
      public boolean categoryTreeLayout;
      public String categoryBackground = "";
      public float categoryBackgroundTileScale = 0.5F;
      public boolean categoryBackgroundDarkening;
      public float categoryBackgroundDarkeningOpacity = 0.45F;
      public String categoryDependency = "";
      public boolean categoryAutoComplete;
      public String subCategoryId = "";
      public String subCategoryParent = "";
      public String subCategoryName = "";
      public String subCategoryNameTranslations = "";
      public String subCategoryIcon = "";
      public boolean subCategoryDefaultOpen;
      public String questId = "";
      public String questOrderToken = "";
      public String questName = "";
      public String questNameTranslations = "";
      public String questIcon = "";
      public String questDescription = "";
      public String questDescriptionTranslations = "";
      public String questMedia = "";
      public String questCategory = "";
      public String questSubCategory = "";
      public String questDependencies = "";
      public boolean questDependencyLock;
      public boolean questOptional;
      public boolean questRepeatable;
      public boolean questAutoComplete;
      public boolean questHiddenUnderDependency;
      public String questCompletion = "";
      public String questReward = "";
      public String loadedQuestType = "";
   }
}
