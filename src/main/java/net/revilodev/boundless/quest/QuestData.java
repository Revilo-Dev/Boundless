package net.revilodev.boundless.quest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.io.BufferedReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Map.Entry;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.WorldData;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.Config;

public final class QuestData {
   private static final Gson GSON = new GsonBuilder().setLenient().create();
   private static final String PATH_QUESTS = "quests";
   private static final String PATH_CATEGORIES = "quests/categories";
   private static final String PATH_SUBCATEGORIES = "quests/subcategories";
   private static final String PATH_SUBCATEGORIES_ALT = "quests/sub_categories";
   private static final String PATH_SUBCATEGORY = "quests/subcategory";
   private static final String PATH_SUBCATEGORY_ALT = "quests/sub-category";
   private static final Path INSTANCE_QUEST_PACKS_ROOT = FMLPaths.GAMEDIR.get().resolve("config").resolve("boundless").resolve("questpacks");
   private static final QuestData.DataStore CLIENT_DATA = new QuestData.DataStore();
   private static final QuestData.DataStore SERVER_DATA = new QuestData.DataStore();

   private QuestData() {
   }

   private static boolean isQuestDisabled(QuestData.Quest q) {
      return Config.isCategoryDisabled(q.category);
   }

   private static boolean isBuiltinQuestNamespace(String namespace) {
      return namespace != null && namespace.equalsIgnoreCase("boundless");
   }

   private static boolean shouldSkipNamespace(String namespace) {
      return !Config.enableBuiltinQuestPack() && isBuiltinQuestNamespace(namespace);
   }

   private static boolean shouldIgnoreQuestJson(Identifier loc) {
      if (loc == null) {
         return false;
      }

      String p = loc.getPath();
      if (p != null && !p.isBlank()) {
         String pl = p.toLowerCase(Locale.ROOT);
         if (pl.equals("quests/example.json")) {
            return true;
         } else if (pl.equals("quests/_example.json")) {
            return true;
         } else {
            return pl.endsWith("/example.json") ? true : pl.endsWith("/_example.json");
         }
      } else {
         return false;
      }
   }

   private static String subKey(String category, String subId) {
      String c = category == null ? "" : category;
      String s = subId == null ? "" : subId;
      return c + "::" + s;
   }

   private static boolean isSubCategoryPath(String path) {
      if (path != null && !path.isBlank()) {
         String p = path.toLowerCase(Locale.ROOT);
         return p.contains("/sub-category/") || p.contains("/subcategories/") || p.contains("/sub_category/") || p.contains("/subcategory/");
      } else {
         return false;
      }
   }

   private static String prettifyId(String raw) {
      if (raw != null && !raw.isBlank()) {
         String clean = raw.replace('_', ' ').replace('-', ' ').trim();
         String[] parts = clean.split("\\s+");
         StringBuilder out = new StringBuilder();

         for (String part : parts) {
            if (!part.isEmpty()) {
               if (out.length() > 0) {
                  out.append(' ');
               }

               out.append(Character.toUpperCase(part.charAt(0)));
               if (part.length() > 1) {
                  out.append(part.substring(1));
               }
            }
         }

         return out.toString();
      } else {
         return "";
      }
   }

   public static void forceReloadAll(MinecraftServer server) {
      CLIENT_DATA.loaded = false;
      SERVER_DATA.loaded = false;
      CLIENT_DATA.worldId = null;
      SERVER_DATA.worldId = null;
      loadServer(server, true);
   }

   private static synchronized void load(ResourceManager rm, boolean forceReload, QuestData.DataStore data) {
      data.clear();
      Map<Identifier, List<Resource>> catStacks = rm.listResourceStacks("quests/categories", rl -> rl.getPath().endsWith(".json"));

      for (Entry<Identifier, List<Resource>> entry : catStacks.entrySet()) {
         if (!shouldSkipNamespace(entry.getKey() == null ? null : entry.getKey().getNamespace())) {
            List<Resource> stack = entry.getValue();
            if (stack != null && !stack.isEmpty()) {
               Resource top = stack.get(stack.size() - 1);

               try (
                  Reader raw = top.openAsReader();
                  Reader reader = new BufferedReader(raw);
               ) {
                  JsonObject obj = safeObject(reader);
                  if (obj != null) {
                     String id = optString(obj, "id");
                     if (id != null && !id.isBlank()) {
                        String icon = optString(obj, "icon");
                        String cname = optString(obj, "name");
                        Map<String, String> nameTranslations = parseNameTranslations(obj);
                        int order = parseIntFlexible(obj, "order", 0);
                        boolean excludeFromAll = parseBoolFlexible(obj, "exclude_from_all", false);
                        String dependency = optString(obj, "dependency");
                        boolean autoComplete = parseBoolFlexible(obj, "auto_complete", parseBoolFlexible(obj, "autoComplete", false));
                        boolean treeLayout = "tree".equalsIgnoreCase(optString(obj, "layout"));
                        String background = optString(obj, "background");
                        float backgroundTileScale = parseFloatFlexible(obj, "background_tile_scale", 0.5F);
                        boolean backgroundDarkening = parseBoolFlexible(obj, "background_darkening", false);
                        float backgroundDarkeningOpacity = parseFloatFlexible(obj, "background_darkening_opacity", 0.45F);
                        List<QuestData.Sticker> stickers = parseStickers(obj);
                        data.categories
                           .put(
                              id,
                              new QuestData.Category(
                                 id,
                                 icon,
                                 cname,
                                 nameTranslations,
                                 order,
                                 excludeFromAll,
                                 dependency,
                                 autoComplete,
                                 treeLayout,
                                 background,
                                 backgroundTileScale,
                                 backgroundDarkening,
                                 backgroundDarkeningOpacity,
                                 stickers
                              )
                           );
                     }
                  }
               } catch (Exception e) {
                  BoundlessDebug.warnRateLimited("category-parse:" + entry.getKey(), 5000L, "could not parse category {}", entry.getKey(), e);
               }
            }
         }
      }

      loadSubCategoriesFromManager(rm, "quests/subcategories", data);
      loadSubCategoriesFromManager(rm, "quests/sub_categories", data);
      loadSubCategoriesFromManager(rm, "quests/subcategory", data);
      loadSubCategoriesFromManager(rm, "quests/sub-category", data);
      Map<Identifier, List<Resource>> questStacks = rm.listResourceStacks("quests", rl -> rl.getPath().endsWith(".json"));

      for (Entry<Identifier, List<Resource>> entry : questStacks.entrySet()) {
         Identifier loc = entry.getKey();
         if (!shouldSkipNamespace(loc == null ? null : loc.getNamespace())) {
            String path = loc.getPath();
            if (!path.contains("/categories/") && !isSubCategoryPath(path) && !shouldIgnoreQuestJson(loc)) {
               List<Resource> stack = entry.getValue();
               if (stack != null && !stack.isEmpty()) {
                  Resource top = stack.get(stack.size() - 1);

                  try (
                     Reader raw = top.openAsReader();
                     Reader reader = new BufferedReader(raw);
                  ) {
                     JsonObject obj = safeObject(reader);
                     if (obj != null) {
                        QuestData.Quest q = parseQuestObject(obj, loc);
                        if (q != null && !isQuestDisabled(q)) {
                           data.quests.put(q.id, q);
                        }
                     }
                  } catch (Exception e) {
                     BoundlessDebug.warnRateLimited("quest-parse:" + loc, 5000L, "could not parse quest {}", loc, e);
                  }
               }
            }
         }
      }

      loadModQuestPacksFromInstance(data);
      ensureSubCategoriesFromQuests(data);
      if (!data.categories.containsKey("all")) {
         data.categories.put("all", new QuestData.Category("all", "minecraft:book", "All", Integer.MIN_VALUE, false, "", false));
      }

      data.rebuildQuestIndex();
   }

   private static void loadModQuestPacksFromInstance(QuestData.DataStore data) {
      if (Files.isDirectory(INSTANCE_QUEST_PACKS_ROOT)) {
         QuestPackStorage.cleanupStagedQuestPacks(INSTANCE_QUEST_PACKS_ROOT);

         try (DirectoryStream<Path> packs = Files.newDirectoryStream(INSTANCE_QUEST_PACKS_ROOT)) {
            for (Path packRoot : packs) {
               if (Files.isDirectory(packRoot)) {
                  String folderName = packRoot.getFileName() == null ? "" : packRoot.getFileName().toString();
                  if (QuestPackStorage.isQuestPackDirectoryName(folderName) && isInstancePackEnabled(packRoot)) {
                     loadModQuestPackData(packRoot, data);
                  }
               }
            }
         } catch (Exception e) {
            BoundlessDebug.warnRateLimited("questpack-load", 5000L, "could not scan questpacks in {}", INSTANCE_QUEST_PACKS_ROOT, e);
         }
      }
   }

   private static boolean isInstancePackEnabled(Path packRoot) {
      if (packRoot == null) {
         return false;
      }

      String id = packRoot.getFileName() == null ? "" : packRoot.getFileName().toString();
      if ("boundless".equalsIgnoreCase(id)) {
         return Config.enableBuiltinQuestPack();
      }

      Boolean enabledFromPackJson = readEnabledFlag(packRoot.resolve("boundless").resolve("pack.json"));
      boolean defaultEnabled;
      if (enabledFromPackJson != null) {
         defaultEnabled = enabledFromPackJson;
      } else {
         Boolean enabledFromMcmeta = readEnabledFlag(packRoot.resolve("pack.mcmeta"));
         defaultEnabled = enabledFromMcmeta == null || enabledFromMcmeta;
      }

      return Config.isQuestPackApplied(id, defaultEnabled);
   }

   private static Boolean readEnabledFlag(Path metaPath) {
      if (metaPath != null && Files.exists(metaPath)) {
         try (Reader reader = Files.newBufferedReader(metaPath, StandardCharsets.UTF_8)) {
            JsonObject root = safeObject(reader);
            if (root != null && root.has("boundless") && root.get("boundless").isJsonObject()) {
               JsonObject boundless = root.getAsJsonObject("boundless");
               if (!boundless.has("enabled")) {
                  return null;
               } else {
                  JsonElement enabled = boundless.get("enabled");
                  if (enabled != null && enabled.isJsonPrimitive()) {
                     JsonPrimitive p = enabled.getAsJsonPrimitive();
                     return p.isBoolean() ? p.getAsBoolean() : Boolean.parseBoolean(p.getAsString());
                  } else {
                     return null;
                  }
               }
            } else {
               return null;
            }
         } catch (Exception ignored) {
            return null;
         }
      } else {
         return null;
      }
   }

   private static void loadModQuestPackData(Path packRoot, QuestData.DataStore data) {
      Path dataRoot = packRoot.resolve("data");
      if (!Files.isDirectory(dataRoot)) {
         String namespace = namespaceFromPackRoot(packRoot);
         Path directQuestsRoot = packRoot.resolve("quests");
         if (Files.isDirectory(directQuestsRoot)) {
            loadQuestNamespace(directQuestsRoot, namespace, data);
         }

         try (DirectoryStream<Path> namespaces = Files.newDirectoryStream(packRoot)) {
            for (Path namespaceDir : namespaces) {
               if (Files.isDirectory(namespaceDir) && Files.isDirectory(namespaceDir.resolve("quests"))) {
                  loadQuestNamespace(namespaceDir.resolve("quests"), normalizeNamespace(namespaceDir.getFileName().toString()), data);
               }
            }
         } catch (Exception e) {
            BoundlessDebug.warnRateLimited("questpack-data:" + packRoot.getFileName(), 5000L, "could not load questpack data from {}", packRoot, e);
         }
      } else {
         try (DirectoryStream<Path> namespaces = Files.newDirectoryStream(dataRoot)) {
            for (Path namespaceDir : namespaces) {
               if (Files.isDirectory(namespaceDir)) {
                  String ns = namespaceDir.getFileName() == null ? "" : normalizeNamespace(namespaceDir.getFileName().toString());
                  Path questsRoot = namespaceDir.resolve("quests");
                  if (Files.isDirectory(questsRoot)) {
                     loadQuestNamespace(questsRoot, ns, data);
                  }
               }
            }
         } catch (Exception e) {
            BoundlessDebug.warnRateLimited("questpack-data:" + packRoot.getFileName(), 5000L, "could not load questpack data from {}", packRoot, e);
         }
      }
   }

