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

public final class QuestProgressState extends SavedData {
   private static final Codec<QuestProgressState> CODEC = CompoundTag.CODEC.xmap(QuestProgressState::load, QuestProgressState::save);
   private static final SavedDataType<QuestProgressState> TYPE = new SavedDataType(
      Identifier.withDefaultNamespace("boundless_quests"), QuestProgressState::new, CODEC
   );
   private final Map<String, Map<String, QuestProgressState.QuestProgress>> byPlayer = new HashMap<>();

   private QuestProgressState() {
   }

   public static QuestProgressState get(ServerLevel level) {
      ServerLevel overworld = level.getServer().overworld();
      return (QuestProgressState)overworld.getDataStorage().computeIfAbsent(TYPE);
   }

   public static QuestProgressState load(CompoundTag tag) {
      QuestProgressState s = new QuestProgressState();

      for (String playerKey : tag.keySet()) {
         CompoundTag inner = tag.getCompoundOrEmpty(playerKey);
         Map<String, QuestProgressState.QuestProgress> m = new HashMap<>();

         for (String questId : inner.keySet()) {
            if (inner.contains(questId)) {
               CompoundTag progressTag = inner.getCompoundOrEmpty(questId);
               QuestProgressState.QuestProgress progress = new QuestProgressState.QuestProgress(
                  progressTag.getStringOr("status", ""),
                  progressTag.getIntOr("claimCount", 0),
                  progressTag.getBooleanOr("scrollRedeemed", false),
                  progressTag.getBooleanOr("scrollCreated", false)
               );
               if (!progress.isEmpty()) {
                  m.put(questId, progress);
               }
            }
         }

         if (!m.isEmpty()) {
            s.byPlayer.put(playerKey, m);
         }
      }

      return s;
   }

   private CompoundTag save() {
      CompoundTag tag = new CompoundTag();

      for (Entry<String, Map<String, QuestProgressState.QuestProgress>> e : this.byPlayer.entrySet()) {
         CompoundTag inner = new CompoundTag();

         for (Entry<String, QuestProgressState.QuestProgress> q : e.getValue().entrySet()) {
            QuestProgressState.QuestProgress progress = q.getValue();
            if (progress != null && !progress.isEmpty()) {
               CompoundTag progressTag = new CompoundTag();
               if (progress.status() != null && !progress.status().isBlank()) {
                  progressTag.putString("status", progress.status());
               }

               if (progress.claimCount() > 0) {
                  progressTag.putInt("claimCount", progress.claimCount());
               }

               if (progress.scrollRedeemed()) {
                  progressTag.putBoolean("scrollRedeemed", true);
               }

               if (progress.scrollCreated()) {
                  progressTag.putBoolean("scrollCreated", true);
               }

               inner.put(q.getKey(), progressTag);
            }
         }

         tag.put(e.getKey(), inner);
      }

      return tag;
   }

   public Map<String, String> snapshotFor(UUID player) {
      Map<String, QuestProgressState.QuestProgress> m = this.byPlayer.get(player.toString());
      if (m != null && !m.isEmpty()) {
         Map<String, String> out = new HashMap<>();
         m.forEach((questId, progress) -> {
            String status = progress == null ? null : progress.status();
            if (status != null && !status.isBlank()) {
               out.put(questId, status);
            }
         });
         return out.isEmpty() ? Map.of() : Map.copyOf(out);
      } else {
         return Map.of();
      }
   }

   public Map<String, QuestProgressState.QuestProgress> progressSnapshotFor(UUID player) {
      Map<String, QuestProgressState.QuestProgress> m = this.byPlayer.get(player.toString());
      return m != null && !m.isEmpty() ? Map.copyOf(m) : Map.of();
   }

   public String get(UUID player, String questId) {
      QuestProgressState.QuestProgress progress = this.rawProgress(player, questId);
      return progress == null ? null : progress.status();
   }

   public QuestProgressState.QuestProgress progress(UUID player, String questId) {
      QuestProgressState.QuestProgress progress = this.rawProgress(player, questId);
      return progress == null
         ? new QuestProgressState.QuestProgress()
         : new QuestProgressState.QuestProgress(progress.status(), progress.claimCount(), progress.scrollRedeemed(), progress.scrollCreated());
   }

   public void set(UUID player, String questId, String status) {
      String key = player.toString();
      Map<String, QuestProgressState.QuestProgress> m = this.byPlayer.computeIfAbsent(key, k -> new HashMap<>());
      QuestProgressState.QuestProgress progress = m.computeIfAbsent(questId, ignored -> new QuestProgressState.QuestProgress());
      String sanitized = sanitizeStatus(status);
      if ((progress.status != null || sanitized != null) && (progress.status == null || !progress.status.equals(sanitized))) {
         progress.status = sanitized;
         if (progress.isEmpty()) {
            m.remove(questId);
         }

         if (m.isEmpty()) {
            this.byPlayer.remove(key);
         }

         this.setDirty();
      } else {
         if (progress.isEmpty()) {
            m.remove(questId);
            if (m.isEmpty()) {
               this.byPlayer.remove(key);
            }
         }
      }
   }

