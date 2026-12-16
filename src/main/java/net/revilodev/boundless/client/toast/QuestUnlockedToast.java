package net.revilodev.boundless.client.toast;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.GuiTextColors;
import net.revilodev.boundless.client.QuestTextFormatting;

public final class QuestUnlockedToast {
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_toast.png");
   private static final Deque<QuestUnlockedToast.Entry> QUEUE = new ArrayDeque<>();
   private final Component title;
   private final Component subtitle;
   private final Item icon;
   private long startedAt;

   private QuestUnlockedToast(Component title, Component subtitle, Item icon) {
      this.title = title;
      this.subtitle = subtitle;
      this.icon = icon;
   }

   public static void show(String questName, Item icon) {
      if (Config.enableQuestToasts()) {
         enqueue(new QuestUnlockedToast(Component.translatable("toast.boundless.quest_unlocked"), Component.literal(questName), icon));
      }
   }

   public static void showCustom(String title, String description, String iconId) {
      if (Config.enableQuestToasts()) {
         Item icon = null;
         try {
            if (iconId != null && !iconId.isBlank()) {
               icon = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(Identifier.parse(iconId)).orElse(null);
            }
         } catch (Exception ignored) {
         }

         enqueue(new QuestUnlockedToast(Component.literal(title == null ? "" : title), Component.literal(description == null ? "" : description), icon));
      }
   }

   private static void enqueue(QuestUnlockedToast toast) {
      if (QUEUE.size() >= 5) {
         QUEUE.removeFirst();
      }

      toast.startedAt = Util.getMillis();
      QUEUE.addLast(new Entry(toast));
   }

   public static void onRenderGui(Post event) {
      if (QUEUE.isEmpty() || !Config.enableQuestToasts()) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      long now = Util.getMillis();
      GuiGraphicsExtractor gg = event.getGuiGraphics();
      int width = 160;
      int height = 32;
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int targetX = Mth.clamp(Math.round((sw - width) * Config.questToastX() / 10000.0F), 0, Math.max(0, sw - width));
      int targetY = Mth.clamp(Math.round((sh - height) * Config.questToastY() / 10000.0F), 0, Math.max(0, sh - height));
      float horizontalPosition = Config.questToastX() / 10000.0F;
      float verticalPosition = Config.questToastY() / 10000.0F;
      boolean left = horizontalPosition < 1.0F / 3.0F;
      boolean right = horizontalPosition > 2.0F / 3.0F;
      boolean bottom = verticalPosition > 2.0F / 3.0F;
      int index = 0;
      int textColor = GuiTextColors.color("toastTextColor", Config.questToastTextColor());
      Iterator<Entry> entries = QUEUE.iterator();
      while (entries.hasNext()) {
         Entry entry = entries.next();
         long age = now - entry.toast.startedAt;
         if (age >= 5000L) {
            entries.remove();
            continue;
         }

         int stackOffset = index++ * (height + 4);
         int toastX = targetX;
         int toastY = bottom ? targetY - stackOffset : targetY + stackOffset;
         float showProgress = Mth.clamp(age / 300.0F, 0.0F, 1.0F);
         float hideProgress = Mth.clamp((age - 4500L) / 500.0F, 0.0F, 1.0F);
         if (left) {
            toastX -= Math.round((1.0F - showProgress) * width);
            toastX -= Math.round(hideProgress * width);
         } else if (right) {
            toastX += Math.round((1.0F - showProgress) * width);
            toastX += Math.round(hideProgress * width);
         } else if (bottom) {
            toastY += Math.round((1.0F - showProgress) * height);
            toastY += Math.round(hideProgress * height);
         } else {
            toastY -= Math.round((1.0F - showProgress) * height);
            toastY -= Math.round(hideProgress * height);
         }

         QuestUnlockedToast toast = entry.toast;
         gg.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, toastX, toastY, 0.0F, 0.0F, width, height, width, height);
         if (toast.icon != null) {
            gg.item(new ItemStack(toast.icon), toastX + 6, toastY + 6);
         }

         gg.text(mc.font, toast.title, toastX + 30, toastY + 7, QuestTextFormatting.opaque(textColor), false);
         gg.text(mc.font, toast.subtitle, toastX + 30, toastY + 18, QuestTextFormatting.opaque(textColor), false);
      }
   }

   private record Entry(QuestUnlockedToast toast) {
   }
}
