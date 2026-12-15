package net.revilodev.boundless.client.editor;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.revilodev.boundless.quest.QuestData;

public final class QuestEditorSuggestionCaches {
   private final List<String> itemIds = new ArrayList<>();
   private final List<String> itemTagIds = new ArrayList<>();
   private final List<String> entityIds = new ArrayList<>();
   private final List<String> effectIds = new ArrayList<>();
   private final List<String> advancementIds = new ArrayList<>();
   private final List<String> lootTableIds = new ArrayList<>();
   private final List<String> biomeIds = new ArrayList<>();
   private final List<String> dimensionIds = new ArrayList<>();
   private final List<String> observeIds = new ArrayList<>();

   public List<String> itemSuggestions() {
      this.ensureItemIdCache();
      return this.itemIds;
   }

   public List<String> itemTagSuggestions() {
      this.ensureItemTagIdCache();
      return this.itemTagIds;
   }

   public List<String> entitySuggestions() {
      this.ensureEntityIdCache();
      return this.entityIds;
   }

   public List<String> effectSuggestions() {
      this.ensureEffectIdCache();
      return this.effectIds;
   }

   public List<String> observeSuggestions() {
      this.ensureObserveIdCache();
      return this.observeIds;
   }

   public List<String> biomeSuggestions() {
      this.ensureBiomeIdCache();
      return this.biomeIds;
   }

   public List<String> dimensionSuggestions() {
      this.ensureDimensionIdCache();
      return this.dimensionIds;
   }

   public List<String> advancementSuggestions() {
      this.ensureAdvancementIdCache();
      return this.advancementIds;
   }

   public List<String> lootTableSuggestions(QuestEditorModels.QuestPack currentPack) {
      this.ensureLootTableIdCache(currentPack);
      if (this.lootTableIds.isEmpty()) {
         this.populateFallbackLootTables(this.lootTableIds);
      }

      return this.lootTableIds;
   }

   public String computeIconSuggestion(String raw) {
      if (raw == null) {
         return "";
      }

      String input = raw.trim().toLowerCase(Locale.ROOT);
      if (input.isBlank()) {
         return "";
      }

      this.ensureItemIdCache();
      String suggestion = this.findSuggestion(this.itemIds, input);
      return suggestion == null ? "" : suggestion;
   }

   public void clearPackScopedCaches() {
      this.advancementIds.clear();
      this.lootTableIds.clear();
      this.biomeIds.clear();
      this.dimensionIds.clear();
      this.observeIds.clear();
   }

   public boolean isSelectableMobEntityId(String entityId) {
      Identifier rl = Identifier.tryParse(this.safe(entityId).trim());
      return rl == null ? false : BuiltInRegistries.ENTITY_TYPE.getOptional(rl).map(type -> type.getCategory() != MobCategory.MISC).orElse(false);
   }

   private void ensureItemIdCache() {
      if (this.itemIds.isEmpty()) {
         for (Identifier rl : BuiltInRegistries.ITEM.keySet()) {
            if (rl != null) {
               this.itemIds.add(rl.toString());
            }
         }

         this.itemIds.sort(String::compareTo);
      }
   }

   private void ensureItemTagIdCache() {
      if (this.itemTagIds.isEmpty()) {
         BuiltInRegistries.ITEM
            .getTags()
            .map(named -> named.key().location())
            .filter(Objects::nonNull)
            .map(rl -> "#" + rl)
            .distinct()
            .sorted(String::compareTo)
            .forEach(this.itemTagIds::add);
         BuiltInRegistries.BLOCK
            .getTags()
            .map(named -> named.key().location())
            .filter(Objects::nonNull)
            .map(rl -> "#" + rl)
            .filter(tag -> !this.itemTagIds.contains(tag))
            .sorted(String::compareTo)
            .forEach(this.itemTagIds::add);
      }
   }

   private void ensureEntityIdCache() {
      if (this.entityIds.isEmpty()) {
         for (Identifier rl : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (rl != null) {
               this.entityIds.add(rl.toString());
            }
         }

         this.entityIds.sort(String::compareTo);
      }
   }

   private void ensureEffectIdCache() {
      if (this.effectIds.isEmpty()) {
         for (Identifier rl : BuiltInRegistries.MOB_EFFECT.keySet()) {
            if (rl != null) {
               this.effectIds.add(rl.toString());
            }
         }

         this.effectIds.sort(String::compareTo);
      }
   }

