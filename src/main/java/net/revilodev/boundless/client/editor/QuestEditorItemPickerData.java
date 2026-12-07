package net.revilodev.boundless.client.editor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.revilodev.boundless.quest.QuestItemSpec;

public final class QuestEditorItemPickerData {
   private String cachedTagFilterQuery = "";
   private final List<String> cachedFilteredTagIds = new ArrayList<>();
   private final LinkedHashMap<String, QuestEditorModels.PickerPageData> itemPickerPageCache = new LinkedHashMap<String, QuestEditorModels.PickerPageData>(
      16, 0.75F, true
   ) {
      @Override
      protected boolean removeEldestEntry(Entry<String, QuestEditorModels.PickerPageData> eldest) {
         return this.size() > 16;
      }
   };
   private final LinkedHashMap<String, QuestEditorModels.TagPageData> itemTagPageCache = new LinkedHashMap<String, QuestEditorModels.TagPageData>(
      8, 0.75F, true
   ) {
      @Override
      protected boolean removeEldestEntry(Entry<String, QuestEditorModels.TagPageData> eldest) {
         return this.size() > 8;
      }
   };
   private final LinkedHashMap<String, List<Item>> itemTagIconItemCache = new LinkedHashMap<String, List<Item>>(128, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, List<Item>> eldest) {
         return this.size() > 128;
      }
   };

   public Map<String, List<Item>> itemTagIconItemCache() {
      return this.itemTagIconItemCache;
   }

   public void invalidate() {
      this.cachedTagFilterQuery = "";
      this.cachedFilteredTagIds.clear();
      this.itemPickerPageCache.clear();
      this.itemTagPageCache.clear();
      this.itemTagIconItemCache.clear();
   }

   public String pickerSelectionId(ItemStack stack, QuestEditorModels.PickerMode pickerMode, QuestEditorModels.ItemPickerTab itemPickerTab, Minecraft minecraft) {
      if (stack != null && !stack.isEmpty()) {
         Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
         if (key == null) {
            return "";
         } else if (pickerMode == QuestEditorModels.PickerMode.ITEMS && itemPickerTab == QuestEditorModels.ItemPickerTab.INVENTORY) {
            String components = this.safe(
                  QuestItemSpec.describeStackComponents(stack, minecraft != null && minecraft.level != null ? minecraft.level.registryAccess() : null)
               )
               .trim();
            return !components.isBlank() && !"{}".equals(components) ? key + components : key.toString();
         } else {
            return key.toString();
         }
      } else {
         return "";
      }
   }

   public QuestEditorItemPickerData.PickerPageResult currentPickerPageData(QuestEditorItemPickerData.PickerPageRequest request) {
      if (request == null) {
         return new QuestEditorItemPickerData.PickerPageResult(0, new QuestEditorModels.PickerPageData(0, List.of(), List.of()));
      }

      if (request.pickerMode == QuestEditorModels.PickerMode.ITEMS && request.itemPickerTab == QuestEditorModels.ItemPickerTab.TAGS) {
         QuestEditorItemPickerData.TagPageResult tagPage = this.currentTagPageData(
            request.itemPickerPage, request.itemPickerSearchQuery, request.pageSize, request.suggestionCaches
         );
         List<ItemStack> items = new ArrayList<>(tagPage.data.entries().size());
         List<String> ids = new ArrayList<>(tagPage.data.entries().size());

         for (QuestEditorModels.TagPageEntry entry : tagPage.data.entries()) {
            items.add(entry.icon());
            ids.add(entry.tagId());
         }

         return new QuestEditorItemPickerData.PickerPageResult(tagPage.page, new QuestEditorModels.PickerPageData(tagPage.data.totalCount(), items, ids));
      } else {
         String query = this.safe(request.itemPickerSearchQuery).trim().toLowerCase(Locale.ROOT);
         String cacheKey = request.pickerMode + "|" + request.itemPickerTab + "|" + request.itemPickerPage + "|" + query;
         if (request.pickerMode != QuestEditorModels.PickerMode.ITEMS || request.itemPickerTab != QuestEditorModels.ItemPickerTab.INVENTORY) {
            QuestEditorModels.PickerPageData cached = this.itemPickerPageCache.get(cacheKey);
            if (cached != null) {
               return new QuestEditorItemPickerData.PickerPageResult(request.itemPickerPage, cached);
            }
         }

         int start = request.itemPickerPage * request.pageSize;
         List<ItemStack> items = new ArrayList<>(request.pageSize);
         List<String> ids = new ArrayList<>(request.pageSize);
         int matched = 0;
         switch (request.pickerMode) {
            case ITEMS:
               if (request.itemPickerTab == QuestEditorModels.ItemPickerTab.CREATIVE) {
                  for (String id : request.suggestionCaches.itemSuggestions()) {
                     if (!"minecraft:air".equals(id) && (query.isBlank() || id.contains(query))) {
                        Identifier rl = Identifier.tryParse(id);
                        if (rl != null) {
                           Item item = (Item)BuiltInRegistries.ITEM.getOptional(rl).orElse(null);
                           if (item != null && item != Items.AIR) {
                              if (matched >= start && items.size() < request.pageSize) {
                                 items.add(new ItemStack(item));
                                 ids.add(id);
                              }

                              matched++;
                           }
                        }
                     }
                  }
               } else if (request.minecraft != null && request.minecraft.player != null) {
                  for (ItemStack stack : request.minecraft.player.getInventory().getNonEquipmentItems()) {
                     if (stack != null && !stack.isEmpty() && stack.getItem() != Items.AIR) {
                        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                        if (query.isBlank() || id.contains(query)) {
                           if (matched >= start && items.size() < request.pageSize) {
                              items.add(stack.copy());
                              ids.add(id);
                           }

                           matched++;
                        }
                     }
                  }
               }
               break;
            case EFFECTS:
               for (String effectId : request.suggestionCaches.effectSuggestions()) {
                  if (query.isBlank() || effectId.toLowerCase(Locale.ROOT).contains(query)) {
                     if (matched >= start && items.size() < request.pageSize) {
                        items.add(QuestEditorItemIcons.effectIconStack(effectId));
                        ids.add(effectId);
                     }

                     matched++;
                  }
               }
               break;
            case MOBS:
               for (String mobId : request.suggestionCaches.entitySuggestions()) {
                  if (request.suggestionCaches.isSelectableMobEntityId(mobId) && (query.isBlank() || mobId.toLowerCase(Locale.ROOT).contains(query))) {
                     if (matched >= start && items.size() < request.pageSize) {
                        ItemStack egg = QuestEditorItemIcons.mobEggIconStack(mobId);
                        items.add(egg.isEmpty() ? new ItemStack(Items.EGG) : egg);
                        ids.add(mobId);
                     }

                     matched++;
                  }
               }
         }

         QuestEditorModels.PickerPageData created = new QuestEditorModels.PickerPageData(matched, items, ids);
         if (request.pickerMode != QuestEditorModels.PickerMode.ITEMS || request.itemPickerTab != QuestEditorModels.ItemPickerTab.INVENTORY) {
            this.itemPickerPageCache.put(cacheKey, created);
         }

         return new QuestEditorItemPickerData.PickerPageResult(request.itemPickerPage, created);
      }
   }

   private QuestEditorItemPickerData.TagPageResult currentTagPageData(
      int itemPickerPage, String itemPickerSearchQuery, int pageSize, QuestEditorSuggestionCaches suggestionCaches
   ) {
      List<String> filtered = this.itemTagPickerIds(itemPickerSearchQuery, suggestionCaches);
      int maxPage = Math.max(0, (filtered.size() - 1) / pageSize);
      int page = Math.max(0, Math.min(itemPickerPage, maxPage));
      String cacheKey = page + "|" + this.safe(itemPickerSearchQuery).trim().toLowerCase(Locale.ROOT);
      QuestEditorModels.TagPageData cached = this.itemTagPageCache.get(cacheKey);
      if (cached != null) {
         return new QuestEditorItemPickerData.TagPageResult(page, cached);
      }

      int start = page * pageSize;
      int end = Math.min(filtered.size(), start + pageSize);
      List<QuestEditorModels.TagPageEntry> entries = new ArrayList<>();

      for (int i = start; i < end; i++) {
         String tagId = filtered.get(i);
         entries.add(
            new QuestEditorModels.TagPageEntry(tagId, QuestEditorItemIcons.itemTagIconStack(tagId, this.itemTagIconItemCache), Component.literal(tagId))
         );
      }

      QuestEditorModels.TagPageData created = new QuestEditorModels.TagPageData(filtered.size(), entries);
      this.itemTagPageCache.put(cacheKey, created);
      return new QuestEditorItemPickerData.TagPageResult(page, created);
   }

   private List<String> itemTagPickerIds(String itemPickerSearchQuery, QuestEditorSuggestionCaches suggestionCaches) {
      String query = this.safe(itemPickerSearchQuery).trim().toLowerCase(Locale.ROOT);
      if (query.equals(this.cachedTagFilterQuery) && !this.cachedFilteredTagIds.isEmpty()) {
         return this.cachedFilteredTagIds;
      }

      this.cachedTagFilterQuery = query;
      this.cachedFilteredTagIds.clear();

      for (String tagId : suggestionCaches.itemTagSuggestions()) {
         String lower = tagId.toLowerCase(Locale.ROOT);
         if (query.isBlank() || lower.contains(query)) {
            this.cachedFilteredTagIds.add(tagId);
         }
      }

      return this.cachedFilteredTagIds;
   }

   private String safe(String value) {
      return value == null ? "" : value;
   }

   public static final class PickerPageRequest {
      public final QuestEditorModels.PickerMode pickerMode;
      public final QuestEditorModels.ItemPickerTab itemPickerTab;
      public final int itemPickerPage;
      public final String itemPickerSearchQuery;
      public final int pageSize;
      public final QuestEditorSuggestionCaches suggestionCaches;
      public final Minecraft minecraft;

      public PickerPageRequest(
         QuestEditorModels.PickerMode pickerMode,
         QuestEditorModels.ItemPickerTab itemPickerTab,
         int itemPickerPage,
         String itemPickerSearchQuery,
         int pageSize,
         QuestEditorSuggestionCaches suggestionCaches,
         Minecraft minecraft
      ) {
         this.pickerMode = pickerMode;
         this.itemPickerTab = itemPickerTab;
         this.itemPickerPage = itemPickerPage;
         this.itemPickerSearchQuery = itemPickerSearchQuery == null ? "" : itemPickerSearchQuery;
         this.pageSize = pageSize;
         this.suggestionCaches = suggestionCaches;
         this.minecraft = minecraft;
      }
   }

   public record PickerPageResult(int page, QuestEditorModels.PickerPageData data) {
   }

   private record TagPageResult(int page, QuestEditorModels.TagPageData data) {
   }
}
