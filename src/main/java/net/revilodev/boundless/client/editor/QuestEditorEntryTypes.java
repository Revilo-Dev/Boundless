package net.revilodev.boundless.client.editor;

import java.util.List;
import java.util.Locale;
import net.revilodev.boundless.compat.LevelUpCompat;

public final class QuestEditorEntryTypes {
   private QuestEditorEntryTypes() {
   }

   public static String label(String type) {
      return switch (safe(type)) {
         case "achieve", "advance", "advancement" -> "advance";
         default -> safe(type).isBlank() ? "?" : safe(type).toLowerCase(Locale.ROOT);
      };
   }

   public static String placeholder(QuestEditorModels.EntryRowKind kind, String type) {
      if (kind == QuestEditorModels.EntryRowKind.DEPENDENCY) {
         return "boundless:quest_id";
      }

      return switch (safe(type)) {
         case "collect", "submit", "item" -> "minecraft:diamond";
         case "kill" -> "minecraft:zombie";
         case "achieve", "advance", "advancement" -> "minecraft:story/mine_stone";
         case "check" -> "Understand";
         case "xp" -> "points 10";
         case "levelup" -> "levels 1";
         case "command" -> "say hello | icon: minecraft:command_block | title: Command";
         case "loot" -> "chests/simple_dungeon | icon: minecraft:chest | title: Loot";
         case "toast" -> "\"Title\" \"Description\" minecraft:diamond";
         case "effect" -> "minecraft:speed";
         case "observe" -> "minecraft:oak_log";
         case "field" -> "\"Expected\" \"Hint text\"";
         case "biome" -> "minecraft:plains";
         case "dimension" -> "minecraft:overworld";
         default -> "";
      };
   }

   public static String normalize(QuestEditorModels.EntryRowKind kind, String rawType) {
      String type = safe(rawType).trim().toLowerCase(Locale.ROOT);
      if (kind == QuestEditorModels.EntryRowKind.COMPLETION) {
         if (type.isBlank()) {
            return "collect";
         }

         return switch (type) {
            case "item" -> "collect";
            case "entity" -> "kill";
            case "advancement" -> "achieve";
            case "input" -> "field";
            default -> entryTypeOptions(kind).contains(type) ? type : "collect";
         };
      } else if (kind == QuestEditorModels.EntryRowKind.REWARD) {
         if (type.isBlank()) {
            return "item";
         }

         return switch (type) {
            case "submit" -> "item";
            case "exp" -> "xp";
            case "loottable" -> "loot";
            case "advancement" -> "advance";
            default -> entryTypeOptions(kind).contains(type) ? type : "item";
         };
      } else {
         return "dependency";
      }
   }

   public static QuestEditorModels.PickerMode pickerModeForType(QuestEditorModels.EntryRowKind kind, String type) {
      if (kind == QuestEditorModels.EntryRowKind.REWARD && "item".equals(type)) {
         return QuestEditorModels.PickerMode.ITEMS;
      }

      if (kind != QuestEditorModels.EntryRowKind.COMPLETION) {
         return QuestEditorModels.PickerMode.NONE;
      }

      return switch (type) {
         case "collect", "submit" -> QuestEditorModels.PickerMode.ITEMS;
         case "kill", "entity" -> QuestEditorModels.PickerMode.MOBS;
         case "effect" -> QuestEditorModels.PickerMode.EFFECTS;
         default -> QuestEditorModels.PickerMode.NONE;
      };
   }

   public static boolean hasRowBrowser(QuestEditorModels.EntryRowKind kind, String type) {
      return pickerModeForType(kind, type) != QuestEditorModels.PickerMode.NONE;
   }

   public static boolean rowHasCount(QuestEditorModels.EntryRowKind kind, String type) {
      if (kind == QuestEditorModels.EntryRowKind.REWARD) {
         return "item".equals(type) || "xp".equals(type) || "levelup".equals(type);
      } else {
         return kind != QuestEditorModels.EntryRowKind.COMPLETION
            ? false
            : "collect".equals(type) || "submit".equals(type) || "kill".equals(type) || "xp".equals(type) || "levelup".equals(type);
      }
   }

   public static List<String> entryTypeOptions(QuestEditorModels.EntryRowKind kind) {
      if (kind == QuestEditorModels.EntryRowKind.COMPLETION) {
         return LevelUpCompat.isAvailable()
            ? List.of("collect", "submit", "kill", "achieve", "effect", "observe", "check", "biome", "dimension", "xp", "levelup", "field")
            : List.of("collect", "submit", "kill", "achieve", "effect", "observe", "check", "biome", "dimension", "xp", "field");
      } else if (kind == QuestEditorModels.EntryRowKind.REWARD) {
         return LevelUpCompat.isAvailable()
            ? List.of("item", "xp", "levelup", "command", "loot", "advance", "toast")
            : List.of("item", "xp", "command", "loot", "advance", "toast");
      } else {
         return List.of();
      }
   }

   private static String safe(String value) {
      return value == null ? "" : value;
   }
}
