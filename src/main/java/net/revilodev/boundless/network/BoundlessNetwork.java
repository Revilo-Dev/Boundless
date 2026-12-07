package net.revilodev.boundless.network;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.QuestPanelClient;
import net.revilodev.boundless.client.screen.QuestEditorScreen;
import net.revilodev.boundless.client.screen.StandaloneQuestBookScreen;
import net.revilodev.boundless.client.toast.QuestUnlockedToast;
import net.revilodev.boundless.item.ModItems;
import net.revilodev.boundless.quest.KillCounterState;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestItemSpec;
import net.revilodev.boundless.quest.QuestObjectiveState;
import net.revilodev.boundless.quest.QuestPackStorage;
import net.revilodev.boundless.quest.QuestProgressState;
import net.revilodev.boundless.quest.QuestTracker;

public final class BoundlessNetwork {
   private static final String CHANNEL = "boundless";
   private static final String VERSION = "3";
   private static final String BUILTIN_QUEST_PACK_ID = "boundless";
   private static boolean REGISTERED = false;
   private static final Gson GSON = new GsonBuilder().setLenient().create();
   private static final Set<String> REDEEM_IN_FLIGHT = ConcurrentHashMap.newKeySet();
   private static final ConcurrentHashMap<String, BoundlessNetwork.QuestPackUploadSession> QUESTPACK_UPLOADS = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<String, Object> QUESTPACK_UPLOAD_LOCKS = new ConcurrentHashMap<>();
   private static final ConcurrentHashMap<UUID, BoundlessNetwork.ObjectiveProgressSnapshot> LAST_OBJECTIVE_SYNC = new ConcurrentHashMap<>();
   private static final AtomicInteger SYNC_ID_GEN = new AtomicInteger();
   private static final int QUEST_CHUNK_BYTES = 60000;
   private static final Path INSTANCE_QUEST_PACKS_ROOT = Config.questPacksRoot();

   private BoundlessNetwork() {
   }

   public static void bootstrap(IEventBus bus) {
      bus.addListener(BoundlessNetwork::register);
   }

   private static void register(RegisterPayloadHandlersEvent event) {
      if (!REGISTERED) {
         REGISTERED = true;
         PayloadRegistrar r = event.registrar("boundless").versioned("3");
         r.playToServer(BoundlessNetwork.Redeem.TYPE, BoundlessNetwork.Redeem.CODEC, BoundlessNetwork::handleRedeem);
         r.playToServer(BoundlessNetwork.Reject.TYPE, BoundlessNetwork.Reject.CODEC, BoundlessNetwork::handleReject);
         r.playToServer(BoundlessNetwork.UndoReject.TYPE, BoundlessNetwork.UndoReject.CODEC, BoundlessNetwork::handleUndoReject);
         r.playToServer(BoundlessNetwork.CreateScroll.TYPE, BoundlessNetwork.CreateScroll.CODEC, BoundlessNetwork::handleCreateScroll);
         r.playToServer(BoundlessNetwork.RestartRepeatable.TYPE, BoundlessNetwork.RestartRepeatable.CODEC, BoundlessNetwork::handleRestartRepeatable);
         r.playToServer(BoundlessNetwork.UpdateFieldInput.TYPE, BoundlessNetwork.UpdateFieldInput.CODEC, BoundlessNetwork::handleUpdateFieldInput);
         r.playToServer(BoundlessNetwork.ReportObserve.TYPE, BoundlessNetwork.ReportObserve.CODEC, BoundlessNetwork::handleReportObserve);
         r.playToServer(BoundlessNetwork.SetQuestPackEnabled.TYPE, BoundlessNetwork.SetQuestPackEnabled.CODEC, BoundlessNetwork::handleSetQuestPackEnabled);
         r.playToServer(BoundlessNetwork.UpdateServerConfig.TYPE, BoundlessNetwork.UpdateServerConfig.CODEC, BoundlessNetwork::handleUpdateServerConfig);
         r.playToServer(BoundlessNetwork.UploadQuestPackChunk.TYPE, BoundlessNetwork.UploadQuestPackChunk.CODEC, BoundlessNetwork::handleUploadQuestPackChunk);
         r.playToServer(BoundlessNetwork.DeleteQuestPack.TYPE, BoundlessNetwork.DeleteQuestPack.CODEC, BoundlessNetwork::handleDeleteQuestPack);
         r.playToClient(BoundlessNetwork.SyncStatus.TYPE, BoundlessNetwork.SyncStatus.CODEC, BoundlessNetwork::handleSyncStatus);
         r.playToClient(BoundlessNetwork.SyncStatuses.TYPE, BoundlessNetwork.SyncStatuses.CODEC, BoundlessNetwork::handleSyncStatuses);
         r.playToClient(BoundlessNetwork.SyncProgressMeta.TYPE, BoundlessNetwork.SyncProgressMeta.CODEC, BoundlessNetwork::handleSyncProgressMeta);
         r.playToClient(
            BoundlessNetwork.SyncObjectiveProgress.TYPE, BoundlessNetwork.SyncObjectiveProgress.CODEC, BoundlessNetwork::handleSyncObjectiveProgress
         );
         r.playToClient(BoundlessNetwork.SyncKills.TYPE, BoundlessNetwork.SyncKills.CODEC, BoundlessNetwork::handleSyncKills);
         r.playToClient(BoundlessNetwork.SyncClear.TYPE, BoundlessNetwork.SyncClear.CODEC, BoundlessNetwork::handleSyncClear);
         r.playToClient(BoundlessNetwork.Toast.TYPE, BoundlessNetwork.Toast.CODEC, BoundlessNetwork::handleToast);
         r.playToClient(BoundlessNetwork.RewardToast.TYPE, BoundlessNetwork.RewardToast.CODEC, BoundlessNetwork::handleRewardToast);
         r.playToClient(BoundlessNetwork.OpenQuestBook.TYPE, BoundlessNetwork.OpenQuestBook.CODEC, BoundlessNetwork::handleOpenQuestBook);
         r.playToClient(BoundlessNetwork.SyncConfig.TYPE, BoundlessNetwork.SyncConfig.CODEC, BoundlessNetwork::handleSyncConfig);
         r.playToClient(BoundlessNetwork.SyncQuestsChunk.TYPE, BoundlessNetwork.SyncQuestsChunk.CODEC, BoundlessNetwork::handleSyncQuestsChunk);
      }
   }

   public static void syncPlayer(ServerPlayer p) {
      long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
      clearObjectiveProgressCache(p);
      PacketDistributor.sendToPlayer(p, new BoundlessNetwork.SyncClear(), new CustomPacketPayload[0]);
      sendConfig(p);
      sendQuestData(p);
      syncPlayerProgress(p);
      if (startedAt != 0L) {
         BoundlessDebug.rateLimited(
            "player-sync:" + p.getUUID(), 2000L, "player={}, elapsed={}ms", p.getGameProfile().name(), (System.nanoTime() - startedAt) / 1000000L
         );
      }
   }

   private static void syncPlayerProgress(ServerPlayer p) {
      if (p != null) {
         long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
         List<BoundlessNetwork.KillEntry> killEntries = new ArrayList<>();
         KillCounterState.get(p.level()).snapshotFor(p.getUUID()).forEach((id, ct) -> killEntries.add(new BoundlessNetwork.KillEntry(id, ct)));
         if (!killEntries.isEmpty()) {
            PacketDistributor.sendToPlayer(p, new BoundlessNetwork.SyncKills(killEntries), new CustomPacketPayload[0]);
         }

         List<BoundlessNetwork.StatusEntry> statuses = new ArrayList<>();
         QuestProgressState.get(p.level())
            .snapshotFor(p.getUUID())
            .forEach((questId, status) -> statuses.add(new BoundlessNetwork.StatusEntry(questId, status)));
         if (!statuses.isEmpty()) {
            PacketDistributor.sendToPlayer(p, new BoundlessNetwork.SyncStatuses(statuses), new CustomPacketPayload[0]);
         }

         List<BoundlessNetwork.ProgressMetaEntry> metaEntries = new ArrayList<>();
         QuestProgressState.get(p.level())
            .progressSnapshotFor(p.getUUID())
            .forEach(
               (questId, progress) -> metaEntries.add(
                  new BoundlessNetwork.ProgressMetaEntry(
                     questId,
                     progress == null ? 0 : progress.claimCount(),
                     progress != null && progress.scrollRedeemed(),
                     progress != null && progress.scrollCreated()
                  )
               )
            );
         if (!metaEntries.isEmpty()) {
            PacketDistributor.sendToPlayer(p, new BoundlessNetwork.SyncProgressMeta(metaEntries), new CustomPacketPayload[0]);
         }

         sendObjectiveProgress(p);
         if (startedAt != 0L) {
            BoundlessDebug.rateLimited(
               "player-progress-sync:" + p.getUUID(),
               2000L,
               "player={}, kills={}, statuses={}, meta={}, elapsed={}ms",
               p.getGameProfile().name(),
               killEntries.size(),
               statuses.size(),
               metaEntries.size(),
               (System.nanoTime() - startedAt) / 1000000L
            );
         }
      }
   }

   public static void sendObjectiveProgress(ServerPlayer player) {
      if (player != null) {
         QuestObjectiveState objectiveState = QuestObjectiveState.get(player.level());
         Map<String, Integer> itemSnapshot = sanitizeObjectiveItems(objectiveState.itemSnapshotFor(player.getUUID()));
         Map<String, Boolean> flagSnapshot = sanitizeObjectiveFlags(objectiveState.flagSnapshotFor(player.getUUID()));
         Map<String, String> inputSnapshot = sanitizeObjectiveInputs(objectiveState.inputSnapshotFor(player.getUUID()));
         BoundlessNetwork.ObjectiveProgressSnapshot next = new BoundlessNetwork.ObjectiveProgressSnapshot(itemSnapshot, flagSnapshot, inputSnapshot);
         BoundlessNetwork.ObjectiveProgressSnapshot previous = LAST_OBJECTIVE_SYNC.put(player.getUUID(), next);
         if (!next.equals(previous)) {
            List<BoundlessNetwork.ObjectiveItemEntry> objectiveItems = new ArrayList<>(itemSnapshot.size());
            itemSnapshot.forEach((key, count) -> objectiveItems.add(new BoundlessNetwork.ObjectiveItemEntry(key, count)));
            List<BoundlessNetwork.ObjectiveFlagEntry> objectiveFlags = new ArrayList<>(flagSnapshot.size());
            flagSnapshot.forEach((key, done) -> objectiveFlags.add(new BoundlessNetwork.ObjectiveFlagEntry(key, done)));
            List<BoundlessNetwork.ObjectiveInputEntry> objectiveInputs = new ArrayList<>(inputSnapshot.size());
            inputSnapshot.forEach((key, value) -> objectiveInputs.add(new BoundlessNetwork.ObjectiveInputEntry(key, value)));
            PacketDistributor.sendToPlayer(
               player, new BoundlessNetwork.SyncObjectiveProgress(objectiveItems, objectiveFlags, objectiveInputs), new CustomPacketPayload[0]
            );
            BoundlessDebug.rateLimited(
               "objective-sync:" + player.getUUID(),
               2000L,
               "player={}, itemEntries={}, flagEntries={}, inputEntries={}",
               player.getGameProfile().name(),
               objectiveItems.size(),
               objectiveFlags.size(),
               objectiveInputs.size()
            );
         }
      }
   }