   public int getClaimCount(UUID player, String questId) {
      QuestProgressState.QuestProgress progress = this.rawProgress(player, questId);
      return progress == null ? 0 : progress.claimCount();
   }

   public boolean hasEverClaimed(UUID player, String questId) {
      return this.getClaimCount(player, questId) > 0;
   }

   public int incrementClaimCount(UUID player, String questId) {
      String key = player.toString();
      Map<String, QuestProgressState.QuestProgress> m = this.byPlayer.computeIfAbsent(key, k -> new HashMap<>());
      QuestProgressState.QuestProgress progress = m.computeIfAbsent(questId, ignored -> new QuestProgressState.QuestProgress());
      progress.claimCount = Math.max(0, progress.claimCount) + 1;
      this.setDirty();
      return progress.claimCount;
   }

   public boolean hasRedeemedScroll(UUID player, String questId) {
      QuestProgressState.QuestProgress progress = this.rawProgress(player, questId);
      return progress != null && progress.scrollRedeemed();
   }

   public boolean hasCreatedScroll(UUID player, String questId) {
      QuestProgressState.QuestProgress progress = this.rawProgress(player, questId);
      return progress != null && progress.scrollCreated();
   }

   public void setScrollRedeemed(UUID player, String questId, boolean redeemed) {
      String key = player.toString();
      Map<String, QuestProgressState.QuestProgress> m = this.byPlayer.computeIfAbsent(key, k -> new HashMap<>());
      QuestProgressState.QuestProgress progress = m.computeIfAbsent(questId, ignored -> new QuestProgressState.QuestProgress());
      if (progress.scrollRedeemed == redeemed) {
         if (progress.isEmpty()) {
            m.remove(questId);
            if (m.isEmpty()) {
               this.byPlayer.remove(key);
            }
         }
      } else {
         progress.scrollRedeemed = redeemed;
         if (progress.isEmpty()) {
            m.remove(questId);
         }

         if (m.isEmpty()) {
            this.byPlayer.remove(key);
         }

         this.setDirty();
      }
   }

   public void setScrollCreated(UUID player, String questId, boolean created) {
      String key = player.toString();
      Map<String, QuestProgressState.QuestProgress> m = this.byPlayer.computeIfAbsent(key, k -> new HashMap<>());
      QuestProgressState.QuestProgress progress = m.computeIfAbsent(questId, ignored -> new QuestProgressState.QuestProgress());
      if (progress.scrollCreated == created) {
         if (progress.isEmpty()) {
            m.remove(questId);
            if (m.isEmpty()) {
               this.byPlayer.remove(key);
            }
         }
      } else {
         progress.scrollCreated = created;
         if (progress.isEmpty()) {
            m.remove(questId);
         }

         if (m.isEmpty()) {
            this.byPlayer.remove(key);
         }

         this.setDirty();
      }
   }

   public void clear(UUID player) {
      this.byPlayer.remove(player.toString());
      this.setDirty();
   }

   private static String sanitizeStatus(String status) {
      return status != null && !status.isBlank() ? status : null;
   }

   private QuestProgressState.QuestProgress rawProgress(UUID player, String questId) {
      Map<String, QuestProgressState.QuestProgress> m = this.byPlayer.get(player.toString());
      return m == null ? null : m.get(questId);
   }

   public static final class QuestProgress {
      private String status;
      private int claimCount;
      private boolean scrollRedeemed;
      private boolean scrollCreated;

      QuestProgress() {
      }

      QuestProgress(String status, int claimCount, boolean scrollRedeemed, boolean scrollCreated) {
         this.status = QuestProgressState.sanitizeStatus(status);
         this.claimCount = Math.max(0, claimCount);
         this.scrollRedeemed = scrollRedeemed;
         this.scrollCreated = scrollCreated;
      }

      public String status() {
         return this.status;
      }

      public int claimCount() {
         return this.claimCount;
      }

      public boolean hasEverClaimed() {
         return this.claimCount > 0;
      }

      public boolean scrollRedeemed() {
         return this.scrollRedeemed;
      }

      public boolean scrollCreated() {
         return this.scrollCreated;
      }

      private boolean isEmpty() {
         return (this.status == null || this.status.isBlank()) && this.claimCount <= 0 && !this.scrollRedeemed && !this.scrollCreated;
      }
   }
}
