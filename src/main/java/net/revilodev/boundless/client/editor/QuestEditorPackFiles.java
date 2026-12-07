package net.revilodev.boundless.client.editor;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.Blaze3D;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.network.BoundlessNetwork;
import net.revilodev.boundless.quest.QuestPackStorage;

public final class QuestEditorPackFiles {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Identifier GENERATED_PACK_ICON = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/pack.png");
   public static final String BUILTIN_PACK_NAME = "boundless";
   private static final long BACKUP_DEBOUNCE_MS = 300L;
   private static final ExecutorService BACKUP_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "Boundless questpack backup");
      thread.setDaemon(true);
      return thread;
   });
   private static final ConcurrentHashMap<Path, QuestEditorPackFiles.BackupRequest> PENDING_BACKUPS = new ConcurrentHashMap<>();
   private static final Set<Path> ACTIVE_BACKUPS = ConcurrentHashMap.newKeySet();
   private static int questPackUploadId = 1;

   private QuestEditorPackFiles() {
   }

   public static Path resourcePacksRoot() {
      return Minecraft.getInstance().gameDirectory.toPath().resolve("resourcepacks");
   }

   public static Path packsRoot() {
      return modDataQuestPacksRoot();
   }

   public static Path modDataQuestPacksRoot() {
      return Config.questPacksRoot();
   }

   public static boolean isInvalidPackFolderName(String name) {
      String value = safe(name).trim();
      String lower = value.toLowerCase(Locale.ROOT);
      return !hasPackNameContent(value)
         || !value.equals(normalizePackName(value))
         || value.startsWith(".")
         || lower.endsWith(".upload")
         || lower.endsWith(".tmp")
         || lower.endsWith(".temp");
   }

   public static boolean hasPackNameContent(String name) {
      return safe(name).toLowerCase(Locale.ROOT).matches(".*[a-z0-9].*");
   }

   public static boolean isInvalidNamespace(String namespace) {
      String value = safe(namespace).trim();
      return value.isBlank() || !value.matches("[a-z0-9_.-]+");
   }

   public static String namespaceFromPackName(String packName) {
      String value = normalizePackName(packName);
      if (value.isBlank()) {
         return "pack";
      }

      String normalized = value.replaceAll("^[_\\.-]+|[_\\.-]+$", "");
      return normalized.isBlank() ? "pack" : normalized;
   }

   public static String normalizePackName(String value) {
      String raw = safe(value).toLowerCase(Locale.ROOT);
      return raw.isBlank() ? "" : raw.replaceAll("\\s+", "-").replaceAll("[^a-z0-9_.-]", "");
   }

   public static String cleanIconId(String raw) {
      String value = safe(raw).trim();
      if (value.isBlank()) {
         return "";
      }

      String normalized = normalizeNamespacedId(value, false);
      return Identifier.tryParse(normalized) == null ? "" : normalized;
   }

   public static List<QuestEditorModels.QuestPack> listPacks() {
      ensureBuiltinPackWorkspace();
      QuestPackStorage.cleanupStagedQuestPacks(packsRoot());
      List<QuestEditorModels.QuestPack> packs = new ArrayList<>();
      Set<String> seen = new HashSet<>();
      Path root = packsRoot();
      if (Files.exists(root)) {
         try (DirectoryStream<Path> stream = Files.newDirectoryStream(root)) {
            for (Path path : stream) {
               if (Files.isDirectory(path)) {
                  String name = path.getFileName().toString();
                  if (isVisibleQuestPackDirectoryName(name)) {
                     String namespace = findNamespace(path);
                     boolean enabled = Config.isQuestPackApplied(name, readPackMeta(path, name).enabled);
                     packs.add(new QuestEditorModels.QuestPack(name, namespace, path, false, enabled));
                     seen.add(name);
                  }
               }
            }
         } catch (IOException var15) {
         }
      }

      Path rpRoot = resourcePacksRoot();
      if (Files.exists(rpRoot)) {
         try (DirectoryStream<Path> stream = Files.newDirectoryStream(rpRoot, "*.zip")) {
            for (Path zip : stream) {
               String file = zip.getFileName().toString();
               if (file.toLowerCase(Locale.ROOT).endsWith(".zip")) {
                  String name = file.substring(0, file.length() - 4);
                  if (!seen.contains(name)) {
                     String namespace = findNamespaceFromZip(zip);
                     if (!namespace.isBlank()) {
                        packs.add(new QuestEditorModels.QuestPack(name, namespace, packsRoot().resolve(name), true));
                        seen.add(name);
                     }
                  }
               }
            }
         } catch (IOException var13) {
         }
      }

      packs.sort(Comparator.comparing(a -> a.name.toLowerCase(Locale.ROOT)));
      return packs;
   }

   public static QuestEditorModels.QuestPack builtinPack() {
      ensureBuiltinPackWorkspace();
      Path root = packsRoot().resolve("boundless");
      return new QuestEditorModels.QuestPack("boundless", "boundless", root, false, Config.enableBuiltinQuestPack());
   }

   public static boolean isBuiltinPack(QuestEditorModels.QuestPack pack) {
      return pack != null && "boundless".equalsIgnoreCase(pack.name);
   }

   private static void ensureBuiltinPackWorkspace() {
      Path root = packsRoot().resolve("boundless");
      Path questsRoot = root.resolve("data").resolve("boundless").resolve("quests");
      Path materializedMarker = root.resolve(".boundless-workspace");

      try {
         if (!Files.exists(materializedMarker) || !containsCompleteBuiltinWorkspace(questsRoot)) {
            copyBundledQuestFiles(questsRoot);
            if (containsCompleteBuiltinWorkspace(questsRoot)) {
               Files.writeString(materializedMarker, "3\n", StandardCharsets.UTF_8);
            }
         }

         if (!Files.exists(packMetaPath(root))) {
            writePackMeta(root, "boundless", "Editable built-in Boundless quest pack", "boundless:quest_book", Config.enableBuiltinQuestPack());
         }
      } catch (Exception var4) {
      }
   }

   private static boolean containsQuestFiles(Path questsRoot) throws IOException {
      if (!Files.isDirectory(questsRoot)) {
         return false;
      }

      try (Stream<Path> files = Files.walk(questsRoot)) {
         return files.anyMatch(path -> Files.isRegularFile(path) && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"));
      }
   }

   private static boolean containsDirectQuestFiles(Path questsRoot) throws IOException {
      if (!Files.isDirectory(questsRoot)) {
         return false;
      }

      try (DirectoryStream<Path> files = Files.newDirectoryStream(questsRoot, "*.json")) {
         return files.iterator().hasNext();
      }
   }

   private static boolean containsCompleteBuiltinWorkspace(Path questsRoot) throws IOException {
      return containsDirectQuestFiles(questsRoot)
         && containsQuestFiles(questsRoot.resolve("categories"))
         && containsQuestFiles(questsRoot.resolve("sub-category"));
   }

   private static void copyBundledQuestFiles(Path questsRoot) throws Exception {
      Files.createDirectories(questsRoot);
      String resourceDirectory = "data/boundless/quests";

      try {
         IModFileInfo modFileInfo = ModList.get().getModFileById("boundless");
         if (modFileInfo != null) {
            for (Path root : modFileInfo.getFile().getContents().getContentRoots()) {
               Path modQuestDirectory = root.resolve("data").resolve("boundless").resolve("quests");
               if (Files.isDirectory(modQuestDirectory)) {
                  copyQuestDirectory(modQuestDirectory, questsRoot);
               }
            }
         }
      } catch (Exception var13) {
      }

      if (!containsCompleteBuiltinWorkspace(questsRoot)) {
         ClassLoader loader = QuestEditorPackFiles.class.getClassLoader();
         copyBundledQuestManifest(loader, resourceDirectory, questsRoot);
         if (!containsCompleteBuiltinWorkspace(questsRoot)) {
            Enumeration<URL> resources = loader.getResources(resourceDirectory);

            while (resources.hasMoreElements()) {
               URL resource = resources.nextElement();
               if ("file".equals(resource.getProtocol())) {
                  copyQuestDirectory(Path.of(resource.toURI()), questsRoot);
               } else if ("jar".equals(resource.getProtocol())) {
                  JarURLConnection connection = (JarURLConnection)resource.openConnection();

                  try (JarFile jar = connection.getJarFile()) {
                     copyQuestJarEntries(jar, resourceDirectory + "/", questsRoot);
                  }
               }
            }

            if (!containsCompleteBuiltinWorkspace(questsRoot)) {
               URL codeSource = QuestEditorPackFiles.class.getProtectionDomain().getCodeSource().getLocation();
               if (codeSource != null && "file".equals(codeSource.getProtocol())) {
                  Path source = Path.of(codeSource.toURI());
                  if (Files.isDirectory(source)) {
                     Path directory = source.resolve(resourceDirectory);
                     if (Files.isDirectory(directory)) {
                        copyQuestDirectory(directory, questsRoot);
                     }
                  } else if (source.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                     try (JarFile jar = new JarFile(source.toFile())) {
                        copyQuestJarEntries(jar, resourceDirectory + "/", questsRoot);
                     }
                  }
               }
            }
         }
      }
   }

   private static void copyBundledQuestManifest(ClassLoader loader, String resourceDirectory, Path questsRoot) {
      String manifestPath = resourceDirectory + "/workspace-files.txt";

      try {
         label109: {
            try (InputStream manifestStream = loader.getResourceAsStream(manifestPath)) {
               if (manifestStream != null) {
                  for (String relative : new BufferedReader(new InputStreamReader(manifestStream, StandardCharsets.UTF_8))
                     .lines()
                     .map(String::trim)
                     .filter(line -> !line.isBlank())
                     .toList()) {
                     Path target = questsRoot.resolve(relative).normalize();
                     if (target.startsWith(questsRoot) && !Files.exists(target)) {
                        try (InputStream input = loader.getResourceAsStream(resourceDirectory + "/" + relative)) {
                           if (input != null) {
                              Path parent = target.getParent();
                              if (parent != null) {
                                 Files.createDirectories(parent);
                              }

                              Files.copy(input, target);
                           }
                        }
                     }
                  }
                  break label109;
               }
            }

            return;
         }
      } catch (IOException var16) {
      }
   }

   private static void copyQuestDirectory(Path source, Path questsRoot) throws IOException {
      try (Stream<Path> files = Files.walk(source)) {
         for (Path file : files.filter(x$0 -> Files.isRegularFile(x$0)).toList()) {
            Path relative = source.relativize(file);
            Path target = questsRoot.resolve(relative).normalize();
            if (target.startsWith(questsRoot)) {
               Path parent = target.getParent();
               if (parent != null) {
                  Files.createDirectories(parent);
               }

               if (!Files.exists(target)) {
                  Files.copy(file, target);
               }
            }
         }
      }
   }

   private static void copyQuestJarEntries(JarFile jar, String prefix, Path questsRoot) throws IOException {
      Enumeration<JarEntry> entries = jar.entries();

      while (entries.hasMoreElements()) {
         JarEntry entry = entries.nextElement();
         if (!entry.isDirectory() && entry.getName().startsWith(prefix)) {
            String relative = entry.getName().substring(prefix.length());
            if (!relative.isBlank()) {
               Path target = questsRoot.resolve(relative).normalize();
               if (target.startsWith(questsRoot)) {
                  Path parent = target.getParent();
                  if (parent != null) {
                     Files.createDirectories(parent);
                  }

                  try (InputStream input = jar.getInputStream(entry)) {
                     if (!Files.exists(target)) {
                        Files.copy(input, target);
                     }
                  }
               }
            }
         }
      }
   }

   public static boolean isVisibleQuestPackDirectoryName(String name) {
      String value = safe(name).trim();
      if (value.isBlank()) {
         return false;
      }

      String lower = value.toLowerCase(Locale.ROOT);
      return !value.startsWith(".") && !lower.endsWith(".upload") && !lower.endsWith(".tmp") && !lower.endsWith(".temp");
   }

   public static QuestEditorModels.QuestPack findPackByName(String name) {
      for (QuestEditorModels.QuestPack pack : listPacks()) {
         if (pack.name.equals(name)) {
            return pack;
         }
      }

      return null;
   }

   public static boolean ensurePack(QuestEditorModels.QuestPack pack) {
      if (pack == null) {
         return false;
      }

      Path root = pack.root;
      return Files.isDirectory(root) ? true : !Files.exists(root);
   }

   public static String findNamespace(Path root) {
      Path data = root.resolve("data");
      if (!Files.isDirectory(data)) {
         return "";
      }

      try (DirectoryStream<Path> stream = Files.newDirectoryStream(data)) {
         String fallback = "";

         for (Path p : stream) {
            if (Files.isDirectory(p)) {
               String namespace = p.getFileName().toString();
               if (fallback.isBlank()) {
                  fallback = namespace;
               }

               Path questsDir = p.resolve("quests");
               if (Files.isDirectory(questsDir)) {
                  return namespace;
               }
            }
         }

         return fallback;
      } catch (IOException var11) {
         return "";
      }
   }

   public static String findNamespaceFromZip(Path zipPath) {
      if (zipPath != null && Files.exists(zipPath)) {
         try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            return zip.stream()
               .map(ZipEntry::getName)
               .filter(Objects::nonNull)
               .map(name -> name.replace('\\', '/'))
               .filter(name -> name.startsWith("data/"))
               .map(name -> name.split("/"))
               .filter(parts -> parts.length >= 3 && "data".equals(parts[0]) && "quests".equals(parts[2]))
               .map(parts -> (String)parts[1])
               .filter(ns -> !ns.isBlank())
               .findFirst()
               .orElse("");
         } catch (IOException var6) {
            return "";
         }
      } else {
         return "";
      }
   }

   public static QuestEditorModels.PackMeta readPackMeta(Path root, String fallbackName) {
      QuestEditorModels.PackMeta meta = new QuestEditorModels.PackMeta();
      meta.description = "Boundless Quest Pack: " + safe(fallbackName);
      meta.enabled = true;
      if (root == null) {
         return meta;
      }

      Path packMeta = packMetaPath(root);
      Path legacyPackMeta = root.resolve("pack.mcmeta");
      Path source = Files.exists(packMeta) ? packMeta : legacyPackMeta;
      if (!Files.exists(source)) {
         return meta;
      }

      try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
         if (!(JsonParser.parseReader(reader) instanceof JsonObject obj)) {
            return meta;
         }

         JsonObject pack = obj.has("pack") && obj.get("pack").isJsonObject() ? obj.getAsJsonObject("pack") : null;
         if (pack != null && pack.has("description") && pack.get("description").isJsonPrimitive()) {
            meta.description = safe(pack.get("description").getAsString());
         }

         JsonObject boundless = obj.has("boundless") && obj.get("boundless").isJsonObject() ? obj.getAsJsonObject("boundless") : null;
         if (boundless != null && boundless.has("icon_path") && boundless.get("icon_path").isJsonPrimitive()) {
            meta.iconPath = safe(boundless.get("icon_path").getAsString());
         }

         if (boundless != null && boundless.has("enabled")) {
            JsonElement enabled = boundless.get("enabled");
            if (enabled != null && enabled.isJsonPrimitive()) {
               try {
                  meta.enabled = enabled.getAsJsonPrimitive().isBoolean() ? enabled.getAsBoolean() : Boolean.parseBoolean(safe(enabled.getAsString()));
               } catch (Exception ignored) {
                  meta.enabled = true;
               }
            }
         }
      } catch (Exception var16) {
      }

      return meta;
   }

   public static boolean setQuestPackEnabled(QuestEditorModels.QuestPack pack, boolean enabled) {
      if (pack != null && pack.root != null) {
         try {
            QuestEditorModels.PackMeta meta = readPackMeta(pack.root, pack.name);
            writePackMeta(pack.root, pack.name, safe(meta.description), safe(meta.iconPath), enabled);
            QuestPackStorage.snapshotQuestPack(pack.root, pack.name, "enabled");
            return true;
         } catch (Exception ignored) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean sendPackEnabled(String id, boolean enabled, boolean builtin) {
      try {
         ClientPacketDistributor.sendToServer(new BoundlessNetwork.SetQuestPackEnabled(id, enabled, builtin), new CustomPacketPayload[0]);
         return true;
      } catch (Throwable ignored) {
         return false;
      }
   }

   public static boolean sendPack(QuestEditorModels.QuestPack pack, boolean enabled) {
      if (pack != null && pack.name != null && !pack.name.isBlank() && pack.root != null && Files.isDirectory(pack.root)) {
         try {
            byte[] zipBytes = zipDirectoryToBytes(pack.root);
            int uploadId = nextQuestPackUploadId();
            int chunkSize = 60000;
            int total = Math.max(1, (zipBytes.length + chunkSize - 1) / chunkSize);

            for (int i = 0; i < total; i++) {
               int start = i * chunkSize;
               int end = Math.min(zipBytes.length, start + chunkSize);
               byte[] part = Arrays.copyOfRange(zipBytes, start, end);
               ClientPacketDistributor.sendToServer(
                  new BoundlessNetwork.UploadQuestPackChunk(pack.name, enabled, uploadId, total, i, part), new CustomPacketPayload[0]
               );
            }

            return true;
         } catch (Throwable ignored) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean sendDeleteQuestPackToServer(String packName) {
      String normalizedName = safe(packName).trim();
      if (!normalizedName.isBlank() && !"boundless".equalsIgnoreCase(normalizedName)) {
         try {
            ClientPacketDistributor.sendToServer(new BoundlessNetwork.DeleteQuestPack(normalizedName), new CustomPacketPayload[0]);
            return true;
         } catch (Throwable ignored) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static int nextQuestPackUploadId() {
      questPackUploadId++;
      if (questPackUploadId <= 0) {
         questPackUploadId = 1;
      }

      return questPackUploadId;
   }

   public static byte[] zipDirectoryToBytes(Path sourceRoot) throws IOException {
      ByteArrayOutputStream out = new ByteArrayOutputStream();

      try (
         ZipOutputStream zos = new ZipOutputStream(out);
         Stream<Path> walk = Files.walk(sourceRoot);
      ) {
         for (Path src : (Iterable<Path>) walk::iterator) {
            if (!Files.isDirectory(src)) {
               Path rel = sourceRoot.relativize(src);
               String entryName = rel.toString().replace('\\', '/');
               zos.putNextEntry(new ZipEntry(entryName));
               Files.copy(src, zos);
               zos.closeEntry();
            }
         }
      }

      return out.toByteArray();
   }

   public static void reloadLater() {
      try {
         Minecraft mc = Minecraft.getInstance();
         if (mc == null) {
            return;
         }

         if (mc.getSingleplayerServer() != null) {
            mc.getSingleplayerServer().execute(() -> {
               try {
                  CommandSourceStack source = mc.getSingleplayerServer().createCommandSourceStack().withSuppressedOutput();
                  mc.getSingleplayerServer().getCommands().performPrefixedCommand(source, "boundless reload");
               } catch (Throwable var2x) {
               }
            });
            return;
         }

         if (mc.player != null && mc.player.connection != null) {
            try {
               mc.player.connection.sendCommand("boundless reload");
            } catch (Throwable ignored) {
               mc.player.connection.sendChat("/boundless reload");
            }
         }
      } catch (Throwable var3) {
      }
   }

   public static void writePackMeta(Path root, String name, String description, String iconPath, boolean enabled) throws IOException {
      JsonObject pack = new JsonObject();
      JsonObject body = new JsonObject();
      body.addProperty("pack_format", 0);
      body.addProperty("description", description);
      pack.add("pack", body);
      JsonObject boundless = new JsonObject();
      if (iconPath != null && !iconPath.isBlank()) {
         boundless.addProperty("icon_path", iconPath);
      }

      boundless.addProperty("enabled", enabled);
      pack.add("boundless", boundless);
      Path meta = packMetaPath(root);
      QuestPackStorage.writeJsonAtomically(GSON, pack, meta);
   }

   public static void backupPack(QuestEditorModels.QuestPack pack, String reason) throws IOException {
      if (pack != null && pack.root != null && pack.name != null) {
         QuestPackStorage.snapshotQuestPack(pack.root, pack.name, reason);
      }
   }

   public static void queueBackupPack(QuestEditorModels.QuestPack pack, String reason) {
      if (pack != null && pack.root != null && pack.name != null) {
         Path key = pack.root.toAbsolutePath().normalize();
         PENDING_BACKUPS.put(key, new QuestEditorPackFiles.BackupRequest(pack.root, pack.name, reason));
         startBackupWorker(key);
      }
   }

   private static void startBackupWorker(Path key) {
      if (ACTIVE_BACKUPS.add(key)) {
         BACKUP_EXECUTOR.execute(() -> drainBackups(key));
      }
   }

   private static void drainBackups(Path key) {
      while (true) {
         try {
            try {
               Thread.sleep(300L);
            } catch (InterruptedException interrupted) {
               Thread.currentThread().interrupt();
               return;
            }

            QuestEditorPackFiles.BackupRequest request = PENDING_BACKUPS.remove(key);
            if (request != null) {
               try {
                  QuestPackStorage.snapshotQuestPack(request.root, request.name, request.reason);
               } catch (IOException var7) {
               }
               continue;
            }
         } finally {
            ACTIVE_BACKUPS.remove(key);
            if (PENDING_BACKUPS.containsKey(key)) {
               startBackupWorker(key);
            }
         }

         return;
      }
   }

   public static Path packMetaPath(Path root) {
      return root.resolve("boundless").resolve("pack.json");
   }

   public static void writePackIcon(Path root, String sourcePath) throws IOException {
      if (root != null) {
         Path iconPath = root.resolve("pack.png");
         String rawSource = safe(sourcePath).trim();
         if (!rawSource.isBlank()) {
            Path source = Path.of(rawSource);
            if (Files.exists(source) && !Files.isDirectory(source)) {
               Files.copy(source, iconPath, StandardCopyOption.REPLACE_EXISTING);
            } else {
               throw new IOException("Icon file missing");
            }
         } else {
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(GENERATED_PACK_ICON)) {
               Files.copy(in, iconPath, StandardCopyOption.REPLACE_EXISTING);
            }
         }
      }
   }

   public static boolean mirrorPackDirectorySafe(QuestEditorModels.QuestPack pack, boolean singleplayerAuthority) {
      if (pack != null && pack.root != null) {
         boolean uploaded = false;
         if (!singleplayerAuthority) {
            uploaded = sendPack(pack, pack.enabled);
         }

         try {
            Path targetRoot = packsRoot().resolve(pack.name);
            Path sourceReal = pack.root.toRealPath();
            Path targetReal = Files.exists(targetRoot) ? targetRoot.toRealPath() : targetRoot.toAbsolutePath().normalize();
            if (sourceReal.equals(targetReal)) {
               return uploaded;
            }

            mirrorDirectory(pack.root, targetRoot);
            return true;
         } catch (IOException var6) {
            return uploaded;
         }
      } else {
         return false;
      }
   }

   public static void mirrorDirectory(Path sourceRoot, Path targetRoot) throws IOException {
      if (sourceRoot != null && targetRoot != null) {
         if (!Files.isDirectory(sourceRoot)) {
            throw new IOException("Source pack folder missing");
         }

         Path sourceReal = sourceRoot.toRealPath();
         Path targetReal = Files.exists(targetRoot) ? targetRoot.toRealPath() : targetRoot.toAbsolutePath().normalize();
         if (!sourceReal.equals(targetReal)) {
            if (Files.exists(targetRoot) && !Files.isDirectory(targetRoot)) {
               Files.deleteIfExists(targetRoot);
            }

            if (Files.exists(targetRoot)) {
               deleteDirectory(targetRoot);
            }

            Files.createDirectories(targetRoot);

            try (Stream<Path> walk = Files.walk(sourceRoot)) {
               for (Path src : (Iterable<Path>) walk::iterator) {
                  Path rel = sourceRoot.relativize(src);
                  if (!rel.toString().isEmpty()) {
                     Path dst = targetRoot.resolve(rel.toString());
                     if (Files.isDirectory(src)) {
                        Files.createDirectories(dst);
                     } else {
                        Path parent = dst.getParent();
                        if (parent != null) {
                           Files.createDirectories(parent);
                        }

                        Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
                     }
                  }
               }
            }
         }
      }
   }

   public static Path nextZipPath(QuestEditorModels.QuestPack pack) throws IOException {
      Path exportRoot = Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("boundless").resolve("exports");
      Files.createDirectories(exportRoot);
      String base = safe(pack == null ? "" : pack.name).isBlank() ? "questpack" : pack.name;
      Path zipPath = exportRoot.resolve(base + ".zip");

      for (int suffix = 1; Files.exists(zipPath); suffix++) {
         zipPath = exportRoot.resolve(base + "-" + suffix + ".zip");
      }

      return zipPath;
   }

   public static void zipDirectory(Path sourceRoot, Path zipPath) throws IOException {
      try (
         ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipPath));
         Stream<Path> walk = Files.walk(sourceRoot);
      ) {
         for (Path src : (Iterable<Path>) walk::iterator) {
            if (!Files.isDirectory(src)) {
               Path rel = sourceRoot.relativize(src);
               String entryName = rel.toString().replace('\\', '/');
               zos.putNextEntry(new ZipEntry(entryName));
               Files.copy(src, zos);
               zos.closeEntry();
            }
         }
      }
   }

   public static void deleteDirectory(Path root) throws IOException {
      if (root != null && Files.exists(root)) {
         try (Stream<Path> walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
               try {
                  Files.deleteIfExists(path);
               } catch (IOException e) {
                  throw new UncheckedIOException(e);
               }
            });
         } catch (UncheckedIOException e) {
            throw e.getCause();
         }
      }
   }

   public static boolean deleteAppliedPackArtifactsSafe(String packName) {
      String normalizedName = safe(packName).trim();
      if (!normalizedName.isBlank() && !"boundless".equalsIgnoreCase(normalizedName)) {
         boolean changed = false;

         try {
            Path packRoot = packsRoot().resolve(normalizedName);
            if (Files.exists(packRoot)) {
               deleteDirectory(packRoot);
               changed = true;
            }
         } catch (IOException var7) {
         }

         try {
            Path legacyZip = resourcePacksRoot().resolve(normalizedName + ".zip");
            if (Files.exists(legacyZip) && Files.deleteIfExists(legacyZip)) {
               changed = true;
            }
         } catch (IOException var6) {
         }

         try {
            Path legacyDir = resourcePacksRoot().resolve("boundless").resolve(normalizedName);
            if (Files.exists(legacyDir)) {
               deleteDirectory(legacyDir);
               changed = true;
            }
         } catch (IOException var5) {
         }

         try {
            QuestPackStorage.deleteQuestPackBackups(normalizedName);
         } catch (IOException var4) {
         }

         return changed;
      } else {
         return false;
      }
   }

   public static void openParentFolder(Path path) {
      if (path != null) {
         Path parent = path.getParent();
         if (parent != null) {
            Blaze3D.openPath(parent);
         }
      }
   }

   private static String normalizeNamespacedId(String raw, boolean allowTags) {
      String id = safe(raw).trim().toLowerCase(Locale.ROOT);
      if (id.isBlank()) {
         return "";
      } else if (allowTags && id.startsWith("#")) {
         String rest = id.substring(1).trim();
         return rest.isBlank() ? "" : "#" + rest;
      } else {
         return id;
      }
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }

   private record BackupRequest(Path root, String name, String reason) {
   }
}