   public static void clearObjectiveProgressCache(ServerPlayer player) {
      if (player != null) {
         LAST_OBJECTIVE_SYNC.remove(player.getUUID());
      }
   }

   private static Map<String, Integer> sanitizeObjectiveItems(Map<String, Integer> snapshot) {
      if (snapshot != null && !snapshot.isEmpty()) {
         Map<String, Integer> sanitized = new HashMap<>();
         snapshot.forEach((key, count) -> {
            if (key != null && !key.isBlank()) {
               int value = Math.max(0, count == null ? 0 : count);
               if (value > 0) {
                  sanitized.put(key, value);
               }
            }
         });
         return sanitized.isEmpty() ? Map.of() : Collections.unmodifiableMap(sanitized);
      } else {
         return Map.of();
      }
   }

   private static Map<String, Boolean> sanitizeObjectiveFlags(Map<String, Boolean> snapshot) {
      if (snapshot != null && !snapshot.isEmpty()) {
         Map<String, Boolean> sanitized = new HashMap<>();
         snapshot.forEach((key, done) -> {
            if (key != null && !key.isBlank() && Boolean.TRUE.equals(done)) {
               sanitized.put(key, true);
            }
         });
         return sanitized.isEmpty() ? Map.of() : Collections.unmodifiableMap(sanitized);
      } else {
         return Map.of();
      }
   }

   private static Map<String, String> sanitizeObjectiveInputs(Map<String, String> snapshot) {
      if (snapshot != null && !snapshot.isEmpty()) {
         Map<String, String> sanitized = new HashMap<>();
         snapshot.forEach((key, value) -> {
            if (key != null && !key.isBlank()) {
               String normalized = value == null ? "" : value.trim();
               if (!normalized.isBlank()) {
                  sanitized.put(key, normalized);
               }
            }
         });
         return sanitized.isEmpty() ? Map.of() : Collections.unmodifiableMap(sanitized);
      } else {
         return Map.of();
      }
   }

   private static void sendConfig(ServerPlayer p) {
      PacketDistributor.sendToPlayer(
         p,
         new BoundlessNetwork.SyncConfig(
            configStringList(Config.disabledCategories()),
            configStringList(Config.appliedQuestPacks()),
            configStringList(Config.disabledQuestPacks()),
            Config.pinnedQuestHudPosition(),
            Config.hideQuestBookInInventory(),
            Config.questBookInventoryButtonPosition(),
            Config.centerInventoryWithQuestPanel(),
            Config.hideCategoryHeader(),
            Config.filterDisplayMode(),
            Config.disableCategories(),
            Config.enableBuiltinQuestPack(),
            Config.hideQuestWidgetIcons(),
            Config.questTextScale(),
            Config.questIconScale(),
            Config.enableQuestSearchBox(),
            Config.customBackgrounds(),
            Config.enableDescriptionColors(),
            String.format(Locale.ROOT, "%06X", Config.questWidgetTextColor()),
            String.format(Locale.ROOT, "%06X", Config.descriptionTextColor()),
            Config.enableDescriptionReadMore(),
            Config.enableDescriptionTextWrapping(),
            Config.descriptionTextAlignment(),
            Config.enableQuestToasts(),
            Config.disableQuestPinning(),
            Config.autoClaimQuestRewards(),
            Config.enableQuestRejecting(),
            Config.enableQuestScrolls(),
            Config.quickEdit(),
            Config.disableQuestBook(),
            Config.spawnWithQuestBook()
         ),
         new CustomPacketPayload[0]
      );
   }

   private static List<String> configStringList(List<? extends String> values) {
      if (values != null && !values.isEmpty()) {
         List<String> out = new ArrayList<>(values.size());

         for (String value : values) {
            if (value != null) {
               out.add(value);
            }
         }

         return out.isEmpty() ? List.of() : List.copyOf(out);
      } else {
         return List.of();
      }
   }

   private static void writeStringList(FriendlyByteBuf buf, List<String> values) {
      List<String> safe = values == null ? List.of() : values;
      buf.writeVarInt(safe.size());

      for (String value : safe) {
         buf.writeUtf(value == null ? "" : value);
      }
   }

   private static List<String> readStringList(FriendlyByteBuf buf) {
      int size = buf.readVarInt();
      if (size >= 0 && size <= 4096) {
         List<String> values = new ArrayList<>(size);

         for (int i = 0; i < size; i++) {
            values.add(buf.readUtf());
         }

         return values;
      } else {
         throw new IllegalArgumentException("string list size " + size);
      }
   }

   public static void sendProgressMeta(ServerPlayer player, String questId) {
      if (player != null && questId != null && !questId.isBlank()) {
         QuestProgressState.QuestProgress progress = QuestProgressState.get(player.level()).progress(player.getUUID(), questId);
         PacketDistributor.sendToPlayer(
            player,
            new BoundlessNetwork.SyncProgressMeta(
               List.of(new BoundlessNetwork.ProgressMetaEntry(questId, progress.claimCount(), progress.scrollRedeemed(), progress.scrollCreated()))
            ),
            new CustomPacketPayload[0]
         );
      }
   }

   private static void sendQuestData(ServerPlayer p) {
      sendQuestData(List.of(p));
   }

   private static void sendQuestData(List<ServerPlayer> players) {
      if (players != null && !players.isEmpty()) {
         long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
         ServerPlayer first = players.get(0);
         if (first != null && first.level().getServer() != null) {
            String json = buildQuestSyncJson(first.level().getServer());

            for (ServerPlayer player : players) {
               if (player != null) {
                  sendQuestJsonChunked(player, json);
               }
            }

            if (startedAt != 0L) {
               BoundlessDebug.rateLimited(
                  "quest-data-sync",
                  2000L,
                  "players={}, questBytes={}, chunksPerPlayer={}, elapsed={}ms",
                  players.size(),
                  json.getBytes(StandardCharsets.UTF_8).length,
                  Math.max(1, (json.getBytes(StandardCharsets.UTF_8).length + 60000 - 1) / 60000),
                  (System.nanoTime() - startedAt) / 1000000L
               );
            }
         }
      }
   }

