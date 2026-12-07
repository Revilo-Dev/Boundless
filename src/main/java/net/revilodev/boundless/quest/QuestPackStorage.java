package net.revilodev.boundless.quest;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.Config;

public final class QuestPackStorage {
   private static final DateTimeFormatter BACKUP_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS", Locale.ROOT);
   private static final DateTimeFormatter BACKUP_DISPLAY_TIMESTAMP = DateTimeFormatter.ofPattern("d/M HH:mm", Locale.ROOT);

   private QuestPackStorage() {
   }

   public static void writeJsonAtomically(Gson gson, JsonElement element, Path target) throws IOException {
      if (gson == null) {
         throw new IOException("Gson unavailable");
      }

      if (element == null) {
         throw new IOException("JSON payload unavailable");
      }

      writeBytesAtomically(gson.toJson(element).getBytes(StandardCharsets.UTF_8), target);
   }

   public static void writeBytesAtomically(byte[] bytes, Path target) throws IOException {
      if (target == null) {
         throw new IOException("Target path unavailable");
      }

      if (bytes != null && bytes.length != 0) {
         Path parent = target.getParent();
         if (parent == null) {
            throw new IOException("Target parent unavailable");
         }

         Files.createDirectories(parent);
         Path temp = parent.resolve("." + target.getFileName() + ".saving");
         Files.write(temp, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
         if (Files.exists(temp) && Files.size(temp) > 0L) {
            try {
               moveReplace(temp, target);
            } catch (IOException e) {
               Files.deleteIfExists(temp);
               throw e;
            }
         } else {
            Files.deleteIfExists(temp);
            throw new IOException("Temporary save file was empty");
         }
      } else {
         throw new IOException("Refusing to write empty file");
      }
   }

   public static void snapshotQuestPack(Path packRoot, String packName, String reason) throws IOException {
      if (packRoot != null && packName != null && !packName.isBlank() && Files.isDirectory(packRoot)) {
         Path packBackupRoot = packBackupRoot(packName);
         Files.createDirectories(packBackupRoot);
         String suffix = sanitizeSegment(reason);
         String name = timestamp() + (suffix.isBlank() ? "" : "-" + suffix);
         Path snapshotRoot = packBackupRoot.resolve(name);
         copyDirectory(packRoot, snapshotRoot);
         pruneSnapshots(packBackupRoot);
      }
   }

   public static List<Path> listSnapshots(String packName) throws IOException {
      Path root = packBackupRoot(packName);
      if (!Files.isDirectory(root)) {
         return List.of();
      }

      try (Stream<Path> stream = Files.list(root)) {
         return stream.filter(x$0 -> Files.isDirectory(x$0))
            .filter(path -> !path.getFileName().toString().startsWith("_"))
            .sorted(Comparator.<Path, String>comparing(path -> path.getFileName().toString()).reversed())
            .toList();
      }
   }

   public static List<QuestPackStorage.Snapshot> listSnapshotDetails(String packName) throws IOException {
      List<QuestPackStorage.Snapshot> snapshots = new ArrayList<>();

      for (Path path : listSnapshots(packName)) {
         String folderName = path.getFileName() == null ? "" : path.getFileName().toString();
         LocalDateTime createdAt = snapshotTimestamp(path, folderName);
         String reason = folderName.length() > 20 ? folderName.substring(20).replace('_', ' ') : "backup";
         snapshots.add(new QuestPackStorage.Snapshot(path, createdAt, reason));
      }

      return List.copyOf(snapshots);
   }

   public static void deleteQuestPackBackups(String packName) throws IOException {
      String normalized = sanitizeSegment(packName);
      if (!normalized.isBlank()) {
         Path backupsRoot = Config.questPackBackupsRoot().toAbsolutePath().normalize();
         Path packRoot = backupsRoot.resolve(normalized).normalize();
         if (!packRoot.startsWith(backupsRoot)) {
            throw new IOException("Invalid questpack backup path");
         }

         deleteDirectory(packRoot);
      }
   }

   public static void restoreSnapshot(Path liveRoot, String packName, Path snapshotRoot) throws IOException {
      if (liveRoot != null && packName != null && !packName.isBlank() && snapshotRoot != null && Files.isDirectory(snapshotRoot)) {
         Path backupRoot = packBackupRoot(packName).toAbsolutePath().normalize();
         Path snapshot = snapshotRoot.toAbsolutePath().normalize();
         if (!snapshot.startsWith(backupRoot)) {
            throw new IOException("Invalid questpack backup");
         }

         Path staged = liveRoot.resolveSibling("." + sanitizeSegment(packName) + ".restore");
         deleteDirectory(staged);

         try {
            copyDirectory(snapshot, staged);
            replaceDirectoryWithArchive(liveRoot, staged, packName, "restored");
         } catch (IOException failure) {
            if (Files.exists(staged)) {
               deleteDirectory(staged);
            }

            throw failure;
         }
      } else {
         throw new IOException("Questpack backup is missing");
      }
   }

   public static void archiveReplacedFile(Path packRoot, String packName, Path original, String reason) throws IOException {
      if (packRoot != null && packName != null && !packName.isBlank() && original != null && Files.exists(original)) {
         Path normalizedPackRoot = packRoot.toAbsolutePath().normalize();
         Path normalizedOriginal = original.toAbsolutePath().normalize();
         if (normalizedOriginal.startsWith(normalizedPackRoot)) {
            Path packBackupRoot = packBackupRoot(packName).resolve("_replaced");
            Path relative = normalizedPackRoot.relativize(normalizedOriginal);
            Path destination = packBackupRoot.resolve(timestamp() + "-" + sanitizeSegment(reason)).resolve(relative);
            Files.createDirectories(destination.getParent());
            Files.copy(normalizedOriginal, destination, StandardCopyOption.REPLACE_EXISTING);
         }
      }
   }

   public static void replaceDirectoryWithArchive(Path liveRoot, Path stagedRoot, String packName, String reason) throws IOException {
      if (stagedRoot != null && Files.isDirectory(stagedRoot)) {
         Path archivedRoot = null;
         if (liveRoot != null && Files.exists(liveRoot)) {
            String archivedReason = sanitizeSegment(reason);
            if (archivedReason.isBlank()) {
               archivedReason = "replaced";
            }

            snapshotQuestPack(liveRoot, packName, archivedReason);
            Path parent = liveRoot.toAbsolutePath().normalize().getParent();
            if (parent == null) {
               throw new IOException("Questpack parent unavailable");
            }

            archivedRoot = parent.resolve("." + sanitizeSegment(packName) + ".replaced");
            deleteDirectory(archivedRoot);
            moveReplace(liveRoot, archivedRoot);
         }

         try {
            moveReplace(stagedRoot, liveRoot);
         } catch (IOException failure) {
            if (archivedRoot != null && Files.exists(archivedRoot) && !Files.exists(liveRoot)) {
               try {
                  moveReplace(archivedRoot, liveRoot);
               } catch (IOException restoreFailure) {
                  failure.addSuppressed(restoreFailure);
               }
            }

            throw failure;
         }

         if (archivedRoot != null) {
            deleteDirectory(archivedRoot);
         }

         snapshotQuestPack(liveRoot, packName, "saved");
      } else {
         throw new IOException("Replacement questpack is missing");
      }
   }

   public static void cleanupStagedQuestPacks(Path packsRoot) {
      if (packsRoot != null && Files.isDirectory(packsRoot)) {
         Path root = packsRoot.toAbsolutePath().normalize();

         try (Stream<Path> entries = Files.list(root)) {
            for (Path staged : (Iterable<Path>) entries::iterator) {
               if (Files.isDirectory(staged)) {
                  String name = staged.getFileName() == null ? "" : staged.getFileName().toString();
                  if (name.startsWith(".") && name.endsWith(".upload")) {
                     try {
                        deleteDirectory(staged);
                     } catch (IOException e) {
                        BoundlessDebug.warnRateLimited("stale-upload:" + name, 5000L, "could not remove stale upload {}", staged, e);
                     }
                  }
               }
            }
         } catch (IOException e) {
            BoundlessDebug.warnRateLimited("stale-upload-scan", 5000L, "could not scan stale uploads in {}", root, e);
         }
      }
   }

   public static boolean isQuestPackDirectoryName(String name) {
      if (name == null) {
         return false;
      }

      String lower = name.toLowerCase(Locale.ROOT);
      return !name.isBlank()
         && !name.startsWith(".")
         && !name.contains("/")
         && !name.contains("\\")
         && !lower.endsWith(".upload")
         && !lower.endsWith(".tmp")
         && !lower.endsWith(".temp");
   }

   private static Path packBackupRoot(String packName) {
      return Config.questPackBackupsRoot().resolve(sanitizeSegment(packName));
   }

   private static String timestamp() {
      return BACKUP_TIMESTAMP.format(LocalDateTime.now());
   }

   private static LocalDateTime snapshotTimestamp(Path path, String folderName) {
      try {
         if (folderName.length() >= 19) {
            return LocalDateTime.parse(folderName.substring(0, 19), BACKUP_TIMESTAMP);
         }
      } catch (Exception var4) {
      }

      try {
         return LocalDateTime.ofInstant(Files.getLastModifiedTime(path).toInstant(), ZoneId.systemDefault());
      } catch (IOException ignored) {
         return LocalDateTime.now();
      }
   }

   private static String sanitizeSegment(String value) {
      String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
      normalized = normalized.replaceAll("[^a-z0-9._-]+", "_");
      return normalized.replaceAll("^[_\\.-]+|[_\\.-]+$", "");
   }

   private static void pruneSnapshots(Path packBackupRoot) throws IOException {
      if (packBackupRoot != null && Files.isDirectory(packBackupRoot)) {
         List<Path> snapshots = new ArrayList<>();

         try (Stream<Path> stream = Files.list(packBackupRoot)) {
            stream.filter(x$0 -> Files.isDirectory(x$0))
               .filter(path -> !path.getFileName().toString().startsWith("_"))
               .sorted(Comparator.<Path, String>comparing(path -> path.getFileName().toString()).reversed())
               .forEach(snapshots::add);
         }

         int limit = Math.max(1, Config.questPackBackupLimit());

         for (int i = limit; i < snapshots.size(); i++) {
            deleteDirectory(snapshots.get(i));
         }
      }
   }

   private static void copyDirectory(Path sourceRoot, Path targetRoot) throws IOException {
      if (!Files.isDirectory(sourceRoot)) {
         throw new IOException("Source questpack folder missing");
      }

      Files.createDirectories(targetRoot);

      try (Stream<Path> walk = Files.walk(sourceRoot)) {
         for (Path source : (Iterable<Path>) walk::iterator) {
            Path destination = targetRoot.resolve(sourceRoot.relativize(source).toString()).normalize();
            if (!destination.startsWith(targetRoot)) {
               throw new IOException("Invalid backup destination");
            }

            if (Files.isDirectory(source)) {
               Files.createDirectories(destination);
            } else {
               Path parent = destination.getParent();
               if (parent != null) {
                  Files.createDirectories(parent);
               }

               Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);
            }
         }
      }
   }

   private static void deleteDirectory(Path root) throws IOException {
      if (root != null && Files.exists(root)) {
         try (Stream<Path> walk = Files.walk(root)) {
            List<Path> paths = new ArrayList<>();

            for (Path path : (Iterable<Path>) walk::iterator) {
               paths.add(path);
            }

            paths.sort(Comparator.comparingInt(Path::getNameCount).reversed());

            for (Path path : paths) {
               Files.deleteIfExists(path);
            }
         }
      }
   }

   private static void moveReplace(Path source, Path target) throws IOException {
      try {
         Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException ignored) {
         Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
      }
   }

   public record Snapshot(Path path, LocalDateTime createdAt, String reason) {
   }
}
