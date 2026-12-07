package net.revilodev.boundless.quest;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

public final class ServerQuestTicker {
   private static final int CHECK_INTERVAL_TICKS = 20;

   private ServerQuestTicker() {
   }

   public static void onPlayerTick(Post e) {
      if (e.getEntity() instanceof ServerPlayer sp) {
         if (!sp.level().isClientSide()) {
            if (QuestTracker.hasPendingServerEvaluation(sp)) {
               QuestTracker.serverTickPlayer(sp);
            } else {
               int slot = Math.floorMod(sp.getUUID().hashCode(), 20);
               if (sp.tickCount % 20 == slot) {
                  QuestTracker.serverTickPlayer(sp);
               }
            }
         }
      }
   }
}
