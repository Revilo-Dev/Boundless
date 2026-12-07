package net.revilodev.boundless.client.editor;

import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

public final class QuestEditorItemPickerRenderer {
   private static final Identifier VANILLA_BUTTON_SPRITE = Identifier.withDefaultNamespace("widget/button");
   private static final Identifier VANILLA_BUTTON_DISABLED_SPRITE = Identifier.withDefaultNamespace("widget/button_disabled");
   private static final Identifier TAB_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab.png");
   private static final Identifier TAB_SELECTED_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab_selected.png");
   private static final Identifier BROWSER_GUI_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/browser-gui.png");
   private static final Identifier BROWSER_SLOT_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/slot.png");
   private static final Identifier BROWSER_TAB_INVENTORY_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/inventory.png");
   private static final Identifier BROWSER_TAB_SEARCH_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/search.png");
   private static final Identifier QUEST_TAB_SCROLL_ICON_TEX = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/scroll-icon.png");
   private static final int TAB_W = 35;
   private static final int TAB_H = 27;
   private static final int TAB_GAP = 3;
   private static final int ITEM_PICKER_W = 172;
   private static final int ITEM_PICKER_H = 112;
   private static final int ITEM_PICKER_Y_OFFSET = -14;
   private static final int ITEM_PICKER_CLOSE_SIZE = 13;
   private static final int ITEM_PICKER_CLOSE_OFFSET = 4;
   private static final int ITEM_PICKER_SEARCH_X = 19;
   private static final int ITEM_PICKER_SEARCH_Y = 94;
   private static final int ITEM_PICKER_SEARCH_W = 146;
   private static final int ITEM_PICKER_GRID_X = 5;
   private static final int ITEM_PICKER_GRID_Y = 19;
   private static final int ITEM_PICKER_CELL = 18;
   private static final int ITEM_PICKER_COLS = 9;
   private static final int ITEM_PICKER_ROWS = 4;
   private static final int ITEM_PICKER_SIDE_TAB_X = -31;
   private static final int ITEM_PICKER_SIDE_TAB_Y = 17;
   private static final int ITEM_PICKER_SIDE_TAB_ICON_SIZE = 16;

   private QuestEditorItemPickerRenderer() {
   }

   public static int pickerX(int screenWidth) {
      return (screenWidth - 172) / 2;
   }

   public static int pickerY(int screenHeight) {
      return Math.max(8, (screenHeight - 112) / 2 + -14);
   }

   public static int closeX(int pickerX) {
      return pickerX + 172 - 4 - 13;
   }

   public static int closeY(int pickerY) {
      return pickerY + 4;
   }

   public static boolean isPointWithin(double mouseX, double mouseY, int x, int y, int width, int height) {
      return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
   }

   public static boolean isMouseOverSideTab(double mouseX, double mouseY, int pickerX, int pickerY, QuestEditorModels.ItemPickerTab tab, boolean allowsTags) {
      int tabX = sideTabX(pickerX);
      int tabY = sideTabY(pickerY, tab, allowsTags);
      return mouseX >= tabX && mouseX <= tabX + 35 && mouseY >= tabY && mouseY <= tabY + 27;
   }

