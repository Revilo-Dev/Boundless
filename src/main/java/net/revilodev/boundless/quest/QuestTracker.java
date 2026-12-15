package net.revilodev.boundless.quest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.BooleanSupplier;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.BoundlessMod;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.compat.LevelUpCompat;
import net.revilodev.boundless.network.BoundlessNetwork;

public final class QuestTracker {
   private static final Gson GSON = new GsonBuilder().setLenient().create();
   private static final Map<String, Map<String, QuestTracker.Status>> WORLD_STATES = new HashMap<>();
   private static final Map<String, Integer> CLIENT_KILLS = new HashMap<>();
   private static final Map<String, Boolean> CLIENT_ADV_DONE = new HashMap<>();
   private static final Map<String, Integer> CLIENT_ITEM_PROGRESS = new HashMap<>();
   private static final Map<String, Boolean> CLIENT_EFFECT_PROGRESS = new HashMap<>();
   private static final Map<String, String> CLIENT_INPUT_PROGRESS = new HashMap<>();
   private static final Map<String, Integer> CLIENT_CLAIM_COUNTS = new HashMap<>();
   private static final Map<String, Boolean> CLIENT_SCROLL_REDEEMED = new HashMap<>();
   private static final Map<String, Boolean> CLIENT_SCROLL_CREATED = new HashMap<>();
   private static final Set<String> CLIENT_REPORTED_OBSERVE = new HashSet<>();
   private static final Map<String, Identifier> RL_CACHE = new HashMap<>();
   private static final Map<String, Optional<Item>> ITEM_BY_ID_CACHE = new HashMap<>();
   private static final Map<String, Holder<MobEffect>> EFFECT_BY_ID_CACHE = new HashMap<>();
   private static final Map<UUID, Integer> SERVER_QUEST_SCAN_CURSOR = new HashMap<>();
   private static final Map<UUID, Integer> SERVER_DIRTY_MASKS = new HashMap<>();
   private static final Map<UUID, QuestTracker.ServerStateSnapshot> SERVER_STATE_SNAPSHOTS = new HashMap<>();
   private static final int SERVER_QUEST_SCAN_BATCH = 32;
   private static final int DIRTY_INVENTORY = 1;
   private static final int DIRTY_EFFECTS = 2;
   private static final int DIRTY_XP = 4;
   private static final int DIRTY_CONTEXT = 8;
   private static final int DIRTY_ALL = 15;
   private static final ThreadLocal<QuestTracker.EvaluationCache> EVALUATION_CACHE = new ThreadLocal<>();
   private static String ACTIVE_KEY = null;
   private static volatile boolean CLIENT_IN_MULTIPLAYER = false;

   private QuestTracker() {
   }

   public static void setClientMultiplayer(boolean v) {
      CLIENT_IN_MULTIPLAYER = v;
   }

   public static void markServerStateDirty(ServerPlayer player) {
      if (player != null) {
         SERVER_DIRTY_MASKS.merge(player.getUUID(), 15, (a, b) -> a | b);
      }
   }

   public static boolean hasPendingServerEvaluation(ServerPlayer player) {
      return player != null && SERVER_QUEST_SCAN_CURSOR.containsKey(player.getUUID());
   }

   public static void clearServerRuntimeState(ServerPlayer player) {
      if (player != null) {
         UUID playerId = player.getUUID();
         SERVER_QUEST_SCAN_CURSOR.remove(playerId);
         SERVER_DIRTY_MASKS.remove(playerId);
         SERVER_STATE_SNAPSHOTS.remove(playerId);
      }
   }

   private static boolean isClientMultiplayer() {
      return FMLEnvironment.getDist() != Dist.CLIENT ? false : QuestTracker.ClientOnly.isClientMultiplayerFlag(CLIENT_IN_MULTIPLAYER);
   }

   public static int getPermanentItemProgress(String key, int current, int required) {
      int req = Math.max(0, required);
      int cur = Math.max(0, current);
      if (req <= 0) {
         return 0;
      }

      int prev = CLIENT_ITEM_PROGRESS.getOrDefault(key, 0);
      int now = Math.max(prev, Math.min(cur, req));
      if (FMLEnvironment.getDist() == Dist.CLIENT && prev > 0) {
         now = QuestTracker.ClientOnly.adjustItemProgress(key, cur, req, prev, now);
      }

      if (now <= 0) {
         CLIENT_ITEM_PROGRESS.remove(key);
         return 0;
      } else {
         CLIENT_ITEM_PROGRESS.put(key, now);
         return now;
      }
   }

   private static int getPermanentItemProgress(Player player, String key, int current, int required) {
      if (player instanceof ServerPlayer sp) {
         return QuestObjectiveState.get(sp.level()).updateItemProgress(sp.getUUID(), key, current, required);
      } else {
         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         return integrated != null
            ? QuestObjectiveState.get(integrated.level()).updateItemProgress(integrated.getUUID(), key, current, required)
            : getPermanentItemProgress(key, current, required);
      }
   }

   private static boolean getPermanentEffectProgress(String key, boolean hasEffect) {
      boolean prev = CLIENT_EFFECT_PROGRESS.getOrDefault(key, false);
      boolean now = prev || hasEffect;
      if (now) {
         CLIENT_EFFECT_PROGRESS.put(key, true);
      }

      return now;
   }

   private static boolean getPermanentEffectProgress(Player player, String key, boolean hasEffect) {
      if (player instanceof ServerPlayer sp) {
         return QuestObjectiveState.get(sp.level()).updateFlagDone(sp.getUUID(), key, hasEffect);
      } else {
         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         return integrated != null
            ? QuestObjectiveState.get(integrated.level()).updateFlagDone(integrated.getUUID(), key, hasEffect)
            : getPermanentEffectProgress(key, hasEffect);
      }
   }

   private static boolean getPermanentFlagProgress(String key, boolean hasNow) {
      boolean prev = CLIENT_EFFECT_PROGRESS.getOrDefault(key, false);
      boolean now = prev || hasNow;
      if (now) {
         CLIENT_EFFECT_PROGRESS.put(key, true);
      }

      return now;
   }

