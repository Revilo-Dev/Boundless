package net.revilodev.boundless.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.editor.QuestEditorTooltips;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestTracker;

public final class CategoryTabsWidget extends AbstractWidget {
   private static final Identifier TAB = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab.png");
   private static final Identifier TAB_SELECTED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab_selected.png");
   private static final Identifier TAB_RIGHT = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab-right.png");
   private static final Identifier TAB_SELECTED_RIGHT = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab_selected-right.png");
   private static final Identifier MOVE_DOWN = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/arrow_down.png");
   private static final Identifier MOVE_UP = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/arrow_up.png");
   private static final Identifier MOVE_DOWN_HIGHLIGHTED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/arrow_down-highlighted.png");
   private static final Identifier MOVE_UP_HIGHLIGHTED = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/arrow_up-highlighted.png");
   private static final Identifier ATTENTION = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/attention.png");
   private static final int PAGE_SIZE = 5;
   private static final int CONTROL_ICON_BASE = 16;
   private static final float CONTROL_ICON_SCALE = 1.0F;
   private static final int CONTROL_ICON = 16;
   private static final int CONTROL_GAP = 3;
   private static final int CONTROL_X_SHIFT = 3;
   private final Minecraft mc = Minecraft.getInstance();
   private final Consumer<String> onSelect;
   private final List<QuestData.Category> categories = new ArrayList<>();
   private String selected = "";
   private int firstVisibleIndex = 0;
   private static final int TAB_W = 35;
   private static final int TAB_H = 27;
   private int cellW = 35;
   private int cellH = 27;
   private int gap = 2;
   private Component pendingTooltip;
   private int pendingTooltipX;
   private int pendingTooltipY;
   private boolean mirrored;

   private int tabRenderX() {
      return this.getX() + Math.max(0, this.width - this.cellW);
   }

   public CategoryTabsWidget(int x, int y, int w, int h, Consumer<String> onSelect) {
      super(x, y, w, h, Component.empty());
      this.onSelect = onSelect;
   }

   public void setBounds(int x, int y, int w, int h) {
      this.setX(x);
      this.setY(y);
      this.width = w;
      this.height = h;
   }

   public void setMirrored(boolean mirrored) {
      this.mirrored = mirrored;
   }

   public void setCategories(List<QuestData.Category> list) {
      this.categories.clear();

      for (QuestData.Category c : list) {
         if (c != null
            && !"all".equalsIgnoreCase(c.id)
            && !Config.isCategoryDisabled(c.id)
            && (this.mc.player == null || QuestData.isCategoryUnlocked(c, this.mc.player))) {
            this.categories.add(c);
         }
      }

      if (this.categories.isEmpty()) {
         this.selected = "";
         this.firstVisibleIndex = 0;
      } else {
         boolean hasSelected = false;

         for (QuestData.Category c : this.categories) {
            if (c.id.equalsIgnoreCase(this.selected)) {
               hasSelected = true;
               break;
            }
         }

         if (!hasSelected) {
            this.selected = this.categories.get(0).id;
         }

         this.ensureSelectedVisible();
      }
   }

   public void setSelected(String id) {
      this.selected = id == null ? "" : id;
      this.ensureSelectedVisible();
   }

   public String getSelectedId() {
      return this.selected;
   }

   public String getSelectedName() {
      if (this.selected != null && !this.selected.isBlank()) {
         for (QuestData.Category c : this.categories) {
            if (c.id.equalsIgnoreCase(this.selected)) {
               return c.name;
            }
         }

         return "";
      } else {
         return "";
      }
   }

   public String selectFirstCategory() {
      if (this.categories.isEmpty()) {
         this.selected = "";
         this.firstVisibleIndex = 0;
         return "";
      } else {
         this.selected = this.categories.get(0).id;
         this.ensureSelectedVisible();
         return this.selected;
      }
   }

   public void renderHoverTooltipOnTop(GuiGraphicsExtractor gg) {
      if (this.pendingTooltip != null) {
         gg.pose().pushMatrix();
         gg.nextStratum();
         QuestEditorTooltips.render(gg, this.mc.font, this.pendingTooltip, this.pendingTooltipX, this.pendingTooltipY);
         gg.pose().popMatrix();
         this.pendingTooltip = null;
      }
   }

   protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      if (this.visible) {
         this.pendingTooltip = null;
         int visibleCount = this.visibleTabCount();
         if (visibleCount > 0) {
            this.clampFirstVisible();
            int x = this.tabRenderX();
            int y = this.getY();
            int start = this.firstVisibleIndex;
            int end = Math.min(this.categories.size(), start + visibleCount);

            for (int idx = start; idx < end; idx++) {
               QuestData.Category c = this.categories.get(idx);
               int i = idx - start;
               int top = y + i * (this.cellH + this.gap);
               boolean sel = !this.selected.isBlank() && c.id.equalsIgnoreCase(this.selected);
               Identifier tex = this.mirrored ? (sel ? TAB_SELECTED_RIGHT : TAB_RIGHT) : (sel ? TAB_SELECTED : TAB);
               int renderX = x + 2 - (sel ? 1 : 0);
               gg.blit(RenderPipelines.GUI_TEXTURED, tex, renderX, top, 0.0F, 0.0F, 35, 27, 35, 27);
               c.iconItem().ifPresent(it -> gg.item(new ItemStack(it), renderX + 10, top + 5));
               if (this.hasRedeemableQuest(c)) {
                  int attentionX = renderX + (this.mirrored ? 4 : 27);
                  gg.blit(RenderPipelines.GUI_TEXTURED, ATTENTION, attentionX, top + 2, 0.0F, 0.0F, 4, 11, 4, 11);
               }

               boolean hover = mouseX >= x && mouseX < x + this.cellW && mouseY >= top && mouseY < top + this.cellH;
               if (hover) {
                  this.pendingTooltip = QuestTextFormatting.component(c.name, 16777215);
                  this.pendingTooltipX = mouseX;
                  this.pendingTooltipY = mouseY;
               }
            }

            this.renderScrollControls(gg, mouseX, mouseY, visibleCount);
         }
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      double mouseX = event.x();
      double mouseY = event.y();
      int button = event.button();
      if (this.visible && this.active) {
         if (button != 1) {
            return false;
         }

         int visibleCount = this.visibleTabCount();
         if (visibleCount <= 0) {
            return false;
         }

         this.clampFirstVisible();
         int x = this.tabRenderX();
         int y = this.getY();
         int start = this.firstVisibleIndex;
         int end = Math.min(this.categories.size(), start + visibleCount);

         for (int idx = start; idx < end; idx++) {
            int i = idx - start;
            int top = y + i * (this.cellH + this.gap);
            if (mouseX >= x && mouseX < x + this.cellW && mouseY >= top && mouseY < top + this.cellH) {
               String id = this.categories.get(idx).id;
               this.selected = id;
               if (this.onSelect != null) {
                  this.onSelect.accept(id);
               }

               return true;
            }
         }

         if (this.categories.size() > 5) {
            if (this.isOverUp(mouseX, mouseY) && this.firstVisibleIndex > 0) {
               this.firstVisibleIndex--;
               return true;
            }

            if (this.isOverDown(mouseX, mouseY, visibleCount) && this.firstVisibleIndex < this.maxFirstVisibleIndex()) {
               this.firstVisibleIndex++;
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (this.visible && this.active && this.categories.size() > 5 && scrollY != 0.0 && this.isMouseOver(mouseX, mouseY)) {
         int previous = this.firstVisibleIndex;
         this.firstVisibleIndex += scrollY > 0.0 ? -1 : 1;
         this.clampFirstVisible();
         return previous != this.firstVisibleIndex;
      } else {
         return false;
      }
   }

   public boolean isMouseOver(double mouseX, double mouseY) {
      int visibleCount = this.visibleTabCount();
      int left = this.tabRenderX();
      int top = this.categories.size() > 5 ? this.upControlY() : this.getY();
      int bottom = this.categories.size() > 5 ? this.downControlY(visibleCount) + 16 : this.getY() + visibleCount * (this.cellH + this.gap);
      return this.visible && mouseX >= left && mouseX < left + this.cellW && mouseY >= top && mouseY < bottom;
   }

   private int visibleTabCount() {
      return 5;
   }

   private int maxFirstVisibleIndex() {
      return Math.max(0, this.categories.size() - 5);
   }

   private void clampFirstVisible() {
      this.firstVisibleIndex = Math.max(0, Math.min(this.firstVisibleIndex, this.maxFirstVisibleIndex()));
   }

   private void ensureSelectedVisible() {
      if (this.selected != null && !this.selected.isBlank() && !this.categories.isEmpty()) {
         int selectedIndex = -1;

         for (int i = 0; i < this.categories.size(); i++) {
            if (this.categories.get(i).id.equalsIgnoreCase(this.selected)) {
               selectedIndex = i;
               break;
            }
         }

         if (selectedIndex < 0) {
            this.clampFirstVisible();
         } else {
            if (selectedIndex < this.firstVisibleIndex) {
               this.firstVisibleIndex = selectedIndex;
            } else if (selectedIndex >= this.firstVisibleIndex + 5) {
               this.firstVisibleIndex = selectedIndex - 5 + 1;
            }

            this.clampFirstVisible();
         }
      } else {
         this.clampFirstVisible();
      }
   }

   private void renderScrollControls(GuiGraphicsExtractor gg, int mouseX, int mouseY, int visibleCount) {
      if (this.categories.size() > 5) {
         int iconX = this.controlsIconX();
         int upY = this.upControlY();
         int downY = this.downControlY(visibleCount);
         boolean hoverUp = this.isOverUp(mouseX, mouseY);
         boolean hoverDown = this.isOverDown(mouseX, mouseY, visibleCount);
         this.drawScaledIcon(gg, hoverUp ? MOVE_UP_HIGHLIGHTED : MOVE_UP, iconX, upY);
         this.drawScaledIcon(gg, hoverDown ? MOVE_DOWN_HIGHLIGHTED : MOVE_DOWN, iconX, downY);
         if (this.hasRedeemableQuestBefore(this.firstVisibleIndex)) {
            gg.blit(RenderPipelines.GUI_TEXTURED, ATTENTION, iconX + 16 + 1, upY - 1, 0.0F, 0.0F, 4, 11, 4, 11);
         }

         if (this.hasRedeemableQuestAfter(this.firstVisibleIndex + visibleCount)) {
            gg.blit(RenderPipelines.GUI_TEXTURED, ATTENTION, iconX + 16 + 1, downY - 1, 0.0F, 0.0F, 4, 11, 4, 11);
         }

         if (hoverUp && this.firstVisibleIndex > 0) {
            this.pendingTooltip = Component.translatable("ui.boundless.pagination.previous");
            this.pendingTooltipX = mouseX;
            this.pendingTooltipY = mouseY;
         } else if (hoverDown && this.firstVisibleIndex < this.maxFirstVisibleIndex()) {
            this.pendingTooltip = Component.translatable("ui.boundless.pagination.next");
            this.pendingTooltipX = mouseX;
            this.pendingTooltipY = mouseY;
         }
      }
   }

   private boolean isOverUp(double mouseX, double mouseY) {
      int iconX = this.controlsIconX();
      int controlsY = this.upControlY();
      return mouseX >= iconX && mouseX < iconX + 16 && mouseY >= controlsY && mouseY < controlsY + 16;
   }

   private boolean isOverDown(double mouseX, double mouseY, int visibleCount) {
      int iconX = this.controlsIconX();
      int downY = this.downControlY(visibleCount);
      return mouseX >= iconX && mouseX < iconX + 16 && mouseY >= downY && mouseY < downY + 16;
   }

   private int controlsIconX() {
      return this.tabRenderX() + (this.cellW - 16) / 2 + 3;
   }

   private int upControlY() {
      return this.getY() - 16 - 3;
   }

   private int downControlY(int visibleCount) {
      return this.getY() + visibleCount * (this.cellH + this.gap) + 1;
   }

   private boolean hasRedeemableQuestBefore(int endExclusive) {
      for (int index = 0; index < Math.min(endExclusive, this.categories.size()); index++) {
         if (this.hasRedeemableQuest(this.categories.get(index))) {
            return true;
         }
      }

      return false;
   }

   private boolean hasRedeemableQuestAfter(int startInclusive) {
      for (int index = Math.max(0, startInclusive); index < this.categories.size(); index++) {
         if (this.hasRedeemableQuest(this.categories.get(index))) {
            return true;
         }
      }

      return false;
   }

   private boolean hasRedeemableQuest(QuestData.Category category) {
      if (category != null && this.mc.player != null) {
         for (QuestData.Quest quest : QuestData.all()) {
            if (quest != null && category.id.equalsIgnoreCase(quest.category)) {
               QuestTracker.Status status = QuestTracker.getStatus(quest, this.mc.player);
               if (status != QuestTracker.Status.REDEEMED
                  && status != QuestTracker.Status.REJECTED
                  && QuestTracker.dependenciesMet(quest, this.mc.player)
                  && (QuestTracker.isReady(quest, this.mc.player) || QuestTracker.canAcknowledge(quest, this.mc.player))) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private void drawScaledIcon(GuiGraphicsExtractor gg, Identifier tex, int x, int y) {
      gg.pose().pushMatrix();
      gg.pose().translate(x, y);
      gg.pose().scale(1.0F, 1.0F);
      gg.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0.0F, 0.0F, 16, 16, 16, 16);
      gg.pose().popMatrix();
   }

   protected void updateWidgetNarration(NarrationElementOutput narration) {
   }
}
