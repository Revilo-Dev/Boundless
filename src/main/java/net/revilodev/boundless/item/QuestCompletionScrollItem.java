package net.revilodev.boundless.item;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.network.BoundlessNetwork;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestProgressState;
import net.revilodev.boundless.quest.QuestTracker;

public final class QuestCompletionScrollItem extends Item {
   private static final String QUEST_ID_KEY = "QuestId";

   public QuestCompletionScrollItem(Properties properties) {
      super(properties);
   }

   public static ItemStack withQuestId(ItemStack stack, String questId) {
      if (stack.isEmpty()) {
         return stack;
      }

      CompoundTag tag = ((CustomData)stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)).copyTag();
      tag.putString("QuestId", questId == null ? "" : questId);
      stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
      return stack;
   }

   public static String getQuestId(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         CustomData customData = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
         if (customData == null) {
            return "";
         }

         CompoundTag tag = customData.copyTag();
         return tag.getStringOr("QuestId", "");
      } else {
         return "";
      }
   }

   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (player instanceof ServerPlayer sp) {
         if (!Config.enableQuestScrolls()) {
            sp.sendOverlayMessage(Component.translatable("item.boundless.quest_completion_scroll.error.disabled").withStyle(ChatFormatting.RED));
            return InteractionResult.FAIL;
         } else {
            String questId = getQuestId(stack);
            if (questId.isBlank()) {
               sp.sendOverlayMessage(Component.translatable("item.boundless.quest_completion_scroll.error.unbound").withStyle(ChatFormatting.RED));
               return InteractionResult.FAIL;
            } else {
               QuestData.Quest quest = QuestData.byIdServer(sp.level().getServer(), questId).orElse(null);
               if (quest == null) {
                  sp.sendOverlayMessage(Component.translatable("item.boundless.quest_completion_scroll.error.missing").withStyle(ChatFormatting.RED));
                  return InteractionResult.FAIL;
               } else if (QuestTracker.hasEverClaimed(quest, sp)) {
                  sp.sendOverlayMessage(Component.translatable("item.boundless.quest_completion_scroll.error.completed").withStyle(ChatFormatting.YELLOW));
                  return InteractionResult.FAIL;
               } else if (QuestTracker.hasRedeemedScroll(quest.id, sp)) {
                  sp.sendOverlayMessage(Component.translatable("item.boundless.quest_completion_scroll.error.redeemed").withStyle(ChatFormatting.YELLOW));
                  return InteractionResult.FAIL;
               } else if (!QuestTracker.dependenciesMet(quest, sp)) {
                  sp.sendOverlayMessage(Component.translatable("item.boundless.quest_completion_scroll.error.locked").withStyle(ChatFormatting.YELLOW));
                  return InteractionResult.FAIL;
               } else if (!QuestTracker.serverRedeem(quest, sp)) {
                  sp.sendOverlayMessage(Component.translatable("item.boundless.quest_completion_scroll.error.redeem_failed").withStyle(ChatFormatting.RED));
                  return InteractionResult.FAIL;
               } else {
                  QuestProgressState.get(sp.level()).setScrollRedeemed(sp.getUUID(), quest.id, true);
                  BoundlessNetwork.sendStatus(sp, quest.id, QuestTracker.Status.REDEEMED.name());
                  BoundlessNetwork.sendProgressMeta(sp, quest.id);
                  stack.shrink(1);
                  return InteractionResult.CONSUME;
               }
            }
         }
      } else {
         return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
      }
   }

   public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
      String questId = getQuestId(stack);
      if (questId.isBlank()) {
         tooltipComponents.accept(Component.translatable("item.boundless.quest_completion_scroll.empty").withStyle(ChatFormatting.GRAY));
      } else {
         QuestData.Quest quest = QuestData.byId(questId).orElse(null);
         if (quest != null) {
            tooltipComponents.accept(Component.literal(quest.name).withStyle(ChatFormatting.GOLD));
         } else {
            tooltipComponents.accept(Component.translatable("item.boundless.quest_completion_scroll.missing").withStyle(ChatFormatting.RED));
         }

         tooltipComponents.accept(Component.literal(questId).withStyle(ChatFormatting.DARK_GRAY));
      }
   }
}