   private static void loadQuestNamespace(Path questsRoot, String namespace, QuestData.DataStore data) {
      if (Files.isDirectory(questsRoot)) {
         String ns = normalizeNamespace(namespace);
         loadCategoriesFromPath(questsRoot.resolve("categories"), ns, data);
         loadSubCategoriesFromPath(questsRoot.resolve("subcategories"), ns, data);
         loadSubCategoriesFromPath(questsRoot.resolve("sub_category"), ns, data);
         loadSubCategoriesFromPath(questsRoot.resolve("subcategory"), ns, data);
         loadSubCategoriesFromPath(questsRoot.resolve("sub-category"), ns, data);
         loadQuestsFromPath(questsRoot, ns, data);
      }
   }

   private static String namespaceFromPackRoot(Path packRoot) {
      return packRoot != null && packRoot.getFileName() != null ? normalizeNamespace(packRoot.getFileName().toString()) : "boundless_pack";
   }

   private static String normalizeNamespace(String raw) {
      String input = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
      StringBuilder out = new StringBuilder(input.length());

      for (int i = 0; i < input.length(); i++) {
         char ch = input.charAt(i);
         if ((ch < 'a' || ch > 'z') && (ch < '0' || ch > '9') && ch != '_' && ch != '-' && ch != '.') {
            out.append('_');
         } else {
            out.append(ch);
         }
      }

      return out.isEmpty() ? "boundless_pack" : out.toString();
   }

