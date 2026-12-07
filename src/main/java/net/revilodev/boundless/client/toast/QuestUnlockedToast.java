package net.revilodev.boundless.client.toast;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.components.toasts.Toast.Visibility;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.Config;

public final class QuestUnlockedToast implements Toast {
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_toast.png");
   private final Component title;
   private final Component subtitle;
   private final Item icon;
   private Visibility visibility = Visibility.SHOW;

   public QuestUnlockedToast(Component title, Component subtitle, Item icon) {
      this.title = title;
      this.subtitle = subtitle;
      this.icon = icon;
   }

   public static void show(String questName, Item icon) {
      if (Config.enableQuestToasts()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null) {
            mc.gui
               .toastManager()
               .addToast(new QuestUnlockedToast(Component.translatable("toast.boundless.quest_unlocked"), Component.literal(questName), icon));
         }
      }
   }

   public static void showCustom(String title, String description, String iconId) {
      if (Config.enableQuestToasts()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc != null) {
            Item icon = null;

            try {
               if (iconId != null && !iconId.isBlank()) {
                  icon = (Item)BuiltInRegistries.ITEM.getOptional(Identifier.parse(iconId)).orElse(null);
               }
            } catch (Exception var6) {
            }

            mc.gui
               .toastManager()
               .addToast(new QuestUnlockedToast(Component.literal(title == null ? "" : title), Component.literal(description == null ? "" : description), icon));
         }
      }
   }

   public Visibility getWantedVisibility() {
      return this.visibility;
   }

   public void update(ToastManager manager, long time) {
      this.visibility = time >= 5000L ? Visibility.HIDE : Visibility.SHOW;
   }

   public void extractRenderState(GuiGraphicsExtractor gg, Font font, long time) {
      gg.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0.0F, 0.0F, this.width(), this.height(), this.width(), this.height());
      if (this.icon != null) {
         gg.item(new ItemStack(this.icon), 6, 6);
      }

      gg.text(font, this.title, 30, 7, -14408668, false);
      gg.text(font, this.subtitle, 30, 18, -7368817, false);
   }

   public int width() {
      return 160;
   }

   public int height() {
      return 32;
   }
}
