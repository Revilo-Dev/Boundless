package net.revilodev.boundless.client.screen;

import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class GuiPositioningScreen extends Screen {
   public enum Target {
      BOOK_BUTTON,
      PINNED_HUD,
      QUEST_TOAST
   }

   private static final Identifier MOVE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/move.png");
   private static final Identifier BOOK = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_button.png");
   private static final Identifier PINNED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pinned_quest_toast.png");
   private static final Identifier TOAST = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/quest_toast.png");
   private static final Identifier INVENTORY = Identifier.withDefaultNamespace("textures/gui/container/inventory.png");
   private static final int INVENTORY_WIDTH = 176;
   private static final int INVENTORY_HEIGHT = 166;
   private static final int BOOK_BUTTON_SIZE = 20;
   private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button");
   private static final Identifier BUTTON_HOVER = Identifier.withDefaultNamespace("widget/button_highlighted");
   private final Screen parent;
   private final Target target;
   private final BiConsumer<Integer, Integer> save;
   private InventoryScreen inventoryPreview;
   private int positionX;
   private int positionY;
   private boolean dragging;
   private int dragOffsetX;
   private int dragOffsetY;

   public GuiPositioningScreen(Screen parent, Target target, int x, int y, BiConsumer<Integer, Integer> save) {
      super(Component.translatable("ui.boundless.settings.position.title"));
      this.parent = parent;
      this.target = target;
      this.positionX = x;
      this.positionY = y;
      this.save = save;
   }

   protected void init() {
      if (this.target == Target.BOOK_BUTTON && this.minecraft != null && this.minecraft.player != null) {
         this.inventoryPreview = new InventoryScreen(this.minecraft.player);
         this.inventoryPreview.init(this.width, this.height);
      }
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      graphics.fill(0, 0, this.width, this.height, -1610612736);
   }

   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      graphics.fill(0, 0, this.width, this.height, -1610612736);
      int centerX = this.width / 2;
      int previewX = this.inventoryLeft();
      int previewY = this.inventoryTop();
      if (this.target == Target.BOOK_BUTTON && this.inventoryPreview != null) {
         graphics.blit(RenderPipelines.GUI_TEXTURED, INVENTORY, previewX, previewY, 0.0F, 0.0F, INVENTORY_WIDTH, INVENTORY_HEIGHT, INVENTORY_WIDTH, INVENTORY_HEIGHT);
         this.inventoryPreview.extractRenderState(graphics, mouseX, mouseY, partialTick);
      }
      graphics.text(this.font, Component.translatable("ui.boundless.settings.position.title"), centerX - 42, 18, -1, false);
      graphics.text(this.font, Component.translatable("ui.boundless.settings.position.subtitle"), centerX - 80, 32, -1, false);

      int nodeX;
      int nodeY;
      int nodeWidth;
      int nodeHeight;
      if (this.target == Target.BOOK_BUTTON) {
         nodeX = previewX + this.positionX;
         nodeY = previewY + this.positionY;
         nodeWidth = BOOK_BUTTON_SIZE;
         nodeHeight = BOOK_BUTTON_SIZE;
         graphics.blit(RenderPipelines.GUI_TEXTURED, BOOK, nodeX, nodeY, 0.0F, 0.0F, BOOK_BUTTON_SIZE, BOOK_BUTTON_SIZE, BOOK_BUTTON_SIZE, BOOK_BUTTON_SIZE);
      } else {
         nodeWidth = 106;
         nodeHeight = 22;
         nodeX = this.percentToPixels(this.positionX, this.width - nodeWidth);
         nodeY = this.percentToPixels(this.positionY, this.height - nodeHeight);
         graphics.blit(RenderPipelines.GUI_TEXTURED, this.target == Target.PINNED_HUD ? PINNED : TOAST, nodeX, nodeY, 0.0F, 0.0F, nodeWidth, nodeHeight, nodeWidth, nodeHeight);
      }

      graphics.blit(RenderPipelines.GUI_TEXTURED, MOVE, nodeX + nodeWidth / 2 - 5, nodeY + nodeHeight / 2 - 5, 0.0F, 0.0F, 10, 10, 10, 10);
      int buttonX = centerX - 30;
      int buttonY = this.height - 32;
      Identifier buttonTexture = mouseX >= buttonX && mouseX < buttonX + 60 && mouseY >= buttonY && mouseY < buttonY + 20 ? BUTTON_HOVER : BUTTON;
      graphics.blitSprite(RenderPipelines.GUI_TEXTURED, buttonTexture, buttonX, buttonY, 60, 20);
      Component done = Component.translatable("ui.boundless.settings.position.done");
      graphics.text(this.font, done, buttonX + (60 - this.font.width(done)) / 2, buttonY + 6, -1, false);
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (event.button() != 1) {
         return false;
      }

      if (event.y() >= this.height - 32 && event.y() < this.height - 12 && event.x() >= this.width / 2 - 30 && event.x() < this.width / 2 + 30) {
         this.finish();
         return true;
      }

      int width = this.target == Target.BOOK_BUTTON ? 20 : 106;
      int height = this.target == Target.BOOK_BUTTON ? 20 : 22;
      int x;
      int y;
      if (this.target == Target.BOOK_BUTTON) {
         x = this.inventoryLeft() + this.positionX;
         y = this.inventoryTop() + this.positionY;
      } else {
         x = this.percentToPixels(this.positionX, this.width - width);
         y = this.percentToPixels(this.positionY, this.height - height);
      }

      if (event.x() >= x && event.x() < x + width && event.y() >= y && event.y() < y + height) {
         this.dragging = true;
         this.dragOffsetX = (int)event.x() - x;
         this.dragOffsetY = (int)event.y() - y;
         return true;
      }

      return true;
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (!this.dragging || event.button() != 1) {
         return false;
      }

      int width = this.target == Target.BOOK_BUTTON ? 20 : 106;
      int height = this.target == Target.BOOK_BUTTON ? 20 : 22;
      int x = (int)event.x() - this.dragOffsetX;
      int y = (int)event.y() - this.dragOffsetY;
      if (this.target == Target.BOOK_BUTTON) {
         this.positionX = Math.max(0, Math.min(INVENTORY_WIDTH - width, x - this.inventoryLeft()));
         this.positionY = Math.max(0, Math.min(INVENTORY_HEIGHT - height, y - this.inventoryTop()));
      } else {
         this.positionX = Math.max(0, Math.min(10000, Math.round((float)x * 10000.0F / Math.max(1, this.width - width))));
         this.positionY = Math.max(0, Math.min(10000, Math.round((float)y * 10000.0F / Math.max(1, this.height - height))));
      }

      return true;
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (event.button() == 1) {
         this.dragging = false;
         return true;
      }

      return false;
   }

   private int percentToPixels(int percent, int available) {
      return Math.round(Math.max(0, Math.min(10000, percent)) * Math.max(0, available) / 10000.0F);
   }

   private int inventoryLeft() {
      if (this.inventoryPreview != null) {
         return this.inventoryPreview.getLeftPos();
      }

      return (this.width - INVENTORY_WIDTH) / 2;
   }

   private int inventoryTop() {
      if (this.inventoryPreview != null) {
         return this.inventoryPreview.getTopPos();
      }

      return (this.height - INVENTORY_HEIGHT) / 2;
   }

   private void finish() {
      if (this.save != null) {
         this.save.accept(this.positionX, this.positionY);
      }

      Minecraft.getInstance().gui.setScreen(this.parent);
   }

   public void onClose() {
      Minecraft.getInstance().gui.setScreen(this.parent);
   }
}
