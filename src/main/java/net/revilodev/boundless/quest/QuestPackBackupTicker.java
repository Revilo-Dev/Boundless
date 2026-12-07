package net.revilodev.boundless.quest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import net.neoforged.neoforge.event.tick.ServerTickEvent.Post;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.Config;

public final class QuestPackBackupTicker {
   private static final ExecutorService BACKUP_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "boundless-questpack-backups");
      thread.setDaemon(true);
      return thread;
   });
   private static long lastBackupAt;
   private static boolean backupRunning;

   private QuestPackBackupTicker() {
   }

   public static void onServerTick(Post event) {
      long interval = Config.questPackBackupIntervalMillis();
      if (interval > 0L) {
         long now = System.currentTimeMillis();
         synchronized (QuestPackBackupTicker.class) {
            if (lastBackupAt == 0L) {
               lastBackupAt = now;
               return;
            }

            if (backupRunning || now - lastBackupAt < interval) {
               return;
            }

            lastBackupAt = now;
            backupRunning = true;
         }

         BACKUP_EXECUTOR.execute(() -> {
            try {
               snapshotAllPacks();
            } finally {
               synchronized (QuestPackBackupTicker.class) {
                  backupRunning = false;
               }
            }
         });
      }
   }

   private static void snapshotAllPacks() {
      Path root = Config.questPacksRoot();
      if (Files.isDirectory(root)) {
         try (Stream<Path> packs = Files.list(root)) {
            for (Path pack : (Iterable<Path>) packs::iterator) {
               if (Files.isDirectory(pack)) {
                  String name = pack.getFileName() == null ? "" : pack.getFileName().toString();
                  if (QuestPackStorage.isQuestPackDirectoryName(name)) {
                     try {
                        QuestPackStorage.snapshotQuestPack(pack, name, "scheduled");
                     } catch (IOException e) {
                        BoundlessDebug.warnRateLimited("scheduled-backup:" + name, 5000L, "could not back up questpack {}", name, e);
                     }
                  }
               }
            }
         } catch (IOException e) {
            BoundlessDebug.warnRateLimited("scheduled-backup-scan", 5000L, "could not scan questpacks for backup", e);
         }
      }
   }
}