   public static void render(QuestEditorItemPickerRenderer.RenderRequest request) {
      if (request != null && request.page != null) {
         GuiGraphicsExtractor gg = request.gg;
         Font font = request.font;
         int x = pickerX(request.screenWidth);
         int y = pickerY(request.screenHeight);
         gg.pose().pushMatrix();
         gg.nextStratum();
         gg.blit(RenderPipelines.GUI_TEXTURED, BROWSER_GUI_TEX, x, y, 0.0F, 0.0F, 172, 112, 172, 112);
         String var10000;
         if (request.blockTexturePicker) {
            var10000 = "Block Textures";
         } else if (request.iconPicker) {
            switch (request.itemPickerTab) {
               case EFFECTS:
                  var10000 = "Icons";
                  break;
               case CUSTOM:
                  var10000 = "Custom Assets";
                  break;
               default:
                  var10000 = "Item Icons";
            }
         } else {
            switch (request.pickerMode) {
               case EFFECTS:
                  var10000 = "Effect Browser";
                  break;
               case MOBS:
                  var10000 = "Mob Browser";
                  break;
               default:
                  var10000 = request.itemPickerTab == QuestEditorModels.ItemPickerTab.TAGS ? "Item groups" : "Item Browser";
            }
         }

         String title = var10000;
         gg.text(font, title, x + (172 - font.width(title)) / 2, y + 4, -16777216, false);
         int closeX = closeX(x);
         int closeY = closeY(y);
         String closeText = "X";
         int closeColor = isPointWithin(request.mouseX, request.mouseY, closeX, closeY, 13, 13) ? -34953 : -53200;
         gg.text(font, closeText, closeX + (13 - font.width(closeText)) / 2, closeY + (13 - 9) / 2, closeColor, false);
         if (request.blockTexturePicker) {
            renderSideTab(gg, x, y, QuestEditorModels.ItemPickerTab.CREATIVE, BROWSER_TAB_SEARCH_TEX, 16, 16, request.itemPickerTab, false);
         } else if (request.backgroundAssetPicker) {
            renderSideTab(
               gg,
               x,
               y,
               QuestEditorModels.ItemPickerTab.CUSTOM,
               Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/style-icon.png"),
               16,
               16,
               request.itemPickerTab,
               false
            );
         } else if (request.iconPicker) {
            renderSideTab(gg, x, y, QuestEditorModels.ItemPickerTab.CREATIVE, BROWSER_TAB_SEARCH_TEX, 16, 16, request.itemPickerTab, false);
            renderSideTab(gg, x, y, QuestEditorModels.ItemPickerTab.EFFECTS, QUEST_TAB_SCROLL_ICON_TEX, 16, 16, request.itemPickerTab, false);
            renderSideTab(
               gg,
               x,
               y,
               QuestEditorModels.ItemPickerTab.CUSTOM,
               Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/style-icon.png"),
               16,
               16,
               request.itemPickerTab,
               false
            );
         } else if (request.pickerMode == QuestEditorModels.PickerMode.ITEMS) {
            renderSideTab(gg, x, y, QuestEditorModels.ItemPickerTab.CREATIVE, BROWSER_TAB_SEARCH_TEX, 16, 16, request.itemPickerTab, request.allowsTags);
            if (request.allowsTags) {
               renderSideTab(gg, x, y, QuestEditorModels.ItemPickerTab.TAGS, QUEST_TAB_SCROLL_ICON_TEX, 16, 16, request.itemPickerTab, true);
            }

            renderSideTab(gg, x, y, QuestEditorModels.ItemPickerTab.INVENTORY, BROWSER_TAB_INVENTORY_TEX, 16, 16, request.itemPickerTab, request.allowsTags);
         }

         if (request.searchBox != null && (!request.iconPicker || request.itemPickerTab != QuestEditorModels.ItemPickerTab.CUSTOM)) {
            request.searchBox.setX(x + 19);
            request.searchBox.setY(y + 94 + 1);
            request.searchBox.setWidth(146);
            request.searchBox.setTextColor(-1);
            request.searchBox.visible = true;
         }

         renderGrid(request, x, y);
         if (request.iconPicker && request.itemPickerTab == QuestEditorModels.ItemPickerTab.CUSTOM) {
            renderVanillaFooterButton(gg, font, x + 24, y + 112 + 4, 124, 16, "Open assets folder", true, false);
         }

         if (request.searchBox != null && (!request.iconPicker || request.itemPickerTab != QuestEditorModels.ItemPickerTab.CUSTOM)) {
            request.searchBox.extractRenderState(gg, request.mouseX, request.mouseY, 0.0F);
         }

         renderSideTabTooltip(request, x, y);
         if (request.multiToggleAvailable) {
            renderFooterControls(gg, font, x, y, request.multiSelect, request.pendingSelection);
         }

         gg.pose().popMatrix();
      }
   }