   private static boolean getPermanentFlagProgress(Player player, String key, boolean hasNow) {
      if (player instanceof ServerPlayer sp) {
         return QuestObjectiveState.get(sp.level()).updateFlagDone(sp.getUUID(), key, hasNow);
      } else {
         if (player != null && player.level().isClientSide() && isClientMultiplayer()) {
            return CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) || hasNow;
         }

         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         return integrated != null
            ? QuestObjectiveState.get(integrated.level()).updateFlagDone(integrated.getUUID(), key, hasNow)
            : getPermanentFlagProgress(key, hasNow);
      }
   }

   private static boolean getPermanentFlagProgress(Player player, String key, BooleanSupplier detector) {
      if (key == null || key.isBlank()) {
         return false;
      } else if (player instanceof ServerPlayer sp) {
         QuestObjectiveState state = QuestObjectiveState.get(sp.level());
         return state.getFlagDone(sp.getUUID(), key) ? true : state.updateFlagDone(sp.getUUID(), key, detector.getAsBoolean());
      } else if (player != null && player.level().isClientSide() && isClientMultiplayer()) {
         return CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) ? true : detector.getAsBoolean();
      } else {
         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         if (integrated != null) {
            QuestObjectiveState state = QuestObjectiveState.get(integrated.level());
            return state.getFlagDone(integrated.getUUID(), key) ? true : state.updateFlagDone(integrated.getUUID(), key, detector.getAsBoolean());
         } else {
            return CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) ? true : getPermanentFlagProgress(key, detector.getAsBoolean());
         }
      }
   }

   public static void setFieldInputProgress(Player player, String key, String value) {
      if (key != null && !key.isBlank()) {
         String normalized = value == null ? "" : value.trim();
         if (player instanceof ServerPlayer sp) {
            QuestObjectiveState.get(sp.level()).setInputProgress(sp.getUUID(), key, normalized);
         }

         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         if (integrated != null) {
            QuestObjectiveState.get(integrated.level()).setInputProgress(integrated.getUUID(), key, normalized);
         }

         if (normalized.isBlank()) {
            CLIENT_INPUT_PROGRESS.remove(key);
         } else {
            CLIENT_INPUT_PROGRESS.put(key, normalized);
         }
      }
   }

   public static String getFieldInputProgress(Player player, String key) {
      if (key == null || key.isBlank()) {
         return "";
      } else if (player instanceof ServerPlayer sp) {
         return QuestObjectiveState.get(sp.level()).getInputProgress(sp.getUUID(), key);
      } else {
         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         return integrated != null
            ? QuestObjectiveState.get(integrated.level()).getInputProgress(integrated.getUUID(), key)
            : CLIENT_INPUT_PROGRESS.getOrDefault(key, "");
      }
   }

   private static ServerPlayer resolveIntegratedServerPlayer(Player player) {
      if (player != null && player.level().isClientSide()) {
         try {
            Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
            Object mc = mcClass.getMethod("getInstance").invoke(null);
            if (mcClass.getMethod("getSingleplayerServer").invoke(mc) instanceof MinecraftServer srv) {
               return srv.getPlayerList().getPlayer(player.getUUID());
            }
         } catch (Throwable var5) {
         }

         return null;
      } else {
         return null;
      }
   }

   private static String sanitize(String s) {
      if (s != null && !s.isBlank()) {
         StringBuilder out = new StringBuilder(s.length());

         for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if ((ch < 'a' || ch > 'z') && (ch < 'A' || ch > 'Z') && (ch < '0' || ch > '9') && ch != '.' && ch != '_' && ch != '-') {
               out.append('_');
            } else {
               out.append(ch);
            }
         }

         return out.isEmpty() ? "default" : out.toString();
      } else {
         return "default";
      }
   }

   private static Identifier tryParseCached(String raw) {
      if (raw == null || raw.isBlank()) {
         return null;
      }

      if (RL_CACHE.containsKey(raw)) {
         return RL_CACHE.get(raw);
      }

      Identifier rl = Identifier.tryParse(raw);
      RL_CACHE.put(raw, rl);
      return rl;
   }

   private static Item resolveItemById(String itemId) {
      if (itemId != null && !itemId.isBlank()) {
         Optional<Item> cached = ITEM_BY_ID_CACHE.get(itemId);
         if (cached != null) {
            return cached.orElse(null);
         }

         Identifier rl = tryParseCached(itemId);
         Optional<Item> resolved = rl == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(rl);
         ITEM_BY_ID_CACHE.put(itemId, resolved);
         return resolved.orElse(null);
      } else {
         return null;
      }
   }

   private static String computeClientKey() {
      return QuestTracker.ClientOnly.computeClientKey();
   }

   private static Map<String, QuestTracker.Status> activeStateMap() {
      String key = ACTIVE_KEY;
      if (key == null) {
         key = "default";
      }

      return WORLD_STATES.computeIfAbsent(key, k -> new LinkedHashMap<>());
   }

   public static void forceSave() {
      if (FMLEnvironment.getDist() == Dist.CLIENT) {
         try {
            if (ACTIVE_KEY == null) {
               ensureClientStateLoaded(null);
            }
         } catch (Throwable var1) {
         }

         if (ACTIVE_KEY != null) {
            QuestTracker.ClientOnly.saveClientState(ACTIVE_KEY);
         }
      }
   }

   private static void ensureClientStateLoaded(Player player) {
      if (FMLEnvironment.getDist() == Dist.CLIENT) {
         String key = computeClientKey();
         if (!key.equals(ACTIVE_KEY)) {
            if (ACTIVE_KEY != null) {
               QuestTracker.ClientOnly.saveClientState(ACTIVE_KEY);
            }

            ACTIVE_KEY = key;
            QuestTracker.ClientOnly.loadClientState(key);
         }
      }
   }

   public static QuestTracker.Status decodeStatus(String raw) {
      if (raw != null && !raw.isBlank()) {
         try {
            return QuestTracker.Status.valueOf(raw);
         } catch (Exception ignored) {
            return QuestTracker.Status.INCOMPLETE;
         }
      } else {
         return QuestTracker.Status.INCOMPLETE;
      }
   }

   private static QuestTracker.Status getServerStatus(ServerPlayer player, String questId) {
      String raw = QuestProgressState.get(player.level()).get(player.getUUID(), questId);
      return decodeStatus(raw);
   }

   public static void setServerStatus(ServerPlayer player, String questId, QuestTracker.Status st) {
      QuestTracker.Status previous = getServerStatus(player, questId);
      QuestProgressState data = QuestProgressState.get(player.level());
      if (st != null && st != QuestTracker.Status.INCOMPLETE) {
         data.set(player.getUUID(), questId, st.name());
      } else {
         data.set(player.getUUID(), questId, null);
      }

      QuestTracker.Status current = st == null ? QuestTracker.Status.INCOMPLETE : st;
      if (previous != current) {
         markServerStateDirty(player);
      }
   }

   public static QuestTracker.Status getStatus(QuestData.Quest q, Player player) {
      if (q == null) {
         return QuestTracker.Status.INCOMPLETE;
      } else if (player instanceof ServerPlayer sp) {
         return getServerStatus(sp, q.id);
      } else {
         if (player != null && player.level().isClientSide()) {
            ensureClientStateLoaded(player);
         }

         return activeStateMap().getOrDefault(q.id, QuestTracker.Status.INCOMPLETE);
      }
   }

   public static QuestTracker.Status getStatus(String questId, Player player) {
      if (player instanceof ServerPlayer sp) {
         return getServerStatus(sp, questId);
      } else {
         if (player != null && player.level().isClientSide()) {
            ensureClientStateLoaded(player);
         }

         return activeStateMap().getOrDefault(questId, QuestTracker.Status.INCOMPLETE);
      }
   }

   public static int getClaimCount(String questId, Player player) {
      if (questId == null || questId.isBlank()) {
         return 0;
      } else if (player instanceof ServerPlayer sp) {
         return QuestProgressState.get(sp.level()).getClaimCount(sp.getUUID(), questId);
      } else {
         if (player != null && player.level().isClientSide()) {
            ensureClientStateLoaded(player);
         }

         return Math.max(0, CLIENT_CLAIM_COUNTS.getOrDefault(questId, 0));
      }
   }

   public static boolean hasEverClaimed(QuestData.Quest q, Player player) {
      return q != null && hasEverClaimed(q.id, player);
   }

   public static boolean hasEverClaimed(String questId, Player player) {
      return getClaimCount(questId, player) > 0 || getStatus(questId, player) == QuestTracker.Status.REDEEMED;
   }

   public static boolean hasRedeemedScroll(String questId, Player player) {
      if (questId == null || questId.isBlank()) {
         return false;
      } else if (player instanceof ServerPlayer sp) {
         return QuestProgressState.get(sp.level()).hasRedeemedScroll(sp.getUUID(), questId);
      } else {
         if (player != null && player.level().isClientSide()) {
            ensureClientStateLoaded(player);
         }

         return Boolean.TRUE.equals(CLIENT_SCROLL_REDEEMED.get(questId));
      }
   }

   public static boolean hasCreatedScroll(String questId, Player player) {
      if (questId == null || questId.isBlank()) {
         return false;
      } else if (player instanceof ServerPlayer sp) {
         return QuestProgressState.get(sp.level()).hasCreatedScroll(sp.getUUID(), questId);
      } else {
         if (player != null && player.level().isClientSide()) {
            ensureClientStateLoaded(player);
         }

         return Boolean.TRUE.equals(CLIENT_SCROLL_CREATED.get(questId));
      }
   }

   public static boolean dependenciesMet(QuestData.Quest q, Player player) {
      if (q == null) {
         return true;
      }

      for (String depId : q.dependencies) {
         QuestData.Quest dep = questByIdForPlayer(depId, player);
         if (dep == null) {
            return false;
         }

         if (q.incompatibleDependencies.contains(depId)) {
            if (isCompletedOrClaimed(dep, player)) {
               return false;
            }
         } else if (!hasEverClaimed(dep, player)) {
            return false;
         }
      }

      for (QuestData.Quest other : player instanceof ServerPlayer serverPlayer
         ? QuestData.incompatibleQuestsServer(serverPlayer.level().getServer(), q.id)
         : QuestData.incompatibleQuests(q.id)) {
         if (other != q && other.incompatibleDependencies.contains(q.id) && isCompletedOrClaimed(other, player)) {
            return false;
         }
      }

      return true;
   }

   private static boolean isCompletedOrClaimed(QuestData.Quest quest, Player player) {
      QuestTracker.Status status = getStatus(quest, player);
      return status == QuestTracker.Status.COMPLETED || status == QuestTracker.Status.REDEEMED || hasEverClaimed(quest, player);
   }

   private static QuestData.Quest questByIdForPlayer(String questId, Player player) {
      return player instanceof ServerPlayer sp ? QuestData.byIdServer(sp.level().getServer(), questId).orElse(null) : QuestData.byId(questId).orElse(null);
   }

   private static boolean shouldAutoClaim(QuestData.Quest q, ServerPlayer player) {
      if (q == null) {
         return Config.autoClaimQuestRewards();
      }

      if (q.autoComplete) {
         return true;
      }

      QuestData.Category category = player == null
         ? QuestData.categoryById(q.category).orElse(null)
         : QuestData.categoryByIdServer(player.level().getServer(), q.category).orElse(null);
      return category != null && category.autoComplete ? true : Config.autoClaimQuestRewards();
   }

   public static boolean isVisible(QuestData.Quest q, Player player) {
      if (q == null || player == null) {
         return false;
      }

      if (Config.isCategoryDisabled(q.category)) {
         return false;
      }

      if (q.hiddenUnderDependency && !q.dependencies.isEmpty() && !dependenciesMet(q, player)) {
         return false;
      }

      QuestTracker.Status st = getStatus(q, player);
      return st == QuestTracker.Status.REJECTED ? false : st != QuestTracker.Status.REDEEMED || q.repeatable;
   }

   public static boolean hasAnyCompleted(Player player) {
      if (player != null && player.level().isClientSide()) {
         ensureClientStateLoaded(player);
      }

      QuestData.loadClient(false);

      for (QuestData.Quest q : QuestData.all()) {
         if (q != null) {
            QuestTracker.Status status = getStatus(q, player);
            if (status == QuestTracker.Status.COMPLETED) {
               boolean dependenciesReady = dependenciesMet(q, player);
               if (isStoredCompletionRedeemable(status, dependenciesReady)) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public static boolean hasCompleted(Player player, String questId) {
      return hasEverClaimed(questId, player);
   }

   private static boolean isSubmissionQuestType(QuestData.Quest q) {
      return q != null && q.type != null ? "submission".equalsIgnoreCase(q.type) || "submit".equalsIgnoreCase(q.type) : false;
   }

   private static boolean isSubmitTarget(QuestData.Quest q, QuestData.Target t) {
      if (t == null) {
         return false;
      } else {
         return t.isSubmit() ? true : isSubmissionQuestType(q) && t.isItem();
      }
   }

   private static boolean hasItemOrSubmitTargets(QuestData.Quest q) {
      if (q != null && q.completion != null && q.completion.targets != null) {
         for (QuestData.Target t : q.completion.targets) {
            if (t != null && (t.isItem() || t.isSubmit() || t.isXp())) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static String flagProgressKey(QuestData.Quest quest, QuestData.Target target) {
      if (quest != null && target != null) {
         String id = target.id == null ? "" : target.id.trim();
         return quest.id + ":" + target.kind + ":" + id;
      } else {
         return "";
      }
   }

   private static int peekPermanentItemProgress(Player player, String key, int current, int required) {
      int req = Math.max(0, required);
      int cur = Math.max(0, current);
      if (req <= 0) {
         return 0;
      } else if (player instanceof ServerPlayer sp) {
         int saved = QuestObjectiveState.get(sp.level()).getItemProgress(sp.getUUID(), key);
         return Math.max(saved, Math.min(cur, req));
      } else if (player != null && player.level().isClientSide() && isClientMultiplayer()) {
         int saved = CLIENT_ITEM_PROGRESS.getOrDefault(key, 0);
         return Math.max(saved, Math.min(cur, req));
      } else {
         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         if (integrated != null) {
            int saved = QuestObjectiveState.get(integrated.level()).getItemProgress(integrated.getUUID(), key);
            return Math.max(saved, Math.min(cur, req));
         } else {
            int saved = CLIENT_ITEM_PROGRESS.getOrDefault(key, 0);
            return Math.max(saved, Math.min(cur, req));
         }
      }
   }

   public static int getTrackedItemProgress(QuestData.Quest quest, QuestData.Target target, Player player) {
      if (quest != null && target != null && player != null) {
         String key = itemProgressKey(quest, target);
         int current = getAcceptedItemCountInInventory(target, player);
         return peekPermanentItemProgress(player, key, current, target.count);
      } else {
         return 0;
      }
   }

   private static boolean peekPermanentFlagProgress(Player player, String key, boolean hasNow) {
      if (player instanceof ServerPlayer sp) {
         return QuestObjectiveState.get(sp.level()).getFlagDone(sp.getUUID(), key) || hasNow;
      } else {
         if (player != null && player.level().isClientSide() && isClientMultiplayer()) {
            return CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) || hasNow;
         }

         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         return integrated != null
            ? QuestObjectiveState.get(integrated.level()).getFlagDone(integrated.getUUID(), key) || hasNow
            : CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) || hasNow;
      }
   }

   private static boolean peekPermanentFlagProgress(Player player, String key, BooleanSupplier detector) {
      if (key == null || key.isBlank()) {
         return false;
      } else if (player instanceof ServerPlayer sp) {
         return QuestObjectiveState.get(sp.level()).getFlagDone(sp.getUUID(), key) ? true : detector.getAsBoolean();
      } else if (player != null && player.level().isClientSide() && isClientMultiplayer()) {
         return CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) ? true : detector.getAsBoolean();
      } else {
         ServerPlayer integrated = resolveIntegratedServerPlayer(player);
         if (integrated != null) {
            return QuestObjectiveState.get(integrated.level()).getFlagDone(integrated.getUUID(), key) ? true : detector.getAsBoolean();
         } else {
            return CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) ? true : detector.getAsBoolean();
         }
      }
   }

   private static boolean shouldUseServerObserveDetection(Player player) {
      return player instanceof ServerPlayer sp ? !sp.level().getServer().isDedicatedServer() : true;
   }

   private static boolean evaluateTarget(QuestData.Quest q, QuestData.Target t, Player player, boolean trackProgress) {
      if (player == null || !isSupportedTarget(t)) {
         return false;
      } else if (isSubmitTarget(q, t)) {
         return getAcceptedItemCountInInventory(t, player) >= t.count;
      } else if (t.isItem()) {
         String key = itemProgressKey(q, t);
         int cur = getAcceptedItemCountInInventory(t, player);
         int prog = trackProgress ? getPermanentItemProgress(player, key, cur, t.count) : peekPermanentItemProgress(player, key, cur, t.count);
         return prog >= t.count;
      } else if (t.isEntity()) {
         return getAcceptedKillCount(t, player) >= t.count;
      } else if (t.isEffect()) {
         String key = flagProgressKey(q, t);
         return trackProgress
            ? getPermanentFlagProgress(player, key, () -> hasEffect(player, t.id))
            : peekPermanentFlagProgress(player, key, () -> hasEffect(player, t.id));
      } else if (t.isAdvancement()) {
         return hasAdvancement(player, t.id);
      } else if (t.isObserve()) {
         String key = flagProgressKey(q, t);
         BooleanSupplier detector = shouldUseServerObserveDetection(player) ? () -> isObservingTarget(player, t.id) : () -> false;
         return trackProgress ? getPermanentFlagProgress(player, key, detector) : peekPermanentFlagProgress(player, key, detector);
      } else if (t.isBiome()) {
         String key = flagProgressKey(q, t);
         return trackProgress
            ? getPermanentFlagProgress(player, key, () -> isInBiome(player, t.id))
            : peekPermanentFlagProgress(player, key, () -> isInBiome(player, t.id));
      } else if (t.isDimension()) {
         String key = flagProgressKey(q, t);
         return trackProgress
            ? getPermanentFlagProgress(player, key, () -> isInDimension(player, t.id))
            : peekPermanentFlagProgress(player, key, () -> isInDimension(player, t.id));
      } else if (t.isCheck()) {
         String key = flagProgressKey(q, t);
         return trackProgress ? getPermanentFlagProgress(player, key, () -> false) : peekPermanentFlagProgress(player, key, () -> false);
      } else if (t.isXp()) {
         return getXpAmount(player, t.id) >= t.count;
      } else if (t.isLevelUpLevel()) {
         return LevelUpCompat.meetsLevelRequirement(player, t.count);
      } else if (t.isFieldInput()) {
         String key = q.id + ":field:" + t.id;
         String value = getFieldInputProgress(player, key);
         return safeNormalizeFieldInput(value).equals(safeNormalizeFieldInput(t.id));
      } else {
         return false;
      }
   }

   public static boolean isSupportedTarget(QuestData.Target target) {
      return target != null
         && (
            target.isItem()
               || target.isSubmit()
               || target.isEntity()
               || target.isEffect()
               || target.isAdvancement()
               || target.isObserve()
               || target.isBiome()
               || target.isDimension()
               || target.isCheck()
               || target.isXp()
               || target.isLevelUpLevel()
               || target.isFieldInput()
         );
   }

   public static boolean isStoredCompletionRedeemable(QuestTracker.Status status, boolean dependenciesMet) {
      return dependenciesMet && status == QuestTracker.Status.COMPLETED;
   }

   public static boolean shouldShowCompletionToast(QuestTracker.Status previous, boolean requirementsMet, boolean dependenciesMet) {
      return previous == QuestTracker.Status.INCOMPLETE && requirementsMet && dependenciesMet;
   }

   public static boolean isTargetSatisfied(QuestData.Quest q, QuestData.Target t, Player player) {
      return evaluateTarget(q, t, player, false);
   }

   public static boolean canAcknowledge(QuestData.Quest q, Player player) {
      if (player == null || q == null || q.completion == null) {
         return false;
      }

      if (!dependenciesMet(q, player)) {
         return false;
      }

      QuestTracker.Status status = getStatus(q, player);
      if (status != QuestTracker.Status.REDEEMED && status != QuestTracker.Status.REJECTED) {
         for (QuestData.Target t : q.completion.targets) {
            if (t != null && t.isCheck() && !evaluateTarget(q, t, player, false)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean acknowledgeCheckObjectives(QuestData.Quest q, Player player) {
      if (player != null && q != null && q.completion != null) {
         boolean changed = false;

         for (QuestData.Target t : q.completion.targets) {
            if (t != null && t.isCheck()) {
               String key = flagProgressKey(q, t);
               if (!getPermanentFlagProgress(player, key, false)) {
                  getPermanentFlagProgress(player, key, true);
                  changed = true;
               }
            }
         }

         return changed;
      } else {
         return false;
      }
   }

   public static boolean isReady(QuestData.Quest q, Player player) {
      if (player != null && q != null && q.completion != null) {
         boolean dependenciesReady = dependenciesMet(q, player);
         if (!dependenciesReady) {
            return false;
         }

         if (isStoredCompletionRedeemable(getStatus(q, player), dependenciesReady)) {
            return true;
         }

         for (QuestData.Target t : q.completion.targets) {
            if (t == null) {
               return false;
            }

            if (!evaluateTarget(q, t, player, false)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static boolean isRedeemable(QuestData.Quest q, Player player) {
      if (player != null && q != null && q.completion != null) {
         boolean dependenciesReady = dependenciesMet(q, player);
         if (!dependenciesReady) {
            return false;
         }

         if (isStoredCompletionRedeemable(getStatus(q, player), true)) {
            return true;
         }

         for (QuestData.Target target : q.completion.targets) {
            if (target == null || !evaluateTarget(q, target, player, false)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static boolean updateProgressAndCheckReady(QuestData.Quest q, Player player) {
      if (player != null && q != null && q.completion != null) {
         boolean dependenciesReady = dependenciesMet(q, player);
         if (!dependenciesReady) {
            return false;
         }

         if (isStoredCompletionRedeemable(getStatus(q, player), dependenciesReady)) {
            return true;
         }

         for (QuestData.Target t : q.completion.targets) {
            if (t == null) {
               return false;
            }

            if (!evaluateTarget(q, t, player, true)) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static int getXpAmount(Player player, String xpType) {
      if (player == null) {
         return 0;
      }

      String mode = normalizeXpType(xpType);
      return "levels".equals(mode) ? Math.max(0, player.experienceLevel) : currentExperiencePoints(player);
   }

   public static String normalizeXpType(String xpType) {
      String mode = xpType == null ? "" : xpType.trim().toLowerCase(Locale.ROOT);
      return "levels".equals(mode) ? "levels" : "points";
   }

   private static String safeNormalizeFieldInput(String value) {
      return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
   }

   public static boolean markFlagProgress(ServerPlayer player, String key) {
      return player != null && key != null && !key.isBlank()
         ? !QuestObjectiveState.get(player.level()).getFlagDone(player.getUUID(), key)
            && QuestObjectiveState.get(player.level()).updateFlagDone(player.getUUID(), key, true)
         : false;
   }

   public static boolean refreshPersistentContextTargets(ServerPlayer player) {
      return refreshPersistentContextTargets(player, true, true, true);
   }

   public static boolean refreshPersistentContextTargets(ServerPlayer player, boolean observe, boolean biome, boolean dimension) {
      return player == null
         ? false
         : refreshPersistentContextTargets(
            player, new ArrayList<>(QuestData.allServer(player.level().getServer())), 0, Integer.MAX_VALUE, observe, biome, dimension
         );
   }

   private static boolean refreshPersistentContextTargets(
      ServerPlayer player, List<QuestData.Quest> quests, int start, int limit, boolean observe, boolean biome, boolean dimension
   ) {
      if (player == null) {
         return false;
      }

      if (quests != null && !quests.isEmpty() && limit > 0) {
         boolean changed = false;
         boolean allowObserveChecks = observe && shouldUseServerObserveDetection(player);
         int total = quests.size();
         int batch = Math.min(total, Math.max(0, limit));

         for (int processed = 0; processed < batch; processed++) {
            QuestData.Quest quest = quests.get((start + processed) % total);
            if (quest != null && quest.completion != null && quest.completion.targets != null && !Config.isCategoryDisabled(quest.category)) {
               QuestTracker.Status status = getServerStatus(player, quest.id);
               if (status != QuestTracker.Status.REDEEMED && status != QuestTracker.Status.REJECTED && dependenciesMet(quest, player)) {
                  for (QuestData.Target target : quest.completion.targets) {
                     if (target != null) {
                        boolean matches = allowObserveChecks && target.isObserve() && isObservingTarget(player, target.id)
                           || biome && target.isBiome() && isInBiome(player, target.id)
                           || dimension && target.isDimension() && isInDimension(player, target.id);
                        if (matches) {
                           changed |= markFlagProgress(player, flagProgressKey(quest, target));
                        }
                     }
                  }
               }
            }
         }

         return changed;
      } else {
         return false;
      }
   }

   public static int getCountInInventory(String id, Player player) {
      if (player != null && id != null && !id.isBlank()) {
         QuestItemSpec spec = QuestItemSpec.parse(id);
         String key = spec.id;
         Identifier rl = tryParseCached(key);
         if (rl == null) {
            return 0;
         }

         Item direct = resolveItemById(key);
         int found = 0;
         RegistryAccess registries = player.registryAccess();
         Inventory inventory = player.getInventory();
         int containerSize = inventory.getContainerSize();
         if (!spec.tag && direct != null) {
            for (int i = 0; i < containerSize; i++) {
               ItemStack s = inventory.getItem(i);
               if (!s.isEmpty() && s.is(direct) && spec.matches(s, registries)) {
                  found += s.getCount();
               }
            }
         } else {
            TagKey<Item> itemTag = TagKey.create(Registries.ITEM, rl);

            for (int i = 0; i < containerSize; i++) {
               ItemStack s = inventory.getItem(i);
               if (!s.isEmpty() && s.is(itemTag) && spec.matches(s, registries)) {
                  found += s.getCount();
               }
            }

            if (found == 0) {
               TagKey<Block> blockTag = TagKey.create(Registries.BLOCK, rl);

               for (int i = 0; i < containerSize; i++) {
                  ItemStack s = inventory.getItem(i);
                  if (!s.isEmpty()
                     && s.getItem() instanceof BlockItem bi
                     && bi.getBlock().builtInRegistryHolder().is(blockTag)
                     && spec.componentsMatch(s, registries)) {
                     found += s.getCount();
                  }
               }
            }
         }

         return found;
      } else {
         return 0;
      }
   }

   public static int getAcceptedItemCountInInventory(QuestData.Target target, Player player) {
      if (target == null) {
         return 0;
      }

      QuestTracker.EvaluationCache cache = evaluationCacheFor(player);
      String cacheKey = acceptedIdsCacheKey(target.acceptedIdsOrLegacy());
      if (cache != null && cache.acceptedItemCounts.containsKey(cacheKey)) {
         return cache.acceptedItemCounts.get(cacheKey);
      }

      int total = 0;

      for (String acceptedId : target.acceptedIdsOrLegacy()) {
         total += getCountInInventory(acceptedId, player);
      }

      total = Math.max(0, total);
      if (cache != null) {
         cache.acceptedItemCounts.put(cacheKey, total);
      }

      return total;
   }

   public static int getKillCount(Player player, String entityId) {
      if (player == null || entityId == null || entityId.isBlank()) {
         return 0;
      } else {
         return player instanceof ServerPlayer sp ? KillCounterState.get(sp.level()).get(player.getUUID(), entityId) : CLIENT_KILLS.getOrDefault(entityId, 0);
      }
   }

   public static int getAcceptedKillCount(QuestData.Target target, Player player) {
      if (target == null) {
         return 0;
      }

      QuestTracker.EvaluationCache cache = evaluationCacheFor(player);
      String cacheKey = acceptedIdsCacheKey(target.acceptedIdsOrLegacy());
      if (cache != null && cache.acceptedKillCounts.containsKey(cacheKey)) {
         return cache.acceptedKillCounts.get(cacheKey);
      }

      int total = 0;

      for (String acceptedId : target.acceptedIdsOrLegacy()) {
         total += getKillCount(player, acceptedId);
      }

      total = Math.max(0, total);
      if (cache != null) {
         cache.acceptedKillCounts.put(cacheKey, total);
      }

      return total;
   }

   public static boolean isInBiome(Player player, String biomeId) {
      if (player != null && biomeId != null && !biomeId.isBlank()) {
         Identifier rl = tryParseCached(biomeId);
         if (rl == null) {
            return false;
         }

         String current = currentBiomeId(player);
         return current != null && rl.toString().equals(current);
      } else {
         return false;
      }
   }

   public static boolean isInDimension(Player player, String dimensionId) {
      if (player != null && dimensionId != null && !dimensionId.isBlank()) {
         Identifier rl = tryParseCached(dimensionId);
         if (rl == null) {
            return false;
         }

         String current = currentDimensionId(player);
         return current != null && rl.toString().equals(current);
      } else {
         return false;
      }
   }

   public static boolean isObservingTarget(Player player, String targetId) {
      if (player != null && targetId != null && !targetId.isBlank()) {
         if (targetId.startsWith("#")) {
            Identifier tagId = tryParseCached(targetId.substring(1));
            return tagId != null && (isLookingAtBlockTag(player, tagId) || isLookingAtItemTag(player, tagId));
         }

         Identifier rl = tryParseCached(targetId);
         if (rl == null) {
            return false;
         } else if (BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
            return isLookingAtEntity(player, rl);
         } else if (BuiltInRegistries.BLOCK.containsKey(rl)) {
            return isLookingAtBlock(player, rl);
         } else {
            return BuiltInRegistries.ITEM.containsKey(rl) ? isLookingAtItem(player, rl) : false;
         }
      } else {
         return false;
      }
   }

   private static boolean isLookingAtBlockTag(Player player, Identifier tagId) {
      HitResult hit = player.pick(24.0, 0.0F, false);
      if (hit instanceof BlockHitResult blockHit && hit.getType() == Type.BLOCK) {
         TagKey<Block> tag = TagKey.create(Registries.BLOCK, tagId);
         return player.level().getBlockState(blockHit.getBlockPos()).getBlock().builtInRegistryHolder().is(tag);
      }

      return false;
   }

   private static boolean isLookingAtItemTag(Player player, Identifier tagId) {
      HitResult hit = player.pick(24.0, 0.0F, false);
      TagKey<Item> tag = TagKey.create(Registries.ITEM, tagId);
      if (hit instanceof BlockHitResult blockHit && hit.getType() == Type.BLOCK) {
         Item blockItem = player.level().getBlockState(blockHit.getBlockPos()).getBlock().asItem();
         return blockItem != null && blockItem.builtInRegistryHolder().is(tag);
      }

      Vec3 start = player.getEyePosition();
      Vec3 look = player.getViewVector(1.0F);
      Vec3 end = start.add(look.scale(24.0));
      AABB bounds = player.getBoundingBox().expandTowards(look.scale(24.0)).inflate(1.0);
      EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, start, end, bounds, entity -> {
         if (!(entity instanceof ItemEntity itemEntity) || !entity.isPickable()) {
            return false;
         }

         return itemEntity.getItem().is(tag);
      }, 576.0);
      return entityHit != null;
   }

   private static boolean isLookingAtBlock(Player player, Identifier targetId) {
      HitResult hit = player.pick(24.0, 0.0F, false);
      if (hit instanceof BlockHitResult blockHit && hit.getType() == Type.BLOCK) {
         Identifier looked = BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(blockHit.getBlockPos()).getBlock());
         return targetId.equals(looked);
      } else {
         return false;
      }
   }

   private static boolean isLookingAtEntity(Player player, Identifier targetId) {
      Vec3 start = player.getEyePosition();
      Vec3 look = player.getViewVector(1.0F);
      Vec3 end = start.add(look.scale(24.0));
      AABB bounds = player.getBoundingBox().expandTowards(look.scale(24.0)).inflate(1.0);
      EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, start, end, bounds, entity -> isObservedEntityMatch(entity, targetId), 576.0);
      return hit != null;
   }

   private static boolean isLookingAtItem(Player player, Identifier targetId) {
      HitResult hit = player.pick(24.0, 0.0F, false);
      if (hit instanceof BlockHitResult blockHit && hit.getType() == Type.BLOCK) {
         Item blockItem = player.level().getBlockState(blockHit.getBlockPos()).getBlock().asItem();
         Identifier blockItemId = blockItem == null ? null : BuiltInRegistries.ITEM.getKey(blockItem);
         if (targetId.equals(blockItemId)) {
            return true;
         }
      }

      Vec3 start = player.getEyePosition();
      Vec3 look = player.getViewVector(1.0F);
      Vec3 end = start.add(look.scale(24.0));
      AABB bounds = player.getBoundingBox().expandTowards(look.scale(24.0)).inflate(1.0);
      EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, start, end, bounds, entity -> isObservedItemMatch(entity, targetId), 576.0);
      return entityHit != null;
   }

   private static boolean isObservedEntityMatch(Entity entity, Identifier targetId) {
      if (entity != null && entity.isPickable()) {
         Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
         return targetId.equals(entityId);
      } else {
         return false;
      }
   }

   private static boolean isObservedItemMatch(Entity entity, Identifier targetId) {
      if (entity != null && entity.isPickable()) {
         ItemStack stack = ItemStack.EMPTY;
         if (entity instanceof ItemEntity itemEntity) {
            stack = itemEntity.getItem();
         } else if (entity instanceof ItemFrame itemFrame) {
            stack = itemFrame.getItem();
         }

         if (stack.isEmpty()) {
            return false;
         }

         Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
         return targetId.equals(itemId);
      } else {
         return false;
      }
   }

   public static String itemProgressKey(QuestData.Quest quest, QuestData.Target target) {
      if (quest != null && target != null) {
         List<String> accepted = target.acceptedIdsOrLegacy();
         if (accepted.size() <= 1) {
            return quest.id + ":" + (accepted.isEmpty() ? target.id : accepted.get(0));
         }

         List<String> sorted = new ArrayList<>(accepted);
         sorted.sort(String::compareTo);
         return quest.id + ":accepted:" + String.join("|", sorted);
      } else {
         return "";
      }
   }

   public static boolean hasEffect(Player player, String effectId) {
      if (player != null && effectId != null && !effectId.isBlank()) {
         QuestTracker.EvaluationCache cache = evaluationCacheFor(player);
         if (cache != null && cache.effectResults.containsKey(effectId)) {
            return cache.effectResults.get(effectId);
         }

         Holder<MobEffect> holder = EFFECT_BY_ID_CACHE.get(effectId);
         if (!EFFECT_BY_ID_CACHE.containsKey(effectId)) {
            Identifier rl = tryParseCached(effectId);
            holder = rl == null ? null : (Holder)BuiltInRegistries.MOB_EFFECT.get(rl).orElse(null);
            EFFECT_BY_ID_CACHE.put(effectId, holder);
         }

         boolean result = holder != null && player.hasEffect(holder);
         if (cache != null) {
            cache.effectResults.put(effectId, result);
         }

         return result;
      } else {
         return false;
      }
   }

   public static boolean hasAdvancement(Player player, String advId) {
      if (player != null && advId != null && !advId.isBlank()) {
         QuestTracker.EvaluationCache cache = evaluationCacheFor(player);
         if (cache != null && cache.advancementResults.containsKey(advId)) {
            return cache.advancementResults.get(advId);
         }

         Identifier rl = tryParseCached(advId);
         if (rl == null) {
            return false;
         }

         if (player instanceof ServerPlayer sp) {
            boolean result = hasAdvancementServer(sp, rl);
            if (cache != null) {
               cache.advancementResults.put(advId, result);
            }

            return result;
         } else if (FMLEnvironment.getDist() == Dist.CLIENT && player.level().isClientSide()) {
            try {
               Class<?> mcClass = Class.forName("net.minecraft.client.Minecraft");
               Object mc = mcClass.getMethod("getInstance").invoke(null);
               if (mcClass.getMethod("getSingleplayerServer").invoke(mc) instanceof MinecraftServer srv) {
                  ServerPlayer sp = srv.getPlayerList().getPlayer(player.getUUID());
                  if (sp != null) {
                     boolean result = hasAdvancementServer(sp, rl);
                     if (cache != null) {
                        cache.advancementResults.put(advId, result);
                     }

                     return result;
                  }
               }
            } catch (Throwable var10) {
            }

            boolean result = CLIENT_ADV_DONE.getOrDefault(progressCacheKey(player, rl.toString()), false);
            if (cache != null) {
               cache.advancementResults.put(advId, result);
            }

            return result;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean hasAdvancementServer(ServerPlayer sp, Identifier rl) {
      AdvancementHolder holder = sp.level().getServer().getAdvancements().get(rl);
      if (holder == null) {
         return false;
      }

      AdvancementProgress prog = sp.getAdvancements().getOrStartProgress(holder);
      boolean done = prog.isDone();
      CLIENT_ADV_DONE.put(progressCacheKey(sp, rl.toString()), done);
      return done;
   }

   private static String progressCacheKey(Player player, String id) {
      String playerKey = player == null ? "none" : player.getUUID().toString();
      String value = id == null ? "" : id;
      return playerKey + "|" + value;
   }

   public static boolean canCreateScroll(QuestData.Quest q, Player player) {
      return Config.enableQuestScrolls() && q != null && player != null && hasEverClaimed(q, player) && !hasCreatedScroll(q.id, player);
   }

   public static boolean canRestartRepeatable(QuestData.Quest q, Player player) {
      return q != null && q.repeatable && player != null && getStatus(q, player) == QuestTracker.Status.REDEEMED;
   }

   public static boolean consumeXpTarget(ServerPlayer player, QuestData.Target target) {
      if (player != null && target != null && target.isXp()) {
         int amount = Math.max(0, target.count);
         if (amount <= 0) {
            return true;
         }

         String mode = normalizeXpType(target.id);
         if ("levels".equals(mode)) {
            QuestTracker.ExperienceSnapshot next = consumeExperience(
               new QuestTracker.ExperienceSnapshot(player.experienceLevel, player.experienceProgress), mode, amount
            );
            if (next == null) {
               return false;
            }

            setExperienceSnapshot(player, next);
            return true;
         } else {
            int current = currentExperiencePoints(player);
            if (current < amount) {
               return false;
            }

            setTotalExperience(player, current - amount);
            return true;
         }
      } else {
         return false;
      }
   }

   public static int currentExperiencePoints(Player player) {
      if (player == null) {
         return 0;
      }

      QuestTracker.EvaluationCache cache = evaluationCacheFor(player);
      if (cache != null && cache.xpPoints != null) {
         return cache.xpPoints;
      }

      int level = Math.max(0, player.experienceLevel);
      int intoLevel = (int)Math.floor(Math.max(0.0F, player.experienceProgress) * xpNeededForNextLevel(level));
      int total = Math.max(0, experienceForLevel(level) + intoLevel);
      if (cache != null) {
         cache.xpPoints = total;
      }

      return total;
   }

   public static QuestTracker.ExperienceSnapshot consumeExperience(QuestTracker.ExperienceSnapshot snapshot, String xpType, int amount) {
      if (snapshot == null) {
         return null;
      }

      int sanitizedAmount = Math.max(0, amount);
      int level = Math.max(0, snapshot.level());
      float progress = Math.max(0.0F, Math.min(1.0F, snapshot.progress()));
      if (sanitizedAmount <= 0) {
         return new QuestTracker.ExperienceSnapshot(level, progress);
      }

      if ("levels".equals(normalizeXpType(xpType))) {
         return level < sanitizedAmount ? null : new QuestTracker.ExperienceSnapshot(level - sanitizedAmount, progress);
      }

      int total = experienceForLevel(level) + (int)Math.floor(progress * xpNeededForNextLevel(level));
      return total < sanitizedAmount ? null : snapshotFromTotalExperience(total - sanitizedAmount);
   }

   public static QuestTracker.ExperienceSnapshot snapshotFromTotalExperience(int totalExperience) {
      int total = Math.max(0, totalExperience);
      int level = 0;

      while (experienceForLevel(level + 1) <= total) {
         level++;
      }

      int base = experienceForLevel(level);
      int needed = xpNeededForNextLevel(level);
      float progress = needed <= 0 ? 0.0F : (float)(total - base) / needed;
      return new QuestTracker.ExperienceSnapshot(level, Math.max(0.0F, Math.min(1.0F, progress)));
   }

   public static void setExperienceSnapshot(ServerPlayer player, QuestTracker.ExperienceSnapshot snapshot) {
      if (player != null && snapshot != null) {
         int level = Math.max(0, snapshot.level());
         int total = experienceForLevel(level) + (int)Math.floor(Math.max(0.0F, Math.min(1.0F, snapshot.progress())) * xpNeededForNextLevel(level));
         setTotalExperience(player, total);
      }
   }

   private static int experienceForLevel(int level) {
      int sanitized = Math.max(0, level);
      if (sanitized <= 16) {
         return sanitized * sanitized + 6 * sanitized;
      } else {
         return sanitized <= 31
            ? (int)Math.floor(2.5 * sanitized * sanitized - 40.5 * sanitized + 360.0)
            : (int)Math.floor(4.5 * sanitized * sanitized - 162.5 * sanitized + 2220.0);
      }
   }

   private static int xpNeededForNextLevel(int level) {
      int sanitized = Math.max(0, level);
      if (sanitized >= 30) {
         return 112 + (sanitized - 30) * 9;
      } else {
         return sanitized >= 15 ? 37 + (sanitized - 15) * 5 : 7 + sanitized * 2;
      }
   }

   private static void setTotalExperience(ServerPlayer player, int totalExperience) {
      int clamped = Math.max(0, totalExperience);
      player.totalExperience = 0;
      player.experienceLevel = 0;
      player.experienceProgress = 0.0F;
      if (clamped > 0) {
         player.giveExperiencePoints(clamped);
      }
   }

   private static void giveExpReward(ServerPlayer player, QuestData.Rewards rewards) {
      if (player != null && rewards != null && rewards.hasExp()) {
         int amount = Math.max(0, rewards.expAmount);
         if (amount > 0) {
            try {
               if ("levelup".equalsIgnoreCase(rewards.expType)) {
                  LevelUpCompat.awardXp(player, amount);
                  return;
               }

               if ("levelup_levels".equalsIgnoreCase(rewards.expType)) {
                  LevelUpCompat.awardLevels(player, amount);
                  return;
               }

               if ("levels".equalsIgnoreCase(rewards.expType)) {
                  player.giveExperienceLevels(amount);
               } else {
                  player.giveExperiencePoints(amount);
               }
            } catch (Throwable t) {
               BoundlessMod.LOGGER
                  .error(
                     "Failed to grant exp reward for player {} quest rewards type={} amount={}",
                     new Object[]{player.getGameProfile().name(), rewards.expType, amount, t}
                  );
            }
         }
      }
   }

   private static void giveLootRewards(ServerPlayer player, QuestData.Rewards rewards) {
      if (player != null && rewards != null && rewards.hasLootTables()) {
         for (QuestData.LootTableReward reward : rewards.lootTables) {
            if (reward != null && reward.lootTable != null && !reward.lootTable.isBlank()) {
               Identifier rl = Identifier.tryParse(reward.lootTable);
               if (rl != null) {
                  LootTable table;
                  try {
                     table = player.level().getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, rl));
                  } catch (Throwable ignored) {
                     table = null;
                  }

                  if (table != null && table != LootTable.EMPTY) {
                     LootParams params = new Builder(player.level())
                        .withParameter(LootContextParams.ORIGIN, player.position())
                        .withParameter(LootContextParams.THIS_ENTITY, player)
                        .create(LootContextParamSets.GIFT);
                     ObjectArrayList<ItemStack> generated = table.getRandomItems(params, player.getRandom());
                     ObjectListIterator var8 = generated.iterator();

                     while (var8.hasNext()) {
                        ItemStack stack = (ItemStack)var8.next();
                        if (stack != null && !stack.isEmpty()) {
                           try {
                              ItemStack copy = stack.copy();
                              if (!player.getInventory().add(copy) && !copy.isEmpty()) {
                                 player.drop(copy, false, Prediction.SERVER_ONLY);
                              }
                           } catch (Throwable t) {
                              BoundlessMod.LOGGER
                                 .error("Failed to grant loot-table reward {} to player {}", new Object[]{reward.lootTable, player.getGameProfile().name(), t});
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void giveItemRewards(ServerPlayer player, QuestData.Quest q) {
      if (player != null && q != null && q.rewards != null && q.rewards.items != null) {
         for (QuestData.RewardEntry r : q.rewards.items) {
            if (r != null && !r.acceptedItemsOrLegacy().isEmpty()) {
               try {
                  List<String> acceptedItems = r.acceptedItemsOrLegacy();
                  Map<String, Integer> grantedCounts = new LinkedHashMap<>();

                  for (int i = 0; i < Math.max(1, r.count); i++) {
                     String rewardId = acceptedItems.get(player.getRandom().nextInt(acceptedItems.size()));
                     grantedCounts.merge(rewardId, 1, Integer::sum);
                  }

                  for (Entry<String, Integer> granted : grantedCounts.entrySet()) {
                     String rewardId = granted.getKey();
                     int amount = granted.getValue() == null ? 0 : granted.getValue();
                     if (amount > 0) {
                        QuestItemSpec spec = QuestItemSpec.parse(rewardId);
                        Identifier rl = tryParseCached(spec.id);
                        if (rl == null) {
                           BoundlessMod.LOGGER.warn("Skipping invalid item reward '{}' for quest {}", rewardId, q.id);
                        } else {
                           Item item = spec.item();
                           if (item == null) {
                              BoundlessMod.LOGGER.warn("Skipping missing item reward '{}' for quest {}", rewardId, q.id);
                           } else {
                              ItemStack stack = createRewardStack(player, spec, item, Math.max(1, amount));
                              if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                                 player.drop(stack, false, Prediction.SERVER_ONLY);
                              }
                           }
                        }
                     }
                  }
               } catch (Throwable t) {
                  BoundlessMod.LOGGER
                     .error(
                        "Failed to grant item reward {} x{} for quest {} to player {}",
                        new Object[]{r.acceptedItemsOrLegacy(), Math.max(1, r.count), q.id, player.getGameProfile().name(), t}
                     );
               }
            }
         }
      }
   }

   private static void giveAdvancementRewards(ServerPlayer player, QuestData.Rewards rewards) {
      if (player != null && rewards != null && rewards.hasAdvancements()) {
         for (QuestData.AdvancementReward reward : rewards.advancements) {
            if (reward != null && reward.advancement != null && !reward.advancement.isBlank()) {
               try {
                  Identifier rl = Identifier.tryParse(reward.advancement);
                  if (rl != null) {
                     AdvancementHolder advancement = player.level().getServer().getAdvancements().get(rl);
                     if (advancement != null) {
                        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(advancement);

                        for (String criterion : progress.getRemainingCriteria()) {
                           player.getAdvancements().award(advancement, criterion);
                        }
                     }
                  }
               } catch (Throwable t) {
                  BoundlessMod.LOGGER
                     .error("Failed to grant advancement reward {} to player {}", new Object[]{reward.advancement, player.getGameProfile().name(), t});
               }
            }
         }
      }
   }

   private static void giveToastRewards(ServerPlayer player, QuestData.Rewards rewards) {
      if (player != null && rewards != null && rewards.hasToasts()) {
         for (QuestData.ToastReward reward : rewards.toasts) {
            if (reward != null) {
               BoundlessNetwork.sendRewardToast(player, reward.title, reward.description, reward.icon);
            }
         }
      }
   }

   private static ItemStack createRewardStack(ServerPlayer player, QuestItemSpec spec, Item item, int count) {
      if (player != null && spec != null && !spec.components.isBlank()) {
         try {
            ItemInput parsed = new ItemParser(player.registryAccess()).parse(new StringReader(spec.commandSyntax()));
            return parsed.createItemStack(count);
         } catch (CommandSyntaxException e) {
            BoundlessMod.LOGGER.warn("Could not parse item reward components '{}'; granting base item", spec.serialized(), e);
         } catch (Throwable t) {
            BoundlessMod.LOGGER.warn("Could not apply item reward components '{}'; granting base item", spec.serialized(), t);
         }
      }

      return new ItemStack(item, count);
   }

   private static void runCommandRewards(ServerPlayer player, QuestData.Quest q) {
      if (player != null && q != null && q.rewards != null) {
         CommandSourceStack css = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.OWNER).withSuppressedOutput();
         LinkedHashSet<String> toRun = new LinkedHashSet<>();
         if (q.rewards.commands != null) {
            for (QuestData.CommandReward cr : q.rewards.commands) {
               if (cr != null && cr.command != null) {
                  String cmd = cr.command.trim();
                  if (!cmd.isBlank()) {
                     if (cmd.startsWith("/")) {
                        cmd = cmd.substring(1).trim();
                     }

                     toRun.add(cmd);
                  }
               }
            }
         }

         if (q.rewards.functions != null) {
            for (QuestData.FunctionReward fr : q.rewards.functions) {
               if (fr != null && fr.function != null) {
                  String fn = fr.function.trim();
                  if (!fn.isBlank()) {
                     if (fn.startsWith("/")) {
                        fn = fn.substring(1).trim();
                     }

                     if (fn.regionMatches(true, 0, "function", 0, "function".length())) {
                        fn = fn.substring("function".length()).trim();
                     }

                     toRun.add("function " + fn);
                  }
               }
            }
         }

         for (String cmd : toRun) {
            try {
               player.level().getServer().getCommands().performPrefixedCommand(css, cmd);
            } catch (Throwable t) {
               BoundlessMod.LOGGER
                  .error("Failed to execute quest reward command '{}' for quest {} player {}", new Object[]{cmd, q.id, player.getGameProfile().name(), t});
            }
         }
      }
   }

   private static void clearQuestCycle(ServerPlayer player, QuestData.Quest q) {
      if (player != null && q != null) {
         QuestObjectiveState.get(player.level()).clearQuest(player.getUUID(), q.id);
      }
   }

   public static void markQuestClaimed(ServerPlayer player, QuestData.Quest q) {
      if (player != null && q != null) {
         QuestProgressState.get(player.level()).incrementClaimCount(player.getUUID(), q.id);
      }
   }

   public static boolean serverRedeem(QuestData.Quest q, ServerPlayer player) {
      if (q != null && player != null) {
         QuestTracker.Status current = getServerStatus(player, q.id);
         if (current != QuestTracker.Status.REDEEMED && current != QuestTracker.Status.REJECTED) {
            markQuestClaimed(player, q);
            clearQuestCycle(player, q);
            setServerStatus(player, q.id, QuestTracker.Status.REDEEMED);
            giveItemRewards(player, q);
            runCommandRewards(player, q);
            giveLootRewards(player, q.rewards);
            giveAdvancementRewards(player, q.rewards);
            giveExpReward(player, q.rewards);
            giveToastRewards(player, q.rewards);
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static void forceCompleteWithoutRewards(QuestData.Quest q, ServerPlayer player) {
      if (q != null && player != null) {
         QuestTracker.Status current = getServerStatus(player, q.id);
         if (current != QuestTracker.Status.REDEEMED && current != QuestTracker.Status.REJECTED) {
            setServerStatus(player, q.id, QuestTracker.Status.COMPLETED);
            BoundlessNetwork.sendStatus(player, q.id, QuestTracker.Status.COMPLETED.name());
         }
      }
   }

   public static boolean restartRepeatable(QuestData.Quest q, ServerPlayer player) {
      if (q != null && player != null && q.repeatable) {
         if (getServerStatus(player, q.id) != QuestTracker.Status.REDEEMED) {
            return false;
         }

         clearQuestCycle(player, q);
         setServerStatus(player, q.id, QuestTracker.Status.INCOMPLETE);
         return true;
      } else {
         return false;
      }
   }

   public static boolean serverReject(QuestData.Quest q, ServerPlayer player) {
      if (q == null || player == null) {
         return false;
      }

      if (!q.optional) {
         return false;
      }

      setServerStatus(player, q.id, QuestTracker.Status.REJECTED);
      return true;
   }

   public static boolean serverUndoReject(QuestData.Quest q, ServerPlayer player) {
      if (q == null || player == null) {
         return false;
      }

      if (!q.optional) {
         return false;
      }

      if (getServerStatus(player, q.id) != QuestTracker.Status.REJECTED) {
         return false;
      }

      setServerStatus(player, q.id, QuestTracker.Status.INCOMPLETE);
      return true;
   }

   public static void reset(Player player) {
      if (player instanceof ServerPlayer sp) {
         QuestProgressState.get(sp.level()).clear(sp.getUUID());
         QuestObjectiveState.get(sp.level()).clearPlayer(sp.getUUID());
         clearServerRuntimeState(sp);
         BoundlessNetwork.syncPlayer(sp);
         CLIENT_EFFECT_PROGRESS.clear();
         if (FMLEnvironment.getDist() == Dist.CLIENT) {
            clientClearAll();
         }
      } else {
         if (player != null && player.level().isClientSide()) {
            clientClearAll();
         }
      }
   }

   public static void clientSetStatus(String questId, QuestTracker.Status st) {
      if (questId != null && st != null) {
         if (FMLEnvironment.getDist() == Dist.CLIENT) {
            try {
               ensureClientStateLoaded(null);
            } catch (Throwable var3) {
            }
         }

         if (st == QuestTracker.Status.INCOMPLETE) {
            activeStateMap().remove(questId);
            clearClientObjectiveForQuest(questId);
         } else {
            activeStateMap().put(questId, st);
            if (st == QuestTracker.Status.REDEEMED) {
               clearClientObjectiveForQuest(questId);
            }
         }

         if (FMLEnvironment.getDist() == Dist.CLIENT && ACTIVE_KEY != null) {
            QuestTracker.ClientOnly.saveClientState(ACTIVE_KEY);
         }
      }
   }

   private static void clearClientObjectiveForQuest(String questId) {
      if (questId != null && !questId.isBlank()) {
         CLIENT_ITEM_PROGRESS.entrySet().removeIf(e -> e.getKey() != null && e.getKey().startsWith(questId + ":"));
         CLIENT_EFFECT_PROGRESS.entrySet().removeIf(e -> e.getKey() != null && e.getKey().startsWith(questId + ":"));
         CLIENT_INPUT_PROGRESS.entrySet().removeIf(e -> e.getKey() != null && e.getKey().startsWith(questId + ":"));
         CLIENT_REPORTED_OBSERVE.removeIf(key -> key != null && key.startsWith(questId + ":observe:"));
      }
   }

   public static void clientSetItemProgress(String key, int count) {
      if (key != null && !key.isBlank()) {
         int sanitized = Math.max(0, count);
         if (sanitized <= 0) {
            CLIENT_ITEM_PROGRESS.remove(key);
         } else {
            CLIENT_ITEM_PROGRESS.put(key, sanitized);
         }
      }
   }

   public static void clientSetFlagProgress(String key, boolean done) {
      if (key != null && !key.isBlank()) {
         if (done) {
            CLIENT_EFFECT_PROGRESS.put(key, true);
         } else {
            CLIENT_EFFECT_PROGRESS.remove(key);
            CLIENT_REPORTED_OBSERVE.remove(key);
         }
      }
   }

   public static void clientSetInputProgress(String key, String value) {
      if (key != null && !key.isBlank()) {
         String normalized = value == null ? "" : value.trim();
         if (normalized.isBlank()) {
            CLIENT_INPUT_PROGRESS.remove(key);
         } else {
            CLIENT_INPUT_PROGRESS.put(key, normalized);
         }
      }
   }

   public static void clientSetClaimCount(String questId, int count) {
      if (questId != null && !questId.isBlank()) {
         int sanitized = Math.max(0, count);
         if (sanitized <= 0) {
            CLIENT_CLAIM_COUNTS.remove(questId);
         } else {
            CLIENT_CLAIM_COUNTS.put(questId, sanitized);
         }
      }
   }

   public static void clientSetScrollRedeemed(String questId, boolean redeemed) {
      if (questId != null && !questId.isBlank()) {
         if (redeemed) {
            CLIENT_SCROLL_REDEEMED.put(questId, true);
         } else {
            CLIENT_SCROLL_REDEEMED.remove(questId);
         }
      }
   }

   public static void clientSetScrollCreated(String questId, boolean created) {
      if (questId != null && !questId.isBlank()) {
         if (created) {
            CLIENT_SCROLL_CREATED.put(questId, true);
         } else {
            CLIENT_SCROLL_CREATED.remove(questId);
         }
      }
   }

   public static void clientSetKill(String entityId, int count) {
      CLIENT_KILLS.put(entityId, Math.max(0, count));
   }

   public static void clientClearAll() {
      CLIENT_KILLS.clear();
      CLIENT_ADV_DONE.clear();
      CLIENT_ITEM_PROGRESS.clear();
      CLIENT_EFFECT_PROGRESS.clear();
      CLIENT_INPUT_PROGRESS.clear();
      CLIENT_CLAIM_COUNTS.clear();
      CLIENT_SCROLL_REDEEMED.clear();
      CLIENT_SCROLL_CREATED.clear();
      CLIENT_REPORTED_OBSERVE.clear();
      if (FMLEnvironment.getDist() == Dist.CLIENT) {
         try {
            ensureClientStateLoaded(null);
         } catch (Throwable var1) {
         }

         activeStateMap().clear();
         if (ACTIVE_KEY != null) {
            QuestTracker.ClientOnly.saveClientState(ACTIVE_KEY);
         }
      }
   }

   public static void tickPlayer(Player player) {
      if (player != null && player.level().isClientSide()) {
         if (player.tickCount % 10 == 0) {
            clientReportObservedTargets(player);
         }

         if (!isClientMultiplayer()) {
            ensureClientStateLoaded(player);
            QuestData.loadClient(false);

            for (QuestData.Quest q : QuestData.all()) {
               if (q != null) {
                  QuestTracker.Status cur = getStatus(q, player);
                  if (cur != QuestTracker.Status.REDEEMED && cur != QuestTracker.Status.REJECTED) {
                     boolean ready = updateProgressAndCheckReady(q, player);
                     boolean hasItemTargets = hasItemOrSubmitTargets(q);
                     if (ready && cur == QuestTracker.Status.INCOMPLETE) {
                        boolean showToast = shouldShowCompletionToast(cur, true, dependenciesMet(q, player));
                        clientSetStatus(q.id, QuestTracker.Status.COMPLETED);
                        if (showToast) {
                           BoundlessNetwork.sendToastLocal(q.id);
                        }
                     } else if ((!hasItemTargets || cur != QuestTracker.Status.COMPLETED || !dependenciesMet(q, player))
                        && !ready
                        && cur == QuestTracker.Status.COMPLETED) {
                        clientSetStatus(q.id, QuestTracker.Status.INCOMPLETE);
                     }
                  }
               }
            }
         }
      }
   }

   private static void clientReportObservedTargets(Player player) {
      if (player != null && player.level().isClientSide() && isClientMultiplayer()) {
         QuestData.loadClient(false);

         for (QuestData.Quest quest : QuestData.all()) {
            if (quest != null && quest.completion != null && quest.completion.targets != null) {
               for (QuestData.Target target : quest.completion.targets) {
                  if (target != null && target.isObserve() && target.id != null && !target.id.isBlank()) {
                     String key = flagProgressKey(quest, target);
                     if (!CLIENT_EFFECT_PROGRESS.getOrDefault(key, false) && !CLIENT_REPORTED_OBSERVE.contains(key) && isObservingTarget(player, target.id)) {
                        ClientPacketDistributor.sendToServer(new BoundlessNetwork.ReportObserve(quest.id, target.id), new CustomPacketPayload[0]);
                        CLIENT_REPORTED_OBSERVE.add(key);
                     }
                  }
               }
            }
         }
      }
   }

   public static void serverTickPlayer(ServerPlayer sp) {
      if (sp != null) {
         long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
         int dirtyMask = consumeServerDirtyMask(sp);
         if (dirtyMask != 0) {
            List<QuestData.Quest> quests = new ArrayList<>(QuestData.allServer(sp.level().getServer()));
            int total = quests.size();
            if (total <= 0) {
               SERVER_QUEST_SCAN_CURSOR.remove(sp.getUUID());
            } else {
               int start = Math.floorMod(SERVER_QUEST_SCAN_CURSOR.getOrDefault(sp.getUUID(), 0), total);
               int batch = Math.min(32, total - start);
               QuestTracker.EvaluationCache cache = new QuestTracker.EvaluationCache(sp.getUUID());
               EVALUATION_CACHE.set(cache);

               try {
                  boolean contextChanged = (dirtyMask & 8) != 0;
                  if (contextChanged || shouldUseServerObserveDetection(sp)) {
                     refreshPersistentContextTargets(sp, quests, start, batch, shouldUseServerObserveDetection(sp), contextChanged, contextChanged);
                  }

                  for (int processed = 0; processed < batch; processed++) {
                     QuestData.Quest q = quests.get(start + processed);
                     if (q != null && questNeedsEvaluationForMask(q, dirtyMask) && !Config.isCategoryDisabled(q.category)) {
                        QuestTracker.Status cur = getServerStatus(sp, q.id);
                        if (cur != QuestTracker.Status.REDEEMED && cur != QuestTracker.Status.REJECTED) {
                           boolean ready = updateProgressAndCheckReady(q, sp);
                           boolean hasItemTargets = hasItemOrSubmitTargets(q);
                           if (ready && cur == QuestTracker.Status.INCOMPLETE) {
                              if (shouldAutoClaim(q, sp)) {
                                 BoundlessNetwork.claimQuest(sp, q);
                              } else {
                                 setServerStatus(sp, q.id, QuestTracker.Status.COMPLETED);
                                 BoundlessNetwork.sendStatus(sp, q.id, QuestTracker.Status.COMPLETED.name());
                              }
                           } else if ((!hasItemTargets || cur != QuestTracker.Status.COMPLETED || !dependenciesMet(q, sp))
                              && !ready
                              && cur == QuestTracker.Status.COMPLETED) {
                              setServerStatus(sp, q.id, QuestTracker.Status.INCOMPLETE);
                              BoundlessNetwork.sendStatus(sp, q.id, QuestTracker.Status.INCOMPLETE.name());
                           }
                        }
                     }
                  }
               } finally {
                  EVALUATION_CACHE.remove();
               }

               int next = start + batch;
               boolean pending = next < total;
               if (pending) {
                  SERVER_QUEST_SCAN_CURSOR.put(sp.getUUID(), next);
                  SERVER_DIRTY_MASKS.merge(sp.getUUID(), dirtyMask, (a, b) -> a | b);
               } else {
                  SERVER_QUEST_SCAN_CURSOR.remove(sp.getUUID());
               }

               BoundlessNetwork.sendObjectiveProgress(sp);
               if (startedAt != 0L) {
                  long elapsedMillis = (System.nanoTime() - startedAt) / 1000000L;
                  BoundlessDebug.rateLimited(
                     "quest-evaluation:" + sp.getUUID(),
                     5000L,
                     "player={}, quests={}/{}, dirtyMask={}, elapsed={}ms, pending={}",
                     sp.getGameProfile().name(),
                     batch,
                     total,
                     dirtyMask,
                     elapsedMillis,
                     pending
                  );
               }
            }
         }
      }
   }

   private static int consumeServerDirtyMask(ServerPlayer sp) {
      int detected = detectServerDirtyMask(sp);
      int pending = SERVER_DIRTY_MASKS.getOrDefault(sp.getUUID(), 0);
      SERVER_DIRTY_MASKS.remove(sp.getUUID());
      return detected | pending;
   }

   private static int detectServerDirtyMask(ServerPlayer sp) {
      QuestTracker.ServerStateSnapshot current = captureServerState(sp);
      QuestTracker.ServerStateSnapshot previous = SERVER_STATE_SNAPSHOTS.put(sp.getUUID(), current);
      if (previous == null) {
         return 15;
      }

      int mask = 0;
      if (previous.inventoryHash != current.inventoryHash) {
         mask |= 1;
      }

      if (previous.effectHash != current.effectHash) {
         mask |= 2;
      }

      if (previous.xpPoints != current.xpPoints) {
         mask |= 4;
      }

      if (!Objects.equals(previous.biomeId, current.biomeId) || !Objects.equals(previous.dimensionId, current.dimensionId)) {
         mask |= 8;
      }

      return mask;
   }

   private static QuestTracker.ServerStateSnapshot captureServerState(ServerPlayer sp) {
      return new QuestTracker.ServerStateSnapshot(inventoryHash(sp), effectHash(sp), currentExperiencePoints(sp), currentBiomeId(sp), currentDimensionId(sp));
   }

   private static long inventoryHash(Player player) {
      if (player == null) {
         return 0L;
      }

      long hash = 1L;
      Inventory inventory = player.getInventory();
      int size = inventory.getContainerSize();

      for (int i = 0; i < size; i++) {
         ItemStack stack = inventory.getItem(i);
         hash = 31L * hash + stack.getCount();
         if (!stack.isEmpty()) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            hash = 31L * hash + (itemId == null ? 0 : itemId.hashCode());
            hash = 31L * hash + stack.getComponentsPatch().hashCode();
         }
      }

      return hash;
   }

   private static long effectHash(Player player) {
      if (player == null) {
         return 0L;
      }

      long hash = 1L;

      for (MobEffectInstance effect : player.getActiveEffects()) {
         if (effect != null) {
            Identifier effectId = BuiltInRegistries.MOB_EFFECT.getKey((MobEffect)effect.getEffect().value());
            hash = 31L * hash + (effectId == null ? 0 : effectId.hashCode());
            hash = 31L * hash + effect.getAmplifier();
         }
      }

      return hash;
   }

   private static String currentBiomeId(Player player) {
      if (player == null) {
         return null;
      }

      QuestTracker.EvaluationCache cache = evaluationCacheFor(player);
      if (cache != null && cache.biomeId != null) {
         return cache.biomeId;
      }

      String biomeId = player.level().getBiome(player.blockPosition()).unwrapKey().map(key -> key.identifier().toString()).orElse("");
      if (cache != null) {
         cache.biomeId = biomeId;
      }

      return biomeId;
   }

   private static String currentDimensionId(Player player) {
      if (player == null) {
         return null;
      }

      QuestTracker.EvaluationCache cache = evaluationCacheFor(player);
      if (cache != null && cache.dimensionId != null) {
         return cache.dimensionId;
      }

      String dimensionId = player.level().dimension().identifier().toString();
      if (cache != null) {
         cache.dimensionId = dimensionId;
      }

      return dimensionId;
   }

   private static QuestTracker.EvaluationCache evaluationCacheFor(Player player) {
      if (player == null) {
         return null;
      }

      QuestTracker.EvaluationCache cache = EVALUATION_CACHE.get();
      return cache != null && player.getUUID().equals(cache.playerId) ? cache : null;
   }

   private static String acceptedIdsCacheKey(List<String> acceptedIds) {
      if (acceptedIds != null && !acceptedIds.isEmpty()) {
         if (acceptedIds.size() == 1) {
            return acceptedIds.get(0);
         }

         List<String> copy = new ArrayList<>(acceptedIds);
         copy.sort(String::compareTo);
         return String.join("|", copy);
      } else {
         return "";
      }
   }

   private static boolean questNeedsEvaluationForMask(QuestData.Quest q, int dirtyMask) {
      if (q == null) {
         return false;
      }

      if ((dirtyMask & 15) == 15) {
         return true;
      }

      if (q.completion != null && q.completion.targets != null) {
         for (QuestData.Target target : q.completion.targets) {
            if (target != null) {
               if ((dirtyMask & 1) == 0 || !target.isItem() && !target.isSubmit()) {
                  if ((dirtyMask & 2) != 0 && target.isEffect()) {
                     return true;
                  }

                  if ((dirtyMask & 4) == 0 || !target.isXp() && !target.isLevelUpLevel()) {
                     if ((dirtyMask & 8) == 0 || !target.isBiome() && !target.isDimension()) {
                        continue;
                     }

                     return true;
                  }

                  return true;
               }

               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private static final class ClientOnly {
      private static boolean isClientMultiplayerFlag(boolean fallback) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return fallback;
            } else {
               return mc.getConnection() == null ? false : !mc.hasSingleplayerServer();
            }
         } catch (Throwable var2) {
            return fallback;
         }
      }

      private static int adjustItemProgress(String key, int current, int required, int prev, int now) {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.player != null) {
               String questId = resolveQuestIdFromProgressKey(key);
               if (!questId.isBlank() && QuestTracker.getStatus(questId, mc.player) == QuestTracker.Status.INCOMPLETE) {
                  return Math.min(current, required);
               }
            }
         } catch (Throwable var7) {
         }

         return now;
      }

      private static String resolveQuestIdFromProgressKey(String key) {
         if (key != null && !key.isBlank()) {
            try {
               QuestData.loadClient(false);
               String best = "";

               for (QuestData.Quest quest : QuestData.all()) {
                  if (quest != null && quest.id != null && !quest.id.isBlank()) {
                     String prefix = quest.id + ":";
                     if (key.startsWith(prefix) && quest.id.length() > best.length()) {
                        best = quest.id;
                     }
                  }
               }

               if (!best.isBlank()) {
                  return best;
               }
            } catch (Throwable var5) {
            }

            int idx = key.indexOf(58);
            return idx > 0 ? key.substring(0, idx) : "";
         } else {
            return "";
         }
      }

      private static String computeClientKey() {
         try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null) {
               return "default";
            }

            if (mc.getSingleplayerServer() != null) {
               String name = mc.getSingleplayerServer().getWorldData().getLevelName();
               if (name == null || name.isBlank()) {
                  name = "world";
               }

               return "sp_" + QuestTracker.sanitize(name);
            }

            if (mc.getCurrentServer() != null) {
               String ip = mc.getCurrentServer().ip;
               if (ip == null || ip.isBlank()) {
                  ip = "multiplayer";
               }

               return "mp_" + QuestTracker.sanitize(ip);
            }
         } catch (Throwable var2) {
         }

         return "default";
      }

      private static Path clientSavePath(String key) {
         Minecraft mc = Minecraft.getInstance();
         File dir = new File(mc.gameDirectory, "config/boundless/quest_state");
         return new File(dir, key + ".json").toPath();
      }

      private static void loadClientState(String key) {
         Map<String, QuestTracker.Status> map = QuestTracker.WORLD_STATES.computeIfAbsent(key, k -> new LinkedHashMap<>());
         map.clear();

         try {
            Path p = clientSavePath(key);
            if (Files.exists(p)) {
               try (BufferedReader r = new BufferedReader(new FileReader(p.toFile()))) {
                  JsonObject obj = (JsonObject)QuestTracker.GSON.fromJson(r, JsonObject.class);
                  if (obj != null) {
                     for (String qid : obj.keySet()) {
                        try {
                           QuestTracker.Status st = QuestTracker.decodeStatus(obj.get(qid).getAsString());
                           map.put(qid, st);
                        } catch (Exception var9) {
                        }
                     }

                     return;
                  }
               }
            }
         } catch (Throwable var11) {
         }
      }

      private static void saveClientState(String key) {
         try {
            Path p = clientSavePath(key);
            Files.createDirectories(p.getParent());
            JsonObject obj = new JsonObject();
            Map<String, QuestTracker.Status> map = QuestTracker.WORLD_STATES.get(key);
            if (map != null) {
               map.forEach((qid, st) -> obj.addProperty(qid, st.name()));
            }

            try (BufferedWriter w = new BufferedWriter(new FileWriter(p.toFile()))) {
               QuestTracker.GSON.toJson(obj, w);
            }
         } catch (Throwable var9) {
         }
      }
   }

   private static final class EvaluationCache {
      private final UUID playerId;
      private final Map<String, Integer> acceptedItemCounts = new HashMap<>();
      private final Map<String, Integer> acceptedKillCounts = new HashMap<>();
      private final Map<String, Boolean> effectResults = new HashMap<>();
      private final Map<String, Boolean> advancementResults = new HashMap<>();
      private String biomeId;
      private String dimensionId;
      private Integer xpPoints;

      private EvaluationCache(UUID playerId) {
         this.playerId = playerId;
      }
   }

   public record ExperienceSnapshot(int level, float progress) {
   }

   private record ServerStateSnapshot(long inventoryHash, long effectHash, int xpPoints, String biomeId, String dimensionId) {
   }

   public enum Status {
      INCOMPLETE,
      COMPLETED,
      REDEEMED,
      REJECTED;
   }
}
