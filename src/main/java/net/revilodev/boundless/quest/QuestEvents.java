package net.revilodev.boundless.quest;

import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;

public final class QuestEvents {
   private QuestEvents() {
   }

   public static void onPlayerTick(Post e) {
      if (e.getEntity() != null) {
         if (e.getEntity().level().isClientSide()) {
            QuestTracker.tickPlayer(e.getEntity());
         }
      }
   }
}
