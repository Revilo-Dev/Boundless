package net.revilodev.boundless.quest;

import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class QuestObjectiveState extends SavedData {
   private static final Codec<QuestObjectiveState> CODEC = CompoundTag.CODEC.xmap(QuestObjectiveState::load, QuestObjectiveState::save);
   private static final SavedDataType<QuestObjectiveState> TYPE = new SavedDataType(
      Identifier.withDefaultNamespace("boundless_quest_objectives"), QuestObjectiveState::new, CODEC
   );
   private final Map<String, Map<String, Integer>> itemProgressByPlayer = new HashMap<>();
   private final Map<String, Map<String, Boolean>> effectProgressByPlayer = new HashMap<>();
   private final Map<String, Map<String, String>> inputProgressByPlayer = new HashMap<>();

   private QuestObjectiveState() {
   }

   public static QuestObjectiveState get(ServerLevel level) {
      ServerLevel overworld = level.getServer().overworld();
      return (QuestObjectiveState)overworld.getDataStorage().computeIfAbsent(TYPE);
   }

   public static QuestObjectiveState load(CompoundTag tag) {
      QuestObjectiveState s = new QuestObjectiveState();
      if (tag.contains("items")) {
         CompoundTag itemsRoot = tag.getCompoundOrEmpty("items");

         for (String playerKey : itemsRoot.keySet()) {
            CompoundTag inner = itemsRoot.getCompoundOrEmpty(playerKey);
            Map<String, Integer> m = new HashMap<>();

            for (String k : inner.keySet()) {
               if (inner.contains(k)) {
                  m.put(k, inner.getIntOr(k, 0));
               }
            }

            if (!m.isEmpty()) {
               s.itemProgressByPlayer.put(playerKey, m);
            }
         }
      }

      if (tag.contains("effects")) {
         CompoundTag effectsRoot = tag.getCompoundOrEmpty("effects");

         for (String playerKey : effectsRoot.keySet()) {
            CompoundTag inner = effectsRoot.getCompoundOrEmpty(playerKey);
            Map<String, Boolean> m = new HashMap<>();

            for (String k : inner.keySet()) {
               if (inner.contains(k)) {
                  m.put(k, inner.getBooleanOr(k, false));
               }
            }

            if (!m.isEmpty()) {
               s.effectProgressByPlayer.put(playerKey, m);
            }
         }
      }

      if (tag.contains("inputs")) {
         CompoundTag inputsRoot = tag.getCompoundOrEmpty("inputs");

         for (String playerKey : inputsRoot.keySet()) {
            CompoundTag inner = inputsRoot.getCompoundOrEmpty(playerKey);
            Map<String, String> m = new HashMap<>();

            for (String k : inner.keySet()) {
               if (inner.contains(k)) {
                  String value = inner.getStringOr(k, "");
                  if (!value.isBlank()) {
                     m.put(k, value);
                  }
               }
            }

            if (!m.isEmpty()) {
               s.inputProgressByPlayer.put(playerKey, m);
            }
         }
      }

      return s;
   }

   private CompoundTag save() {
      CompoundTag tag = new CompoundTag();
      CompoundTag itemsRoot = new CompoundTag();

      for (Entry<String, Map<String, Integer>> e : this.itemProgressByPlayer.entrySet()) {
         CompoundTag inner = new CompoundTag();

         for (Entry<String, Integer> q : e.getValue().entrySet()) {
            inner.putInt(q.getKey(), Math.max(0, q.getValue()));
         }

         itemsRoot.put(e.getKey(), inner);
      }

      tag.put("items", itemsRoot);
      CompoundTag effectsRoot = new CompoundTag();

      for (Entry<String, Map<String, Boolean>> e : this.effectProgressByPlayer.entrySet()) {
         CompoundTag inner = new CompoundTag();

         for (Entry<String, Boolean> q : e.getValue().entrySet()) {
            inner.putBoolean(q.getKey(), Boolean.TRUE.equals(q.getValue()));
         }

         effectsRoot.put(e.getKey(), inner);
      }

      tag.put("effects", effectsRoot);
      CompoundTag inputsRoot = new CompoundTag();

      for (Entry<String, Map<String, String>> e : this.inputProgressByPlayer.entrySet()) {
         CompoundTag inner = new CompoundTag();

         for (Entry<String, String> q : e.getValue().entrySet()) {
            String value = q.getValue() == null ? "" : q.getValue().trim();
            if (!value.isBlank()) {
               inner.putString(q.getKey(), value);
            }
         }

         if (!inner.isEmpty()) {
            inputsRoot.put(e.getKey(), inner);
         }
      }

      tag.put("inputs", inputsRoot);
      return tag;
   }

   public int getItemProgress(UUID player, String key) {
      Map<String, Integer> m = this.itemProgressByPlayer.get(player.toString());
      return m == null ? 0 : Math.max(0, m.getOrDefault(key, 0));
   }

   public int updateItemProgress(UUID player, String key, int current, int required) {
      String p = player.toString();
      Map<String, Integer> m = this.itemProgressByPlayer.get(p);
      int prev = m == null ? 0 : Math.max(0, m.getOrDefault(key, 0));
      int now = Math.max(prev, Math.min(Math.max(0, current), Math.max(0, required)));
      if (now <= 0) {
         if (m != null && m.remove(key) != null) {
            if (m.isEmpty()) {
               this.itemProgressByPlayer.remove(p);
            }

            this.setDirty();
         }

         return 0;
      } else {
         if (now != prev) {
            if (m == null) {
               m = new HashMap<>();
               this.itemProgressByPlayer.put(p, m);
            }

            m.put(key, now);
            this.setDirty();
         }

         return now;
      }
   }

   public boolean getEffectDone(UUID player, String key) {
      return this.getFlagDone(player, key);
   }

   public boolean getFlagDone(UUID player, String key) {
      Map<String, Boolean> m = this.effectProgressByPlayer.get(player.toString());
      return m == null ? false : Boolean.TRUE.equals(m.get(key));
   }

   public boolean updateEffectDone(UUID player, String key, boolean hasNow) {
      return this.updateFlagDone(player, key, hasNow);
   }

   public boolean updateFlagDone(UUID player, String key, boolean hasNow) {
      String p = player.toString();
      Map<String, Boolean> m = this.effectProgressByPlayer.get(p);
      boolean prev = m != null && Boolean.TRUE.equals(m.get(key));
      boolean now = prev || hasNow;
      if (now) {
         if (!prev) {
            if (m == null) {
               m = new HashMap<>();
               this.effectProgressByPlayer.put(p, m);
            }

            m.put(key, true);
            this.setDirty();
         }
      } else if (m != null && m.remove(key) != null) {
         if (m.isEmpty()) {
            this.effectProgressByPlayer.remove(p);
         }

         this.setDirty();
      }

      return now;
   }

   public String getInputProgress(UUID player, String key) {
      if (key != null && !key.isBlank()) {
         Map<String, String> m = this.inputProgressByPlayer.get(player.toString());
         return m == null ? "" : m.getOrDefault(key, "");
      } else {
         return "";
      }
   }

   public void setInputProgress(UUID player, String key, String value) {
      if (key != null && !key.isBlank()) {
         String p = player.toString();
         String normalized = value == null ? "" : value.trim();
         Map<String, String> m = this.inputProgressByPlayer.get(p);
         if (normalized.isBlank()) {
            if (m != null && m.remove(key) != null) {
               if (m.isEmpty()) {
                  this.inputProgressByPlayer.remove(p);
               }

               this.setDirty();
            }
         } else {
            String prev = m == null ? null : m.get(key);
            if (!normalized.equals(prev)) {
               if (m == null) {
                  m = new HashMap<>();
                  this.inputProgressByPlayer.put(p, m);
               }

               m.put(key, normalized);
               this.setDirty();
            }
         }
      }
   }

   public void clearPlayer(UUID player) {
      String p = player.toString();
      boolean changed = this.itemProgressByPlayer.remove(p) != null;
      changed |= this.effectProgressByPlayer.remove(p) != null;
      changed |= this.inputProgressByPlayer.remove(p) != null;
      if (changed) {
         this.setDirty();
      }
   }

   public void clearQuest(UUID player, String questId) {
      String p = player.toString();
      if (questId != null && !questId.isBlank()) {
         boolean changed = false;
         Map<String, Integer> items = this.itemProgressByPlayer.get(p);
         if (items != null) {
            boolean removed = items.entrySet().removeIf(entry -> entry.getKey() != null && entry.getKey().startsWith(questId + ":"));
            if (removed) {
               changed = true;
            }

            if (items.isEmpty()) {
               this.itemProgressByPlayer.remove(p);
            }
         }

         Map<String, Boolean> effects = this.effectProgressByPlayer.get(p);
         if (effects != null) {
            boolean removed = effects.entrySet().removeIf(entry -> entry.getKey() != null && entry.getKey().startsWith(questId + ":"));
            if (removed) {
               changed = true;
            }

            if (effects.isEmpty()) {
               this.effectProgressByPlayer.remove(p);
            }
         }

         Map<String, String> inputs = this.inputProgressByPlayer.get(p);
         if (inputs != null) {
            boolean removed = inputs.entrySet().removeIf(entry -> entry.getKey() != null && entry.getKey().startsWith(questId + ":"));
            if (removed) {
               changed = true;
            }

            if (inputs.isEmpty()) {
               this.inputProgressByPlayer.remove(p);
            }
         }

         if (changed) {
            this.setDirty();
         }
      }
   }

   public Map<String, Integer> itemSnapshotFor(UUID player) {
      Map<String, Integer> snapshot = this.itemProgressByPlayer.get(player.toString());
      return snapshot != null && !snapshot.isEmpty() ? Map.copyOf(snapshot) : Map.of();
   }

   public Map<String, Boolean> flagSnapshotFor(UUID player) {
      Map<String, Boolean> snapshot = this.effectProgressByPlayer.get(player.toString());
      return snapshot != null && !snapshot.isEmpty() ? Map.copyOf(snapshot) : Map.of();
   }

   public Map<String, String> inputSnapshotFor(UUID player) {
      Map<String, String> snapshot = this.inputProgressByPlayer.get(player.toString());
      return snapshot != null && !snapshot.isEmpty() ? Map.copyOf(snapshot) : Map.of();
   }
}
