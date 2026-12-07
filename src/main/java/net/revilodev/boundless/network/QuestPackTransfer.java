package net.revilodev.boundless.network;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class QuestPackTransfer {
   static final int CHUNK_BYTES = 60000;
   static final int MAX_UPLOAD_BYTES = 67108864;
   static final int MAX_EXPANDED_BYTES = 268435456;
   static final int MAX_ZIP_ENTRIES = 20000;
   static final int MAX_SYNC_BYTES = 134217728;
   static final int MAX_UPLOAD_PARTS = 1119;
   static final int MAX_SYNC_PARTS = 2237;
   static final int MAX_UPLOAD_SESSIONS = 8;
   static final long UPLOAD_SESSION_TIMEOUT_MS = 60000L;
   static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(task -> {
      Thread thread = new Thread(task, "boundless-questpack-io");
      thread.setDaemon(true);
      return thread;
   });

   private QuestPackTransfer() {
   }

   static void extractZip(InputStream input, Path targetRoot) throws IOException {
      if (input != null && targetRoot != null) {
         byte[] buffer = new byte[16384];
         long expandedBytes = 0L;
         int entries = 0;

         ZipEntry entry;
         try (ZipInputStream zip = new ZipInputStream(input)) {
            while ((entry = zip.getNextEntry()) != null) {
               if (++entries > 20000) {
                  throw new IOException("Questpack contains too many files");
               }

               String name = entry.getName();
               if (name != null && !name.isBlank()) {
                  Path destination = targetRoot.resolve(name).normalize();
                  if (!destination.startsWith(targetRoot)) {
                     throw new IOException("Invalid questpack zip entry");
                  }

                  if (entry.isDirectory()) {
                     Files.createDirectories(destination);
                     zip.closeEntry();
                  } else {
                     Path parent = destination.getParent();
                     if (parent != null) {
                        Files.createDirectories(parent);
                     }

                     int read;
                     try (OutputStream output = Files.newOutputStream(
                           destination, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE
                        )) {
                        while ((read = zip.read(buffer)) >= 0) {
                           if (read != 0) {
                              expandedBytes += read;
                              if (expandedBytes > 268435456L) {
                                 throw new IOException("Questpack expands beyond the safe size limit");
                              }

                              output.write(buffer, 0, read);
                           }
                        }
                     }

                     zip.closeEntry();
                  }
               } else {
                  zip.closeEntry();
               }
            }
         }
      } else {
         throw new IOException("Upload data unavailable");
      }
   }
}
