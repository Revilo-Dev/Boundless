package net.revilodev.boundless.compat;

import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.client.QuestPanelClient;

@JeiPlugin
public final class BoundlessJeiPlugin implements IModPlugin {
   public Identifier getPluginUid() {
      return Identifier.fromNamespaceAndPath("boundless", "jei_plugin");
   }

   public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
      JeiCompat.setRuntime(jeiRuntime);
   }

   public void registerGuiHandlers(IGuiHandlerRegistration registration) {
      registration.addGuiContainerHandler(InventoryScreen.class, new IGuiContainerHandler<InventoryScreen>() {
         public List<Rect2i> getGuiExtraAreas(InventoryScreen screen) {
            return QuestPanelClient.getJeiExtraAreas(screen);
         }
      });
   }
}
