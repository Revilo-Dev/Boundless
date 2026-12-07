package net.revilodev.boundless.client;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.client.editor.QuestEditorTooltips;

public final class QuestPanelExpandButton extends AbstractButton {
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/tree/button-enlarge.png");
   private final BooleanSupplier expanded;
   private final Runnable onPress;

   public QuestPanelExpandButton(int x, int y, BooleanSupplier expanded, Runnable onPress) {
      super(x, y, 7, 7, Component.empty());
      this.expanded = expanded;
      this.onPress = onPress;
   }

   public void onPress(InputWithModifiers input) {
      if (this.onPress != null) {
         this.onPress.run();
      }
   }

   protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      graphics.pose().pushMatrix();
      graphics.nextStratum();
      graphics.blit(
         RenderPipelines.GUI_TEXTURED, TEXTURE, this.getX(), this.getY(), 0.0F, 0.0F, this.getWidth(), this.getHeight(), this.getWidth(), this.getHeight()
      );
      graphics.pose().popMatrix();
      if (this.isMouseOver(mouseX, mouseY)) {
         QuestEditorTooltips.render(
            graphics,
            Minecraft.getInstance().font,
            Component.literal(this.expanded.getAsBoolean() ? "Collapse tree panel" : "Expand tree panel"),
            mouseX,
            mouseY - 12
         );
      }
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }
}
