package net.revilodev.boundless.compat;

import java.lang.reflect.Method;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.revilodev.boundless.BoundlessDebug;
import net.revilodev.boundless.client.QuestPanelClient;

public final class AuraCompat {
   private static final String AURA_MOD_ID = "aura";
   private static final String PANEL_EVENT_CLASS = "net.revilodev.aura.api.PanelStateChangedEvent";
   private static final Identifier AURA_INVENTORY_PANEL = Identifier.fromNamespaceAndPath("aura", "inventory_panel");
   private static Method panelIdMethod;
   private static Method openMethod;
   private static boolean registered;

   private AuraCompat() {
   }

   public static void register() {
      if (!registered && ModList.get().isLoaded("aura")) {
         try {
            Class eventClass = Class.forName("net.revilodev.aura.api.PanelStateChangedEvent");
            panelIdMethod = eventClass.getMethod("panelId");
            openMethod = eventClass.getMethod("open");
            NeoForge.EVENT_BUS.addListener(eventClass, AuraCompat::onPanelStateChanged);
            registered = true;
         } catch (ReflectiveOperationException | LinkageError e) {
            BoundlessDebug.warnRateLimited("aura-panel-compat", 5000L, "could not register Aura panel compatibility", e);
         }
      }
   }

   private static void onPanelStateChanged(Object event) {
      try {
         if (!Boolean.TRUE.equals(openMethod.invoke(event))) {
            return;
         }

         Object panelId = panelIdMethod.invoke(event);
         if (!AURA_INVENTORY_PANEL.equals(panelId)) {
            return;
         }

         QuestPanelClient.closeAllOpenPanels();
      } catch (ReflectiveOperationException | RuntimeException e) {
         BoundlessDebug.warnRateLimited("aura-panel-event", 5000L, "could not handle Aura panel state", e);
      }
   }

   public static void closeAuraInventoryPanels() {
      if (ModList.get().isLoaded("aura")) {
         try {
            Class<?> panelClass = Class.forName("net.revilodev.aura.client.skills.SkillsPanelClient");
            panelClass.getMethod("closeAllOpenPanels").invoke(null);
         } catch (ReflectiveOperationException | LinkageError e) {
            BoundlessDebug.warnRateLimited("aura-panel-close", 5000L, "could not close Aura inventory panels", e);
         }
      }
   }
}
