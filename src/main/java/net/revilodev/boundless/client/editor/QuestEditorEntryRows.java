package net.revilodev.boundless.client.editor;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.revilodev.boundless.quest.QuestItemSpec;

public final class QuestEditorEntryRows {
   private QuestEditorEntryRows() {
   }

   public static String displayValue(QuestEditorModels.EntryRowKind kind, String type, QuestEditorModels.ParsedEntry parsed, String rawLine) {
      String normalizedType = QuestEditorEntryTypes.normalize(kind, type);
      if (!usesCompactBody(kind, normalizedType)) {
         return safe(rawLine);
      } else if (parsed == null) {
         return bodyWithoutType(rawLine);
      } else if ("check".equals(normalizedType)) {
         String value = safe(parsed.id).trim();
         return value.isBlank() ? "Understand" : value;
      } else {
         return safe(parsed.id).trim();
      }
   }

   public static boolean usesCompactBody(QuestEditorModels.EntryRowKind kind, String type) {
      return kind != QuestEditorModels.EntryRowKind.COMPLETION
         ? false
         : "observe".equals(type) || "check".equals(type) || "biome".equals(type) || "dimension".equals(type);
   }

   public static String composeLine(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, QuestEditorEntryRows.RowMaps maps) {
      String raw = safe(box == null ? "" : box.getValue()).trim();
      if (kind == QuestEditorModels.EntryRowKind.DEPENDENCY) {
         return raw;
      }

      String type = effectiveType(kind, box, maps);
      if (raw.isBlank()) {
         return "";
      }

      if (kind == QuestEditorModels.EntryRowKind.COMPLETION && "levelup".equals(type)) {
         return type + ": levels " + count(box, maps);
      }

      if (QuestEditorEntryTypes.hasRowBrowser(kind, type)) {
         String itemId = safe(maps.selectedItemIdByBox.get(box)).trim();
         List<String> acceptedIds = selectedIds(box, maps);
         String components = safe(maps.selectedItemComponentsByBox.get(box)).trim();
         int count = count(box, maps);
         if (!itemId.isBlank() && !acceptedIds.isEmpty()) {
            if (acceptedIds.size() > 1) {
               return type + ": [" + String.join(" | ", acceptedIds) + "]" + (QuestEditorEntryTypes.rowHasCount(kind, type) ? " " + count : "");
            }

            return type + ": " + itemId + (components.isBlank() ? "" : components) + (QuestEditorEntryTypes.rowHasCount(kind, type) ? " " + count : "");
         }
      }

      QuestEditorModels.ParsedEntry parsed = parsedBody(kind, box, raw, maps);
      String body;
      if (parsed != null) {
         if ("field".equals(type)) {
            String hint = safe(parsed.hint).replace("\\", "\\\\").replace("\"", "\\\"");
            body = "\"" + safe(parsed.id).replace("\\", "\\\\").replace("\"", "\\\"") + "\" \"" + hint + "\"";
         } else if ("command".equals(type)) {
            body = parsed.id;
         } else {
            int count = QuestEditorEntryTypes.rowHasCount(kind, type) ? count(box, maps) : parsed.count;
            body = parsed.id + (QuestEditorEntryTypes.rowHasCount(kind, type) ? " " + count : "");
         }
      } else {
         body = bodyWithoutType(raw);
         if (QuestEditorEntryTypes.rowHasCount(kind, type)) {
            body = bodyWithCount(body, count(box, maps));
         }
      }

      body = safe(body).trim();
      return body.isBlank() ? "" : type + ": " + body;
   }

   public static QuestEditorModels.ParsedEntry parsedBody(
      QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, String raw, QuestEditorEntryRows.RowMaps maps
   ) {
      String value = safe(raw).trim();
      if (value.isBlank()) {
         return null;
      }

      QuestEditorModels.ParsedEntry parsed = QuestEditorEntryCodec.parseEntry(value);
      if (!containsExplicitType(kind, value)) {
         String type = effectiveType(kind, box, maps);
         if ("field".equals(type)) {
            List<String> quoted = QuestEditorEntryCodec.parseQuotedSegments(value);
            if (quoted.size() < 2) {
               return null;
            }

            String expected = quoted.get(0).trim();
            String hint = quoted.get(1).trim();
            return expected.isBlank() ? null : new QuestEditorModels.ParsedEntry(type, expected, 1, hint);
         } else {
            int count = QuestEditorEntryTypes.rowHasCount(kind, type) ? count(box, maps) : 1;
            return new QuestEditorModels.ParsedEntry(type, value, count);
         }
      } else {
         return parsed;
      }
   }

   public static boolean containsExplicitType(QuestEditorModels.EntryRowKind kind, String raw) {
      String value = safe(raw).trim();
      if (value.isBlank()) {
         return false;
      } else {
         int colon = value.indexOf(58);
         if (colon <= 0) {
            return false;
         } else {
            String prefix = value.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            if (prefix.isBlank()) {
               return false;
            } else {
               return kind == QuestEditorModels.EntryRowKind.DEPENDENCY
                  ? true
                  : QuestEditorEntryTypes.entryTypeOptions(kind).contains(prefix)
                     || "advancement".equals(prefix) && kind == QuestEditorModels.EntryRowKind.COMPLETION
                     || "advancement".equals(prefix) && kind == QuestEditorModels.EntryRowKind.REWARD
                     || "entity".equals(prefix) && kind == QuestEditorModels.EntryRowKind.COMPLETION
                     || "item".equals(prefix) && kind == QuestEditorModels.EntryRowKind.COMPLETION
                     || "submit".equals(prefix) && kind == QuestEditorModels.EntryRowKind.REWARD
                     || "exp".equals(prefix) && kind == QuestEditorModels.EntryRowKind.REWARD
                     || "loottable".equals(prefix) && kind == QuestEditorModels.EntryRowKind.REWARD
                     || "input".equals(prefix) && kind == QuestEditorModels.EntryRowKind.COMPLETION;
            }
         }
      }
   }

