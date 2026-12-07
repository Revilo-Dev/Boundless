package net.revilodev.boundless.quest;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.revilodev.boundless.network.BoundlessNetwork;

public final class ServerQuestEvents {
   private ServerQuestEvents() {
   }

   public static void onLogout(PlayerLoggedOutEvent e) {
      if (e.getEntity() instanceof ServerPlayer sp) {
         BoundlessNetwork.clearObjectiveProgressCache(sp);
         QuestTracker.clearServerRuntimeState(sp);
         QuestProgressState.get(sp.level()).setDirty();
         QuestObjectiveState.get(sp.level()).setDirty();
         KillCounterState.get(sp.level()).setDirty();
         sp.level().getServer().overworld().getDataStorage().saveAndJoin();
      }
   }

   public static void onChangedDimension(PlayerChangedDimensionEvent e) {
      if (e.getEntity() instanceof ServerPlayer sp) {
         QuestTracker.markServerStateDirty(sp);
         QuestTracker.serverTickPlayer(sp);
         BoundlessNetwork.syncPlayer(sp);
      }
   }

   public static void onRespawn(PlayerRespawnEvent e) {
      if (e.getEntity() instanceof ServerPlayer sp) {
         QuestTracker.markServerStateDirty(sp);
         QuestTracker.serverTickPlayer(sp);
         BoundlessNetwork.syncPlayer(sp);
      }
   }
}