   private void ensureObserveIdCache() {
      if (this.observeIds.isEmpty()) {
         for (Identifier rl : BuiltInRegistries.ITEM.keySet()) {
            if (rl != null && !"minecraft:air".equals(rl.toString()) && !this.observeIds.contains(rl.toString())) {
               this.observeIds.add(rl.toString());
            }
         }

         for (Identifier rl : BuiltInRegistries.BLOCK.keySet()) {
            if (rl != null && !"minecraft:air".equals(rl.toString()) && !this.observeIds.contains(rl.toString())) {
               this.observeIds.add(rl.toString());
            }
         }

         this.ensureEntityIdCache();

         for (String entityId : this.entityIds) {
            if (this.isSelectableMobEntityId(entityId) && !this.observeIds.contains(entityId)) {
               this.observeIds.add(entityId);
            }
         }

         BuiltInRegistries.BLOCK.getTags()
            .map(named -> named.key().location())
            .filter(Objects::nonNull)
            .map(rl -> "#" + rl)
            .forEach(tag -> {
               if (!this.observeIds.contains(tag)) {
                  this.observeIds.add(tag);
               }
            });

         this.observeIds.sort(String::compareTo);
      }
   }

   private void ensureBiomeIdCache() {
      if (this.biomeIds.isEmpty()) {
         Minecraft minecraft = Minecraft.getInstance();
         if (minecraft != null && minecraft.level != null) {
            minecraft.level.registryAccess().lookupOrThrow(Registries.BIOME).listElementIds().forEach(key -> this.biomeIds.add(key.identifier().toString()));
         }

         this.biomeIds.sort(String::compareTo);
      }
   }

   private void ensureDimensionIdCache() {
      if (this.dimensionIds.isEmpty()) {
         Minecraft minecraft = Minecraft.getInstance();
         if (minecraft != null && minecraft.getConnection() != null) {
            for (ResourceKey<Level> levelKey : minecraft.getConnection().levels()) {
               if (levelKey != null) {
                  this.dimensionIds.add(levelKey.identifier().toString());
               }
            }
         } else if (minecraft != null && minecraft.level != null) {
            this.dimensionIds.add(minecraft.level.dimension().identifier().toString());
         }

         this.dimensionIds.sort(String::compareTo);
      }
   }

   private void ensureAdvancementIdCache() {
      if (this.advancementIds.isEmpty()) {
         for (QuestData.Quest quest : QuestData.all()) {
            if (quest != null && quest.completion != null && quest.completion.targets != null) {
               for (QuestData.Target target : quest.completion.targets) {
                  if (target != null && target.isAdvancement() && target.id != null && !target.id.isBlank() && !this.advancementIds.contains(target.id)) {
                     this.advancementIds.add(target.id);
                  }
               }
            }
         }

         if (Minecraft.getInstance().getConnection() != null) {
            try {
               Object advancements = Minecraft.getInstance().getConnection().getAdvancements();
               Object tree = this.invokeObject(advancements, "getTree", "tree");
               Object roots = this.invokeObject(tree, "roots", "getRoots");
               if (roots instanceof Iterable) {
                  for (Object node : (Iterable)roots) {
                     this.collectAdvancementNodeIds(node);
                  }
               }
            } catch (Exception var7) {
            }
         }

         this.advancementIds.sort(String::compareTo);
      }
   }

   private void collectAdvancementNodeIds(Object node) {
      if (node != null) {
         Object holder = this.invokeObject(node, "holder", "getHolder", "advancement");
         Object id = this.invokeObject(holder, "id", "getId");
         if (id != null) {
            String sid = id.toString();
            if (!sid.isBlank() && !this.advancementIds.contains(sid)) {
               this.advancementIds.add(sid);
            }
         }

         Object children = this.invokeObject(node, "children", "getChildren");
         if (children instanceof Iterable) {
            for (Object child : (Iterable)children) {
               this.collectAdvancementNodeIds(child);
            }
         }
      }
   }

