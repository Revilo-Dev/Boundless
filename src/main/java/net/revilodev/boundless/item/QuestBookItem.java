package net.revilodev.boundless.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.Level;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.network.BoundlessNetwork;

public class QuestBookItem extends Item {
   public QuestBookItem(Properties props) {
      super(props);
   }

   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (Config.disableQuestBook()) {
         return InteractionResult.PASS;
      }

      if (!level.isClientSide() && player instanceof ServerPlayer sp) {
         BoundlessNetwork.sendOpenQuestBook(sp);
      }

      return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
   }
}
