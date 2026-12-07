package net.revilodev.boundless.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.editor.QuestEditorTooltips;

public final class QuestFilterBar extends AbstractWidget {
   private static final int BTN_W = 20;
   private static final int BTN_H = 20;
   private static final int BTN_GAP = 2;
   private static final int TAB_W = 32;
   private static final int TAB_H = 32;
   private static final int TAB_SELECTED_H = 35;
   private static final int GAP = -2;
   private static final int BAR_H = 35;
   private static final int SIDE_GAP = 1;
   private static final Identifier TEX_COMPLETE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-completed.png");
   private static final Identifier TEX_COMPLETE_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-completed-pulled.png");
   private static final Identifier TEX_COMPLETE_SELECTED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-completed-selected.png");
   private static final Identifier TEX_REJECT = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-trash.png");
   private static final Identifier TEX_REJECT_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-trash-pulled.png");
   private static final Identifier TEX_REJECT_SELECTED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-trash-select.png");
   private static final Identifier TEX_LOCKED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-locked.png");
   private static final Identifier TEX_LOCKED_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-locked-pulled.png");
   private static final Identifier TEX_LOCKED_SELECTED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-locked-selected.png");
   private static final Identifier TEX_SETTINGS = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-settings.png");
   private static final Identifier TEX_SETTINGS_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/pull-tab-settings-pulled.png");
   private static final Identifier BTN_COMPLETE = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_complete.png");
   private static final Identifier BTN_COMPLETE_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_complete_hovered.png");
   private static final Identifier BTN_COMPLETE_DISABLED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_complete_disabled.png");
   private static final Identifier BTN_REJECT = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject.png");
   private static final Identifier BTN_REJECT_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject_hovered.png");
   private static final Identifier BTN_REJECT_DISABLED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_reject_disabled.png");
   private static final Identifier BTN_LOCKED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_locked.png");
   private static final Identifier BTN_LOCKED_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_locked_hovered.png");
   private static final Identifier BTN_LOCKED_DISABLED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/button_locked_disabled.png");
   private static boolean showCompleted = false;
   private static boolean showRejected = false;
   private static boolean showLocked = true;
   private static boolean treeShowCompleted = true;
   private static boolean treeShowRejected = false;
   private static boolean treeShowLocked = true;
   private final Runnable onSettings;
   private boolean treeMode;
   private Component pendingTooltip;
   private int pendingTooltipX;
   private int pendingTooltipY;

   public QuestFilterBar(int x, int y) {
      this(x, y, null);
   }

   public QuestFilterBar(int x, int y, Runnable onSettings) {
      super(x, y, 92, 35, Component.empty());
      this.onSettings = onSettings;
   }

   public static boolean allowCompleted() {
      return showCompleted;
   }

   public static boolean allowRejected() {
      return showRejected;
   }

   public static boolean allowLocked() {
      return showLocked;
   }

   public static boolean treeAllowCompleted() {
      return treeShowCompleted;
   }

   public static boolean treeAllowRejected() {
      return treeShowRejected;
   }

   public static boolean treeAllowLocked() {
      return treeShowLocked;
   }

   public void setTreeMode(boolean treeMode) {
      this.treeMode = treeMode;
   }

   private boolean completedState() {
      return this.treeMode ? treeShowCompleted : showCompleted;
   }

   private boolean rejectedState() {
      return this.treeMode ? treeShowRejected : showRejected;
   }

   private boolean lockedState() {
      return this.treeMode ? treeShowLocked : showLocked;
   }

   private void toggleCompleted() {
      if (this.treeMode) {
         treeShowCompleted = !treeShowCompleted;
      } else {
         showCompleted = !showCompleted;
      }
   }

   private void toggleRejected() {
      if (this.treeMode) {
         treeShowRejected = !treeShowRejected;
      } else {
         showRejected = !showRejected;
      }
   }

   private void toggleLocked() {
      if (this.treeMode) {
         treeShowLocked = !treeShowLocked;
      } else {
         showLocked = !showLocked;
      }
   }

   public void setBounds(int x, int y, int w, int h) {
      this.setX(x);
      this.setY(y);
      this.width = w;
      this.height = h;
   }

   public int getPreferredWidth() {
      if (Config.displayFiltersAsButtons()) {
         return 64;
      }

      int count = this.showSettingsButton() ? 4 : 3;
      return 32 * count + -2 * (count - 1);
   }

   public int getPreferredHeight() {
      return Config.displayFiltersAsButtons() ? 20 : 35;
   }

   protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      this.pendingTooltip = null;
      if (!Config.hideFilters()) {
         if (Config.displayFiltersAsButtons()) {
            this.renderAsButtons(gg, mouseX, mouseY);
         } else {
            int bx = this.getX();
            int by = this.getY();
            this.drawButton(
               gg,
               bx,
               by,
               this.completedState(),
               TEX_COMPLETE,
               TEX_COMPLETE_HOVER,
               TEX_COMPLETE_SELECTED,
               Component.translatable("ui.boundless.filter.show_redeemed"),
               mouseX,
               mouseY
            );
            bx += 30;
            this.drawButton(
               gg,
               bx,
               by,
               this.rejectedState(),
               TEX_REJECT,
               TEX_REJECT_HOVER,
               TEX_REJECT_SELECTED,
               Component.translatable("ui.boundless.filter.show_rejected"),
               mouseX,
               mouseY
            );
            bx += 30;
            this.drawButton(
               gg,
               bx,
               by,
               this.lockedState(),
               TEX_LOCKED,
               TEX_LOCKED_HOVER,
               TEX_LOCKED_SELECTED,
               Component.translatable("ui.boundless.filter.show_locked"),
               mouseX,
               mouseY
            );
            bx += 30;
            if (this.showSettingsButton()) {
               this.drawHoverButton(gg, bx, by, TEX_SETTINGS, TEX_SETTINGS_HOVER, Component.translatable("ui.boundless.settings"), mouseX, mouseY);
            }
         }
      }
   }

   private void renderAsButtons(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      int x = this.getX();
      int y = this.getY();
      this.drawSquareButton(
         gg,
         x,
         y,
         this.completedState(),
         BTN_COMPLETE,
         BTN_COMPLETE_HOVER,
         BTN_COMPLETE_DISABLED,
         Component.translatable("ui.boundless.filter.show_redeemed"),
         mouseX,
         mouseY
      );
      x += 22;
      this.drawSquareButton(
         gg,
         x,
         y,
         this.rejectedState(),
         BTN_REJECT,
         BTN_REJECT_HOVER,
         BTN_REJECT_DISABLED,
         Component.translatable("ui.boundless.filter.show_rejected"),
         mouseX,
         mouseY
      );
      x += 22;
      this.drawSquareButton(
         gg,
         x,
         y,
         this.lockedState(),
         BTN_LOCKED,
         BTN_LOCKED_HOVER,
         BTN_LOCKED_DISABLED,
         Component.translatable("ui.boundless.filter.show_locked"),
         mouseX,
         mouseY
      );
   }

   private void drawButton(
      GuiGraphicsExtractor gg,
      int x,
      int y,
      boolean state,
      Identifier normal,
      Identifier pulled,
      Identifier selected,
      Component tooltip,
      int mouseX,
      int mouseY
   ) {
      boolean hover = mouseX >= x && mouseX < x + 32 && mouseY >= y && mouseY < y + 35;
      Identifier tex = state ? selected : (hover ? pulled : normal);
      int h = state ? 35 : 32;
      int drawY = y + 35 - h;
      gg.blit(RenderPipelines.GUI_TEXTURED, tex, x, drawY, 0.0F, 0.0F, 32, h, 32, h);
      if (hover) {
         this.queueTooltip(tooltip, mouseX, mouseY);
      }
   }

   private void drawHoverButton(GuiGraphicsExtractor gg, int x, int y, Identifier normal, Identifier hoverTex, Component tooltip, int mouseX, int mouseY) {
      boolean hover = mouseX >= x && mouseX < x + 32 && mouseY >= y && mouseY < y + 35;
      Identifier tex = hover ? hoverTex : normal;
      int drawY = y + 35 - 32;
      gg.blit(RenderPipelines.GUI_TEXTURED, tex, x, drawY, 0.0F, 0.0F, 32, 32, 32, 32);
      if (hover) {
         this.queueTooltip(tooltip, mouseX, mouseY);
      }
   }

   private void drawSquareButton(
      GuiGraphicsExtractor gg,
      int x,
      int y,
      boolean state,
      Identifier enabled,
      Identifier hovered,
      Identifier disabled,
      Component tooltip,
      int mouseX,
      int mouseY
   ) {
      boolean hover = mouseX >= x && mouseX < x + 20 && mouseY >= y && mouseY < y + 20;
      Identifier tex = state ? (hover ? hovered : enabled) : disabled;
      gg.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 0.0F, 0.0F, 20, 20, 20, 20);
      if (hover) {
         this.queueTooltip(tooltip, mouseX, mouseY);
      }
   }

   public void renderHoverTooltipOnTop(GuiGraphicsExtractor gg) {
      if (this.pendingTooltip != null) {
         QuestEditorTooltips.render(gg, Minecraft.getInstance().font, this.pendingTooltip, this.pendingTooltipX, this.pendingTooltipY);
         this.pendingTooltip = null;
      }
   }

   private void queueTooltip(Component tooltip, int mouseX, int mouseY) {
      this.pendingTooltip = tooltip;
      this.pendingTooltipX = mouseX;
      this.pendingTooltipY = mouseY;
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mx = event.x();
      double my = event.y();
      int button = event.button();
      if (!this.visible || !this.active) {
         return false;
      }

      if (button != 1) {
         return false;
      }

      if (Config.hideFilters()) {
         return false;
      }

      if (Config.displayFiltersAsButtons()) {
         int bx = this.getX();
         int by = this.getY();
         if (this.hitSquare(mx, my, bx, by)) {
            this.toggleCompleted();
            return true;
         } else {
            bx += 22;
            if (this.hitSquare(mx, my, bx, by)) {
               this.toggleRejected();
               return true;
            } else {
               bx += 22;
               if (this.hitSquare(mx, my, bx, by)) {
                  this.toggleLocked();
                  return true;
               } else {
                  return false;
               }
            }
         }
      } else {
         int bx = this.getX();
         int by = this.getY();
         if (this.hit(mx, my, bx, by)) {
            this.toggleCompleted();
            return true;
         }

         bx += 30;
         if (this.hit(mx, my, bx, by)) {
            this.toggleRejected();
            return true;
         }

         bx += 30;
         if (this.hit(mx, my, bx, by)) {
            this.toggleLocked();
            return true;
         }

         bx += 30;
         if (this.showSettingsButton() && this.hit(mx, my, bx, by)) {
            if (this.onSettings != null) {
               this.onSettings.run();
            }

            return true;
         } else {
            return false;
         }
      }
   }

   private boolean hit(double mx, double my, int x, int y) {
      return mx >= x && mx < x + 32 && my >= y && my < y + 35;
   }

   private boolean hitSquare(double mx, double my, int x, int y) {
      return mx >= x && mx < x + 20 && my >= y && my < y + 20;
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }

   private boolean showSettingsButton() {
      if (this.onSettings == null) {
         return false;
      }

      LocalPlayer player = Minecraft.getInstance().player;
      return player != null;
   }
}
