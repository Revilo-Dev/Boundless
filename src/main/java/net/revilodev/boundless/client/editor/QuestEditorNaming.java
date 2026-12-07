package net.revilodev.boundless.client.editor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.revilodev.boundless.client.QuestTextFormatting;

public final class QuestEditorNaming {
   private QuestEditorNaming() {
   }

   public static String cleanId(String value, boolean commaSeparated) {
      String raw = safe(value);
      if (raw.isEmpty()) {
         return raw;
      }

      if (!commaSeparated) {
         return raw.toLowerCase(Locale.ROOT).replace(' ', '-');
      }

      String[] parts = raw.split(",", -1);
      StringBuilder out = new StringBuilder();

      for (int i = 0; i < parts.length; i++) {
         if (i > 0) {
            out.append(',');
         }

         String p = parts[i];
         String trimmedLeading = p.replaceAll("^\\s+", "");
         String normalized = trimmedLeading.toLowerCase(Locale.ROOT).replace(' ', '-');
         out.append(normalized);
      }

      return out.toString();
   }

   public static String cleanPackName(String value) {
      String raw = safe(value).toLowerCase(Locale.ROOT);
      return raw.isBlank() ? "" : raw.replaceAll("\\s+", "-").replaceAll("[^a-z0-9_.-]", "");
   }

   public static String idFromDisplayName(String value) {
      return Normalizer.normalize(QuestTextFormatting.strip(value), Form.NFKD)
         .replaceAll("\\p{M}+", "")
         .toLowerCase(Locale.ROOT)
         .replaceAll("[^a-z0-9]+", "-")
         .replaceAll("(^-+|-+$)", "");
   }

   public static String nextCopyId(String baseId, Path dir) {
      String base = safe(baseId).trim();
      if (!base.isBlank() && dir != null) {
         String candidate = base + "_copy";

         for (int counter = 2; Files.exists(dir.resolve(candidate + ".json")); counter++) {
            candidate = base + "_copy" + counter;
         }

         return candidate;
      } else {
         return baseId;
      }
   }

   public static String nextCopyPack(String baseName) {
      String base = cleanPackName(baseName);
      if (base.isBlank()) {
         return "new-pack";
      }

      Set<String> existing = new HashSet<>();

      for (QuestEditorModels.QuestPack pack : QuestEditorPackFiles.listPacks()) {
         if (pack != null && pack.name != null && !pack.name.isBlank()) {
            existing.add(pack.name);
         }
      }

      if (!existing.contains(base) && !Files.exists(QuestEditorPackFiles.packsRoot().resolve(base))) {
         return base;
      }

      String copyBase = base + "-copy";
      if (!existing.contains(copyBase) && !Files.exists(QuestEditorPackFiles.packsRoot().resolve(copyBase))) {
         return copyBase;
      }

      int index = 2;

      while (true) {
         String candidate = copyBase + "-" + index;
         if (!existing.contains(candidate) && !Files.exists(QuestEditorPackFiles.packsRoot().resolve(candidate))) {
            return candidate;
         }

         index++;
      }
   }

   public static QuestEditorModels.IndexName splitName(String raw) {
      if (raw == null) {
         return new QuestEditorModels.IndexName("", "");
      }

      String trimmed = raw.trim();
      if (trimmed.isBlank()) {
         return new QuestEditorModels.IndexName("", "");
      }

      int dash = trimmed.indexOf(45);
      if (dash > 0) {
         String left = trimmed.substring(0, dash).trim();
         String right = trimmed.substring(dash + 1).trim();
         if (!left.isBlank() && left.chars().allMatch(Character::isDigit)) {
            return new QuestEditorModels.IndexName(left, right);
         }
      }

      return new QuestEditorModels.IndexName("", trimmed);
   }

   public static String orderFromPath(Path path) {
      return path == null ? "" : splitName(QuestEditorJsonFiles.fileId(path)).index;
   }

   public static String nextOrder(QuestEditorModels.QuestPack pack) {
      if (pack == null) {
         return "01";
      }

      int max = 0;

      for (QuestEditorModels.NamedEntry entry : QuestEditorJsonFiles.listQuestEntries(pack)) {
         String index = splitName(QuestEditorJsonFiles.fileId(entry.path)).index;
         if (!index.isBlank()) {
            try {
               max = Math.max(max, Integer.parseInt(index));
            } catch (NumberFormatException var6) {
            }
         }
      }

      return String.format(Locale.ROOT, "%02d", max + 1);
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }
}
