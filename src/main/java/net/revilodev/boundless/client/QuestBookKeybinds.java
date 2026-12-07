package net.revilodev.boundless.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.screen.StandaloneQuestBookScreen;

public final class QuestBookKeybinds {
   private static final Category CATEGORY = new Category(Identifier.fromNamespaceAndPath("boundless", "quests"));
   private static final String KEY_OPEN = "key.boundless.open_quest_book";
   private static KeyMapping openQuestBook;
   private static boolean registered = false;

   private QuestBookKeybinds() {
   }

   public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
      if (!registered) {
         registered = true;
         if (openQuestBook == null) {
            event.registerCategory(CATEGORY);
            openQuestBook = new KeyMapping("key.boundless.open_quest_book", Type.KEYBOARD, 48, CATEGORY);
         }

         event.register(openQuestBook);
      }
   }

   public static void onClientTick(Post event) {
      if (openQuestBook != null) {
         if (!Config.disableQuestBook()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null) {
               while (openQuestBook.consumeClick()) {
                  if (mc.gui.screen() == null) {
                     mc.gui.setScreen(new StandaloneQuestBookScreen());
                  }
               }
            }
         }
      }
   }
}