   private static void renderGrid(QuestEditorItemPickerRenderer.RenderRequest request, int x, int y) {
      GuiGraphicsExtractor gg = request.gg;
      Font font = request.font;
      List<ItemStack> items = request.page.items();
      List<String> ids = request.page.ids();
      int gridX = x + 5;
      int gridY = y + 19;
      ItemStack hovered = ItemStack.EMPTY;
      String hoveredId = "";

      for (int i = 0; i < 36; i++) {
         int col = i % 9;
         int row = i / 9;
         int sx = gridX + col * 18;
         int sy = gridY + row * 18;
         boolean cellHover = request.mouseX >= sx && request.mouseX <= sx + 18 && request.mouseY >= sy && request.mouseY <= sy + 18;
         gg.blit(RenderPipelines.GUI_TEXTURED, BROWSER_SLOT_TEX, sx, sy, 0.0F, 0.0F, 18, 18, 18, 18);
         if (i < items.size()) {
            ItemStack stack = items.get(i);
            String selectedId = i < ids.size() ? ids.get(i) : request.selectionId.apply(stack);
            if (request.blockTexturePicker && stack.getItem() instanceof BlockItem blockItem) {
               TextureAtlasSprite sprite = Minecraft.getInstance()
                  .getModelManager()
                  .getBlockStateModelSet()
                  .getParticleMaterial(blockItem.getBlock().defaultBlockState())
                  .sprite();
               gg.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, sx + 1, sy + 1, 16, 16);
            } else if (request.iconPicker && request.itemPickerTab == QuestEditorModels.ItemPickerTab.CUSTOM) {
               Identifier texture = QuestEditorCustomIcons.texture(selectedId);
               if (texture != null) {
                  gg.blit(RenderPipelines.GUI_TEXTURED, texture, sx + 1, sy + 1, 0.0F, 0.0F, 16, 16, 16, 16);
               }
            } else if (request.pickerMode == QuestEditorModels.PickerMode.EFFECTS
               || request.iconPicker && request.itemPickerTab == QuestEditorModels.ItemPickerTab.EFFECTS) {
               String emoji = QuestEditorEmojis.nameFromIconId(selectedId);
               if (emoji != null) {
                  gg.blit(RenderPipelines.GUI_TEXTURED, QuestEditorEmojis.texture(emoji), sx + 1, sy + 1, 0.0F, 0.0F, 16, 16, 16, 16);
               } else {
                  QuestEditorItemIcons.renderEffectPickerIcon(gg, stack, sx + 1, sy + 1);
               }
            } else {
               gg.item(stack, sx + 1, sy + 1);
            }

            if (request.multiSelect && request.pendingSelection.contains(selectedId)) {
               gg.fill(sx + 1, sy + 1, sx + 18 - 1, sy + 18 - 1, 1714922058);
               gg.fill(sx, sy, sx + 18, sy + 1, -8585348);
               gg.fill(sx, sy + 18 - 1, sx + 18, sy + 18, -8585348);
               gg.fill(sx, sy, sx + 1, sy + 18, -8585348);
               gg.fill(sx + 18 - 1, sy, sx + 18, sy + 18, -8585348);
            }

            if (cellHover) {
               hovered = stack;
               hoveredId = selectedId;
            }
         }
      }

