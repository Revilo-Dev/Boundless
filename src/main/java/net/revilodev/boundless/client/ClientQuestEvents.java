package net.revilodev.boundless.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestTracker;

public final class ClientQuestEvents {
   public static void onRegisterClientReloadListeners(AddClientReloadListenersEvent event) {
      event.addListener(Identifier.fromNamespaceAndPath("boundless", "quest_data"), new SimplePreparableReloadListener<Void>() {
         protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
            return null;
         }

         protected void apply(Void ignored, ResourceManager resourceManager, ProfilerFiller profiler) {
            QuestData.loadClient(true);
            QuestData.relocalizeClientTranslations();
            QuestPanelClient.applyConfigChanges();
         }
      });
   }

   public static void onClientLogin(LoggingIn e) {
      QuestData.loadClient(true);
      QuestTracker.setClientMultiplayer(!Minecraft.getInstance().hasSingleplayerServer());
   }

   public static void onClientLogout(LoggingOut e) {
      QuestTracker.forceSave();
      QuestTracker.setClientMultiplayer(false);
   }

   public static void onClientLevelUnload(Unload e) {
      if (e.getLevel().isClientSide()) {
         QuestTracker.forceSave();
         QuestTracker.setClientMultiplayer(false);
      }
   }
}