   public static String bodyWithCount(String body, int count) {
      String value = safe(body).trim();
      if (value.isBlank()) {
         return value;
      }

      String[] tokens = value.split("\\s+");
      if (tokens.length > 0) {
         try {
            Integer.parseInt(tokens[tokens.length - 1]);
            StringBuilder withoutCount = new StringBuilder();

            for (int i = 0; i < tokens.length - 1; i++) {
               if (i > 0) {
                  withoutCount.append(' ');
               }

               withoutCount.append(tokens[i]);
            }

            value = withoutCount.toString().trim();
         } catch (NumberFormatException var6) {
         }
      }

      return value.isBlank() ? value : value + " " + Math.max(1, count);
   }

   public static String bodyWithoutType(String raw) {
      String line = safe(raw).trim();
      int colon = line.indexOf(58);
      return colon > 0 ? line.substring(colon + 1).trim() : line;
   }

   public static String effectiveType(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, QuestEditorEntryRows.RowMaps maps) {
      String cached = maps.entryTypeByBox.get(box);
      if (cached != null && !cached.isBlank()) {
         return cached;
      }

      QuestEditorModels.ParsedEntry parsed = QuestEditorEntryCodec.parseEntry(safe(box == null ? "" : box.getValue()));

      String fallback = switch (kind) {
         case COMPLETION -> "collect";
         case REWARD -> "item";
         case DEPENDENCY -> "";
      };
      String detected = parsed == null ? fallback : QuestEditorEntryTypes.normalize(kind, parsed.type);
      if (box != null && !detected.isBlank()) {
         maps.entryTypeByBox.put(box, detected);
      }

      return detected;
   }

   public static int count(ScaledMultiLineEditBox box, QuestEditorEntryRows.RowMaps maps) {
      Integer value = maps.entryCountByBox.get(box);
      return value != null && value >= 1 ? value : 1;
   }

   public static String displayNameForRow(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, String itemId, QuestEditorEntryRows.RowMaps maps) {
      String type = effectiveType(kind, box, maps);
      String normalizedItemId = QuestItemSpec.stripComponents(itemId);
      if ("kill".equals(type) || "entity".equals(type)) {
         return QuestEditorItemIcons.mobDisplayNameForMobId(normalizedItemId).getString();
      } else if ("effect".equals(type)) {
         return QuestEditorItemIcons.effectDisplayName(normalizedItemId);
      } else if ("achieve".equals(type) || "advance".equals(type) || "advancement".equals(type)) {
         return normalizedItemId;
      } else {
         return !"observe".equals(type) && !"biome".equals(type) && !"dimension".equals(type)
            ? QuestEditorItemIcons.displayNameForItem(normalizedItemId)
            : normalizedItemId;
      }
   }

   public static String displayNameForSelection(
      QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box, List<String> ids, QuestEditorEntryRows.RowMaps maps
   ) {
      List<String> acceptedIds = ids == null ? List.of() : ids;
      if (acceptedIds.isEmpty()) {
         return "";
      }

      if (acceptedIds.size() == 1) {
         return displayNameForRow(kind, box, acceptedIds.get(0), maps);
      }

      String type = effectiveType(kind, box, maps);
      String first = displayNameForRow(kind, box, acceptedIds.get(0), maps);
      String label = !"kill".equals(type) && !"entity".equals(type) ? " items" : " mobs";
      return first + " +" + (acceptedIds.size() - 1) + label;
   }

   public static List<String> selectedIds(ScaledMultiLineEditBox box, QuestEditorEntryRows.RowMaps maps) {
      List<String> ids = maps.selectedItemIdsByBox.get(box);
      if (ids != null && !ids.isEmpty()) {
         return ids;
      }

      String single = safe(maps.selectedItemIdByBox.get(box)).trim();
      return single.isBlank() ? List.of() : List.of(single);
   }

   public static boolean shouldExpandFocused(QuestEditorModels.EntryRowKind kind, ScaledMultiLineEditBox box) {
      if (kind != QuestEditorModels.EntryRowKind.DEPENDENCY && box != null && box.isFocused()) {
         String value = safe(box.getValue());
         return value.indexOf(10) >= 0 || value.indexOf(13) >= 0;
      } else {
         return false;
      }
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }

   public record RowMaps(
      Map<ScaledMultiLineEditBox, String> entryTypeByBox,
      Map<ScaledMultiLineEditBox, Integer> entryCountByBox,
      Map<ScaledMultiLineEditBox, String> selectedItemIdByBox,
      Map<ScaledMultiLineEditBox, List<String>> selectedItemIdsByBox,
      Map<ScaledMultiLineEditBox, String> selectedItemComponentsByBox
   ) {
   }
}