      renderHoveredTooltip(request, font, hovered, hoveredId);
   }

   private static void renderHoveredTooltip(QuestEditorItemPickerRenderer.RenderRequest request, Font font, ItemStack hovered, String hoveredId) {
      if (!hovered.isEmpty()) {
         if (request.iconPicker && request.itemPickerTab == QuestEditorModels.ItemPickerTab.CUSTOM) {
            QuestEditorTooltips.render(
               request.gg, font, Component.literal(hoveredId.substring("boundless:custom_assets/".length())), request.mouseX, request.mouseY
            );
         } else {
            if (QuestEditorEmojis.nameFromIconId(hoveredId) != null) {
               return;
            }

            if (request.pickerMode == QuestEditorModels.PickerMode.ITEMS && request.itemPickerTab == QuestEditorModels.ItemPickerTab.TAGS && request.allowsTags
               )
             {
               QuestEditorTooltips.render(request.gg, font, Component.literal(hoveredId), request.mouseX, request.mouseY);
            } else if (request.pickerMode == QuestEditorModels.PickerMode.MOBS) {
               QuestEditorTooltips.render(request.gg, font, QuestEditorItemIcons.mobDisplayNameForMobId(hoveredId), request.mouseX, request.mouseY);
            } else if (request.pickerMode == QuestEditorModels.PickerMode.EFFECTS) {
               QuestEditorTooltips.render(
                  request.gg, font, QuestEditorItemIcons.effectDisplayNameForPickerItem(hovered, request.effectIds), request.mouseX, request.mouseY
               );
            } else {
               request.gg.pose().pushMatrix();
               request.gg.nextStratum();
               QuestEditorTooltips.renderItem(request.gg, font, hovered, request.mouseX, request.mouseY);
               request.gg.pose().popMatrix();
            }
         }
      }
   }

   private static void renderSideTabTooltip(QuestEditorItemPickerRenderer.RenderRequest request, int pickerX, int pickerY) {
      if (request.blockTexturePicker) {
         if (isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CREATIVE, false)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("Full block textures"), request.mouseX, request.mouseY);
         }
      } else if (request.backgroundAssetPicker) {
         if (isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CUSTOM, false)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("Custom background assets"), request.mouseX, request.mouseY);
         }
      } else if (request.iconPicker) {
         if (isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CREATIVE, false)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("Items"), request.mouseX, request.mouseY);
         } else if (isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.EFFECTS, false)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("Icons"), request.mouseX, request.mouseY);
         } else if (isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CUSTOM, false)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("Custom Assets"), request.mouseX, request.mouseY);
         }
      } else if (request.pickerMode == QuestEditorModels.PickerMode.ITEMS) {
         if (isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CREATIVE, request.allowsTags)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("All Items"), request.mouseX, request.mouseY);
         } else if (request.allowsTags && isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.TAGS, true)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("Item Tags"), request.mouseX, request.mouseY);
         } else if (isMouseOverSideTab(request.mouseX, request.mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.INVENTORY, request.allowsTags)) {
            QuestEditorTooltips.render(request.gg, request.font, Component.literal("Inventory"), request.mouseX, request.mouseY);
         }
      }
   }

   private static void renderFooterControls(GuiGraphicsExtractor gg, Font font, int pickerX, int pickerY, boolean multiSelect, Set<String> pendingSelection) {
      int toggleX = pickerX + 6;
      int footerY = pickerY + 112 + 4;
      int doneX = pickerX + 172 - 62;
      renderVanillaFooterButton(gg, font, toggleX, footerY, 86, 16, "Select Multiple", true, multiSelect);
      renderVanillaFooterButton(gg, font, doneX, footerY, 56, 16, "Done", !pendingSelection.isEmpty(), false);
      if (!pendingSelection.isEmpty()) {
         String countText = Integer.toString(pendingSelection.size());
         gg.text(font, countText, doneX + 4, footerY + 4, -1, false);
      }
   }

   private static void renderVanillaFooterButton(
      GuiGraphicsExtractor gg, Font font, int x, int y, int width, int height, String text, boolean enabled, boolean selected
   ) {
      Identifier sprite = enabled ? VANILLA_BUTTON_SPRITE : VANILLA_BUTTON_DISABLED_SPRITE;
      gg.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
      if (selected) {
         gg.fill(x + 1, y + 1, x + width - 1, y + height - 1, 1714922058);
      }

      int textColor = enabled ? -1 : -6250336;
      int textX = x + (width - font.width(text)) / 2;
      int textY = y + (height - 8) / 2;
      gg.text(font, text, textX, textY, textColor, false);
   }

   private static void renderSideTab(
      GuiGraphicsExtractor gg,
      int pickerX,
      int pickerY,
      QuestEditorModels.ItemPickerTab tab,
      Identifier icon,
      int iconTexW,
      int iconTexH,
      QuestEditorModels.ItemPickerTab selectedTab,
      boolean allowsTags
   ) {
      boolean selected = selectedTab == tab;
      int tabX = sideTabX(pickerX);
      int tabY = sideTabY(pickerY, tab, allowsTags);
      int renderX = tabX + 1 - (selected ? 1 : 0);
      gg.blit(RenderPipelines.GUI_TEXTURED, selected ? TAB_SELECTED_TEX : TAB_TEX, renderX, tabY, 0.0F, 0.0F, 35, 27, 35, 27);
      int iconSize = Math.min(16, Math.min(iconTexW, iconTexH));
      int iconX = renderX + (35 - iconSize) / 2;
      int iconY = tabY + (27 - iconSize) / 2;
      blitScaled(gg, icon, iconX, iconY, iconSize, iconSize, iconTexW, iconTexH);
   }

   private static int sideTabX(int pickerX) {
      return pickerX + -31;
   }

   private static int sideTabY(int pickerY, QuestEditorModels.ItemPickerTab tab, boolean allowsTags) {
      int index = switch (tab) {
         case EFFECTS, TAGS -> 1;
         case CUSTOM -> 2;
         case CREATIVE -> 0;
         case INVENTORY -> allowsTags ? 2 : 1;
      };
      return pickerY + 17 + index * 30;
   }

   private static void blitScaled(GuiGraphicsExtractor gg, Identifier texture, int x, int y, int width, int height, int texW, int texH) {
      gg.pose().pushMatrix();
      gg.pose().translate(x, y);
      gg.pose().scale((float)width / texW, (float)height / texH);
      gg.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, texW, texH, texW, texH);
      gg.pose().popMatrix();
   }

   public static final class RenderRequest {
      public final GuiGraphicsExtractor gg;
      public final Font font;
      public final EditBox searchBox;
      public final int screenWidth;
      public final int screenHeight;
      public final int mouseX;
      public final int mouseY;
      public final QuestEditorModels.PickerMode pickerMode;
      public final boolean iconPicker;
      public final QuestEditorModels.ItemPickerTab itemPickerTab;
      public final boolean allowsTags;
      public final boolean multiToggleAvailable;
      public final boolean multiSelect;
      public final Set<String> pendingSelection;
      public final QuestEditorModels.PickerPageData page;
      public final List<String> effectIds;
      public final Function<ItemStack, String> selectionId;
      public final boolean blockTexturePicker;
      public final boolean backgroundAssetPicker;

      public RenderRequest(
         GuiGraphicsExtractor gg,
         Font font,
         EditBox searchBox,
         int screenWidth,
         int screenHeight,
         int mouseX,
         int mouseY,
         QuestEditorModels.PickerMode pickerMode,
         QuestEditorModels.ItemPickerTab itemPickerTab,
         boolean iconPicker,
         boolean allowsTags,
         boolean multiToggleAvailable,
         boolean multiSelect,
         Set<String> pendingSelection,
         QuestEditorModels.PickerPageData page,
         List<String> effectIds,
         Function<ItemStack, String> selectionId,
         boolean blockTexturePicker,
         boolean backgroundAssetPicker
      ) {
         this.gg = gg;
         this.font = font;
         this.searchBox = searchBox;
         this.screenWidth = screenWidth;
         this.screenHeight = screenHeight;
         this.mouseX = mouseX;
         this.mouseY = mouseY;
         this.pickerMode = pickerMode;
         this.itemPickerTab = itemPickerTab;
         this.iconPicker = iconPicker;
         this.allowsTags = allowsTags;
         this.multiToggleAvailable = multiToggleAvailable;
         this.multiSelect = multiSelect;
         this.pendingSelection = pendingSelection == null ? Set.of() : pendingSelection;
         this.page = page;
         this.effectIds = effectIds == null ? List.of() : effectIds;
         this.selectionId = selectionId == null ? stack -> "" : selectionId;
         this.blockTexturePicker = blockTexturePicker;
         this.backgroundAssetPicker = backgroundAssetPicker;
      }
   }
}
