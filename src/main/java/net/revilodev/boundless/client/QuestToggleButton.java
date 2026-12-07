package net.revilodev.boundless.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class QuestToggleButton extends AbstractButton {
   private Identifier texNormal;
   private Identifier texHover;
   private final Runnable onPress;

   public QuestToggleButton(int x, int y, Identifier normal, Identifier hover, Runnable onPress) {
      super(x, y, 20, 18, Component.empty());
      this.texNormal = normal;
      this.texHover = hover;
      this.onPress = onPress;
   }

   public void setTextures(Identifier normal, Identifier hover) {
      this.texNormal = normal;
      this.texHover = hover;
   }

   public void onPress(InputWithModifiers input) {
      if (this.onPress != null) {
         this.onPress.run();
      }
   }

   protected void extractContents(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      boolean hovered = this.isMouseOver(mouseX, mouseY);
      Identifier tex = hovered ? this.texHover : this.texNormal;
      gg.blit(RenderPipelines.GUI_TEXTURED, tex, this.getX(), this.getY(), 0.0F, 0.0F, this.width, this.height, this.width, this.height);
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }
}