   private static String buildQuestSyncJson(MinecraftServer server) {
      Collection<QuestData.Quest> quests = QuestData.allServer(server);
      List<QuestData.Category> categories = QuestData.categoriesOrderedServer(server);
      List<QuestData.SubCategory> subCats = QuestData.subCategoriesAllOrderedServer(server);
      JsonObject root = new JsonObject();
      JsonArray cats = new JsonArray();

      for (QuestData.Category c : categories) {
         JsonObject o = new JsonObject();
         o.addProperty("id", c.id);
         o.addProperty("icon", c.icon);
         o.addProperty("name", c.name);
         o.addProperty("order", c.order);
         o.addProperty("excludeFromAll", c.excludeFromAll);
         o.addProperty("dependency", c.dependency);
         o.addProperty("autoComplete", c.autoComplete);
         o.addProperty("treeLayout", c.treeLayout);
         o.addProperty("background", c.background);
         o.addProperty("backgroundTileScale", c.backgroundTileScale);
         o.addProperty("backgroundDarkening", c.backgroundDarkening);
         o.addProperty("backgroundDarkeningOpacity", c.backgroundDarkeningOpacity);
         JsonArray stickers = new JsonArray();

         for (QuestData.Sticker sticker : c.stickers) {
            JsonObject stickerJson = new JsonObject();
            stickerJson.addProperty("type", sticker.type());
            stickerJson.addProperty("value", sticker.value());
            stickerJson.addProperty("x", sticker.x());
            stickerJson.addProperty("y", sticker.y());
            stickerJson.addProperty("scale", sticker.scale());
            stickers.add(stickerJson);
         }

         o.add("stickers", stickers);
         cats.add(o);
      }

      root.add("categories", cats);
      JsonArray scs = new JsonArray();

      for (QuestData.SubCategory sc : subCats) {
         JsonObject o = new JsonObject();
         o.addProperty("id", sc.id);
         o.addProperty("category", sc.category);
         o.addProperty("icon", sc.icon);
         o.addProperty("name", sc.name);
         o.addProperty("order", sc.order);
         o.addProperty("defaultOpen", sc.defaultOpen);
         if (sc.sourcePath != null && !sc.sourcePath.isBlank()) {
            o.addProperty("sourcePath", sc.sourcePath);
         }

         JsonArray qids = new JsonArray();

         for (String qid : sc.quests) {
            qids.add(qid);
         }

         o.add("quests", qids);
         scs.add(o);
      }

      root.add("subCategories", scs);
      JsonArray qs = new JsonArray();

      for (QuestData.Quest q : quests) {
         JsonObject o = new JsonObject();
         o.addProperty("id", q.id);
         o.addProperty("name", q.name);
         o.addProperty("icon", q.icon);
         o.addProperty("description", q.description);
         JsonObject translations = new JsonObject();
         LinkedHashSet<String> translationLocales = new LinkedHashSet<>(q.nameTranslations.keySet());
         translationLocales.addAll(q.descriptionTranslations.keySet());

         for (String locale : translationLocales) {
            JsonObject translation = new JsonObject();
            String translatedName = q.nameTranslations.get(locale);
            String translatedDescription = q.descriptionTranslations.get(locale);
            if (translatedName != null && !translatedName.isBlank()) {
               translation.addProperty("name", translatedName);
            }

            if (translatedDescription != null && !translatedDescription.isBlank()) {
               translation.addProperty("description", translatedDescription);
            }

            if (!translation.isEmpty()) {
               translations.add(locale, translation);
            }
         }

         if (!translations.isEmpty()) {
            o.add("translations", translations);
         }

         if (q.media != null && !q.media.isBlank()) {
            o.addProperty("media", q.media);
         }

         JsonArray deps = new JsonArray();

         for (String d : q.dependencies) {
            deps.add(d);
         }

         o.add("dependencies", deps);
         JsonArray incompatibleDeps = new JsonArray();

         for (String d : q.incompatibleDependencies) {
            incompatibleDeps.add(d);
         }

         o.add("incompatibleDependencies", incompatibleDeps);
         o.addProperty("optional", q.optional);
         o.addProperty("repeatable", q.repeatable);
         o.addProperty("hiddenUnderDependency", q.hiddenUnderDependency);
         o.addProperty("lockAfterDependency", q.lockAfterDependency);
         if (q.rewards != null) {
            JsonObject ro = new JsonObject();
            JsonArray items = new JsonArray();

            for (QuestData.RewardEntry r : q.rewards.items) {
               JsonObject io = new JsonObject();
               io.addProperty("item", r.item);
               if (r.acceptedItemsOrLegacy().size() > 1) {
                  JsonArray acceptedItems = new JsonArray();

                  for (String acceptedId : r.acceptedItemsOrLegacy()) {
                     acceptedItems.add(acceptedId);
                  }

                  io.add("acceptedItems", acceptedItems);
               }

               io.addProperty("count", r.count);
               items.add(io);
            }

            ro.add("items", items);
            JsonArray cmds = new JsonArray();

            for (QuestData.CommandReward cr : q.rewards.commands) {
               JsonObject co = new JsonObject();
               co.addProperty("command", cr.command);
               co.addProperty("icon", cr.icon);
               co.addProperty("title", cr.title);
               cmds.add(co);
            }

            ro.add("commands", cmds);
            JsonArray fns = new JsonArray();

            for (QuestData.FunctionReward fr : q.rewards.functions) {
               JsonObject fo = new JsonObject();
               fo.addProperty("function", fr.function);
               fo.addProperty("icon", fr.icon);
               fo.addProperty("title", fr.title);
               fns.add(fo);
            }

            ro.add("functions", fns);
            JsonArray lootTables = new JsonArray();

            for (QuestData.LootTableReward lr : q.rewards.lootTables) {
               JsonObject lo = new JsonObject();
               lo.addProperty("lootTable", lr.lootTable);
               lo.addProperty("icon", lr.icon);
               lo.addProperty("title", lr.title);
               lootTables.add(lo);
            }

            ro.add("lootTables", lootTables);
            JsonArray advancements = new JsonArray();

            for (QuestData.AdvancementReward ar : q.rewards.advancements) {
               JsonObject ao = new JsonObject();
               ao.addProperty("advancement", ar.advancement);
               advancements.add(ao);
            }

            ro.add("advancements", advancements);
            JsonArray toasts = new JsonArray();

            for (QuestData.ToastReward tr : q.rewards.toasts) {
               JsonObject to = new JsonObject();
               to.addProperty("title", tr.title);
               to.addProperty("description", tr.description);
               to.addProperty("icon", tr.icon);
               toasts.add(to);
            }

            ro.add("toasts", toasts);
            ro.addProperty("expType", q.rewards.expType);
            ro.addProperty("expAmount", q.rewards.expAmount);
            o.add("rewards", ro);
         }

         o.addProperty("type", q.type);
         if (q.completion != null) {
            JsonObject co = new JsonObject();
            JsonArray targets = new JsonArray();

            for (QuestData.Target t : q.completion.targets) {
               JsonObject to = new JsonObject();
               to.addProperty("kind", t.kind);
               to.addProperty("id", t.id);
               if (!t.isItem() && !t.isSubmit()) {
                  if (t.isEntity()) {
                     JsonArray acceptedMobs = new JsonArray();

                     for (String acceptedId : t.acceptedIdsOrLegacy()) {
                        acceptedMobs.add(acceptedId);
                     }

                     to.add("acceptedMobs", acceptedMobs);
                  }
               } else {
                  JsonArray acceptedItems = new JsonArray();

                  for (String acceptedId : t.acceptedIdsOrLegacy()) {
                     acceptedItems.add(acceptedId);
                  }

                  to.add("acceptedItems", acceptedItems);
               }

               to.addProperty("count", t.count);
               if (t.hint != null && !t.hint.isBlank()) {
                  to.addProperty("hint", t.hint);
               }

               targets.add(to);
            }

            co.add("targets", targets);
            o.add("completion", co);
         }

         o.addProperty("category", q.category);
         if (q.subCategory != null && !q.subCategory.isBlank()) {
            o.addProperty("subCategory", q.subCategory);
         }

         if (q.sourcePath != null && !q.sourcePath.isBlank()) {
            o.addProperty("sourcePath", q.sourcePath);
         }

         if (q.treeX != -1) {
            o.addProperty("treeX", q.treeX);
         }

         if (q.treeY != -1) {
            o.addProperty("treeY", q.treeY);
         }

         o.addProperty("treeBackground", q.treeBackground);
         o.addProperty("treeOrigin", q.treeOrigin);
         qs.add(o);
      }

      root.add("quests", qs);
      return GSON.toJson(root);
   }

   private static void sendQuestJsonChunked(ServerPlayer p, String json) {
      if (json == null) {
         json = "";
      }

      byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
      int syncId = SYNC_ID_GEN.incrementAndGet();
      int total = (bytes.length + 60000 - 1) / 60000;
      if (total <= 0) {
         total = 1;
      }

      for (int i = 0; i < total; i++) {
         int start = i * 60000;
         int end = Math.min(bytes.length, start + 60000);
         byte[] part = start >= end ? new byte[0] : Arrays.copyOfRange(bytes, start, end);
         PacketDistributor.sendToPlayer(p, new BoundlessNetwork.SyncQuestsChunk(syncId, total, i, part), new CustomPacketPayload[0]);
      }

      BoundlessDebug.rateLimited(
         "quest-chunks:" + p.getUUID(), 2000L, "player={}, syncId={}, bytes={}, chunks={}", p.getGameProfile().name(), syncId, bytes.length, total
      );
   }

   public static void sendStatus(ServerPlayer p, String questId, String status) {
      PacketDistributor.sendToPlayer(p, new BoundlessNetwork.SyncStatus(questId, status), new CustomPacketPayload[0]);
   }

   public static void sendToast(ServerPlayer p, String questId) {
      PacketDistributor.sendToPlayer(p, new BoundlessNetwork.Toast(questId), new CustomPacketPayload[0]);
   }

   public static void sendRewardToast(ServerPlayer p, String title, String description, String icon) {
      PacketDistributor.sendToPlayer(p, new BoundlessNetwork.RewardToast(title, description, icon), new CustomPacketPayload[0]);
   }

   public static void sendOpenQuestBook(ServerPlayer p) {
      PacketDistributor.sendToPlayer(p, new BoundlessNetwork.OpenQuestBook(), new CustomPacketPayload[0]);
   }

   public static void sendToastLocal(String questId) {
      QuestData.byId(questId).ifPresent(q -> QuestUnlockedToast.show(q.name, q.iconItem().orElse(null)));
   }