   private static void loadCategoriesFromPath(Path categoriesDir, String namespace, QuestData.DataStore data) {
      if (Files.isDirectory(categoriesDir)) {
         try (DirectoryStream<Path> files = Files.newDirectoryStream(categoriesDir, "*.json")) {
            for (Path file : files) {
               try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                  JsonObject obj = safeObject(reader);
                  if (obj != null) {
                     String id = optString(obj, "id");
                     if (id != null && !id.isBlank()) {
                        String icon = optString(obj, "icon");
                        String cname = optString(obj, "name");
                        Map<String, String> nameTranslations = parseNameTranslations(obj);
                        int order = parseIntFlexible(obj, "order", 0);
                        boolean excludeFromAll = parseBoolFlexible(obj, "exclude_from_all", false);
                        String dependency = optString(obj, "dependency");
                        boolean autoComplete = parseBoolFlexible(obj, "auto_complete", parseBoolFlexible(obj, "autoComplete", false));
                        boolean treeLayout = "tree".equalsIgnoreCase(optString(obj, "layout"));
                        String background = optString(obj, "background");
                        float backgroundTileScale = parseFloatFlexible(obj, "background_tile_scale", 0.5F);
                        boolean backgroundDarkening = parseBoolFlexible(obj, "background_darkening", false);
                        float backgroundDarkeningOpacity = parseFloatFlexible(obj, "background_darkening_opacity", 0.45F);
                        List<QuestData.Sticker> stickers = parseStickers(obj);
                        data.categories
                           .put(
                              id,
                              new QuestData.Category(
                                 id,
                                 icon,
                                 cname,
                                 nameTranslations,
                                 order,
                                 excludeFromAll,
                                 dependency,
                                 autoComplete,
                                 treeLayout,
                                 background,
                                 backgroundTileScale,
                                 backgroundDarkening,
                                 backgroundDarkeningOpacity,
                                 stickers
                              )
                           );
                     }
                  }
               } catch (Exception e) {
                  BoundlessDebug.warnRateLimited("category-file:" + file, 5000L, "could not parse category file {}", file, e);
               }
            }
         } catch (Exception var27) {
         }
      }
   }

   private static void loadSubCategoriesFromPath(Path subDir, String namespace, QuestData.DataStore data) {
      if (Files.isDirectory(subDir)) {
         try (DirectoryStream<Path> files = Files.newDirectoryStream(subDir, "*.json")) {
            for (Path file : files) {
               try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                  JsonObject obj = safeObject(reader);
                  if (obj != null) {
                     String relPath = "quests/" + subDir.getFileName() + "/" + file.getFileName();
                     readSubCategoryObject(obj, relPath, data);
                  }
               } catch (Exception e) {
                  BoundlessDebug.warnRateLimited("subcategory-file:" + file, 5000L, "could not parse subcategory file {}", file, e);
               }
            }
         } catch (Exception var14) {
         }
      }
   }

   private static void loadQuestsFromPath(Path questsRoot, String namespace, QuestData.DataStore data) {
      if (Files.isDirectory(questsRoot)) {
         try (Stream<Path> stream = Files.walk(questsRoot)) {
            stream.filter(x$0 -> Files.isRegularFile(x$0)).filter(path -> path.toString().toLowerCase(Locale.ROOT).endsWith(".json")).forEach(path -> {
               try {
                  String rel = questsRoot.relativize(path).toString().replace('\\', '/');
                  if (!rel.startsWith("categories/")) {
                     if (!isSubCategoryPath("quests/" + rel)) {
                        Identifier loc = Identifier.fromNamespaceAndPath(namespace, "quests/" + rel);
                        if (!shouldIgnoreQuestJson(loc)) {
                           try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                              JsonObject obj = safeObject(reader);
                              if (obj != null) {
                                 QuestData.Quest q = parseQuestObject(obj, loc);
                                 if (q != null && !isQuestDisabled(q)) {
                                    data.quests.put(q.id, q);
                                 }

                                 return;
                              }
                           }
                        }
                     }
                  }
               } catch (Exception e) {
                  BoundlessDebug.warnRateLimited("quest-file:" + path, 5000L, "could not parse quest file {}", path, e);
               }
            });
         } catch (Exception var8) {
         }
      }
   }

   private static void loadSubCategoriesFromManager(ResourceManager rm, String path, QuestData.DataStore data) {
      Map<Identifier, List<Resource>> subStacks = rm.listResourceStacks(path, rl -> rl.getPath().endsWith(".json"));

      for (Entry<Identifier, List<Resource>> entry : subStacks.entrySet()) {
         Identifier loc = entry.getKey();
         if (!shouldSkipNamespace(loc == null ? null : loc.getNamespace())) {
            List<Resource> stack = entry.getValue();
            if (stack != null && !stack.isEmpty()) {
               Resource top = stack.get(stack.size() - 1);

               try (
                  Reader raw = top.openAsReader();
                  Reader reader = new BufferedReader(raw);
               ) {
                  JsonObject obj = safeObject(reader);
                  if (obj != null) {
                     readSubCategoryObject(obj, loc == null ? "" : loc.getPath(), data);
                  }
               } catch (Exception e) {
                  BoundlessDebug.warnRateLimited("subcategory-parse:" + loc, 5000L, "could not parse subcategory {}", loc, e);
               }
            }
         }
      }
   }

   private static boolean readSubCategoryObject(JsonObject obj, String sourcePath, QuestData.DataStore data) {
      String id = optString(obj, "id");
      if (id != null && !id.isBlank()) {
         String cat = optString(obj, "category");
         if (cat == null) {
            cat = "";
         }

         String icon = optString(obj, "icon");
         String name = optString(obj, "name");
         Map<String, String> nameTranslations = parseNameTranslations(obj);
         int order = parseIntFlexible(obj, "order", 0);
         boolean defaultOpen = parseBoolFlexible(obj, "default_open", true);
         if (obj.has("defaultOpen")) {
            defaultOpen = parseBoolFlexible(obj, "defaultOpen", defaultOpen);
         }

         String key = subKey(cat, id);
         data.subCategories.put(key, new QuestData.SubCategory(id, cat, icon, name, nameTranslations, order, defaultOpen, List.of(), sourcePath));
         return true;
      } else {
         return false;
      }
   }

   private static void ensureSubCategoriesFromQuests(QuestData.DataStore data) {
      for (QuestData.Quest q : data.quests.values()) {
         if (q != null && q.subCategory != null && !q.subCategory.isBlank()) {
            String cat = q.category;
            String subId = q.subCategory;
            String key = subKey(cat, subId);
            String wildcardKey = subKey("", subId);
            if (!data.subCategories.containsKey(key) && !data.subCategories.containsKey(wildcardKey)) {
               QuestData.Category c = data.categories.get(cat);
               String icon = c != null ? c.icon : q.icon;
               String name = prettifyId(subId);
               data.subCategories.put(key, new QuestData.SubCategory(subId, cat, icon, name, 0, true, List.of(), ""));
            }
         }
      }
   }

   public static synchronized void loadClient(boolean forceReload) {
      if (FMLEnvironment.getDist() == Dist.CLIENT) {
         Minecraft mc = Minecraft.getInstance();
         if (!CLIENT_DATA.networkAuthoritative || mc.getConnection() == null) {
            String worldId = null;

            try {
               if (mc.getSingleplayerServer() != null) {
                  WorldData swd = mc.getSingleplayerServer().getWorldData();
                  worldId = swd.getLevelName() + "@" + mc.getSingleplayerServer().overworld().getSeed();
               }
            } catch (Throwable var6) {
            }

            if (forceReload || !Objects.equals(CLIENT_DATA.worldId, worldId) || !CLIENT_DATA.loaded) {
               CLIENT_DATA.worldId = worldId;
               long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
               ResourceManager rm = mc.getResourceManager();
               load(rm, forceReload, CLIENT_DATA);
               CLIENT_DATA.loaded = true;
               if (startedAt != 0L) {
                  BoundlessDebug.rateLimited(
                     "client-quest-load",
                     2000L,
                     "forceReload={}, quests={}, categories={}, elapsed={}ms",
                     forceReload,
                     CLIENT_DATA.quests.size(),
                     CLIENT_DATA.categories.size(),
                     (System.nanoTime() - startedAt) / 1000000L
                  );
               }
            }
         }
      }
   }

   public static synchronized void loadServer(MinecraftServer server, boolean forceReload) {
      String worldId;
      try {
         worldId = server.getWorldData().getLevelName() + "@" + server.overworld().getSeed();
      } catch (Throwable t) {
         worldId = server.getWorldData().getLevelName();
      }

      if (forceReload || !Objects.equals(SERVER_DATA.worldId, worldId) || !SERVER_DATA.loaded) {
         SERVER_DATA.worldId = worldId;
         long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
         ResourceManager rm = server.getServerResources().resourceManager();
         load(rm, forceReload, SERVER_DATA);
         SERVER_DATA.loaded = true;
         if (startedAt != 0L) {
            BoundlessDebug.rateLimited(
               "server-quest-load",
               2000L,
               "world={}, forceReload={}, quests={}, categories={}, elapsed={}ms",
               worldId,
               forceReload,
               SERVER_DATA.quests.size(),
               SERVER_DATA.categories.size(),
               (System.nanoTime() - startedAt) / 1000000L
            );
         }
      }
   }

   public static synchronized boolean isEmpty() {
      return CLIENT_DATA.quests.isEmpty();
   }

   public static synchronized Collection<QuestData.Quest> all() {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      return CLIENT_DATA.questView;
   }

   public static synchronized List<QuestData.Quest> questsForCategory(String categoryId) {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      return categoryId != null && !categoryId.isBlank() && !"all".equalsIgnoreCase(categoryId)
         ? CLIENT_DATA.questsByCategory.getOrDefault(categoryKey(categoryId), List.of())
         : CLIENT_DATA.orderedQuests;
   }

   public static synchronized long clientRevision() {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      return CLIENT_DATA.revision;
   }

   public static synchronized Collection<QuestData.Quest> allServer(MinecraftServer server) {
      loadServer(server, false);
      return SERVER_DATA.questView;
   }

   public static synchronized List<QuestData.Quest> incompatibleQuests(String questId) {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      return CLIENT_DATA.incompatibleByQuestId.getOrDefault(questId, List.of());
   }

   public static synchronized List<QuestData.Quest> incompatibleQuestsServer(MinecraftServer server, String questId) {
      loadServer(server, false);
      return SERVER_DATA.incompatibleByQuestId.getOrDefault(questId, List.of());
   }

   public static synchronized Optional<QuestData.Quest> byId(String id) {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      return Optional.ofNullable(CLIENT_DATA.quests.get(id));
   }

   public static synchronized Optional<QuestData.Quest> byIdServer(MinecraftServer server, String id) {
      if (!SERVER_DATA.loaded) {
         loadServer(server, false);
      }

      return Optional.ofNullable(SERVER_DATA.quests.get(id));
   }

   public static synchronized Optional<QuestData.Category> categoryById(String id) {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      return Optional.ofNullable(CLIENT_DATA.categories.get(id));
   }

   public static synchronized Optional<QuestData.Category> categoryByIdServer(MinecraftServer server, String id) {
      if (!SERVER_DATA.loaded) {
         loadServer(server, false);
      }

      return Optional.ofNullable(SERVER_DATA.categories.get(id));
   }

   public static synchronized boolean isCategoryUnlocked(QuestData.Category c, Player player) {
      if (c == null) {
         return true;
      } else if (c.dependency != null && !c.dependency.isBlank()) {
         QuestData.Quest q = byId(c.dependency).orElse(null);
         return q == null ? true : QuestTracker.getStatus(q, player) == QuestTracker.Status.REDEEMED;
      } else {
         return true;
      }
   }

   public static synchronized boolean includeQuestInAll(QuestData.Quest q, Player player) {
      if (q == null) {
         return false;
      } else {
         QuestData.Category c = CLIENT_DATA.categories.getOrDefault(q.category, null);
         if (c == null) {
            return true;
         } else {
            return c.excludeFromAll ? false : isCategoryUnlocked(c, player);
         }
      }
   }

   public static synchronized List<QuestData.Category> categoriesOrdered() {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      if (!CLIENT_DATA.categories.containsKey("all")) {
         CLIENT_DATA.categories.put("all", new QuestData.Category("all", "minecraft:book", "All", Integer.MIN_VALUE, false, "", false));
      }

      List<QuestData.Category> list = new ArrayList<>(CLIENT_DATA.categories.values());
      list.sort((a, b) -> {
         if ("all".equals(a.id)) {
            return -1;
         } else if ("all".equals(b.id)) {
            return 1;
         } else {
            return a.order != b.order ? Integer.compare(a.order, b.order) : a.name.compareToIgnoreCase(b.name);
         }
      });
      return list;
   }

   public static synchronized List<QuestData.Category> categoriesOrderedServer(MinecraftServer server) {
      loadServer(server, false);
      if (!SERVER_DATA.categories.containsKey("all")) {
         SERVER_DATA.categories.put("all", new QuestData.Category("all", "minecraft:book", "All", Integer.MIN_VALUE, false, "", false));
      }

      List<QuestData.Category> list = new ArrayList<>(SERVER_DATA.categories.values());
      list.sort((a, b) -> {
         if ("all".equals(a.id)) {
            return -1;
         } else if ("all".equals(b.id)) {
            return 1;
         } else {
            return a.order != b.order ? Integer.compare(a.order, b.order) : a.name.compareToIgnoreCase(b.name);
         }
      });
      return list;
   }

   public static synchronized List<QuestData.SubCategory> subCategoriesAllOrdered() {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      ensureSubCategoriesFromQuests(CLIENT_DATA);
      return buildSubCategoryList(null, CLIENT_DATA);
   }

   public static synchronized List<QuestData.SubCategory> subCategoriesAllOrderedServer(MinecraftServer server) {
      loadServer(server, false);
      ensureSubCategoriesFromQuests(SERVER_DATA);
      return buildSubCategoryList(null, SERVER_DATA);
   }

   public static synchronized List<QuestData.SubCategory> subCategoriesForCategory(String categoryId) {
      if (!CLIENT_DATA.loaded) {
         loadClient(false);
      }

      ensureSubCategoriesFromQuests(CLIENT_DATA);
      return buildSubCategoryList(categoryId, CLIENT_DATA);
   }

   private static List<QuestData.SubCategory> buildSubCategoryList(String categoryFilter, QuestData.DataStore data) {
      Map<String, List<QuestData.Quest>> grouped = new LinkedHashMap<>();

      for (QuestData.Quest q : data.quests.values()) {
         if (q != null && q.subCategory != null && !q.subCategory.isBlank() && (categoryFilter == null || q.category.equalsIgnoreCase(categoryFilter))) {
            String key = subKey(q.category, q.subCategory);
            grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(q);
         }
      }

      List<QuestData.SubCategory> out = new ArrayList<>();

      for (Entry<String, List<QuestData.Quest>> entry : grouped.entrySet()) {
         String key = entry.getKey();
         List<QuestData.Quest> qs = entry.getValue();
         if (qs != null && !qs.isEmpty()) {
            qs.sort(Comparator.comparing(QuestData.Quest::sourceSortKey));
            QuestData.SubCategory meta = data.subCategories.get(key);
            if (meta == null) {
               meta = data.subCategories.get(subKey("", qs.get(0).subCategory));
            }

            String cat = qs.get(0).category;
            String id = meta != null ? meta.id : qs.get(0).subCategory;
            String icon = meta != null ? meta.icon : qs.get(0).icon;
            String name = meta != null ? meta.name : prettifyId(id);
            Map<String, String> nameTranslations = meta != null ? meta.nameTranslations : Map.of();
            int order = meta != null ? meta.order : 0;
            boolean defaultOpen = meta != null ? meta.defaultOpen : true;
            String sourcePath = meta != null ? meta.sourcePath : "";
            List<String> questIds = new ArrayList<>(qs.size());

            for (QuestData.Quest q : qs) {
               questIds.add(q.id);
            }

            out.add(new QuestData.SubCategory(id, cat, icon, name, nameTranslations, order, defaultOpen, questIds, sourcePath));
         }
      }

      out.sort((a, b) -> {
         int catx = a.category.compareToIgnoreCase(b.category);
         if (catx != 0) {
            return catx;
         }

         int order = Integer.compare(a.order, b.order);
         if (order != 0) {
            return order;
         }

         String ak = a.sourceSortKey();
         String bk = b.sourceSortKey();
         int sk = ak.compareToIgnoreCase(bk);
         return sk != 0 ? sk : a.name.compareToIgnoreCase(b.name);
      });
      return out;
   }

   private static QuestData.Quest parseQuestObject(JsonObject obj, Identifier src) {
      String id = optString(obj, "id");
      if (id == null || id.isBlank()) {
         String p = src.getPath();
         int lastSlash = p.lastIndexOf(47);
         String n = lastSlash >= 0 ? p.substring(lastSlash + 1) : p;
         id = n.endsWith(".json") ? n.substring(0, n.length() - 5) : n;
      }

      String name = optString(obj, "name");
      String icon = optString(obj, "icon");
      String description = optString(obj, "description");
      Map<String, String> nameTranslations = parseTranslations(obj, "name");
      Map<String, String> descriptionTranslations = parseTranslations(obj, "description");
      String media = optString(obj, "media");
      List<String> deps = parseDependencies(obj);
      List<String> incompatibleDeps = parseStringList(obj, "incompatible_dependencies");
      boolean optional = parseBoolFlexible(obj, "optional", false);
      boolean repeatable = parseBoolFlexible(obj, "repeatable", false);
      boolean autoComplete = parseBoolFlexible(obj, "auto_complete", parseBoolFlexible(obj, "autoComplete", false));
      boolean lockAfterDependency = parseBoolFlexible(obj, "lock_after_dependency", parseBoolFlexible(obj, "lockAfterDependency", false));
      boolean hiddenUnderDependency = parseBoolFlexible(obj, "hiddenUnderDependency", parseBoolFlexible(obj, "hidden_under_dependency", false));
      JsonElement rewardEl = obj.has("reward") ? obj.get("reward") : null;
      QuestData.Rewards rewards = parseRewards(rewardEl);
      String type = optString(obj, "type");
      QuestData.Completion completion = parseCompletion(obj.get("completion"), type);
      String category = optString(obj, "category");
      String subCategory = optString(obj, "sub-category");
      if (subCategory == null) {
         subCategory = optString(obj, "sub_category");
      }

      if (subCategory == null) {
         subCategory = optString(obj, "subCategory");
      }

      String sourcePath = src == null ? "" : src.getPath();
      int treeX = parseIntFlexible(obj, "tree_x", -1);
      int treeY = parseIntFlexible(obj, "tree_y", -1);
      String treeBackground = optString(obj, "tree_background");
      boolean treeOrigin = parseBoolFlexible(obj, "tree_origin", false);
      return new QuestData.Quest(
         id,
         name,
         icon,
         description,
         nameTranslations,
         descriptionTranslations,
         deps,
         incompatibleDeps,
         lockAfterDependency,
         optional,
         repeatable,
         autoComplete,
         hiddenUnderDependency,
         rewards,
         type,
         completion,
         category,
         subCategory,
         sourcePath,
         treeX,
         treeY,
         treeBackground,
         treeOrigin,
         media
      );
   }

   public static synchronized void relocalizeClientTranslations() {
      for (QuestData.Category category : CLIENT_DATA.categories.values()) {
         category.relocalize();
      }

      for (QuestData.SubCategory subCategory : CLIENT_DATA.subCategories.values()) {
         subCategory.relocalize();
      }

      for (QuestData.Quest quest : CLIENT_DATA.quests.values()) {
         quest.relocalize();
      }

      CLIENT_DATA.revision++;
   }

   private static Map<String, String> parseTranslations(JsonObject obj, String field) {
      if (obj != null && obj.has("translations") && obj.get("translations").isJsonObject()) {
         Map<String, String> values = new LinkedHashMap<>();

         for (Entry<String, JsonElement> entry : obj.getAsJsonObject("translations").entrySet()) {
            if (entry.getValue().isJsonObject()) {
               String value = optString(entry.getValue().getAsJsonObject(), field);
               if (value != null && !value.isBlank()) {
                  values.put(normalizeLocale(entry.getKey()), value);
               }
            }
         }

         return values;
      } else {
         return Map.of();
      }
   }

   private static Map<String, String> parseNameTranslations(JsonObject obj) {
      Map<String, String> values = parseTranslations(obj, "name");
      if (values.isEmpty() && obj != null && obj.has("nameTranslations") && obj.get("nameTranslations").isJsonObject()) {
         Map<String, String> serialized = new LinkedHashMap<>();

         for (Entry<String, JsonElement> entry : obj.getAsJsonObject("nameTranslations").entrySet()) {
            if (entry.getValue().isJsonPrimitive()) {
               String value = entry.getValue().getAsString();
               if (value != null && !value.isBlank()) {
                  serialized.put(normalizeLocale(entry.getKey()), value);
               }
            }
         }

         return serialized;
      } else {
         return values;
      }
   }

   private static String normalizeLocale(String locale) {
      return locale == null ? "" : locale.trim().toLowerCase(Locale.ROOT).replace('-', '_');
   }

   private static List<String> parseStringList(JsonObject obj, String key) {
      if (obj != null && obj.has(key) && obj.get(key).isJsonArray()) {
         LinkedHashSet<String> values = new LinkedHashSet<>();

         for (JsonElement element : obj.getAsJsonArray(key)) {
            if (element.isJsonPrimitive()) {
               String value = element.getAsString().trim();
               if (!value.isBlank()) {
                  values.add(value);
               }
            }
         }

         return List.copyOf(values);
      } else {
         return List.of();
      }
   }

   private static List<String> parseDependencies(JsonObject obj) {
      LinkedHashSet<String> set = new LinkedHashSet<>();
      if (!obj.has("dependencies")) {
         return List.of();
      }

      JsonElement depEl = obj.get("dependencies");
      if (depEl.isJsonArray()) {
         for (JsonElement d : depEl.getAsJsonArray()) {
            if (d.isJsonPrimitive()) {
               String s = d.getAsString();
               if (s != null && !s.isBlank()) {
                  set.add(s);
               }
            }
         }
      } else if (depEl.isJsonPrimitive()) {
         String s = depEl.getAsString();
         if (s != null && !s.isBlank()) {
            set.add(s);
         }
      }

      return new ArrayList<>(set);
   }

   private static QuestData.Rewards parseRewards(JsonElement el) {
      if (el != null && !el.isJsonNull()) {
         List<QuestData.RewardEntry> items = new ArrayList<>();
         List<QuestData.CommandReward> commands = new ArrayList<>();
         List<QuestData.FunctionReward> functions = new ArrayList<>();
         List<QuestData.LootTableReward> lootTables = new ArrayList<>();
         List<QuestData.AdvancementReward> advancements = new ArrayList<>();
         List<QuestData.ToastReward> toasts = new ArrayList<>();
         String expType = "";
         int expAmount = 0;
         if (el.isJsonPrimitive()) {
            String cmd = el.getAsString();
            if (cmd != null && !cmd.isBlank()) {
               commands.add(new QuestData.CommandReward(cmd, "", ""));
            }

            return new QuestData.Rewards(items, commands, functions, lootTables, advancements, toasts, expType, expAmount);
         } else if (el.isJsonArray()) {
            for (JsonElement e : el.getAsJsonArray()) {
               if (e.isJsonObject()) {
                  JsonObject r = e.getAsJsonObject();
                  String item = optString(r, "item");
                  int count = r.has("count") && r.get("count").isJsonPrimitive() && r.getAsJsonPrimitive("count").isNumber()
                     ? r.getAsJsonPrimitive("count").getAsInt()
                     : 1;
                  List<String> accepted = readAcceptedIds(r, "acceptedItems", "item");
                  if (!accepted.isEmpty()) {
                     items.add(new QuestData.RewardEntry(accepted, count));
                  } else if (item != null && !item.isBlank()) {
                     items.add(new QuestData.RewardEntry(item, count));
                  }
               }
            }

            return new QuestData.Rewards(items, commands, functions, lootTables, advancements, toasts, expType, expAmount);
         } else {
            if (!el.isJsonObject()) {
               return new QuestData.Rewards(items, commands, functions, lootTables, advancements, toasts, expType, expAmount);
            }

            JsonObject obj = el.getAsJsonObject();
            if (obj.has("items") && obj.get("items").isJsonArray()) {
               for (JsonElement e : obj.getAsJsonArray("items")) {
                  if (e.isJsonObject()) {
                     JsonObject r = e.getAsJsonObject();
                     String item = optString(r, "item");
                     int count = r.has("count") && r.get("count").isJsonPrimitive() && r.getAsJsonPrimitive("count").isNumber()
                        ? r.getAsJsonPrimitive("count").getAsInt()
                        : 1;
                     List<String> accepted = readAcceptedIds(r, "acceptedItems", "item");
                     if (!accepted.isEmpty()) {
                        items.add(new QuestData.RewardEntry(accepted, count));
                     } else if (item != null && !item.isBlank()) {
                        items.add(new QuestData.RewardEntry(item, count));
                     }
                  }
               }
            } else if (obj.has("item")) {
               String item = optString(obj, "item");
               int count = obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                  ? obj.getAsJsonPrimitive("count").getAsInt()
                  : 1;
               List<String> accepted = readAcceptedIds(obj, "acceptedItems", "item");
               if (!accepted.isEmpty()) {
                  items.add(new QuestData.RewardEntry(accepted, count));
               } else if (item != null && !item.isBlank()) {
                  items.add(new QuestData.RewardEntry(item, count));
               }
            }

            if (obj.has("command") && obj.get("command").isJsonPrimitive()) {
               String cmd = obj.get("command").getAsString();
               if (cmd != null && !cmd.isBlank()) {
                  commands.add(new QuestData.CommandReward(cmd, "", ""));
               }
            }

            if (obj.has("commands") && obj.get("commands").isJsonArray()) {
               for (JsonElement ce : obj.getAsJsonArray("commands")) {
                  if (ce != null) {
                     if (ce.isJsonPrimitive()) {
                        String cmd = ce.getAsString();
                        if (cmd != null && !cmd.isBlank()) {
                           commands.add(new QuestData.CommandReward(cmd, "", ""));
                        }
                     } else if (ce.isJsonObject()) {
                        JsonObject co = ce.getAsJsonObject();
                        String cmd = optString(co, "command");
                        String icon = optString(co, "icon");
                        String title = optString(co, "title");
                        if (cmd != null && !cmd.isBlank()) {
                           commands.add(new QuestData.CommandReward(cmd, icon, title));
                        }
                     }
                  }
               }
            }

            if (obj.has("functions") && obj.get("functions").isJsonArray()) {
               for (JsonElement fe : obj.getAsJsonArray("functions")) {
                  if (fe != null) {
                     if (fe.isJsonPrimitive()) {
                        String fn = fe.getAsString();
                        if (fn != null && !fn.isBlank()) {
                           functions.add(new QuestData.FunctionReward(fn, "", ""));
                        }
                     } else if (fe.isJsonObject()) {
                        JsonObject fo = fe.getAsJsonObject();
                        String fn = optString(fo, "function");
                        String icon = optString(fo, "icon");
                        String title = optString(fo, "title");
                        if (fn != null && !fn.isBlank()) {
                           functions.add(new QuestData.FunctionReward(fn, icon, title));
                        }
                     }
                  }
               }
            }

            if (obj.has("lootTable") && obj.get("lootTable").isJsonPrimitive()) {
               String lootTable = obj.get("lootTable").getAsString();
               if (lootTable != null && !lootTable.isBlank()) {
                  lootTables.add(new QuestData.LootTableReward(lootTable, "", ""));
               }
            }

            if (obj.has("lootTables") && obj.get("lootTables").isJsonArray()) {
               for (JsonElement le : obj.getAsJsonArray("lootTables")) {
                  if (le != null) {
                     if (le.isJsonPrimitive()) {
                        String lootTable = le.getAsString();
                        if (lootTable != null && !lootTable.isBlank()) {
                           lootTables.add(new QuestData.LootTableReward(lootTable, "", ""));
                        }
                     } else if (le.isJsonObject()) {
                        JsonObject lo = le.getAsJsonObject();
                        String lootTable = optString(lo, "lootTable");
                        String icon = optString(lo, "icon");
                        String title = optString(lo, "title");
                        if (lootTable != null && !lootTable.isBlank()) {
                           lootTables.add(new QuestData.LootTableReward(lootTable, icon, title));
                        }
                     }
                  }
               }
            }

            if (obj.has("advancement") && obj.get("advancement").isJsonPrimitive()) {
               String advancement = obj.get("advancement").getAsString();
               if (advancement != null && !advancement.isBlank()) {
                  advancements.add(new QuestData.AdvancementReward(advancement));
               }
            }

            if (obj.has("advancements") && obj.get("advancements").isJsonArray()) {
               for (JsonElement ae : obj.getAsJsonArray("advancements")) {
                  if (ae != null) {
                     if (ae.isJsonPrimitive()) {
                        String advancement = ae.getAsString();
                        if (advancement != null && !advancement.isBlank()) {
                           advancements.add(new QuestData.AdvancementReward(advancement));
                        }
                     } else if (ae.isJsonObject()) {
                        String advancement = optString(ae.getAsJsonObject(), "advancement");
                        if (advancement != null && !advancement.isBlank()) {
                           advancements.add(new QuestData.AdvancementReward(advancement));
                        }
                     }
                  }
               }
            }

            if (obj.has("toast") && obj.get("toast").isJsonObject()) {
               JsonObject toast = obj.getAsJsonObject("toast");
               String title = optString(toast, "title");
               String description = optString(toast, "description");
               String icon = optString(toast, "icon");
               if (title != null && !title.isBlank() || description != null && !description.isBlank() || icon != null && !icon.isBlank()) {
                  toasts.add(new QuestData.ToastReward(title, description, icon));
               }
            }

            if (obj.has("toasts") && obj.get("toasts").isJsonArray()) {
               for (JsonElement te : obj.getAsJsonArray("toasts")) {
                  if (te.isJsonObject()) {
                     JsonObject toast = te.getAsJsonObject();
                     String title = optString(toast, "title");
                     String description = optString(toast, "description");
                     String icon = optString(toast, "icon");
                     if (title != null && !title.isBlank() || description != null && !description.isBlank() || icon != null && !icon.isBlank()) {
                        toasts.add(new QuestData.ToastReward(title, description, icon));
                     }
                  }
               }
            }

            if (obj.has("exp") && obj.get("exp").isJsonPrimitive()) {
               expType = obj.get("exp").getAsString();
            }

            if (obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()) {
               expAmount = obj.getAsJsonPrimitive("count").getAsInt();
            }

            return new QuestData.Rewards(items, commands, functions, lootTables, advancements, toasts, expType, expAmount);
         }
      } else {
         return new QuestData.Rewards(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), "", 0);
      }
   }

   private static QuestData.Completion parseCompletion(JsonElement el, String type) {
      if (el != null && !el.isJsonNull()) {
         List<QuestData.Target> out = new ArrayList<>();
         if (el.isJsonObject()) {
            JsonObject obj = el.getAsJsonObject();
            if (obj.has("complete") && obj.get("complete").isJsonArray()) {
               for (JsonElement e : obj.getAsJsonArray("complete")) {
                  if (e.isJsonObject()) {
                     parseNewFormatTarget(e.getAsJsonObject(), out);
                  }
               }

               return new QuestData.Completion(out);
            }
         }

         if (el.isJsonArray()) {
            for (JsonElement e : el.getAsJsonArray()) {
               if (e.isJsonObject()) {
                  parseTargetObject(e.getAsJsonObject(), out);
               }
            }

            return new QuestData.Completion(out);
         } else {
            if (el.isJsonObject()) {
               JsonObject obj = el.getAsJsonObject();
               if (obj.has("collect")) {
                  List<String> accepted = readAcceptedIds(obj, "acceptedItems", "collect");
                  int count = obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                     ? obj.getAsJsonPrimitive("count").getAsInt()
                     : 1;
                  if (!accepted.isEmpty()) {
                     out.add(new QuestData.Target("item", accepted, count));
                  }

                  return new QuestData.Completion(out);
               }

               if (obj.has("targets") && obj.get("targets").isJsonArray()) {
                  for (JsonElement e : obj.getAsJsonArray("targets")) {
                     if (e.isJsonObject()) {
                        parseTargetObject(e.getAsJsonObject(), out);
                     }
                  }

                  return new QuestData.Completion(out);
               }

               if (obj.has("item")) {
                  out.add(
                     new QuestData.Target(
                        "item",
                        List.of(optString(obj, "item")),
                        obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                           ? obj.getAsJsonPrimitive("count").getAsInt()
                           : 1
                     )
                  );
                  return new QuestData.Completion(out);
               }

               if (obj.has("acceptedItems")) {
                  List<String> accepted = readAcceptedIds(obj, "acceptedItems", "");
                  int count = obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                     ? obj.getAsJsonPrimitive("count").getAsInt()
                     : 1;
                  if (!accepted.isEmpty()) {
                     out.add(new QuestData.Target("item", accepted, count));
                  }

                  return new QuestData.Completion(out);
               }

               if (obj.has("submit")) {
                  List<String> accepted = readAcceptedIds(obj, "acceptedItems", "submit");
                  out.add(
                     new QuestData.Target(
                        "submit",
                        accepted,
                        obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                           ? obj.getAsJsonPrimitive("count").getAsInt()
                           : 1
                     )
                  );
                  return new QuestData.Completion(out);
               }

               if (obj.has("entity")) {
                  out.add(
                     new QuestData.Target(
                        "entity",
                        List.of(optString(obj, "entity")),
                        obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                           ? obj.getAsJsonPrimitive("count").getAsInt()
                           : 1
                     )
                  );
                  return new QuestData.Completion(out);
               }

               if (obj.has("kill") || obj.has("acceptedMobs")) {
                  List<String> accepted = readAcceptedIds(obj, "acceptedMobs", "kill");
                  int count = obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                     ? obj.getAsJsonPrimitive("count").getAsInt()
                     : 1;
                  if (!accepted.isEmpty()) {
                     out.add(new QuestData.Target("entity", accepted, count));
                  }

                  return new QuestData.Completion(out);
               }

               if (obj.has("effect")) {
                  out.add(new QuestData.Target("effect", optString(obj, "effect"), 1));
                  return new QuestData.Completion(out);
               }

               if (obj.has("advancement")) {
                  out.add(new QuestData.Target("advancement", optString(obj, "advancement"), 1));
                  return new QuestData.Completion(out);
               }

               if (obj.has("observe")) {
                  out.add(new QuestData.Target("observe", optString(obj, "observe"), 1));
                  return new QuestData.Completion(out);
               }

               if (obj.has("check")) {
                  String text = obj.get("check").isJsonPrimitive() ? obj.get("check").getAsString() : "";
                  if (text == null || text.isBlank() || "true".equalsIgnoreCase(text.trim())) {
                     text = "Understand";
                  }

                  out.add(new QuestData.Target("check", text, 1));
                  return new QuestData.Completion(out);
               }

               if (obj.has("biome")) {
                  out.add(new QuestData.Target("biome", optString(obj, "biome"), 1));
                  return new QuestData.Completion(out);
               }

               if (obj.has("dimension")) {
                  out.add(new QuestData.Target("dimension", optString(obj, "dimension"), 1));
                  return new QuestData.Completion(out);
               }

               if (obj.has("xp")) {
                  out.add(
                     new QuestData.Target(
                        "xp",
                        optString(obj, "xp"),
                        obj.has("count") && obj.get("count").isJsonPrimitive() && obj.getAsJsonPrimitive("count").isNumber()
                           ? obj.getAsJsonPrimitive("count").getAsInt()
                           : 1
                     )
                  );
                  return new QuestData.Completion(out);
               }

               if (obj.has("field")) {
                  String value = optString(obj, "field");
                  String hint = optString(obj, "field_text");
                  if (hint == null || hint.isBlank()) {
                     hint = optString(obj, "fieldText");
                  }

                  if (value != null && !value.isBlank()) {
                     out.add(new QuestData.Target("field", value, 1, hint));
                  }

                  return new QuestData.Completion(out);
               }
            }

            return new QuestData.Completion(List.of());
         }
      } else {
         return new QuestData.Completion(List.of());
      }
   }

   private static void parseNewFormatTarget(JsonObject o, List<QuestData.Target> out) {
      if (o.has("collect")) {
         List<String> ids = readAcceptedIds(o, "acceptedItems", "collect");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (!ids.isEmpty()) {
            out.add(new QuestData.Target("item", ids, count));
         }
      } else if (o.has("submit")) {
         List<String> ids = readAcceptedIds(o, "acceptedItems", "submit");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (!ids.isEmpty()) {
            out.add(new QuestData.Target("submit", ids, count));
         }
      } else if (o.has("kill")) {
         List<String> ids = readAcceptedIds(o, "acceptedMobs", "kill");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (!ids.isEmpty()) {
            out.add(new QuestData.Target("entity", ids, count));
         }
      } else if (!o.has("achieve") && !o.has("advancement")) {
         if (o.has("effect")) {
            String eff = o.get("effect").getAsString();
            out.add(new QuestData.Target("effect", eff, 1));
         } else if (o.has("observe")) {
            out.add(new QuestData.Target("observe", o.get("observe").getAsString(), 1));
         } else if (o.has("check")) {
            String text = o.get("check").isJsonPrimitive() ? o.get("check").getAsString() : "";
            if (text == null || text.isBlank() || "true".equalsIgnoreCase(text.trim())) {
               text = "Understand";
            }

            out.add(new QuestData.Target("check", text, 1));
         } else if (o.has("biome")) {
            out.add(new QuestData.Target("biome", o.get("biome").getAsString(), 1));
         } else if (o.has("dimension")) {
            out.add(new QuestData.Target("dimension", o.get("dimension").getAsString(), 1));
         } else if (o.has("xp")) {
            String xpType = o.get("xp").getAsString();
            int count = o.has("count") ? o.get("count").getAsInt() : 1;
            out.add(new QuestData.Target("xp", xpType, count));
         } else if (o.has("levelup_level")) {
            int count;
            try {
               count = o.get("levelup_level").getAsInt();
            } catch (Exception ignored) {
               count = o.has("count") ? o.get("count").getAsInt() : 1;
            }

            out.add(new QuestData.Target("levelup_level", "level", count));
         } else {
            if (o.has("field")) {
               String fieldValue = o.get("field").getAsString();
               String hint = "";
               if (o.has("field_text") && o.get("field_text").isJsonPrimitive()) {
                  hint = o.get("field_text").getAsString();
               } else if (o.has("fieldText") && o.get("fieldText").isJsonPrimitive()) {
                  hint = o.get("fieldText").getAsString();
               }

               out.add(new QuestData.Target("field", fieldValue, 1, hint));
            }
         }
      } else {
         String adv = o.has("advancement") ? o.get("advancement").getAsString() : o.get("achieve").getAsString();
         out.add(new QuestData.Target("advancement", adv, 1));
      }
   }

   private static void parseTargetObject(JsonObject o, List<QuestData.Target> out) {
      if (o.has("submit")) {
         List<String> items = readAcceptedIds(o, "acceptedItems", "submit");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (!items.isEmpty()) {
            out.add(new QuestData.Target("submit", items, count));
         }
      } else if (o.has("item")) {
         List<String> items = readAcceptedIds(o, "acceptedItems", "item");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (!items.isEmpty()) {
            out.add(new QuestData.Target("item", items, count));
         }
      } else if (o.has("entity")) {
         List<String> entities = readAcceptedIds(o, "acceptedMobs", "entity");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (!entities.isEmpty()) {
            out.add(new QuestData.Target("entity", entities, count));
         }
      } else if (o.has("kill") || o.has("acceptedMobs")) {
         List<String> entities = readAcceptedIds(o, "acceptedMobs", "kill");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (!entities.isEmpty()) {
            out.add(new QuestData.Target("entity", entities, count));
         }
      } else if (o.has("effect")) {
         String eff = optString(o, "effect");
         if (eff != null && !eff.isBlank()) {
            out.add(new QuestData.Target("effect", eff, 1));
         }
      } else if (o.has("advancement")) {
         String adv = optString(o, "advancement");
         if (adv != null && !adv.isBlank()) {
            out.add(new QuestData.Target("advancement", adv, 1));
         }
      } else if (o.has("observe")) {
         String observe = optString(o, "observe");
         if (observe != null && !observe.isBlank()) {
            out.add(new QuestData.Target("observe", observe, 1));
         }
      } else if (o.has("check")) {
         String text = optString(o, "check");
         if (text == null || text.isBlank() || "true".equalsIgnoreCase(text.trim())) {
            text = "Understand";
         }

         out.add(new QuestData.Target("check", text, 1));
      } else if (o.has("biome")) {
         String biome = optString(o, "biome");
         if (biome != null && !biome.isBlank()) {
            out.add(new QuestData.Target("biome", biome, 1));
         }
      } else if (o.has("dimension")) {
         String dimension = optString(o, "dimension");
         if (dimension != null && !dimension.isBlank()) {
            out.add(new QuestData.Target("dimension", dimension, 1));
         }
      } else if (o.has("xp")) {
         String xpType = optString(o, "xp");
         int count = o.has("count") ? o.get("count").getAsInt() : 1;
         if (xpType != null && !xpType.isBlank()) {
            out.add(new QuestData.Target("xp", xpType, count));
         }
      } else if (o.has("levelup_level")) {
         int count;
         try {
            count = o.get("levelup_level").getAsInt();
         } catch (Exception ignored) {
            count = o.has("count") ? o.get("count").getAsInt() : 1;
         }

         out.add(new QuestData.Target("levelup_level", "level", count));
      } else {
         if (o.has("field")) {
            String fieldValue = optString(o, "field");
            if (fieldValue == null || fieldValue.isBlank()) {
               return;
            }

            String hint = optString(o, "field_text");
            if (hint == null || hint.isBlank()) {
               hint = optString(o, "fieldText");
            }

            out.add(new QuestData.Target("field", fieldValue, 1, hint));
         }
      }
   }

   private static List<String> readAcceptedIds(JsonObject obj, String listKey, String singleKey) {
      List<String> out = new ArrayList<>();
      if (obj == null) {
         return out;
      }

      if (listKey != null && obj.has(listKey) && obj.get(listKey).isJsonArray()) {
         for (JsonElement element : obj.getAsJsonArray(listKey)) {
            if (element != null && element.isJsonPrimitive()) {
               String value = element.getAsString();
               if (value != null && !value.isBlank() && !out.contains(value)) {
                  out.add(value);
               }
            }
         }
      }

      if (singleKey != null && obj.has(singleKey)) {
         JsonElement element = obj.get(singleKey);
         if (element != null) {
            if (element.isJsonArray()) {
               for (JsonElement value : element.getAsJsonArray()) {
                  if (value != null && value.isJsonPrimitive()) {
                     String raw = value.getAsString();
                     if (raw != null && !raw.isBlank() && !out.contains(raw)) {
                        out.add(raw);
                     }
                  }
               }
            } else if (element.isJsonPrimitive()) {
               String value = element.getAsString();
               if (value != null && !value.isBlank() && !out.contains(value)) {
                  out.add(value);
               }
            }
         }
      }

      return out;
   }

   public static QuestData.NetworkSnapshot parseNetworkJson(String json) {
      long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
      QuestData.DataStore parsed = new QuestData.DataStore();

      try {
         JsonElement rootEl = (JsonElement)GSON.fromJson(json, JsonElement.class);
         if (rootEl != null && rootEl.isJsonObject()) {
            JsonObject root = rootEl.getAsJsonObject();
            if (root.has("categories") && root.get("categories").isJsonArray()) {
               for (JsonElement el : root.getAsJsonArray("categories")) {
                  if (el.isJsonObject()) {
                     JsonObject o = el.getAsJsonObject();
                     String id = optString(o, "id");
                     if (id != null && !id.isBlank()) {
                        String icon = optString(o, "icon");
                        String name = optString(o, "name");
                        Map<String, String> nameTranslations = parseNameTranslations(o);
                        int order = parseIntFlexible(o, "order", 0);
                        boolean excludeFromAll = parseBoolFlexible(o, "excludeFromAll", false);
                        String dependency = optString(o, "dependency");
                        boolean autoComplete = parseBoolFlexible(o, "auto_complete", parseBoolFlexible(o, "autoComplete", false));
                        boolean treeLayout = parseBoolFlexible(o, "treeLayout", false);
                        String background = optString(o, "background");
                        float backgroundTileScale = parseFloatFlexible(o, "backgroundTileScale", 0.5F);
                        boolean backgroundDarkening = parseBoolFlexible(o, "backgroundDarkening", false);
                        float backgroundDarkeningOpacity = parseFloatFlexible(o, "backgroundDarkeningOpacity", 0.45F);
                        List<QuestData.Sticker> stickers = parseStickers(o);
                        parsed.categories
                           .put(
                              id,
                              new QuestData.Category(
                                 id,
                                 icon,
                                 name,
                                 nameTranslations,
                                 order,
                                 excludeFromAll,
                                 dependency,
                                 autoComplete,
                                 treeLayout,
                                 background,
                                 backgroundTileScale,
                                 backgroundDarkening,
                                 backgroundDarkeningOpacity,
                                 stickers
                              )
                           );
                     }
                  }
               }
            }

            if (root.has("subCategories") && root.get("subCategories").isJsonArray()) {
               for (JsonElement el : root.getAsJsonArray("subCategories")) {
                  if (el.isJsonObject()) {
                     JsonObject o = el.getAsJsonObject();
                     String id = optString(o, "id");
                     if (id != null && !id.isBlank()) {
                        String cat = optString(o, "category");
                        if (cat == null) {
                           cat = "";
                        }

                        String icon = optString(o, "icon");
                        String name = optString(o, "name");
                        Map<String, String> nameTranslations = parseNameTranslations(o);
                        int order = parseIntFlexible(o, "order", 0);
                        boolean defaultOpen = parseBoolFlexible(o, "defaultOpen", true);
                        String sourcePath = optString(o, "sourcePath");
                        List<String> questIds = new ArrayList<>();
                        if (o.has("quests") && o.get("quests").isJsonArray()) {
                           for (JsonElement qe : o.getAsJsonArray("quests")) {
                              if (qe.isJsonPrimitive()) {
                                 String qid = qe.getAsString();
                                 if (qid != null && !qid.isBlank()) {
                                    questIds.add(qid);
                                 }
                              }
                           }
                        }

                        String key = subKey(cat, id);
                        parsed.subCategories
                           .put(key, new QuestData.SubCategory(id, cat, icon, name, nameTranslations, order, defaultOpen, questIds, sourcePath));
                     }
                  }
               }
            }

            if (root.has("quests") && root.get("quests").isJsonArray()) {
               for (JsonElement el : root.getAsJsonArray("quests")) {
                  if (el.isJsonObject()) {
                     JsonObject o = el.getAsJsonObject();
                     String id = optString(o, "id");
                     if (id != null && !id.isBlank()) {
                        String name = optString(o, "name");
                        String icon = optString(o, "icon");
                        String description = optString(o, "description");
                        Map<String, String> nameTranslations = parseTranslations(o, "name");
                        Map<String, String> descriptionTranslations = parseTranslations(o, "description");
                        String media = optString(o, "media");
                        List<String> deps = new ArrayList<>();
                        if (o.has("dependencies") && o.get("dependencies").isJsonArray()) {
                           for (JsonElement d : o.getAsJsonArray("dependencies")) {
                              if (d.isJsonPrimitive()) {
                                 String s = d.getAsString();
                                 if (!s.isBlank()) {
                                    deps.add(s);
                                 }
                              }
                           }
                        }

                        List<String> incompatibleDeps = parseStringList(o, "incompatibleDependencies");
                        boolean optional = parseBoolFlexible(o, "optional", false);
                        boolean repeatable = parseBoolFlexible(o, "repeatable", false);
                        boolean autoComplete = parseBoolFlexible(o, "auto_complete", parseBoolFlexible(o, "autoComplete", false));
                        boolean lockAfterDependency = parseBoolFlexible(o, "lock_after_dependency", parseBoolFlexible(o, "lockAfterDependency", false));
                        boolean hiddenUnderDependency = parseBoolFlexible(o, "hiddenUnderDependency", false);
                        QuestData.Rewards rewards = new QuestData.Rewards(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), "", 0);
                        if (o.has("rewards") && o.get("rewards").isJsonObject()) {
                           JsonObject ro = o.getAsJsonObject("rewards");
                           List<QuestData.RewardEntry> rItems = new ArrayList<>();
                           if (ro.has("items") && ro.get("items").isJsonArray()) {
                              for (JsonElement ie : ro.getAsJsonArray("items")) {
                                 if (ie.isJsonObject()) {
                                    JsonObject io = ie.getAsJsonObject();
                                    String item = optString(io, "item");
                                    int cnt = io.has("count") ? io.get("count").getAsInt() : 1;
                                    if (item != null && !item.isBlank()) {
                                       rItems.add(new QuestData.RewardEntry(item, cnt));
                                    }
                                 }
                              }
                           }

                           List<QuestData.CommandReward> cmds = new ArrayList<>();
                           if (ro.has("command") && ro.get("command").isJsonPrimitive()) {
                              String c = ro.get("command").getAsString();
                              if (c != null && !c.isBlank()) {
                                 cmds.add(new QuestData.CommandReward(c, "", ""));
                              }
                           }

                           if (ro.has("commands") && ro.get("commands").isJsonArray()) {
                              for (JsonElement ce : ro.getAsJsonArray("commands")) {
                                 if (ce != null) {
                                    if (ce.isJsonPrimitive()) {
                                       String c = ce.getAsString();
                                       if (c != null && !c.isBlank()) {
                                          cmds.add(new QuestData.CommandReward(c, "", ""));
                                       }
                                    } else if (ce.isJsonObject()) {
                                       JsonObject co = ce.getAsJsonObject();
                                       String c = optString(co, "command");
                                       String ic = optString(co, "icon");
                                       String ti = optString(co, "title");
                                       if (c != null && !c.isBlank()) {
                                          cmds.add(new QuestData.CommandReward(c, ic, ti));
                                       }
                                    }
                                 }
                              }
                           }

                           List<QuestData.FunctionReward> fns = new ArrayList<>();
                           if (ro.has("functions") && ro.get("functions").isJsonArray()) {
                              for (JsonElement fe : ro.getAsJsonArray("functions")) {
                                 if (fe != null) {
                                    if (fe.isJsonPrimitive()) {
                                       String f = fe.getAsString();
                                       if (f != null && !f.isBlank()) {
                                          fns.add(new QuestData.FunctionReward(f, "", ""));
                                       }
                                    } else if (fe.isJsonObject()) {
                                       JsonObject fo = fe.getAsJsonObject();
                                       String f = optString(fo, "function");
                                       String ic = optString(fo, "icon");
                                       String ti = optString(fo, "title");
                                       if (f != null && !f.isBlank()) {
                                          fns.add(new QuestData.FunctionReward(f, ic, ti));
                                       }
                                    }
                                 }
                              }
                           }

                           List<QuestData.LootTableReward> lootTables = new ArrayList<>();
                           if (ro.has("lootTables") && ro.get("lootTables").isJsonArray()) {
                              for (JsonElement le : ro.getAsJsonArray("lootTables")) {
                                 if (le.isJsonObject()) {
                                    JsonObject lo = le.getAsJsonObject();
                                    String lootTable = optString(lo, "lootTable");
                                    String ic = optString(lo, "icon");
                                    String ti = optString(lo, "title");
                                    if (lootTable != null && !lootTable.isBlank()) {
                                       lootTables.add(new QuestData.LootTableReward(lootTable, ic, ti));
                                    }
                                 }
                              }
                           }

                           List<QuestData.AdvancementReward> advancements = new ArrayList<>();
                           if (ro.has("advancements") && ro.get("advancements").isJsonArray()) {
                              for (JsonElement ae : ro.getAsJsonArray("advancements")) {
                                 if (ae != null) {
                                    if (ae.isJsonPrimitive()) {
                                       String advancement = ae.getAsString();
                                       if (advancement != null && !advancement.isBlank()) {
                                          advancements.add(new QuestData.AdvancementReward(advancement));
                                       }
                                    } else if (ae.isJsonObject()) {
                                       String advancement = optString(ae.getAsJsonObject(), "advancement");
                                       if (advancement != null && !advancement.isBlank()) {
                                          advancements.add(new QuestData.AdvancementReward(advancement));
                                       }
                                    }
                                 }
                              }
                           }

                           List<QuestData.ToastReward> toasts = new ArrayList<>();
                           if (ro.has("toasts") && ro.get("toasts").isJsonArray()) {
                              for (JsonElement te : ro.getAsJsonArray("toasts")) {
                                 if (te.isJsonObject()) {
                                    JsonObject toast = te.getAsJsonObject();
                                    String title = optString(toast, "title");
                                    String toastDescription = optString(toast, "description");
                                    String toastIcon = optString(toast, "icon");
                                    if (title != null && !title.isBlank()
                                       || toastDescription != null && !toastDescription.isBlank()
                                       || toastIcon != null && !toastIcon.isBlank()) {
                                       toasts.add(new QuestData.ToastReward(title, toastDescription, toastIcon));
                                    }
                                 }
                              }
                           }

                           String expType = optString(ro, "expType");
                           int expAmount = ro.has("expAmount") && ro.get("expAmount").isJsonPrimitive() && ro.getAsJsonPrimitive("expAmount").isNumber()
                              ? ro.getAsJsonPrimitive("expAmount").getAsInt()
                              : 0;
                           rewards = new QuestData.Rewards(rItems, cmds, fns, lootTables, advancements, toasts, expType, expAmount);
                        }

                        String type = optString(o, "type");
                        QuestData.Completion completion = new QuestData.Completion(List.of());
                        if (o.has("completion") && o.get("completion").isJsonObject()) {
                           JsonObject co = o.getAsJsonObject("completion");
                           List<QuestData.Target> targets = new ArrayList<>();
                           if (co.has("targets") && co.get("targets").isJsonArray()) {
                              for (JsonElement te : co.getAsJsonArray("targets")) {
                                 if (te.isJsonObject()) {
                                    JsonObject to = te.getAsJsonObject();
                                    String kind = optString(to, "kind");

                                    List<String> acceptedIds = switch (kind == null ? "" : kind) {
                                       case "item", "submit" -> readAcceptedIds(to, "acceptedItems", "id");
                                       case "entity" -> readAcceptedIds(to, "acceptedMobs", "id");
                                       default -> {
                                          String tid = optString(to, "id");
                                          yield tid != null && !tid.isBlank() ? List.of(tid) : List.of();
                                       }
                                    };
                                    int count = to.has("count") ? to.get("count").getAsInt() : 1;
                                    String hint = optString(to, "hint");
                                    if (kind != null && !kind.isBlank() && !acceptedIds.isEmpty()) {
                                       targets.add(new QuestData.Target(kind, acceptedIds, count, hint));
                                    }
                                 }
                              }
                           }

                           completion = new QuestData.Completion(targets);
                        }

                        String category = optString(o, "category");
                        String subCategory = optString(o, "subCategory");
                        String sourcePath = optString(o, "sourcePath");
                        int treeX = parseIntFlexible(o, "treeX", -1);
                        int treeY = parseIntFlexible(o, "treeY", -1);
                        String treeBackground = optString(o, "treeBackground");
                        boolean treeOrigin = parseBoolFlexible(o, "treeOrigin", false);
                        QuestData.Quest q = new QuestData.Quest(
                           id,
                           name,
                           icon,
                           description,
                           nameTranslations,
                           descriptionTranslations,
                           deps,
                           incompatibleDeps,
                           lockAfterDependency,
                           optional,
                           repeatable,
                           autoComplete,
                           hiddenUnderDependency,
                           rewards,
                           type,
                           completion,
                           category,
                           subCategory,
                           sourcePath,
                           treeX,
                           treeY,
                           treeBackground,
                           treeOrigin,
                           media
                        );
                        if (!isQuestDisabled(q)) {
                           parsed.quests.put(q.id, q);
                        }
                     }
                  }
               }
            }

            if (!parsed.categories.containsKey("all")) {
               parsed.categories.put("all", new QuestData.Category("all", "minecraft:book", "All", Integer.MIN_VALUE, false, "", false));
            }

            ensureSubCategoriesFromQuests(parsed);
            if (startedAt != 0L) {
               BoundlessDebug.rateLimited(
                  "client-quest-parse",
                  2000L,
                  "bytes={}, quests={}, categories={}, elapsed={}ms",
                  json == null ? 0 : json.length(),
                  parsed.quests.size(),
                  parsed.categories.size(),
                  (System.nanoTime() - startedAt) / 1000000L
               );
            }

            return new QuestData.NetworkSnapshot(
               Collections.unmodifiableMap(new LinkedHashMap<>(parsed.quests)),
               Collections.unmodifiableMap(new LinkedHashMap<>(parsed.categories)),
               Collections.unmodifiableMap(new LinkedHashMap<>(parsed.subCategories))
            );
         } else {
            throw new IllegalArgumentException("Quest sync root is invalid");
         }
      } catch (Exception e) {
         throw new IllegalArgumentException("Could not parse synced quest data", e);
      }
   }

   public static synchronized void applyNetworkSnapshot(QuestData.NetworkSnapshot snapshot) {
      if (snapshot != null) {
         CLIENT_DATA.clear();
         CLIENT_DATA.quests.putAll(snapshot.quests());
         CLIENT_DATA.categories.putAll(snapshot.categories());
         CLIENT_DATA.subCategories.putAll(snapshot.subCategories());
         CLIENT_DATA.rebuildQuestIndex();
         CLIENT_DATA.worldId = null;
         CLIENT_DATA.networkAuthoritative = true;
         CLIENT_DATA.loaded = true;
      }
   }

   public static void applyNetworkJson(String json) {
      applyNetworkSnapshot(parseNetworkJson(json));
   }

   public static synchronized void clearClientNetworkData() {
      if (FMLEnvironment.getDist() == Dist.CLIENT) {
         CLIENT_DATA.clear();
         CLIENT_DATA.rebuildQuestIndex();
         CLIENT_DATA.networkAuthoritative = false;
         CLIENT_DATA.worldId = null;
         CLIENT_DATA.loaded = true;
      }
   }

   private static String optString(JsonObject o, String key) {
      return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
   }

   private static int parseIntFlexible(JsonObject o, String key, int def) {
      if (!o.has(key)) {
         return def;
      }

      JsonPrimitive p = o.getAsJsonPrimitive(key);
      if (p == null) {
         return def;
      }

      if (p.isNumber()) {
         return p.getAsInt();
      }

      try {
         return Integer.parseInt(p.getAsString());
      } catch (Exception ignored) {
         return def;
      }
   }

   private static boolean parseBoolFlexible(JsonObject o, String key, boolean def) {
      if (!o.has(key)) {
         return def;
      }

      JsonPrimitive p = o.getAsJsonPrimitive(key);
      if (p == null) {
         return def;
      }

      if (p.isBoolean()) {
         return p.getAsBoolean();
      }

      try {
         return Boolean.parseBoolean(p.getAsString());
      } catch (Exception ignored) {
         return def;
      }
   }

   private static String categoryKey(String categoryId) {
      return categoryId == null ? "" : categoryId.trim().toLowerCase(Locale.ROOT);
   }

   private static float parseFloatFlexible(JsonObject o, String key, float def) {
      if (o != null && o.has(key) && !o.get(key).isJsonNull()) {
         try {
            return o.get(key).getAsFloat();
         } catch (RuntimeException ignored) {
            return def;
         }
      } else {
         return def;
      }
   }

   private static List<QuestData.Sticker> parseStickers(JsonObject object) {
      if (object != null && object.has("stickers") && object.get("stickers").isJsonArray()) {
         List<QuestData.Sticker> stickers = new ArrayList<>();

         for (JsonElement element : object.getAsJsonArray("stickers")) {
            if (element.isJsonObject()) {
               JsonObject sticker = element.getAsJsonObject();
               String type = optString(sticker, "type");
               String value = optString(sticker, "value");
               if (value != null && !value.isBlank()) {
                  stickers.add(
                     new QuestData.Sticker(
                        type, value, parseIntFlexible(sticker, "x", 0), parseIntFlexible(sticker, "y", 0), parseFloatFlexible(sticker, "scale", 1.0F)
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

   private static JsonObject safeObject(Reader reader) {
      JsonElement el = (JsonElement)GsonHelper.fromJson(GSON, reader, JsonElement.class);
      return el != null && el.isJsonObject() ? el.getAsJsonObject() : null;
   }

   public static final class AdvancementReward {
      public final String advancement;

      public AdvancementReward(String advancement) {
         this.advancement = advancement == null ? "" : advancement;
      }
   }

   public static final class Category {
      public final String id;
      public final String icon;
      public final String fallbackName;
      public final Map<String, String> nameTranslations;
      public String name;
      public final int order;
      public final boolean excludeFromAll;
      public final String dependency;
      public final boolean autoComplete;
      public final boolean treeLayout;
      public final String background;
      public final float backgroundTileScale;
      public final boolean backgroundDarkening;
      public final float backgroundDarkeningOpacity;
      public final List<QuestData.Sticker> stickers;

      public Category(String id, String icon, String name, int order, boolean excludeFromAll, String dependency, boolean autoComplete) {
         this(id, icon, name, order, excludeFromAll, dependency, autoComplete, false, "");
      }

      public Category(String id, String icon, String name, int order, boolean excludeFromAll, String dependency, boolean autoComplete, boolean treeLayout) {
         this(id, icon, name, order, excludeFromAll, dependency, autoComplete, treeLayout, "");
      }

      public Category(
         String id, String icon, String name, int order, boolean excludeFromAll, String dependency, boolean autoComplete, boolean treeLayout, String background
      ) {
         this(id, icon, name, order, excludeFromAll, dependency, autoComplete, treeLayout, background, false, 0.45F);
      }

      public Category(
         String id,
         String icon,
         String name,
         int order,
         boolean excludeFromAll,
         String dependency,
         boolean autoComplete,
         boolean treeLayout,
         String background,
         boolean backgroundDarkening,
         float backgroundDarkeningOpacity
      ) {
         this(
            id,
            icon,
            name,
            order,
            excludeFromAll,
            dependency,
            autoComplete,
            treeLayout,
            background,
            0.5F,
            backgroundDarkening,
            backgroundDarkeningOpacity,
            List.of()
         );
      }

      public Category(
         String id,
         String icon,
         String name,
         int order,
         boolean excludeFromAll,
         String dependency,
         boolean autoComplete,
         boolean treeLayout,
         String background,
         boolean backgroundDarkening,
         float backgroundDarkeningOpacity,
         List<QuestData.Sticker> stickers
      ) {
         this(
            id,
            icon,
            name,
            order,
            excludeFromAll,
            dependency,
            autoComplete,
            treeLayout,
            background,
            0.5F,
            backgroundDarkening,
            backgroundDarkeningOpacity,
            stickers
         );
      }

      public Category(
         String id,
         String icon,
         String name,
         int order,
         boolean excludeFromAll,
         String dependency,
         boolean autoComplete,
         boolean treeLayout,
         String background,
         float backgroundTileScale,
         boolean backgroundDarkening,
         float backgroundDarkeningOpacity,
         List<QuestData.Sticker> stickers
      ) {
         this(
            id,
            icon,
            name,
            Map.of(),
            order,
            excludeFromAll,
            dependency,
            autoComplete,
            treeLayout,
            background,
            backgroundTileScale,
            backgroundDarkening,
            backgroundDarkeningOpacity,
            stickers
         );
      }

      public Category(
         String id,
         String icon,
         String name,
         Map<String, String> nameTranslations,
         int order,
         boolean excludeFromAll,
         String dependency,
         boolean autoComplete,
         boolean treeLayout,
         String background,
         float backgroundTileScale,
         boolean backgroundDarkening,
         float backgroundDarkeningOpacity,
         List<QuestData.Sticker> stickers
      ) {
         this.id = id;
         this.icon = icon != null && !icon.isBlank() ? icon : "minecraft:book";
         this.fallbackName = name != null && !name.isBlank() ? name : id;
         this.nameTranslations = QuestData.Quest.immutableTranslations(nameTranslations);
         this.name = QuestData.Quest.localizedQuestText(this.fallbackName, this.nameTranslations, id);
         this.order = order;
         this.excludeFromAll = excludeFromAll;
         this.dependency = dependency == null ? "" : dependency;
         this.autoComplete = autoComplete;
         this.treeLayout = treeLayout;
         this.background = background == null ? "" : background;
         this.backgroundTileScale = Math.max(0.1F, Math.min(2.0F, backgroundTileScale));
         this.backgroundDarkening = backgroundDarkening;
         this.backgroundDarkeningOpacity = Math.max(0.0F, Math.min(1.0F, backgroundDarkeningOpacity));
         this.stickers = stickers == null ? List.of() : List.copyOf(stickers);
      }

      private void relocalize() {
         this.name = QuestData.Quest.localizedQuestText(this.fallbackName, this.nameTranslations, this.id);
      }

      public Optional<Item> iconItem() {
         try {
            if (this.icon != null && !this.icon.isBlank() && !this.icon.contains("textures/")) {
               Identifier rl = Identifier.parse(this.icon);
               return BuiltInRegistries.ITEM.getOptional(rl);
            } else {
               return Optional.empty();
            }
         } catch (Exception ignored) {
            return Optional.empty();
         }
      }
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

   public static final class Completion {
      public final List<QuestData.Target> targets;

      public Completion(List<QuestData.Target> targets) {
         this.targets = targets == null ? List.of() : List.copyOf(targets);
      }
   }

   private static final class DataStore {
      final Map<String, QuestData.Quest> quests = new LinkedHashMap<>();
      final Map<String, QuestData.Category> categories = new LinkedHashMap<>();
      final Map<String, QuestData.SubCategory> subCategories = new LinkedHashMap<>();
      final Map<String, List<QuestData.Quest>> questsByCategory = new HashMap<>();
      final Map<String, List<QuestData.Quest>> incompatibleByQuestId = new HashMap<>();
      final Collection<QuestData.Quest> questView = Collections.unmodifiableCollection(this.quests.values());
      List<QuestData.Quest> orderedQuests = List.of();
      boolean loaded;
      boolean networkAuthoritative;
      String worldId;
      long revision;

      void clear() {
         this.quests.clear();
         this.categories.clear();
         this.subCategories.clear();
         this.questsByCategory.clear();
         this.incompatibleByQuestId.clear();
         this.orderedQuests = List.of();
      }

      void rebuildQuestIndex() {
         List<QuestData.Quest> ordered = new ArrayList<>(this.quests.values());
         ordered.sort(Comparator.comparing(QuestData.Quest::sourceSortKey));
         this.orderedQuests = List.copyOf(ordered);
         Map<String, List<QuestData.Quest>> grouped = new HashMap<>();
         Map<String, List<QuestData.Quest>> incompatible = new HashMap<>();

         for (QuestData.Quest quest : ordered) {
            if (quest != null) {
               grouped.computeIfAbsent(QuestData.categoryKey(quest.category), ignored -> new ArrayList<>()).add(quest);

               for (String questId : quest.incompatibleDependencies) {
                  incompatible.computeIfAbsent(questId, ignored -> new ArrayList<>()).add(quest);
               }
            }
         }

         this.questsByCategory.clear();

         for (Entry<String, List<QuestData.Quest>> entry : grouped.entrySet()) {
            this.questsByCategory.put(entry.getKey(), List.copyOf(entry.getValue()));
         }

         this.incompatibleByQuestId.clear();

         for (Entry<String, List<QuestData.Quest>> entry : incompatible.entrySet()) {
            this.incompatibleByQuestId.put(entry.getKey(), List.copyOf(entry.getValue()));
         }

         this.revision++;
      }
   }

   public static final class FunctionReward {
      public final String function;
      public final String icon;
      public final String title;

      public FunctionReward(String function, String icon, String title) {
         this.function = function == null ? "" : function;
         this.icon = icon == null ? "" : icon;
         this.title = title == null ? "" : title;
      }
   }

   public static final class LootTableReward {
      public final String lootTable;
      public final String icon;
      public final String title;

      public LootTableReward(String lootTable, String icon, String title) {
         this.lootTable = lootTable == null ? "" : lootTable;
         this.icon = icon == null ? "" : icon;
         this.title = title == null ? "" : title;
      }
   }

   public record NetworkSnapshot(
      Map<String, QuestData.Quest> quests, Map<String, QuestData.Category> categories, Map<String, QuestData.SubCategory> subCategories
   ) {
   }

   public static final class Quest {
      public final String id;
      public String name;
      private final String fallbackName;
      public final Map<String, String> nameTranslations;
      public final String icon;
      public String description;
      private final String fallbackDescription;
      public final Map<String, String> descriptionTranslations;
      public final String media;
      public final List<String> dependencies;
      public final List<String> incompatibleDependencies;
      public final boolean lockAfterDependency;
      public final boolean optional;
      public final boolean repeatable;
      public final boolean autoComplete;
      public final boolean hiddenUnderDependency;
      public final QuestData.Rewards rewards;
      public final String type;
      public final QuestData.Completion completion;
      public final String category;
      public final String subCategory;
      public final String sourcePath;
      public final int treeX;
      public final int treeY;
      public final String treeBackground;
      public final boolean treeOrigin;

      public Quest(
         String id,
         String name,
         String icon,
         String description,
         List<String> dependencies,
         boolean lockAfterDependency,
         boolean optional,
         boolean repeatable,
         boolean autoComplete,
         boolean hiddenUnderDependency,
         QuestData.Rewards rewards,
         String type,
         QuestData.Completion completion,
         String category,
         String subCategory,
         String sourcePath
      ) {
         this(
            id,
            name,
            icon,
            description,
            dependencies,
            lockAfterDependency,
            optional,
            repeatable,
            autoComplete,
            hiddenUnderDependency,
            rewards,
            type,
            completion,
            category,
            subCategory,
            sourcePath,
            -1,
            -1,
            "square"
         );
      }

      public Quest(
         String id,
         String name,
         String icon,
         String description,
         List<String> dependencies,
         boolean lockAfterDependency,
         boolean optional,
         boolean repeatable,
         boolean autoComplete,
         boolean hiddenUnderDependency,
         QuestData.Rewards rewards,
         String type,
         QuestData.Completion completion,
         String category,
         String subCategory,
         String sourcePath,
         int treeX,
         int treeY,
         String treeBackground
      ) {
         this(
            id,
            name,
            icon,
            description,
            dependencies,
            lockAfterDependency && dependencies != null ? dependencies : List.of(),
            lockAfterDependency,
            optional,
            repeatable,
            autoComplete,
            hiddenUnderDependency,
            rewards,
            type,
            completion,
            category,
            subCategory,
            sourcePath,
            treeX,
            treeY,
            treeBackground,
            false
         );
      }

      public Quest(
         String id,
         String name,
         String icon,
         String description,
         List<String> dependencies,
         List<String> incompatibleDependencies,
         boolean lockAfterDependency,
         boolean optional,
         boolean repeatable,
         boolean autoComplete,
         boolean hiddenUnderDependency,
         QuestData.Rewards rewards,
         String type,
         QuestData.Completion completion,
         String category,
         String subCategory,
         String sourcePath,
         int treeX,
         int treeY,
         String treeBackground,
         boolean treeOrigin
      ) {
         this(
            id,
            name,
            icon,
            description,
            dependencies,
            incompatibleDependencies,
            lockAfterDependency,
            optional,
            repeatable,
            autoComplete,
            hiddenUnderDependency,
            rewards,
            type,
            completion,
            category,
            subCategory,
            sourcePath,
            treeX,
            treeY,
            treeBackground,
            treeOrigin,
            ""
         );
      }

      public Quest(
         String id,
         String name,
         String icon,
         String description,
         List<String> dependencies,
         List<String> incompatibleDependencies,
         boolean lockAfterDependency,
         boolean optional,
         boolean repeatable,
         boolean autoComplete,
         boolean hiddenUnderDependency,
         QuestData.Rewards rewards,
         String type,
         QuestData.Completion completion,
         String category,
         String subCategory,
         String sourcePath,
         int treeX,
         int treeY,
         String treeBackground,
         boolean treeOrigin,
         String media
      ) {
         this(
            id,
            name,
            icon,
            description,
            Map.of(),
            Map.of(),
            dependencies,
            incompatibleDependencies,
            lockAfterDependency,
            optional,
            repeatable,
            autoComplete,
            hiddenUnderDependency,
            rewards,
            type,
            completion,
            category,
            subCategory,
            sourcePath,
            treeX,
            treeY,
            treeBackground,
            treeOrigin,
            media
         );
      }

      public Quest(
         String id,
         String name,
         String icon,
         String description,
         Map<String, String> nameTranslations,
         Map<String, String> descriptionTranslations,
         List<String> dependencies,
         List<String> incompatibleDependencies,
         boolean lockAfterDependency,
         boolean optional,
         boolean repeatable,
         boolean autoComplete,
         boolean hiddenUnderDependency,
         QuestData.Rewards rewards,
         String type,
         QuestData.Completion completion,
         String category,
         String subCategory,
         String sourcePath,
         int treeX,
         int treeY,
         String treeBackground,
         boolean treeOrigin,
         String media
      ) {
         this.id = Objects.requireNonNull(id);
         this.nameTranslations = immutableTranslations(nameTranslations);
         this.descriptionTranslations = immutableTranslations(descriptionTranslations);
         this.fallbackName = name != null && !name.isBlank() ? name : id;
         this.fallbackDescription = description == null ? "" : description;
         this.name = localizedQuestText(this.fallbackName, this.nameTranslations, id);
         this.icon = icon != null && !icon.isBlank() ? icon : "boundless:quest_book";
         this.description = localizedQuestText(this.fallbackDescription, this.descriptionTranslations, "");
         this.media = media == null ? "" : media;
         this.dependencies = dependencies == null ? List.of() : List.copyOf(dependencies);
         this.incompatibleDependencies = !lockAfterDependency || incompatibleDependencies != null && !incompatibleDependencies.isEmpty()
            ? (incompatibleDependencies == null ? List.of() : List.copyOf(incompatibleDependencies))
            : this.dependencies;
         this.lockAfterDependency = lockAfterDependency;
         this.optional = optional;
         this.repeatable = repeatable;
         this.autoComplete = autoComplete;
         this.hiddenUnderDependency = hiddenUnderDependency;
         this.rewards = rewards;
         this.type = type == null ? "collection" : type;
         this.completion = completion;
         this.category = category != null && !category.isBlank() ? category : "misc";
         this.subCategory = subCategory == null ? "" : subCategory;
         this.sourcePath = sourcePath == null ? "" : sourcePath;
         this.treeX = treeX;
         this.treeY = treeY;
         this.treeBackground = normalizeTreeBackground(treeBackground);
         this.treeOrigin = treeOrigin;
      }

      private static Map<String, String> immutableTranslations(Map<String, String> translations) {
         if (translations != null && !translations.isEmpty()) {
            Map<String, String> normalized = new LinkedHashMap<>();
            translations.forEach((locale, text) -> {
               String key = normalizeLocale(locale);
               if (!key.isBlank() && text != null && !text.isBlank()) {
                  normalized.put(key, text);
               }
            });
            return normalized.isEmpty() ? Map.of() : Collections.unmodifiableMap(normalized);
         } else {
            return Map.of();
         }
      }

      private static String localizedQuestText(String fallback, Map<String, String> translations, String emptyFallback) {
         String base = fallback != null && !fallback.isBlank() ? fallback : emptyFallback;
         if (Config.multiLanguageQuests() && translations != null && !translations.isEmpty() && FMLEnvironment.getDist() == Dist.CLIENT) {
            String locale = normalizeLocale(Config.preferredLanguage());
            if (locale.isBlank() || "client".equals(locale)) {
               try {
                  locale = normalizeLocale(Minecraft.getInstance().getLanguageManager().getSelected());
               } catch (Throwable ignored) {
                  locale = "en_us";
               }
            }

            String translated = translatedText(translations, locale);
            if (translated == null) {
               translated = translatedText(translations, "en_us");
            }

            if (translated == null) {
               translated = translations.get("en");
            }

            return translated != null && !translated.isBlank() ? translated : base;
         } else {
            return base;
         }
      }

      private static String translatedText(Map<String, String> translations, String locale) {
         String translated = translations.get(locale);
         if (translated == null && locale.contains("_")) {
            translated = translations.get(locale.substring(0, locale.indexOf(95)));
         }

         return translated;
      }

      private static String normalizeLocale(String locale) {
         return locale == null ? "" : locale.trim().toLowerCase(Locale.ROOT).replace('-', '_');
      }

      private void relocalize() {
         this.name = localizedQuestText(this.fallbackName, this.nameTranslations, this.id);
         this.description = localizedQuestText(this.fallbackDescription, this.descriptionTranslations, "");
      }

      private static String normalizeTreeBackground(String raw) {
         String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);

         return switch (value) {
            case "circle", "diamond", "rounded_square", "square" -> value;
            default -> "square";
         };
      }

      public Optional<Item> iconItem() {
         try {
            if (this.icon != null && !this.icon.isBlank() && !this.icon.contains("textures/")) {
               Identifier rl = Identifier.parse(this.icon);
               return BuiltInRegistries.ITEM.getOptional(rl);
            } else {
               return Optional.empty();
            }
         } catch (Exception ignored) {
            return Optional.empty();
         }
      }

      public String sourceSortKey() {
         return this.sourcePath != null && !this.sourcePath.isBlank() ? this.sourcePath.toLowerCase(Locale.ROOT) : this.id.toLowerCase(Locale.ROOT);
      }

      public String sourceFileName() {
         if (this.sourcePath != null && !this.sourcePath.isBlank()) {
            int lastSlash = this.sourcePath.lastIndexOf(47);
            return lastSlash >= 0 ? this.sourcePath.substring(lastSlash + 1) : this.sourcePath;
         } else {
            return this.id;
         }
      }
   }

   public static final class RewardEntry {
      public final String item;
      public final List<String> acceptedItems;
      public final int count;

      public RewardEntry(String item, int count) {
         this(item != null && !item.isBlank() ? List.of(item) : List.of(), count);
      }

      public RewardEntry(List<String> acceptedItems, int count) {
         List<String> normalized = new ArrayList<>();
         if (acceptedItems != null) {
            for (String acceptedItem : acceptedItems) {
               if (acceptedItem != null) {
                  String trimmed = acceptedItem.trim();
                  if (!trimmed.isBlank() && !normalized.contains(trimmed)) {
                     normalized.add(trimmed);
                  }
               }
            }
         }

         this.acceptedItems = List.copyOf(normalized);
         this.item = this.acceptedItems.isEmpty() ? "" : this.acceptedItems.get(0);
         this.count = Math.max(1, count);
      }

      public List<String> acceptedItemsOrLegacy() {
         return this.acceptedItems.isEmpty() && this.item != null && !this.item.isBlank() ? List.of(this.item) : this.acceptedItems;
      }
   }

   public static final class Rewards {
      public final List<QuestData.RewardEntry> items;
      public final List<QuestData.CommandReward> commands;
      public final List<QuestData.FunctionReward> functions;
      public final List<QuestData.LootTableReward> lootTables;
      public final List<QuestData.AdvancementReward> advancements;
      public final List<QuestData.ToastReward> toasts;
      public final String expType;
      public final int expAmount;

      public Rewards(
         List<QuestData.RewardEntry> items,
         List<QuestData.CommandReward> commands,
         List<QuestData.FunctionReward> functions,
         List<QuestData.LootTableReward> lootTables,
         List<QuestData.AdvancementReward> advancements,
         List<QuestData.ToastReward> toasts,
         String expType,
         int expAmount
      ) {
         this.items = items == null ? List.of() : List.copyOf(items);
         this.commands = commands == null ? List.of() : List.copyOf(commands);
         this.functions = functions == null ? List.of() : List.copyOf(functions);
         this.lootTables = lootTables == null ? List.of() : List.copyOf(lootTables);
         this.advancements = advancements == null ? List.of() : List.copyOf(advancements);
         this.toasts = toasts == null ? List.of() : List.copyOf(toasts);
         this.expType = expType == null ? "" : expType;
         this.expAmount = Math.max(0, expAmount);
      }

      public boolean hasExp() {
         return !this.expType.isBlank() && this.expAmount > 0;
      }

      public boolean hasCommands() {
         return this.commands != null && !this.commands.isEmpty();
      }

      public boolean hasFunctions() {
         return this.functions != null && !this.functions.isEmpty();
      }

      public boolean hasLootTables() {
         return this.lootTables != null && !this.lootTables.isEmpty();
      }

      public boolean hasAdvancements() {
         return this.advancements != null && !this.advancements.isEmpty();
      }

      public boolean hasToasts() {
         return this.toasts != null && !this.toasts.isEmpty();
      }

      public boolean hasAny() {
         return this.items != null && !this.items.isEmpty()
            || this.hasCommands()
            || this.hasFunctions()
            || this.hasLootTables()
            || this.hasAdvancements()
            || this.hasToasts()
            || this.hasExp();
      }
   }

   public record Sticker(String type, String value, int x, int y, float scale) {
      public Sticker(String type, String value, int x, int y) {
         this(type, value, x, y, 1.0F);
      }

      public Sticker {
         type = "icon".equalsIgnoreCase(type) ? "icon" : "text";
         value = value == null ? "" : value;
         scale = Math.max(0.25F, Math.min(4.0F, scale));
      }
   }

   public static final class SubCategory {
      public final String id;
      public final String category;
      public final String icon;
      public final String fallbackName;
      public final Map<String, String> nameTranslations;
      public String name;
      public final int order;
      public final boolean defaultOpen;
      public final List<String> quests;
      public final String sourcePath;

      public SubCategory(String id, String category, String icon, String name, int order, boolean defaultOpen, List<String> quests, String sourcePath) {
         this(id, category, icon, name, Map.of(), order, defaultOpen, quests, sourcePath);
      }

      public SubCategory(
         String id,
         String category,
         String icon,
         String name,
         Map<String, String> nameTranslations,
         int order,
         boolean defaultOpen,
         List<String> quests,
         String sourcePath
      ) {
         this.id = id == null ? "" : id;
         this.category = category == null ? "" : category;
         this.icon = icon != null && !icon.isBlank() ? icon : "minecraft:book";
         this.fallbackName = name != null && !name.isBlank() ? name : this.id;
         this.nameTranslations = QuestData.Quest.immutableTranslations(nameTranslations);
         this.name = QuestData.Quest.localizedQuestText(this.fallbackName, this.nameTranslations, this.id);
         this.order = order;
         this.defaultOpen = defaultOpen;
         this.quests = quests == null ? List.of() : List.copyOf(quests);
         this.sourcePath = sourcePath == null ? "" : sourcePath;
      }

      private void relocalize() {
         this.name = QuestData.Quest.localizedQuestText(this.fallbackName, this.nameTranslations, this.id);
      }

      public Optional<Item> iconItem() {
         try {
            if (this.icon != null && !this.icon.isBlank() && !this.icon.contains("textures/")) {
               Identifier rl = Identifier.parse(this.icon);
               return BuiltInRegistries.ITEM.getOptional(rl);
            } else {
               return Optional.empty();
            }
         } catch (Exception ignored) {
            return Optional.empty();
         }
      }

      public String sourceSortKey() {
         if (this.sourcePath != null && !this.sourcePath.isBlank()) {
            String p = this.sourcePath;
            int lastSlash = p.lastIndexOf(47);
            String name = lastSlash >= 0 ? p.substring(lastSlash + 1) : p;
            return name.toLowerCase(Locale.ROOT);
         } else {
            return this.id.toLowerCase(Locale.ROOT);
         }
      }
   }

   public static final class Target {
      public final String kind;
      public final String id;
      public final List<String> acceptedIds;
      public final int count;
      public final String hint;

      public Target(String kind, String id, int count) {
         this(kind, id != null && !id.isBlank() ? List.of(id) : List.of(), count, "");
      }

      public Target(String kind, String id, int count, String hint) {
         this(kind, id != null && !id.isBlank() ? List.of(id) : List.of(), count, hint);
      }

      public Target(String kind, List<String> acceptedIds, int count) {
         this(kind, acceptedIds, count, "");
      }

      public Target(String kind, List<String> acceptedIds, int count, String hint) {
         this.kind = kind;
         List<String> normalized = new ArrayList<>();
         if (acceptedIds != null) {
            for (String acceptedId : acceptedIds) {
               if (acceptedId != null) {
                  String trimmed = acceptedId.trim();
                  if (!trimmed.isBlank() && !normalized.contains(trimmed)) {
                     normalized.add(trimmed);
                  }
               }
            }
         }

         this.acceptedIds = List.copyOf(normalized);
         this.id = this.acceptedIds.isEmpty() ? "" : this.acceptedIds.get(0);
         this.count = Math.max(1, count);
         this.hint = hint == null ? "" : hint;
      }

      public boolean isItem() {
         return "item".equals(this.kind);
      }

      public boolean isSubmit() {
         return "submit".equals(this.kind);
      }

      public boolean isEntity() {
         return "entity".equals(this.kind);
      }

      public boolean isEffect() {
         return "effect".equals(this.kind);
      }

      public boolean isAdvancement() {
         return "advancement".equals(this.kind);
      }

      public boolean isXp() {
         return "xp".equals(this.kind);
      }

      public boolean isLevelUpLevel() {
         return "levelup_level".equals(this.kind);
      }

      public boolean isFieldInput() {
         return "field".equals(this.kind);
      }

      public boolean isObserve() {
         return "observe".equals(this.kind);
      }

      public boolean isCheck() {
         return "check".equals(this.kind);
      }

      public boolean isBiome() {
         return "biome".equals(this.kind);
      }

      public boolean isDimension() {
         return "dimension".equals(this.kind);
      }

      public boolean hasMultipleAcceptedIds() {
         return this.acceptedIds.size() > 1;
      }

      public List<String> acceptedIdsOrLegacy() {
         return this.acceptedIds.isEmpty() && !this.id.isBlank() ? List.of(this.id) : this.acceptedIds;
      }
   }

   public static final class ToastReward {
      public final String title;
      public final String description;
      public final String icon;

      public ToastReward(String title, String description, String icon) {
         this.title = title == null ? "" : title;
         this.description = description == null ? "" : description;
         this.icon = icon == null ? "" : icon;
      }
   }
}