   private void ensureLootTableIdCache(QuestEditorModels.QuestPack currentPack) {
      if (this.lootTableIds.isEmpty()) {
         Set<String> found = new LinkedHashSet<>();

         try {
            Minecraft.getInstance()
               .getResourceManager()
               .listResources("loot_tables", path -> path != null && path.getPath().endsWith(".json"))
               .keySet()
               .forEach(rl -> this.addLootTableIdentifier(rl, found));
            Minecraft.getInstance()
               .getResourceManager()
               .listResources("loot_table", path -> path != null && path.getPath().endsWith(".json"))
               .keySet()
               .forEach(rl -> this.addLootTableIdentifier(rl, found));
         } catch (Exception var8) {
         }

         this.collectLootTablesFromVersionJar(found);
         if (currentPack != null && currentPack.root != null) {
            this.collectLootTablesFromDirectory(currentPack.root, found);
         }

         Path rpRoot = QuestEditorPackFiles.resourcePacksRoot();
         if (Files.isDirectory(rpRoot)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(rpRoot)) {
               for (Path entry : stream) {
                  if (entry != null && Files.exists(entry)) {
                     if (Files.isDirectory(entry)) {
                        this.collectLootTablesFromDirectory(entry, found);
                     } else if (entry.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) {
                        this.collectLootTablesFromZip(entry, found);
                     }
                  }
               }
            } catch (IOException var10) {
            }
         }

         this.lootTableIds.addAll(found);
         this.lootTableIds.sort(String::compareTo);
      }
   }

   private void collectLootTablesFromDirectory(Path root, Set<String> out) {
      if (root != null && out != null && Files.isDirectory(root)) {
         try (Stream<Path> walk = Files.walk(root)) {
            walk.filter(x$0 -> Files.isRegularFile(x$0)).forEach(path -> this.addLootTablePath(root.relativize(path).toString().replace('\\', '/'), out));
         } catch (IOException var8) {
         }
      }
   }

   private void collectLootTablesFromZip(Path zipPath, Set<String> out) {
      if (zipPath != null && out != null && Files.exists(zipPath)) {
         try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            zip.stream().map(ZipEntry::getName).filter(Objects::nonNull).map(name -> name.replace('\\', '/')).forEach(name -> this.addLootTablePath(name, out));
         } catch (IOException var8) {
         }
      }
   }

   private void collectLootTablesFromVersionJar(Set<String> out) {
      if (out != null) {
         Path versionsRoot = Minecraft.getInstance().gameDirectory.toPath().resolve("versions");
         Path jarPath = null;

         try {
            String version = SharedConstants.getCurrentVersion().name();
            if (version != null && !version.isBlank()) {
               Path exact = versionsRoot.resolve(version).resolve(version + ".jar");
               if (Files.exists(exact)) {
                  jarPath = exact;
               }
            }
         } catch (Exception var11) {
         }

         if (jarPath == null && Files.isDirectory(versionsRoot)) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(versionsRoot)) {
               List<Path> candidates = new ArrayList<>();

               for (Path entry : stream) {
                  if (entry != null && Files.isDirectory(entry)) {
                     String name = entry.getFileName().toString();
                     if (name.startsWith("1.21")) {
                        Path candidate = entry.resolve(name + ".jar");
                        if (Files.exists(candidate)) {
                           candidates.add(candidate);
                        }
                     }
                  }
               }

               candidates.sort(Comparator.comparing(Path::toString).reversed());
               if (!candidates.isEmpty()) {
                  jarPath = candidates.get(0);
               }
            } catch (IOException var13) {
            }
         }

         if (jarPath != null) {
            this.collectLootTablesFromZip(jarPath, out);
         }
      }
   }

   private void addLootTablePath(String path, Set<String> out) {
      if (path != null && out != null) {
         String clean = path.replace('\\', '/');
         if (clean.endsWith(".json") && clean.startsWith("data/")) {
            String marker;
            if (clean.contains("/loot_tables/")) {
               marker = "/loot_tables/";
            } else {
               if (!clean.contains("/loot_table/")) {
                  return;
               }

               marker = "/loot_table/";
            }

            int namespaceStart = "data/".length();
            int markerIndex = clean.indexOf(marker, namespaceStart);
            if (markerIndex > namespaceStart) {
               String namespace = clean.substring(namespaceStart, markerIndex);
               String idPath = clean.substring(markerIndex + marker.length(), clean.length() - ".json".length());
               if (!namespace.isBlank() && !idPath.isBlank()) {
                  this.addLootTableId(namespace, idPath, out);
               }
            }
         }
      }
   }

   private void addLootTableIdentifier(Identifier rl, Set<String> out) {
      if (rl != null && out != null) {
         String path = rl.getPath();
         if (path != null && !path.isBlank()) {
            String marker;
            if (path.startsWith("loot_tables/")) {
               marker = "loot_tables/";
            } else {
               if (!path.startsWith("loot_table/")) {
                  return;
               }

               marker = "loot_table/";
            }

            String idPath = path.substring(marker.length());
            if (idPath.endsWith(".json")) {
               idPath = idPath.substring(0, idPath.length() - ".json".length());
            }

            this.addLootTableId(rl.getNamespace(), idPath, out);
         }
      }
   }

   private void addLootTableId(String namespace, String idPath, Set<String> out) {
      if (namespace != null && !namespace.isBlank() && idPath != null && !idPath.isBlank() && out != null) {
         String normalizedPath = idPath.replace('\\', '/');
         if (normalizedPath.startsWith("chests/") || normalizedPath.startsWith("entities/")) {
            if ("minecraft".equals(namespace)) {
               out.add(normalizedPath);
            } else {
               out.add(namespace + ":" + normalizedPath);
            }
         }
      }
   }

   private void populateFallbackLootTables(List<String> out) {
      if (out != null) {
         Set<String> found = new LinkedHashSet<>(out);
         String[] chestDefaults = new String[]{
            "chests/abandoned_mineshaft",
            "chests/ancient_city",
            "chests/ancient_city_ice_box",
            "chests/bastion_bridge",
            "chests/bastion_hoglin_stable",
            "chests/bastion_other",
            "chests/bastion_treasure",
            "chests/buried_treasure",
            "chests/desert_pyramid",
            "chests/end_city_treasure",
            "chests/igloo_chest",
            "chests/jungle_temple",
            "chests/jungle_temple_dispenser",
            "chests/nether_bridge",
            "chests/pillager_outpost",
            "chests/ruined_portal",
            "chests/shipwreck_map",
            "chests/shipwreck_supply",
            "chests/shipwreck_treasure",
            "chests/simple_dungeon",
            "chests/spawn_bonus_chest",
            "chests/stronghold_corridor",
            "chests/stronghold_crossing",
            "chests/stronghold_library",
            "chests/trial_chambers/corridor",
            "chests/trial_chambers/entrance",
            "chests/trial_chambers/intersection",
            "chests/trial_chambers/reward",
            "chests/trial_chambers/reward_common",
            "chests/trial_chambers/reward_ominous",
            "chests/trial_chambers/supply",
            "chests/underwater_ruin_big",
            "chests/underwater_ruin_small",
            "chests/village/village_armorer",
            "chests/village/village_butcher",
            "chests/village/village_cartographer",
            "chests/village/village_desert_house",
            "chests/village/village_fisher",
            "chests/village/village_fletcher",
            "chests/village/village_mason",
            "chests/village/village_plains_house",
            "chests/village/village_savanna_house",
            "chests/village/village_shepherd",
            "chests/village/village_snowy_house",
            "chests/village/village_taiga_house",
            "chests/village/village_tannery",
            "chests/village/village_temple",
            "chests/village/village_toolsmith",
            "chests/village/village_weaponsmith",
            "chests/woodland_mansion"
         };

         for (String chest : chestDefaults) {
            found.add(chest);
         }

         for (Identifier rl : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (rl != null) {
               found.add("entities/" + rl.getPath());
            }
         }

         out.clear();
         out.addAll(found);
         out.sort(String::compareTo);
      }
   }

   private String findSuggestion(List<String> cache, String prefix) {
      if (cache != null && !cache.isEmpty() && prefix != null && !prefix.isBlank()) {
         String p = prefix.toLowerCase(Locale.ROOT);

         for (String id : cache) {
            String low = id.toLowerCase(Locale.ROOT);
            if (low.startsWith(p)) {
               return id;
            }

            int colon = low.indexOf(58);
            if (colon >= 0 && colon + 1 < low.length() && low.substring(colon + 1).startsWith(p)) {
               return id;
            }
         }

         return "";
      } else {
         return "";
      }
   }

   private Object invokeObject(Object target, String... methods) {
      if (target != null && methods != null) {
         for (String method : methods) {
            if (method != null && !method.isBlank()) {
               try {
                  Method m = target.getClass().getMethod(method);
                  Object value = m.invoke(target);
                  if (value != null) {
                     return value;
                  }
               } catch (Exception var9) {
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private String safe(String value) {
      return value == null ? "" : value;
   }
}
