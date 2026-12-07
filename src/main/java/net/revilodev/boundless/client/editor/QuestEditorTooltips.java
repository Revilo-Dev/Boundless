package net.revilodev.boundless.client.editor;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

public final class QuestEditorTooltips {
   private QuestEditorTooltips() {
   }

   public static void render(GuiGraphicsExtractor graphics, Font font, Component text, int mouseX, int mouseY) {
      if (text != null) {
         renderFormatted(graphics, font, List.of(text.getVisualOrderText()), mouseX, mouseY);
      }
   }

   public static void renderComponents(GuiGraphicsExtractor graphics, Font font, List<Component> lines, int mouseX, int mouseY) {
      if (lines != null && !lines.isEmpty()) {
         renderFormatted(graphics, font, lines.stream().map(Component::getVisualOrderText).toList(), mouseX, mouseY);
      }
   }

   public static void renderFormatted(GuiGraphicsExtractor graphics, Font font, List<? extends FormattedCharSequence> lines, int mouseX, int mouseY) {
      if (lines != null && !lines.isEmpty()) {
         graphics.pose().pushMatrix();
         graphics.nextStratum();
         List<ClientTooltipComponent> components = lines.stream().<ClientTooltipComponent>map(ClientTooltipComponent::create).toList();
         graphics.tooltip(font, components, mouseX, mouseY, DefaultTooltipPositioner.INSTANCE, null, false);
         graphics.pose().popMatrix();
      }
   }

   public static void renderItem(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int mouseX, int mouseY) {
      if (stack != null && !stack.isEmpty()) {
         List<ClientTooltipComponent> components = Screen.getTooltipFromItem(Minecraft.getInstance(), stack)
            .stream()
            .map(Component::getVisualOrderText)
            .<ClientTooltipComponent>map(ClientTooltipComponent::create)
            .toList();
         graphics.pose().pushMatrix();
         graphics.nextStratum();
         graphics.tooltip(font, components, mouseX, mouseY, DefaultTooltipPositioner.INSTANCE, null, false, stack);
         graphics.pose().popMatrix();
      }
   }
}