   private static void handleRedeem(BoundlessNetwork.Redeem p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = (ServerPlayer)ctx.player();
         QuestData.byIdServer(sp.level().getServer(), p.questId()).ifPresent(q -> {
            if (QuestTracker.canAcknowledge(q, sp)) {
               if (QuestTracker.acknowledgeCheckObjectives(q, sp)) {
                  sendObjectiveProgress(sp);
                  if (QuestTracker.updateProgressAndCheckReady(q, sp)) {
                     claimQuest(sp, q);
                  }
               }
            } else if (QuestTracker.updateProgressAndCheckReady(q, sp)) {
               claimQuest(sp, q);
            }
         });
      });
   }

   private static void handleReject(BoundlessNetwork.Reject p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = (ServerPlayer)ctx.player();
         if (Config.enableQuestRejecting()) {
            QuestData.byIdServer(sp.level().getServer(), p.questId()).ifPresent(q -> {
               if (QuestTracker.serverReject(q, sp)) {
                  QuestTracker.setServerStatus(sp, q.id, QuestTracker.Status.REJECTED);
                  sendStatus(sp, q.id, QuestTracker.Status.REJECTED.name());
               }
            });
         }
      });
   }

   private static void handleCreateScroll(BoundlessNetwork.CreateScroll p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = (ServerPlayer)ctx.player();
         if (Config.enableQuestScrolls()) {
            QuestData.byIdServer(sp.level().getServer(), p.questId()).ifPresent(q -> {
               if (QuestTracker.canCreateScroll(q, sp)) {
                  QuestProgressState.get(sp.level()).setScrollCreated(sp.getUUID(), q.id, true);
                  ItemStack stack = ModItems.createQuestScroll(q.id);
                  if (!sp.getInventory().add(stack) && !stack.isEmpty()) {
                     sp.drop(stack, false, Prediction.SERVER_ONLY);
                  }

                  sendProgressMeta(sp, q.id);
               }
            });
         }
      });
   }

   private static void handleUndoReject(BoundlessNetwork.UndoReject p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = (ServerPlayer)ctx.player();
         QuestData.byIdServer(sp.level().getServer(), p.questId()).ifPresent(q -> {
            if (QuestTracker.serverUndoReject(q, sp)) {
               sendStatus(sp, q.id, QuestTracker.Status.INCOMPLETE.name());
            }
         });
      });
   }

   private static void handleRestartRepeatable(BoundlessNetwork.RestartRepeatable p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = (ServerPlayer)ctx.player();
         QuestData.byIdServer(sp.level().getServer(), p.questId()).ifPresent(q -> {
            if (QuestTracker.restartRepeatable(q, sp)) {
               sendStatus(sp, q.id, QuestTracker.Status.INCOMPLETE.name());
            }
         });
      });
   }

   private static void handleUpdateFieldInput(BoundlessNetwork.UpdateFieldInput p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = (ServerPlayer)ctx.player();
         if (sp != null && p.questId() != null && !p.questId().isBlank() && p.targetId() != null && !p.targetId().isBlank()) {
            QuestData.Quest quest = QuestData.byIdServer(sp.level().getServer(), p.questId()).orElse(null);
            if (quest != null && quest.completion != null && quest.completion.targets != null) {
               boolean validFieldTarget = false;

               for (QuestData.Target t : quest.completion.targets) {
                  if (t != null && t.isFieldInput() && p.targetId().equals(t.id)) {
                     validFieldTarget = true;
                     break;
                  }
               }

               if (validFieldTarget) {
                  String key = p.questId() + ":field:" + p.targetId();
                  QuestTracker.setFieldInputProgress(sp, key, p.value());
                  QuestTracker.markServerStateDirty(sp);
                  QuestTracker.serverTickPlayer(sp);
                  sendObjectiveProgress(sp);
               }
            }
         }
      });
   }

   private static void handleSetQuestPackEnabled(BoundlessNetwork.SetQuestPackEnabled p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = operator(ctx);
         if (sp != null) {
            if (p.builtin()) {
               Config.ENABLE_BUILTIN_QUEST_PACK.set(p.enabled());
               Config.saveLater();
            } else {
               String id = p.id() == null ? "" : p.id().trim();
               if (id.isBlank()) {
                  return;
               }

               if (id.contains("/") || id.contains("\\")) {
                  return;
               }

               Path packRoot = INSTANCE_QUEST_PACKS_ROOT.resolve(id).normalize();
               if (!packRoot.startsWith(INSTANCE_QUEST_PACKS_ROOT) || !Files.isDirectory(packRoot)) {
                  return;
               }

               Config.setQuestPackApplied(id, p.enabled());
            }

            reloadAndSyncAll(sp.level().getServer());
         }
      });
   }

   private static void handleUpdateServerConfig(BoundlessNetwork.UpdateServerConfig p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = operator(ctx);
         if (sp != null) {
            Config.DISABLE_CATEGORIES.set(p.disableCategories());
            Config.CUSTOM_BACKGROUNDS.set(p.customBackgrounds());
            Config.DISABLE_QUEST_PINNING.set(p.disableQuestPinning());
            Config.AUTO_CLAIM_QUEST_REWARDS.set(p.autoClaimQuestRewards());
            Config.ENABLE_QUEST_REJECTING.set(p.enableQuestRejecting());
            Config.ENABLE_QUEST_SCROLLS.set(p.enableQuestScrolls());
            Config.QUICK_EDIT.set(p.quickEdit());
            Config.DISABLE_QUEST_BOOK.set(p.disableQuestBook());
            Config.SPAWN_WITH_QUEST_BOOK.set(p.spawnWithQuestBook());
            Config.saveLater();

            for (ServerPlayer player : sp.level().getServer().getPlayerList().getPlayers()) {
               sendConfig(player);
            }
         }
      });
   }

   private static void handleUploadQuestPackChunk(BoundlessNetwork.UploadQuestPackChunk p, IPayloadContext ctx) {
      ctx.enqueueWork(
         () -> {
            ServerPlayer sp = operator(ctx);
            if (sp != null) {
               String id = normalizeQuestPackFolderName(p.id());
               if (!id.isBlank()) {
                  pruneUploadSessions();
                  if (p.totalParts() > 0 && p.totalParts() <= 1119) {
                     if (p.index() >= 0 && p.index() < p.totalParts()) {
                        if (p.part() != null && p.part().length <= 60000) {
                           String key = sp.getUUID() + ":" + id + ":" + p.uploadId();
                           long playerSessions = QUESTPACK_UPLOADS.keySet().stream().filter(value -> value.startsWith(sp.getUUID() + ":")).count();
                           if (QUESTPACK_UPLOADS.containsKey(key) || playerSessions < 8L) {
                              BoundlessNetwork.QuestPackUploadSession session = QUESTPACK_UPLOADS.compute(
                                 key,
                                 (ignored, existing) -> (BoundlessNetwork.QuestPackUploadSession)(existing != null && existing.totalParts == p.totalParts()
                                    ? existing
                                    : new BoundlessNetwork.QuestPackUploadSession(id, p.enabled(), p.totalParts()))
                              );
                              if (session != null) {
                                 if (session.parts[p.index()] == null) {
                                    if (!session.accept(p.index(), p.part())) {
                                       QUESTPACK_UPLOADS.remove(key);
                                       BoundlessDebug.warnRateLimited(
                                          "questpack-upload-limit:" + sp.getUUID(),
                                          5000L,
                                          "rejected oversized questpack upload from {}",
                                          sp.getGameProfile().name()
                                       );
                                       return;
                                    }

                                    session.received++;
                                 }

                                 if (session.received >= session.totalParts) {
                                    QUESTPACK_UPLOADS.remove(key);
                                    byte[] zipBytes = session.join();

                                    try {
                                       synchronized (QUESTPACK_UPLOAD_LOCKS.computeIfAbsent(id, ignored -> new Object())) {
                                          writeUploadedQuestPack(id, zipBytes);
                                          Config.setQuestPackApplied(id, session.enabled);
                                          reloadAndSyncAll(sp.level().getServer());
                                       }
                                    } catch (IOException ignored) {
                                       QuestPackStorage.cleanupStagedQuestPacks(INSTANCE_QUEST_PACKS_ROOT);
                                       if (Files.isDirectory(INSTANCE_QUEST_PACKS_ROOT.resolve(id))) {
                                          Config.setQuestPackApplied(id, session.enabled);
                                          reloadAndSyncAll(sp.level().getServer());
                                       }
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      );
   }

   private static void handleDeleteQuestPack(BoundlessNetwork.DeleteQuestPack p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = operator(ctx);
         if (sp != null) {
            String id = normalizeQuestPackFolderName(p.id());
            if (!id.isBlank() && !"boundless".equalsIgnoreCase(id)) {
               MinecraftServer server = sp.level().getServer();
               CompletableFuture.runAsync(() -> {
                  try {
                     deleteDirectoryIfExists(INSTANCE_QUEST_PACKS_ROOT.resolve(id).normalize());
                     QuestPackStorage.deleteQuestPackBackups(id);
                  } catch (IOException e) {
                     throw new CompletionException(e);
                  }
               }, QuestPackTransfer.IO_EXECUTOR).whenComplete((ignored, failure) -> server.execute(() -> {
                  if (failure != null) {
                     BoundlessDebug.warnRateLimited("questpack-delete:" + id, 5000L, "could not delete questpack {}", id, failure);
                  } else {
                     Config.setQuestPackApplied(id, false);
                     reloadAndSyncAll(server);
                  }
               }));
            }
         }
      });
   }

   private static ServerPlayer operator(IPayloadContext ctx) {
      if (ctx.player() instanceof ServerPlayer player) {
         return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) ? player : null;
      } else {
         return null;
      }
   }

   private static void handleReportObserve(BoundlessNetwork.ReportObserve p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         ServerPlayer sp = (ServerPlayer)ctx.player();
         if (sp != null && p.questId() != null && !p.questId().isBlank() && p.targetId() != null && !p.targetId().isBlank()) {
            QuestData.byIdServer(sp.level().getServer(), p.questId()).ifPresent(q -> {
               if (q.completion != null && q.completion.targets != null) {
                  for (QuestData.Target target : q.completion.targets) {
                     if (target != null && target.isObserve() && p.targetId().equals(target.id)) {
                        String key = QuestTracker.flagProgressKey(q, target);
                        if (QuestTracker.markFlagProgress(sp, key)) {
                           BoundlessDebug.rateLimited("observe-report", 2000L, "player={}, quest={}, target={}", sp.getGameProfile().name(), q.id, target.id);
                           QuestTracker.markServerStateDirty(sp);
                           sendObjectiveProgress(sp);
                           QuestTracker.serverTickPlayer(sp);
                        }
                        break;
                     }
                  }
               }
            });
         }
      });
   }

   public static void reloadAndSyncAll(MinecraftServer server) {
      if (server != null) {
         reloadAndSync(server, server.getPlayerList().getPlayers());
      }
   }

   public static void reloadAndSync(MinecraftServer server, List<ServerPlayer> players) {
      if (server != null && players != null && !players.isEmpty()) {
         QuestData.loadServer(server, true);

         for (ServerPlayer player : players) {
            if (player != null) {
               QuestTracker.clearServerRuntimeState(player);
               QuestTracker.markServerStateDirty(player);
               QuestTracker.serverTickPlayer(player);
               clearObjectiveProgressCache(player);
               PacketDistributor.sendToPlayer(player, new BoundlessNetwork.SyncClear(), new CustomPacketPayload[0]);
               sendConfig(player);
            }
         }

         sendQuestData(players);

         for (ServerPlayer player : players) {
            syncPlayerProgress(player);
         }
      }
   }

   private static String normalizeQuestPackFolderName(String raw) {
      String id = raw == null ? "" : raw.trim();
      if (id.isBlank()) {
         return "";
      } else if (".".equals(id) || "..".equals(id)) {
         return "";
      } else if (!id.contains("/") && !id.contains("\\") && !id.matches(".*[<>:\"|?*].*")) {
         String lower = id.toLowerCase(Locale.ROOT);
         return !id.startsWith(".") && !lower.endsWith(".upload") && !lower.endsWith(".tmp") && !lower.endsWith(".temp") ? id : "";
      } else {
         return "";
      }
   }

   private static void writeUploadedQuestPack(String id, byte[] zipBytes) throws IOException {
      Files.createDirectories(INSTANCE_QUEST_PACKS_ROOT);
      QuestPackStorage.cleanupStagedQuestPacks(INSTANCE_QUEST_PACKS_ROOT);
      Path targetRoot = INSTANCE_QUEST_PACKS_ROOT.resolve(id).normalize();
      if (!targetRoot.startsWith(INSTANCE_QUEST_PACKS_ROOT)) {
         throw new IOException("Invalid questpack path");
      }

      if (targetRoot.equals(INSTANCE_QUEST_PACKS_ROOT)) {
         throw new IOException("Invalid questpack path");
      }

      Path tempRoot = INSTANCE_QUEST_PACKS_ROOT.resolve("." + id + ".uploading").normalize();
      deleteDirectoryIfExists(tempRoot);
      Files.createDirectories(tempRoot);

      try {
         byte[] safeBytes = zipBytes == null ? new byte[0] : zipBytes;
         if (safeBytes.length > 67108864) {
            throw new IOException("Questpack upload is too large");
         }

         QuestPackTransfer.extractZip(new ByteArrayInputStream(safeBytes), tempRoot);
         QuestPackStorage.replaceDirectoryWithArchive(targetRoot, tempRoot, id, "uploaded");
      } finally {
         deleteDirectoryIfExists(tempRoot);
      }
   }

   private static void pruneUploadSessions() {
      long cutoff = System.currentTimeMillis() - 60000L;
      QUESTPACK_UPLOADS.entrySet().removeIf(entry -> entry.getValue() == null || entry.getValue().lastUpdatedMs < cutoff);
   }

   private static void deleteDirectoryIfExists(Path root) throws IOException {
      if (root != null && Files.exists(root)) {
         Path normalized = root.normalize();
         if (!normalized.startsWith(INSTANCE_QUEST_PACKS_ROOT)) {
            throw new IOException("Invalid questpack path");
         }

         if (normalized.equals(INSTANCE_QUEST_PACKS_ROOT)) {
            throw new IOException("Invalid questpack path");
         }

         try (Stream<Path> walk = Files.walk(normalized)) {
            List<Path> paths = new ArrayList<>();

            for (Path path : (Iterable<Path>) walk::iterator) {
               paths.add(path);
            }

            paths.sort((a, b) -> b.getNameCount() - a.getNameCount());

            for (Path path : paths) {
               Files.deleteIfExists(path);
            }
         }
      }
   }

   private static void handleSyncStatus(BoundlessNetwork.SyncStatus p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> QuestTracker.clientSetStatus(p.questId(), QuestTracker.decodeStatus(p.status())));
   }

   private static void handleSyncStatuses(BoundlessNetwork.SyncStatuses p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         for (BoundlessNetwork.StatusEntry e : p.entries()) {
            QuestTracker.clientSetStatus(e.questId(), QuestTracker.decodeStatus(e.status()));
         }
      });
   }

   private static void handleSyncProgressMeta(BoundlessNetwork.SyncProgressMeta p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         for (BoundlessNetwork.ProgressMetaEntry e : p.entries()) {
            QuestTracker.clientSetClaimCount(e.questId(), e.claimCount());
            QuestTracker.clientSetScrollRedeemed(e.questId(), e.scrollRedeemed());
            QuestTracker.clientSetScrollCreated(e.questId(), e.scrollCreated());
         }
      });
   }

   private static void handleSyncObjectiveProgress(BoundlessNetwork.SyncObjectiveProgress p, IPayloadContext ctx) {
      ctx.enqueueWork(
         () -> {
            BoundlessDebug.rateLimited(
               "client-objective-apply", 2000L, "itemEntries={}, flagEntries={}, inputEntries={}", p.items().size(), p.flags().size(), p.inputs().size()
            );

            for (BoundlessNetwork.ObjectiveItemEntry entry : p.items()) {
               QuestTracker.clientSetItemProgress(entry.key(), entry.count());
            }

            for (BoundlessNetwork.ObjectiveFlagEntry entry : p.flags()) {
               QuestTracker.clientSetFlagProgress(entry.key(), entry.done());
            }

            for (BoundlessNetwork.ObjectiveInputEntry entry : p.inputs()) {
               QuestTracker.clientSetInputProgress(entry.key(), entry.value());
            }
         }
      );
   }

   private static void handleSyncKills(BoundlessNetwork.SyncKills p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         for (BoundlessNetwork.KillEntry e : p.entries()) {
            QuestTracker.clientSetKill(e.entityId(), e.count());
         }
      });
   }

   private static void handleSyncClear(BoundlessNetwork.SyncClear p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         QuestTracker.clientClearAll();
         QuestData.clearClientNetworkData();
         BoundlessNetwork.ClientQuestSync.clear();
      });
   }

   private static void handleToast(BoundlessNetwork.Toast p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> QuestData.byId(p.questId()).ifPresent(q -> QuestUnlockedToast.show(q.name, q.iconItem().orElse(null))));
   }

   private static void handleRewardToast(BoundlessNetwork.RewardToast p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> QuestUnlockedToast.showCustom(p.title(), p.description(), p.icon()));
   }

   private static void handleOpenQuestBook(BoundlessNetwork.OpenQuestBook p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         if (ctx.player().level().isClientSide() && !Config.disableQuestBook()) {
            BoundlessNetwork.ClientOnly.openQuestBook();
         }
      });
   }

   private static void handleSyncConfig(BoundlessNetwork.SyncConfig p, IPayloadContext ctx) {
      ctx.enqueueWork(
         () -> {
            Config.applySyncedFromServer(
               p.disabledCategories(),
               p.appliedQuestPacks(),
               p.disabledQuestPacks(),
               p.pinnedQuestHudPosition(),
               p.hideQuestBookInInventory(),
               p.questBookInventoryButtonPosition(),
               p.centerInventoryWithQuestPanel(),
               p.hideCategoryHeader(),
               p.filterDisplayMode(),
               p.disableCategories(),
               p.enableBuiltinQuestPack(),
               p.hideQuestWidgetIcons(),
               p.questTextScale(),
               p.questIconScale(),
               p.enableQuestSearchBox(),
               p.customBackgrounds(),
               p.enableDescriptionColors(),
               p.questWidgetTextColor(),
               p.descriptionTextColor(),
               p.enableDescriptionReadMore(),
               p.enableDescriptionTextWrapping(),
               p.descriptionTextAlignment(),
               p.enableQuestToasts(),
               p.disableQuestPinning(),
               p.autoClaimQuestRewards(),
               p.enableQuestRejecting(),
               p.enableQuestScrolls(),
               p.quickEdit(),
               p.disableQuestBook(),
               p.spawnWithQuestBook()
            );
            BoundlessNetwork.ClientOnly.applyConfigChanges();
         }
      );
   }

   private static void handleSyncQuestsChunk(BoundlessNetwork.SyncQuestsChunk p, IPayloadContext ctx) {
      ctx.enqueueWork(() -> BoundlessNetwork.ClientQuestSync.accept(p));
   }

   private static boolean questHasSubmit(QuestData.Quest q) {
      if (q != null && q.completion != null) {
         if (!"submission".equalsIgnoreCase(q.type) && !"submit".equalsIgnoreCase(q.type)) {
            for (QuestData.Target t : q.completion.targets) {
               if (isSubmitTarget(q, t)) {
                  return true;
               }
            }

            return false;
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   private static boolean isSubmitTarget(QuestData.Quest q, QuestData.Target t) {
      return t == null
         ? false
         : "submit".equalsIgnoreCase(t.kind)
            || "xp".equalsIgnoreCase(t.kind)
            || ("submission".equalsIgnoreCase(q.type) || "submit".equalsIgnoreCase(q.type)) && t.isItem();
   }

   public static boolean claimQuest(ServerPlayer sp, QuestData.Quest q) {
      if (sp != null && q != null) {
         String lockKey = sp.getUUID() + ":" + q.id;
         if (!REDEEM_IN_FLIGHT.add(lockKey)) {
            return false;
         }

         try {
            QuestTracker.Status status = QuestTracker.getStatus(q, sp);
            if (status == QuestTracker.Status.REDEEMED || status == QuestTracker.Status.REJECTED) {
               return false;
            }

            if (!QuestTracker.updateProgressAndCheckReady(q, sp)) {
               return false;
            }

            if (questHasSubmit(q) && !consumeSubmitTargets(sp, q)) {
               return false;
            }

            boolean ok;
            try {
               ok = QuestTracker.serverRedeem(q, sp);
            } catch (Throwable ignored) {
               ok = false;
            }

            if (!ok) {
               return false;
            }

            sendStatus(sp, q.id, QuestTracker.Status.REDEEMED.name());
            sendProgressMeta(sp, q.id);
            return true;
         } finally {
            REDEEM_IN_FLIGHT.remove(lockKey);
         }
      } else {
         return false;
      }
   }

   private static boolean consumeSubmitTargets(ServerPlayer sp, QuestData.Quest q) {
      if (sp != null && q != null && q.completion != null) {
         Inventory inv = sp.getInventory();
         int size = inv.getContainerSize();
         ItemStack[] sim = new ItemStack[size];

         for (int i = 0; i < size; i++) {
            sim[i] = inv.getItem(i).copy();
         }

         Provider registries = sp.registryAccess();
         QuestTracker.ExperienceSnapshot simulatedXp = new QuestTracker.ExperienceSnapshot(sp.experienceLevel, sp.experienceProgress);
         boolean hasXpSubmitTarget = false;

         for (QuestData.Target t : q.completion.targets) {
            if (t != null) {
               boolean submitTarget = isSubmitTarget(q, t);
               if (submitTarget) {
                  if (t.isXp()) {
                     hasXpSubmitTarget = true;
                     simulatedXp = QuestTracker.consumeExperience(simulatedXp, t.id, t.count);
                     if (simulatedXp == null) {
                        return false;
                     }
                  } else {
                     int need = Math.max(1, t.count);
                     if (!canAndTakeAcceptedItems(sim, t.acceptedIdsOrLegacy(), need, registries)) {
                        return false;
                     }
                  }
               }
            }
         }

         for (QuestData.Target t : q.completion.targets) {
            if (t != null) {
               boolean submitTarget = isSubmitTarget(q, t);
               if (submitTarget && !t.isXp()) {
                  int need = Math.max(1, t.count);
                  if (!takeAcceptedItems(inv, t.acceptedIdsOrLegacy(), need, registries)) {
                     return false;
                  }
               }
            }
         }

         if (hasXpSubmitTarget) {
            QuestTracker.setExperienceSnapshot(sp, simulatedXp);
         }

         inv.setChanged();
         sp.containerMenu.broadcastChanges();
         return true;
      } else {
         return false;
      }
   }

   private static boolean canAndTakeAcceptedItems(ItemStack[] stacks, List<String> acceptedIds, int toTake, Provider registries) {
      int remaining = Math.max(0, toTake);
      if (remaining <= 0) {
         return true;
      }

      for (String raw : acceptedIds == null ? List.<String>of() : acceptedIds) {
         if (remaining <= 0) {
            break;
         }

         QuestItemSpec spec = QuestItemSpec.parse(raw);
         if (!spec.id.isBlank()) {
            int available = acceptedItemCount(stacks, spec, registries);
            if (available > 0) {
               int consume = Math.min(remaining, available);
               if (!takeAcceptedItem(stacks, spec, consume, registries)) {
                  return false;
               }

               remaining -= consume;
            }
         }
      }

      return remaining <= 0;
   }

   private static boolean takeAcceptedItems(Inventory inventory, List<String> acceptedIds, int toTake, Provider registries) {
      int remaining = Math.max(0, toTake);
      if (remaining <= 0) {
         return true;
      }

      for (String raw : acceptedIds == null ? List.<String>of() : acceptedIds) {
         if (remaining <= 0) {
            break;
         }

         QuestItemSpec spec = QuestItemSpec.parse(raw);
         if (!spec.id.isBlank()) {
            int available = acceptedItemCount(inventory, spec, registries);
            if (available > 0) {
               int consume = Math.min(remaining, available);
               if (!takeAcceptedItem(inventory, spec, consume, registries)) {
                  return false;
               }

               remaining -= consume;
            }
         }
      }

      return remaining <= 0;
   }

   private static int acceptedItemCount(ItemStack[] stacks, QuestItemSpec spec, Provider registries) {
      if (stacks == null || spec == null || spec.id.isBlank()) {
         return 0;
      }

      if (spec.tag) {
         Identifier tagRl;
         try {
            tagRl = Identifier.parse(spec.id);
         } catch (Exception ignored) {
            return 0;
         }

         return countTag(stacks, TagKey.create(Registries.ITEM, tagRl), spec, registries);
      } else {
         Item item = spec.item();
         return item == null ? 0 : countItem(stacks, item, spec, registries);
      }
   }

   private static int acceptedItemCount(Inventory inventory, QuestItemSpec spec, Provider registries) {
      if (inventory == null || spec == null || spec.id.isBlank()) {
         return 0;
      }

      if (spec.tag) {
         Identifier tagRl;
         try {
            tagRl = Identifier.parse(spec.id);
         } catch (Exception ignored) {
            return 0;
         }

         return countTag(inventory, TagKey.create(Registries.ITEM, tagRl), spec, registries);
      } else {
         Item item = spec.item();
         return item == null ? 0 : countItem(inventory, item, spec, registries);
      }
   }

   private static boolean takeAcceptedItem(ItemStack[] stacks, QuestItemSpec spec, int toTake, Provider registries) {
      if (spec.tag) {
         Identifier tagRl;
         try {
            tagRl = Identifier.parse(spec.id);
         } catch (Exception ignored) {
            return false;
         }

         return takeTag(stacks, TagKey.create(Registries.ITEM, tagRl), spec, toTake, registries);
      } else {
         Item item = spec.item();
         return item != null && takeItem(stacks, item, spec, toTake, registries);
      }
   }

   private static boolean takeAcceptedItem(Inventory inventory, QuestItemSpec spec, int toTake, Provider registries) {
      if (spec.tag) {
         Identifier tagRl;
         try {
            tagRl = Identifier.parse(spec.id);
         } catch (Exception ignored) {
            return false;
         }

         return takeTag(inventory, TagKey.create(Registries.ITEM, tagRl), spec, toTake, registries);
      } else {
         Item item = spec.item();
         return item != null && takeItem(inventory, item, spec, toTake, registries);
      }
   }

   private static int countItem(ItemStack[] stacks, Item item, QuestItemSpec spec, Provider registries) {
      int have = 0;

      for (ItemStack stack : stacks) {
         if (stack != null && !stack.isEmpty() && stack.is(item) && (spec == null || spec.matches(stack, registries))) {
            have += stack.getCount();
         }
      }

      return have;
   }

   private static int countTag(ItemStack[] stacks, TagKey<Item> tag, QuestItemSpec spec, Provider registries) {
      int have = 0;

      for (ItemStack stack : stacks) {
         if (stack != null && !stack.isEmpty() && stack.is(tag) && (spec == null || spec.matches(stack, registries))) {
            have += stack.getCount();
         }
      }

      return have;
   }

   private static int countItem(Inventory inventory, Item item, QuestItemSpec spec, Provider registries) {
      int have = 0;
      int size = inventory.getContainerSize();

      for (int i = 0; i < size; i++) {
         ItemStack stack = inventory.getItem(i);
         if (!stack.isEmpty() && stack.is(item) && (spec == null || spec.matches(stack, registries))) {
            have += stack.getCount();
         }
      }

      return have;
   }

   private static int countTag(Inventory inventory, TagKey<Item> tag, QuestItemSpec spec, Provider registries) {
      int have = 0;
      int size = inventory.getContainerSize();

      for (int i = 0; i < size; i++) {
         ItemStack stack = inventory.getItem(i);
         if (!stack.isEmpty() && stack.is(tag) && (spec == null || spec.matches(stack, registries))) {
            have += stack.getCount();
         }
      }

      return have;
   }

   private static boolean canTakeItem(ItemStack[] stacks, Item item, QuestItemSpec spec, int needed, Provider registries) {
      int have = 0;

      for (ItemStack s : stacks) {
         if (s != null && !s.isEmpty() && s.is(item) && (spec == null || spec.matches(s, registries))) {
            have += s.getCount();
            if (have >= needed) {
               return true;
            }
         }
      }

      return have >= needed;
   }

   private static boolean canTakeTag(ItemStack[] stacks, TagKey<Item> tag, QuestItemSpec spec, int needed, Provider registries) {
      int have = 0;

      for (ItemStack s : stacks) {
         if (s != null && !s.isEmpty() && s.is(tag) && (spec == null || spec.matches(s, registries))) {
            have += s.getCount();
            if (have >= needed) {
               return true;
            }
         }
      }

      return have >= needed;
   }

   private static boolean takeItem(ItemStack[] stacks, Item item, QuestItemSpec spec, int toTake, Provider registries) {
      int remaining = toTake;

      for (int i = 0; i < stacks.length && remaining > 0; i++) {
         ItemStack s = stacks[i];
         if (s != null && !s.isEmpty() && s.is(item) && (spec == null || spec.matches(s, registries))) {
            int take = Math.min(remaining, s.getCount());
            s.shrink(take);
            remaining -= take;
            if (s.isEmpty()) {
               stacks[i] = ItemStack.EMPTY;
            }
         }
      }

      return remaining <= 0;
   }

   private static boolean takeTag(ItemStack[] stacks, TagKey<Item> tag, QuestItemSpec spec, int toTake, Provider registries) {
      int remaining = toTake;

      for (int i = 0; i < stacks.length && remaining > 0; i++) {
         ItemStack s = stacks[i];
         if (s != null && !s.isEmpty() && s.is(tag) && (spec == null || spec.matches(s, registries))) {
            int take = Math.min(remaining, s.getCount());
            s.shrink(take);
            remaining -= take;
            if (s.isEmpty()) {
               stacks[i] = ItemStack.EMPTY;
            }
         }
      }

      return remaining <= 0;
   }

   private static boolean takeItem(Inventory inv, Item item, QuestItemSpec spec, int toTake, Provider registries) {
      int remaining = toTake;
      int size = inv.getContainerSize();

      for (int i = 0; i < size && remaining > 0; i++) {
         ItemStack s = inv.getItem(i);
         if (!s.isEmpty() && s.is(item) && (spec == null || spec.matches(s, registries))) {
            int take = Math.min(remaining, s.getCount());
            s.shrink(take);
            remaining -= take;
            if (s.isEmpty()) {
               inv.setItem(i, ItemStack.EMPTY);
            }
         }
      }

      return remaining <= 0;
   }

   private static boolean takeTag(Inventory inv, TagKey<Item> tag, QuestItemSpec spec, int toTake, Provider registries) {
      int remaining = toTake;
      int size = inv.getContainerSize();

      for (int i = 0; i < size && remaining > 0; i++) {
         ItemStack s = inv.getItem(i);
         if (!s.isEmpty() && s.is(tag) && (spec == null || spec.matches(s, registries))) {
            int take = Math.min(remaining, s.getCount());
            s.shrink(take);
            remaining -= take;
            if (s.isEmpty()) {
               inv.setItem(i, ItemStack.EMPTY);
            }
         }
      }

      return remaining <= 0;
   }

   private static final class ClientOnly {
      private static void openQuestBook() {
         Minecraft.getInstance().gui.setScreen(new StandaloneQuestBookScreen());
      }

      private static void applyConfigChanges() {
         QuestPanelClient.applyConfigChanges();
         if (Minecraft.getInstance().gui.screen() instanceof StandaloneQuestBookScreen screen) {
            screen.refreshSyncedData();
         }

         if (Minecraft.getInstance().gui.screen() instanceof QuestEditorScreen screen) {
            screen.refreshSyncedData();
         }
      }
   }

   private static final class ClientQuestSync {
      private static int activeSyncId = -1;
      private static int newestSyncIdSeen = -1;
      private static int expected = -1;
      private static byte[][] parts = null;
      private static int received = 0;
      private static int receivedBytes = 0;
      private static long generation = 0L;

      private static void reset() {
         activeSyncId = -1;
         expected = -1;
         parts = null;
         received = 0;
         receivedBytes = 0;
      }

      private static void clear() {
         reset();
         newestSyncIdSeen = -1;
         generation++;
      }

      private static void accept(BoundlessNetwork.SyncQuestsChunk p) {
         if (p != null) {
            int sid = p.syncId();
            int total = p.totalParts();
            int idx = p.index();
            if (total <= 0 || total > 2237) {
               reset();
            } else if (idx >= 0 && idx < total) {
               if (p.part() == null || p.part().length > 60000) {
                  reset();
               } else if (sid >= newestSyncIdSeen) {
                  if (activeSyncId != sid || expected != total || parts == null) {
                     generation++;
                     activeSyncId = sid;
                     newestSyncIdSeen = sid;
                     expected = total;
                     parts = new byte[total][];
                     received = 0;
                  }

                  if (parts[idx] == null) {
                     if (receivedBytes > 134217728 - p.part().length) {
                        reset();
                        BoundlessDebug.warnRateLimited("client-quest-sync-limit", 5000L, "rejected quest sync larger than {} bytes", 134217728);
                        return;
                     }

                     parts[idx] = p.part();
                     received++;
                     receivedBytes = receivedBytes + p.part().length;
                  }

                  if (received >= expected) {
                     long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
                     int totalLen = 0;

                     for (int i = 0; i < expected; i++) {
                        if (parts[i] == null) {
                           reset();
                           return;
                        }

                        totalLen += parts[i].length;
                     }

                     byte[] all = new byte[totalLen];
                     int off = 0;

                     for (int i = 0; i < expected; i++) {
                        byte[] b = parts[i];
                        System.arraycopy(b, 0, all, off, b.length);
                        off += b.length;
                     }

                     String json = new String(all, StandardCharsets.UTF_8);
                     long parseGeneration = generation;
                     int parsedBytes = totalLen;
                     int parsedChunks = total;
                     reset();
                     CompletableFuture.<QuestData.NetworkSnapshot>supplyAsync(() -> QuestData.parseNetworkJson(json))
                        .whenComplete(
                           (snapshot, failure) -> Minecraft.getInstance()
                              .execute(
                                 () -> {
                                    if (parseGeneration == generation) {
                                       if (failure == null && snapshot != null) {
                                          QuestData.applyNetworkSnapshot(snapshot);
                                          BoundlessNetwork.ClientOnly.applyConfigChanges();
                                          if (startedAt != 0L) {
                                             BoundlessDebug.rateLimited(
                                                "client-quest-sync",
                                                2000L,
                                                "syncId={}, bytes={}, chunks={}, elapsed={}ms",
                                                sid,
                                                parsedBytes,
                                                parsedChunks,
                                                (System.nanoTime() - startedAt) / 1000000L
                                             );
                                          }
                                       } else {
                                          BoundlessDebug.warnRateLimited("client-quest-parse", 5000L, "could not parse synced quest data", failure);
                                       }
                                    }
                                 }
                              )
                        );
                  }
               }
            } else {
               reset();
            }
         }
      }
   }

   public record CreateScroll(String questId) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.CreateScroll> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "create_scroll"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.CreateScroll> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeUtf(p.questId), buf -> new BoundlessNetwork.CreateScroll(buf.readUtf())
      );

      public Type<BoundlessNetwork.CreateScroll> type() {
         return TYPE;
      }
   }

   public record DeleteQuestPack(String id) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.DeleteQuestPack> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "delete_questpack"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.DeleteQuestPack> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeUtf(p.id == null ? "" : p.id), buf -> new BoundlessNetwork.DeleteQuestPack(buf.readUtf())
      );

      public Type<BoundlessNetwork.DeleteQuestPack> type() {
         return TYPE;
      }
   }

   public record KillEntry(String entityId, int count) {
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.KillEntry> CODEC = StreamCodec.of((buf, e) -> {
         buf.writeUtf(e.entityId);
         buf.writeVarInt(e.count);
      }, buf -> new BoundlessNetwork.KillEntry(buf.readUtf(), buf.readVarInt()));
   }

   public record ObjectiveFlagEntry(String key, boolean done) {
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.ObjectiveFlagEntry> CODEC = StreamCodec.of((buf, e) -> {
         buf.writeUtf(e.key);
         buf.writeBoolean(e.done);
      }, buf -> new BoundlessNetwork.ObjectiveFlagEntry(buf.readUtf(), buf.readBoolean()));
   }

   public record ObjectiveInputEntry(String key, String value) {
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.ObjectiveInputEntry> CODEC = StreamCodec.of((buf, e) -> {
         buf.writeUtf(e.key);
         buf.writeUtf(e.value == null ? "" : e.value);
      }, buf -> new BoundlessNetwork.ObjectiveInputEntry(buf.readUtf(), buf.readUtf()));
   }

   public record ObjectiveItemEntry(String key, int count) {
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.ObjectiveItemEntry> CODEC = StreamCodec.of((buf, e) -> {
         buf.writeUtf(e.key);
         buf.writeVarInt(e.count);
      }, buf -> new BoundlessNetwork.ObjectiveItemEntry(buf.readUtf(), buf.readVarInt()));
   }

   private record ObjectiveProgressSnapshot(Map<String, Integer> items, Map<String, Boolean> flags, Map<String, String> inputs) {
      private static BoundlessNetwork.ObjectiveProgressSnapshot empty() {
         return new BoundlessNetwork.ObjectiveProgressSnapshot(Map.of(), Map.of(), Map.of());
      }
   }

   public record OpenQuestBook() implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.OpenQuestBook> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "open_quest_book"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.OpenQuestBook> CODEC = StreamCodec.of(
         (buf, p) -> {}, buf -> new BoundlessNetwork.OpenQuestBook()
      );

      public Type<BoundlessNetwork.OpenQuestBook> type() {
         return TYPE;
      }
   }

   public record ProgressMetaEntry(String questId, int claimCount, boolean scrollRedeemed, boolean scrollCreated) {
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.ProgressMetaEntry> CODEC = StreamCodec.of((buf, e) -> {
         buf.writeUtf(e.questId);
         buf.writeVarInt(e.claimCount);
         buf.writeBoolean(e.scrollRedeemed);
         buf.writeBoolean(e.scrollCreated);
      }, buf -> new BoundlessNetwork.ProgressMetaEntry(buf.readUtf(), buf.readVarInt(), buf.readBoolean(), buf.readBoolean()));
   }

   private static final class QuestPackUploadSession {
      final String id;
      final boolean enabled;
      final int totalParts;
      final byte[][] parts;
      int received;
      int totalBytes;
      long lastUpdatedMs;

      QuestPackUploadSession(String id, boolean enabled, int totalParts) {
         this.id = id;
         this.enabled = enabled;
         this.totalParts = totalParts;
         this.parts = new byte[totalParts][];
         this.lastUpdatedMs = System.currentTimeMillis();
      }

      boolean accept(int index, byte[] part) {
         if (index < 0 || index >= this.parts.length || part == null) {
            return false;
         }

         if (this.totalBytes > 67108864 - part.length) {
            return false;
         }

         this.parts[index] = part;
         this.totalBytes += part.length;
         this.lastUpdatedMs = System.currentTimeMillis();
         return true;
      }

      byte[] join() {
         int len = 0;

         for (byte[] part : this.parts) {
            if (part != null) {
               len += part.length;
            }
         }

         byte[] out = new byte[len];
         int off = 0;

         for (byte[] part : this.parts) {
            if (part != null) {
               System.arraycopy(part, 0, out, off, part.length);
               off += part.length;
            }
         }

         return out;
      }
   }

   public record Redeem(String questId) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.Redeem> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "redeem"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.Redeem> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeUtf(p.questId), buf -> new BoundlessNetwork.Redeem(buf.readUtf())
      );

      public Type<BoundlessNetwork.Redeem> type() {
         return TYPE;
      }
   }

   public record Reject(String questId) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.Reject> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "reject"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.Reject> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeUtf(p.questId), buf -> new BoundlessNetwork.Reject(buf.readUtf())
      );

      public Type<BoundlessNetwork.Reject> type() {
         return TYPE;
      }
   }

   public record ReportObserve(String questId, String targetId) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.ReportObserve> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "report_observe"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.ReportObserve> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeUtf(p.questId == null ? "" : p.questId);
         buf.writeUtf(p.targetId == null ? "" : p.targetId);
      }, buf -> new BoundlessNetwork.ReportObserve(buf.readUtf(), buf.readUtf()));

      public Type<BoundlessNetwork.ReportObserve> type() {
         return TYPE;
      }
   }

   public record RestartRepeatable(String questId) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.RestartRepeatable> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "restart_repeatable"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.RestartRepeatable> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeUtf(p.questId), buf -> new BoundlessNetwork.RestartRepeatable(buf.readUtf())
      );

      public Type<BoundlessNetwork.RestartRepeatable> type() {
         return TYPE;
      }
   }

   public record RewardToast(String title, String description, String icon) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.RewardToast> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "reward_toast"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.RewardToast> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeUtf(p.title == null ? "" : p.title);
         buf.writeUtf(p.description == null ? "" : p.description);
         buf.writeUtf(p.icon == null ? "" : p.icon);
      }, buf -> new BoundlessNetwork.RewardToast(buf.readUtf(), buf.readUtf(), buf.readUtf()));

      public Type<BoundlessNetwork.RewardToast> type() {
         return TYPE;
      }
   }

   public record SetQuestPackEnabled(String id, boolean enabled, boolean builtin) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SetQuestPackEnabled> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "set_questpack_enabled"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SetQuestPackEnabled> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeUtf(p.id == null ? "" : p.id);
         buf.writeBoolean(p.enabled);
         buf.writeBoolean(p.builtin);
      }, buf -> new BoundlessNetwork.SetQuestPackEnabled(buf.readUtf(), buf.readBoolean(), buf.readBoolean()));

      public Type<BoundlessNetwork.SetQuestPackEnabled> type() {
         return TYPE;
      }
   }

   public record StatusEntry(String questId, String status) {
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.StatusEntry> CODEC = StreamCodec.of((buf, e) -> {
         buf.writeUtf(e.questId);
         buf.writeUtf(e.status);
      }, buf -> new BoundlessNetwork.StatusEntry(buf.readUtf(), buf.readUtf()));
   }

   public record SyncClear() implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncClear> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_clear"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncClear> CODEC = StreamCodec.of((b, p) -> {}, b -> new BoundlessNetwork.SyncClear());

      public Type<BoundlessNetwork.SyncClear> type() {
         return TYPE;
      }
   }

   public record SyncConfig(
      List<String> disabledCategories,
      List<String> appliedQuestPacks,
      List<String> disabledQuestPacks,
      String pinnedQuestHudPosition,
      boolean hideQuestBookInInventory,
      String questBookInventoryButtonPosition,
      boolean centerInventoryWithQuestPanel,
      boolean hideCategoryHeader,
      String filterDisplayMode,
      boolean disableCategories,
      boolean enableBuiltinQuestPack,
      boolean hideQuestWidgetIcons,
      double questTextScale,
      double questIconScale,
      boolean enableQuestSearchBox,
      boolean customBackgrounds,
      boolean enableDescriptionColors,
      String questWidgetTextColor,
      String descriptionTextColor,
      boolean enableDescriptionReadMore,
      boolean enableDescriptionTextWrapping,
      String descriptionTextAlignment,
      boolean enableQuestToasts,
      boolean disableQuestPinning,
      boolean autoClaimQuestRewards,
      boolean enableQuestRejecting,
      boolean enableQuestScrolls,
      boolean quickEdit,
      boolean disableQuestBook,
      boolean spawnWithQuestBook
   ) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncConfig> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_config"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncConfig> CODEC = StreamCodec.of(
         (buf, p) -> {
            BoundlessNetwork.writeStringList(buf, p.disabledCategories);
            BoundlessNetwork.writeStringList(buf, p.appliedQuestPacks);
            BoundlessNetwork.writeStringList(buf, p.disabledQuestPacks);
            buf.writeUtf(p.pinnedQuestHudPosition == null ? "" : p.pinnedQuestHudPosition);
            buf.writeBoolean(p.hideQuestBookInInventory);
            buf.writeUtf(p.questBookInventoryButtonPosition == null ? "" : p.questBookInventoryButtonPosition);
            buf.writeBoolean(p.centerInventoryWithQuestPanel);
            buf.writeBoolean(p.hideCategoryHeader);
            buf.writeUtf(p.filterDisplayMode == null ? "" : p.filterDisplayMode);
            buf.writeBoolean(p.disableCategories);
            buf.writeBoolean(p.enableBuiltinQuestPack);
            buf.writeBoolean(p.hideQuestWidgetIcons);
            buf.writeDouble(p.questTextScale);
            buf.writeDouble(p.questIconScale);
            buf.writeBoolean(p.enableQuestSearchBox);
            buf.writeBoolean(p.customBackgrounds);
            buf.writeBoolean(p.enableDescriptionColors);
            buf.writeUtf(p.questWidgetTextColor == null ? "" : p.questWidgetTextColor);
            buf.writeUtf(p.descriptionTextColor == null ? "" : p.descriptionTextColor);
            buf.writeBoolean(p.enableDescriptionReadMore);
            buf.writeBoolean(p.enableDescriptionTextWrapping);
            buf.writeUtf(p.descriptionTextAlignment == null ? "" : p.descriptionTextAlignment);
            buf.writeBoolean(p.enableQuestToasts);
            buf.writeBoolean(p.disableQuestPinning);
            buf.writeBoolean(p.autoClaimQuestRewards);
            buf.writeBoolean(p.enableQuestRejecting);
            buf.writeBoolean(p.enableQuestScrolls);
            buf.writeBoolean(p.quickEdit);
            buf.writeBoolean(p.disableQuestBook);
            buf.writeBoolean(p.spawnWithQuestBook);
         },
         buf -> new BoundlessNetwork.SyncConfig(
            BoundlessNetwork.readStringList(buf),
            BoundlessNetwork.readStringList(buf),
            BoundlessNetwork.readStringList(buf),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean()
         )
      );

      public Type<BoundlessNetwork.SyncConfig> type() {
         return TYPE;
      }
   }

   public record SyncKills(List<BoundlessNetwork.KillEntry> entries) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncKills> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_kills"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncKills> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entries.size());

         for (BoundlessNetwork.KillEntry e : p.entries) {
            BoundlessNetwork.KillEntry.CODEC.encode(buf, e);
         }
      }, buf -> {
         int n = buf.readVarInt();
         List<BoundlessNetwork.KillEntry> list = new ArrayList<>(n);

         for (int i = 0; i < n; i++) {
            list.add((BoundlessNetwork.KillEntry)BoundlessNetwork.KillEntry.CODEC.decode(buf));
         }

         return new BoundlessNetwork.SyncKills(list);
      });

      public Type<BoundlessNetwork.SyncKills> type() {
         return TYPE;
      }
   }

   public record SyncObjectiveProgress(
      List<BoundlessNetwork.ObjectiveItemEntry> items, List<BoundlessNetwork.ObjectiveFlagEntry> flags, List<BoundlessNetwork.ObjectiveInputEntry> inputs
   ) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncObjectiveProgress> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_objective_progress"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncObjectiveProgress> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.items.size());

         for (BoundlessNetwork.ObjectiveItemEntry entry : p.items) {
            BoundlessNetwork.ObjectiveItemEntry.CODEC.encode(buf, entry);
         }

         buf.writeVarInt(p.flags.size());

         for (BoundlessNetwork.ObjectiveFlagEntry entry : p.flags) {
            BoundlessNetwork.ObjectiveFlagEntry.CODEC.encode(buf, entry);
         }

         buf.writeVarInt(p.inputs.size());

         for (BoundlessNetwork.ObjectiveInputEntry entry : p.inputs) {
            BoundlessNetwork.ObjectiveInputEntry.CODEC.encode(buf, entry);
         }
      }, buf -> {
         int itemCount = buf.readVarInt();
         List<BoundlessNetwork.ObjectiveItemEntry> items = new ArrayList<>(itemCount);

         for (int i = 0; i < itemCount; i++) {
            items.add((BoundlessNetwork.ObjectiveItemEntry)BoundlessNetwork.ObjectiveItemEntry.CODEC.decode(buf));
         }

         int flagCount = buf.readVarInt();
         List<BoundlessNetwork.ObjectiveFlagEntry> flags = new ArrayList<>(flagCount);

         for (int i = 0; i < flagCount; i++) {
            flags.add((BoundlessNetwork.ObjectiveFlagEntry)BoundlessNetwork.ObjectiveFlagEntry.CODEC.decode(buf));
         }

         int inputCount = buf.readVarInt();
         List<BoundlessNetwork.ObjectiveInputEntry> inputs = new ArrayList<>(inputCount);

         for (int i = 0; i < inputCount; i++) {
            inputs.add((BoundlessNetwork.ObjectiveInputEntry)BoundlessNetwork.ObjectiveInputEntry.CODEC.decode(buf));
         }

         return new BoundlessNetwork.SyncObjectiveProgress(items, flags, inputs);
      });

      public Type<BoundlessNetwork.SyncObjectiveProgress> type() {
         return TYPE;
      }
   }

   public record SyncProgressMeta(List<BoundlessNetwork.ProgressMetaEntry> entries) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncProgressMeta> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_progress_meta"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncProgressMeta> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entries.size());

         for (BoundlessNetwork.ProgressMetaEntry e : p.entries) {
            BoundlessNetwork.ProgressMetaEntry.CODEC.encode(buf, e);
         }
      }, buf -> {
         int n = buf.readVarInt();
         List<BoundlessNetwork.ProgressMetaEntry> list = new ArrayList<>(n);

         for (int i = 0; i < n; i++) {
            list.add((BoundlessNetwork.ProgressMetaEntry)BoundlessNetwork.ProgressMetaEntry.CODEC.decode(buf));
         }

         return new BoundlessNetwork.SyncProgressMeta(list);
      });

      public Type<BoundlessNetwork.SyncProgressMeta> type() {
         return TYPE;
      }
   }

   public record SyncQuestsChunk(int syncId, int totalParts, int index, byte[] part) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncQuestsChunk> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_quests_chunk"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncQuestsChunk> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.syncId);
         buf.writeVarInt(p.totalParts);
         buf.writeVarInt(p.index);
         buf.writeVarInt(p.part.length);
         buf.writeBytes(p.part);
      }, buf -> {
         int syncId = buf.readVarInt();
         int total = buf.readVarInt();
         int idx = buf.readVarInt();
         int len = buf.readVarInt();
         if (len >= 0 && len <= 60000) {
            byte[] bytes = new byte[len];
            buf.readBytes(bytes);
            return new BoundlessNetwork.SyncQuestsChunk(syncId, total, idx, bytes);
         } else {
            throw new IllegalArgumentException("chunk len " + len);
         }
      });

      public Type<BoundlessNetwork.SyncQuestsChunk> type() {
         return TYPE;
      }
   }

   public record SyncStatus(String questId, String status) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncStatus> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_status"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncStatus> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeUtf(p.questId);
         buf.writeUtf(p.status);
      }, buf -> new BoundlessNetwork.SyncStatus(buf.readUtf(), buf.readUtf()));

      public Type<BoundlessNetwork.SyncStatus> type() {
         return TYPE;
      }
   }

   public record SyncStatuses(List<BoundlessNetwork.StatusEntry> entries) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.SyncStatuses> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "sync_statuses"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.SyncStatuses> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeVarInt(p.entries.size());

         for (BoundlessNetwork.StatusEntry e : p.entries) {
            BoundlessNetwork.StatusEntry.CODEC.encode(buf, e);
         }
      }, buf -> {
         int n = buf.readVarInt();
         List<BoundlessNetwork.StatusEntry> list = new ArrayList<>(n);

         for (int i = 0; i < n; i++) {
            list.add((BoundlessNetwork.StatusEntry)BoundlessNetwork.StatusEntry.CODEC.decode(buf));
         }

         return new BoundlessNetwork.SyncStatuses(list);
      });

      public Type<BoundlessNetwork.SyncStatuses> type() {
         return TYPE;
      }
   }

   public record Toast(String questId) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.Toast> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "toast"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.Toast> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeUtf(p.questId), buf -> new BoundlessNetwork.Toast(buf.readUtf())
      );

      public Type<BoundlessNetwork.Toast> type() {
         return TYPE;
      }
   }

   public record UndoReject(String questId) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.UndoReject> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "undo_reject"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.UndoReject> CODEC = StreamCodec.of(
         (buf, p) -> buf.writeUtf(p.questId), buf -> new BoundlessNetwork.UndoReject(buf.readUtf())
      );

      public Type<BoundlessNetwork.UndoReject> type() {
         return TYPE;
      }
   }

   public record UpdateFieldInput(String questId, String targetId, String value) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.UpdateFieldInput> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "update_field_input"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.UpdateFieldInput> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeUtf(p.questId);
         buf.writeUtf(p.targetId);
         buf.writeUtf(p.value == null ? "" : p.value);
      }, buf -> new BoundlessNetwork.UpdateFieldInput(buf.readUtf(), buf.readUtf(), buf.readUtf()));

      public Type<BoundlessNetwork.UpdateFieldInput> type() {
         return TYPE;
      }
   }

   public record UpdateServerConfig(
      String pinnedQuestHudPosition,
      boolean hideQuestBookInInventory,
      String questBookInventoryButtonPosition,
      boolean centerInventoryWithQuestPanel,
      boolean hideCategoryHeader,
      String filterDisplayMode,
      boolean disableCategories,
      boolean hideQuestWidgetIcons,
      double questTextScale,
      double questIconScale,
      boolean enableQuestSearchBox,
      boolean customBackgrounds,
      boolean enableDescriptionColors,
      String questWidgetTextColor,
      String descriptionTextColor,
      boolean enableDescriptionReadMore,
      boolean enableDescriptionTextWrapping,
      String descriptionTextAlignment,
      boolean enableQuestToasts,
      boolean disableQuestPinning,
      boolean autoClaimQuestRewards,
      boolean enableQuestRejecting,
      boolean enableQuestScrolls,
      boolean quickEdit,
      boolean disableQuestBook,
      boolean spawnWithQuestBook
   ) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.UpdateServerConfig> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "update_server_config"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.UpdateServerConfig> CODEC = StreamCodec.of(
         (buf, p) -> {
            buf.writeUtf(p.pinnedQuestHudPosition == null ? "" : p.pinnedQuestHudPosition);
            buf.writeBoolean(p.hideQuestBookInInventory);
            buf.writeUtf(p.questBookInventoryButtonPosition == null ? "" : p.questBookInventoryButtonPosition);
            buf.writeBoolean(p.centerInventoryWithQuestPanel);
            buf.writeBoolean(p.hideCategoryHeader);
            buf.writeUtf(p.filterDisplayMode == null ? "" : p.filterDisplayMode);
            buf.writeBoolean(p.disableCategories);
            buf.writeBoolean(p.hideQuestWidgetIcons);
            buf.writeDouble(p.questTextScale);
            buf.writeDouble(p.questIconScale);
            buf.writeBoolean(p.enableQuestSearchBox);
            buf.writeBoolean(p.customBackgrounds);
            buf.writeBoolean(p.enableDescriptionColors);
            buf.writeUtf(p.questWidgetTextColor == null ? "" : p.questWidgetTextColor);
            buf.writeUtf(p.descriptionTextColor == null ? "" : p.descriptionTextColor);
            buf.writeBoolean(p.enableDescriptionReadMore);
            buf.writeBoolean(p.enableDescriptionTextWrapping);
            buf.writeUtf(p.descriptionTextAlignment == null ? "" : p.descriptionTextAlignment);
            buf.writeBoolean(p.enableQuestToasts);
            buf.writeBoolean(p.disableQuestPinning);
            buf.writeBoolean(p.autoClaimQuestRewards);
            buf.writeBoolean(p.enableQuestRejecting);
            buf.writeBoolean(p.enableQuestScrolls);
            buf.writeBoolean(p.quickEdit);
            buf.writeBoolean(p.disableQuestBook);
            buf.writeBoolean(p.spawnWithQuestBook);
         },
         buf -> new BoundlessNetwork.UpdateServerConfig(
            buf.readUtf(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readDouble(),
            buf.readDouble(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readUtf(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean(),
            buf.readBoolean()
         )
      );

      public Type<BoundlessNetwork.UpdateServerConfig> type() {
         return TYPE;
      }
   }

   public record UploadQuestPackChunk(String id, boolean enabled, int uploadId, int totalParts, int index, byte[] part) implements CustomPacketPayload {
      public static final Type<BoundlessNetwork.UploadQuestPackChunk> TYPE = new Type(Identifier.fromNamespaceAndPath("boundless", "upload_questpack_chunk"));
      public static final StreamCodec<FriendlyByteBuf, BoundlessNetwork.UploadQuestPackChunk> CODEC = StreamCodec.of((buf, p) -> {
         buf.writeUtf(p.id == null ? "" : p.id);
         buf.writeBoolean(p.enabled);
         buf.writeVarInt(p.uploadId);
         buf.writeVarInt(p.totalParts);
         buf.writeVarInt(p.index);
         byte[] safe = p.part == null ? new byte[0] : p.part;
         buf.writeVarInt(safe.length);
         buf.writeBytes(safe);
      }, buf -> {
         String id = buf.readUtf();
         boolean enabled = buf.readBoolean();
         int uploadId = buf.readVarInt();
         int totalParts = buf.readVarInt();
         int index = buf.readVarInt();
         int len = buf.readVarInt();
         if (len >= 0 && len <= 60000) {
            byte[] bytes = new byte[len];
            buf.readBytes(bytes);
            return new BoundlessNetwork.UploadQuestPackChunk(id, enabled, uploadId, totalParts, index, bytes);
         } else {
            throw new IllegalArgumentException("questpack chunk len " + len);
         }
      });

      public Type<BoundlessNetwork.UploadQuestPackChunk> type() {
         return TYPE;
      }
   }
}
