package net.revilodev.boundless;

import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementEarnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.revilodev.boundless.client.ClientQuestEvents;
import net.revilodev.boundless.client.QuestBookKeybinds;
import net.revilodev.boundless.client.QuestPanelClient;
import net.revilodev.boundless.client.toast.QuestUnlockedToast;
import net.revilodev.boundless.command.BoundlessCommands;
import net.revilodev.boundless.compat.AuraCompat;
import net.revilodev.boundless.item.ModItems;
import net.revilodev.boundless.network.BoundlessNetwork;
import net.revilodev.boundless.quest.KillCounterState;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestEvents;
import net.revilodev.boundless.quest.QuestPackBackupTicker;
import net.revilodev.boundless.quest.QuestTracker;
import net.revilodev.boundless.quest.ServerQuestEvents;
import net.revilodev.boundless.quest.ServerQuestTicker;
import org.slf4j.Logger;

@Mod("boundless")
public final class BoundlessMod {
   public static final String MOD_ID = "boundless";
   public static final Logger LOGGER = LogUtils.getLogger();

   public BoundlessMod(ModContainer modContainer, IEventBus modBus) {
      modContainer.registerConfig(Type.LOCAL, Config.SPEC, "boundless-common.toml");
      ModItems.register(modBus);
      modBus.addListener(this::commonSetup);
      modBus.addListener(this::addCreative);
      if (FMLEnvironment.getDist() == Dist.CLIENT) {
         modBus.addListener(this::clientSetup);
         modBus.addListener(QuestBookKeybinds::onRegisterKeyMappings);
         modBus.addListener(ClientQuestEvents::onRegisterClientReloadListeners);
         NeoForge.EVENT_BUS.addListener(QuestBookKeybinds::onClientTick);
      }

      BoundlessNetwork.bootstrap(modBus);
      NeoForge.EVENT_BUS.register(this);
      NeoForge.EVENT_BUS.addListener(QuestEvents::onPlayerTick);
      NeoForge.EVENT_BUS.addListener(ServerQuestEvents::onLogout);
      NeoForge.EVENT_BUS.addListener(ServerQuestEvents::onChangedDimension);
      NeoForge.EVENT_BUS.addListener(ServerQuestEvents::onRespawn);
      NeoForge.EVENT_BUS.addListener(ServerQuestTicker::onPlayerTick);
      NeoForge.EVENT_BUS.addListener(QuestPackBackupTicker::onServerTick);
   }

   private void commonSetup(FMLCommonSetupEvent event) {
      LOGGER.info("Boundless common setup complete");
   }

   private void clientSetup(FMLClientSetupEvent event) {
      AuraCompat.register();
      NeoForge.EVENT_BUS.addListener(QuestPanelClient::onScreenInit);
      NeoForge.EVENT_BUS.addListener(QuestPanelClient::onScreenClosing);
      NeoForge.EVENT_BUS.addListener(QuestPanelClient::onScreenRenderPre);
      NeoForge.EVENT_BUS.addListener(QuestPanelClient::onScreenRenderPost);
      NeoForge.EVENT_BUS.addListener(QuestUnlockedToast::onRenderGui);
      NeoForge.EVENT_BUS.addListener(QuestPanelClient::onMouseScrolled);
      NeoForge.EVENT_BUS.addListener(QuestPanelClient::onMouseButtonPressed);
      NeoForge.EVENT_BUS.addListener(ClientQuestEvents::onClientLogin);
      NeoForge.EVENT_BUS.addListener(ClientQuestEvents::onClientLogout);
      NeoForge.EVENT_BUS.addListener(ClientQuestEvents::onClientLevelUnload);
   }

   private void addCreative(BuildCreativeModeTabContentsEvent event) {
      if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
         if (!Config.disableQuestBook()) {
            event.accept((ItemLike)ModItems.QUEST_BOOK.get());
         }

         if (Config.enableQuestScrolls()) {
            event.accept((ItemLike)ModItems.QUEST_COMPLETION_SCROLL.get());
         }
      }
   }

   @SubscribeEvent
   public void onRegisterCommands(RegisterCommandsEvent event) {
      BoundlessCommands.register(event.getDispatcher());
   }

   @SubscribeEvent
   public void onServerStarting(ServerStartingEvent event) {
      QuestData.loadServer(event.getServer(), true);
   }

   @SubscribeEvent
   public void onPlayerLoggedIn(PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer sp) {
         long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
         if (!Config.disableQuestBook() && Config.spawnWithQuestBook() && !hasQuestBook(sp)) {
            sp.getInventory().add(new ItemStack((ItemLike)ModItems.QUEST_BOOK.get()));
         }

         QuestTracker.markServerStateDirty(sp);
         QuestTracker.serverTickPlayer(sp);
         BoundlessNetwork.syncPlayer(sp);
         if (startedAt != 0L) {
            BoundlessDebug.rateLimited(
               "player-login:" + sp.getUUID(),
               2000L,
               "player={}, onlinePlayers={}, elapsed={}ms",
               sp.getGameProfile().name(),
               sp.level().getServer().getPlayerList().getPlayerCount(),
               (System.nanoTime() - startedAt) / 1000000L
            );
         }
      }
   }

   @SubscribeEvent
   public void onDatapackSync(OnDatapackSyncEvent event) {
      long startedAt = BoundlessDebug.enabled() ? System.nanoTime() : 0L;
      List<ServerPlayer> players = event.getRelevantPlayers().toList();
      BoundlessNetwork.reloadAndSync(event.getPlayerList().getServer(), players);
      if (startedAt != 0L) {
         BoundlessDebug.rateLimited("datapack-sync", 2000L, "players={}, elapsed={}ms", players.size(), (System.nanoTime() - startedAt) / 1000000L);
      }
   }

   private static boolean hasQuestBook(ServerPlayer player) {
      if (player == null) {
         return false;
      }

      for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
         if (!stack.isEmpty() && stack.is((Item)ModItems.QUEST_BOOK.get())) {
            return true;
         }
      }

      return false;
   }

   @SubscribeEvent
   public void onLivingDeath(LivingDeathEvent event) {
      if (event.getEntity() instanceof LivingEntity victim) {
         if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            if (sp.level() instanceof ServerLevel server) {
               Identifier rl = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());
               if (rl != null) {
                  KillCounterState.get(server).inc(sp.getUUID(), rl.toString());
                  int count = KillCounterState.get(server).get(sp.getUUID(), rl.toString());
                  BoundlessNetwork.KillEntry entry = new BoundlessNetwork.KillEntry(rl.toString(), count);
                  BoundlessNetwork.SyncKills payload = new BoundlessNetwork.SyncKills(List.of(entry));
                  PacketDistributor.sendToPlayer(sp, payload, new CustomPacketPayload[0]);
                  QuestTracker.markServerStateDirty(sp);
                  QuestTracker.serverTickPlayer(sp);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onAdvancementEarned(AdvancementEarnEvent event) {
      if (event.getEntity() instanceof ServerPlayer sp) {
         QuestTracker.markServerStateDirty(sp);
         QuestTracker.serverTickPlayer(sp);
      }
   }
}
