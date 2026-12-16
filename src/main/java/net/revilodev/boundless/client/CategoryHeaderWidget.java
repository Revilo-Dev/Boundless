package net.revilodev.boundless.client;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.Config;

public final class CategoryHeaderWidget extends AbstractWidget {
   private static final Identifier HEADER_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/3-slice-header.png");
   private static final int TEX_W = 72;
   private static final int TEX_H = 10;
   private static final int SLICE = 3;
   private final Supplier<String> titleSupplier;
   private int panelX;
   private int panelY;
   private int panelW;

   public CategoryHeaderWidget(int panelX, int panelY, int panelW, Supplier<String> titleSupplier) {
      super(panelX, panelY, panelW, 10, Component.empty());
      this.panelX = panelX;
      this.panelY = panelY;
      this.panelW = panelW;
      this.titleSupplier = titleSupplier;
   }

   public void setPanelBounds(int x, int y, int w) {
      this.panelX = x;
      this.panelY = y;
      this.panelW = w;
      this.setX(x);
      this.setY(y);
      this.width = w;
   }

   protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      String title = this.titleSupplier == null ? "" : this.titleSupplier.get();
      if (title == null || title.isBlank()) {
         title = Component.translatable("ui.boundless.categories").getString();
      }

      Font font = Minecraft.getInstance().font;
      int headerColor = GuiTextColors.color("headerTextColor", Config.headerTextColor());
      Component formattedTitle = QuestTextFormatting.component(title, headerColor);
      int textW = font.width(formattedTitle);
      int headerW = Math.max(22, textW + 10);
      int x = this.panelX + 5;
      int y = this.panelY - 7;
      int middleW = Math.max(0, headerW - 6);
      gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x, y, 0.0F, 0.0F, 3, 10, 72, 10);

      for (int i = 0; i < middleW; i++) {
         gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x + 3 + i, y, 3.0F, 0.0F, 1, 10, 72, 10);
      }

      gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x + 3 + middleW, y, 69.0F, 0.0F, 3, 10, 72, 10);
      int textX = x + (headerW - textW) / 2;
      int textY = y + 4;
      gg.text(font, formattedTitle, textX, textY, QuestTextFormatting.opaque(headerColor), false);
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }
}
