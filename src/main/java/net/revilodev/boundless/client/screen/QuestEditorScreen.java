package net.revilodev.boundless.client.screen;

import com.mojang.blaze3d.Blaze3D;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.revilodev.boundless.Config;
import net.revilodev.boundless.client.QuestCategoryBackgroundRenderer;
import net.revilodev.boundless.client.QuestMediaRenderer;
import net.revilodev.boundless.client.QuestPanelBackgroundRenderer;
import net.revilodev.boundless.client.QuestPanelSlider;
import net.revilodev.boundless.client.QuestTextFormatting;
import net.revilodev.boundless.client.editor.QuestEditorControls;
import net.revilodev.boundless.client.editor.QuestEditorCustomIcons;
import net.revilodev.boundless.client.editor.QuestEditorEmojis;
import net.revilodev.boundless.client.editor.QuestEditorEntryCodec;
import net.revilodev.boundless.client.editor.QuestEditorEntryTypes;
import net.revilodev.boundless.client.editor.QuestEditorItemIcons;
import net.revilodev.boundless.client.editor.QuestEditorItemPickerData;
import net.revilodev.boundless.client.editor.QuestEditorItemPickerRenderer;
import net.revilodev.boundless.client.editor.QuestEditorJsonFiles;
import net.revilodev.boundless.client.editor.QuestEditorModels;
import net.revilodev.boundless.client.editor.QuestEditorRowControls;
import net.revilodev.boundless.client.editor.QuestEditorSuggestionRenderer;
import net.revilodev.boundless.client.editor.QuestEditorTooltips;
import net.revilodev.boundless.client.editor.QuestEditorTreeWidget;
import net.revilodev.boundless.client.editor.QuestEditorValidation;
import net.revilodev.boundless.client.editor.QuestNativeDialogs;
import net.revilodev.boundless.client.editor.ScaledMultiLineEditBox;
import net.revilodev.boundless.compat.LevelUpCompat;
import net.revilodev.boundless.quest.QuestData;
import net.revilodev.boundless.quest.QuestItemSpec;
import net.revilodev.boundless.quest.QuestPackStorage;

public final class QuestEditorScreen extends QuestEditor {
   private static final Identifier LANGUAGE_ICON = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/icons/language.png");

   public QuestEditorScreen(Screen parent) {
      super(parent);
   }

   public QuestEditorScreen(Screen parent, QuestData.Quest quest) {
      super(parent, quest);
   }

   @Override
   protected QuestEditorScreen.CategoryWorkspaceTab createCategoryWorkspaceTab(QuestEditorModels.NamedEntry category, int y) {
      return new QuestEditorScreen.CategoryWorkspaceTab(category, y);
   }

   @Override
   protected QuestEditorScreen.LanguageToggleButton createLanguageToggleButton(boolean description) {
      return new QuestEditorScreen.LanguageToggleButton(description);
   }

   @Override
   protected QuestEditorScreen.TranslationRow createTranslationRow(boolean description, String locale) {
      return new QuestEditorScreen.TranslationRow(description, locale);
   }

   public void extractBackground(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
   }

   public void extractRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
      mouseX = Math.round(mouseX / this.uiScale);
      mouseY = Math.round(mouseY / this.uiScale);
      gg.pose().pushMatrix();
      gg.pose().scale(this.uiScale, this.uiScale);
      this.pendingEditorTooltip = List.of();
      this.updateLeftPaneLayout();
      if (this.editorType != QuestEditorModels.EditorType.PACK_CREATE && this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS) {
      }

      this.updateDeleteHold(mouseX, mouseY);
      gg.fill(0, 0, this.width, this.height, -1610612736);
      QuestPanelBackgroundRenderer.render(gg, PANEL_TEX, this.leftX, this.topY, this.panelWidth, this.panelHeight);
      QuestPanelBackgroundRenderer.render(gg, PANEL_TEX, this.rightX, this.topY, this.editorPanelWidth, this.panelHeight);
      this.renderListPackBackground(gg);
      gg.enableScissor(this.pxRight, this.py, this.pxRight + this.pw, this.py + this.ph);
      this.renderEditorFields(gg, mouseX, mouseY);
      gg.disableScissor();
      this.renderPanelHeader(gg, this.leftX, this.panelHeaderTitle());
      this.renderSideTabs(gg, mouseX, mouseY);
      boolean leftVisible = this.leftList != null && this.leftList.visible;
      boolean treeVisible = this.questTree != null && this.questTree.visible;
      boolean backVisible = this.backButton != null && this.backButton.visible;
      boolean saveVisible = this.saveButton != null && this.saveButton.visible;
      if (this.exportPackButton != null && this.exportPackButton.visible) {
         boolean exportVisible = true;
      } else {
         boolean exportVisible = false;
      }

      boolean duplicateVisible = this.duplicateButton != null && this.duplicateButton.visible;
      boolean deleteQuestVisible = this.deleteQuestButton != null && this.deleteQuestButton.visible;
      boolean questSearchVisible = this.questSearchBox != null && this.questSearchBox.visible;
      boolean createEntryVisible = this.createEntryButton != null && this.createEntryButton.visible;
      boolean treeMoveVisible = this.treeMoveButton != null && this.treeMoveButton.visible;
      boolean treeDeleteVisible = this.treeDeleteButton != null && this.treeDeleteButton.visible;
      boolean treeConnectorVisible = this.treeConnectorButton != null && this.treeConnectorButton.visible;
      boolean treeExpandVisible = this.treeExpandButton != null && this.treeExpandButton.visible;
      if (this.leftList != null) {
         this.leftList.visible = false;
      }

      if (this.questTree != null) {
         this.questTree.visible = false;
      }

      if (this.backButton != null) {
         this.backButton.visible = false;
      }

      if (this.saveButton != null) {
         this.saveButton.visible = false;
      }

      if (this.duplicateButton != null) {
         this.duplicateButton.visible = false;
      }

      if (this.deleteQuestButton != null) {
         this.deleteQuestButton.visible = false;
      }

      if (this.questSearchBox != null) {
         this.questSearchBox.visible = false;
      }

      if (this.createEntryButton != null) {
         this.createEntryButton.visible = false;
      }

      if (this.treeMoveButton != null) {
         this.treeMoveButton.visible = false;
      }

      if (this.treeDeleteButton != null) {
         this.treeDeleteButton.visible = false;
      }

      if (this.treeConnectorButton != null) {
         this.treeConnectorButton.visible = false;
      }

      if (this.treeExpandButton != null) {
         this.treeExpandButton.visible = false;
      }

      gg.enableScissor(this.pxRight, this.py, this.pxRight + this.pw, this.py + this.ph);
      super.extractRenderState(gg, mouseX, mouseY, partialTick);
      gg.disableScissor();
      if (this.leftList != null) {
         this.leftList.visible = leftVisible;
      }

      if (this.questTree != null) {
         this.questTree.visible = treeVisible;
      }

      if (this.backButton != null) {
         this.backButton.visible = backVisible;
      }

      if (this.saveButton != null) {
         this.saveButton.visible = saveVisible;
      }

      if (this.duplicateButton != null) {
         this.duplicateButton.visible = duplicateVisible;
      }

      if (this.deleteQuestButton != null) {
         this.deleteQuestButton.visible = deleteQuestVisible;
      }

      if (this.questSearchBox != null) {
         this.questSearchBox.visible = questSearchVisible;
      }

      if (this.createEntryButton != null) {
         this.createEntryButton.visible = createEntryVisible;
      }

      if (this.treeMoveButton != null) {
         this.treeMoveButton.visible = treeMoveVisible;
      }

      if (this.treeDeleteButton != null) {
         this.treeDeleteButton.visible = treeDeleteVisible;
      }

      if (this.treeConnectorButton != null) {
         this.treeConnectorButton.visible = treeConnectorVisible;
      }

      if (this.treeExpandButton != null) {
         this.treeExpandButton.visible = treeExpandVisible;
      }

      if (this.leftList != null && this.leftList.visible) {
         this.leftList.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.questTree != null && this.questTree.visible) {
         this.questTree.setTooltipSuppressed(this.isTreeTooltipCovered(mouseX, mouseY) || this.hasForegroundOverlay());
         this.questTree.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.treeExpandButton != null && this.treeExpandButton.visible) {
         this.treeExpandButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      gg.pose().pushMatrix();
      gg.nextStratum();

      for (QuestEditorScreen.CategoryWorkspaceTab tab : this.categoryWorkspaceTabs) {
         if (tab.visible) {
            tab.extractRenderState(gg, mouseX, mouseY, partialTick);
         }
      }

      if (this.categoryWorkspaceUpButton != null && this.categoryWorkspaceUpButton.visible) {
         this.categoryWorkspaceUpButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.categoryWorkspaceDownButton != null && this.categoryWorkspaceDownButton.visible) {
         this.categoryWorkspaceDownButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.backButton != null && this.backButton.visible) {
         this.backButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.duplicateButton != null && this.duplicateButton.visible) {
         this.duplicateButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.deleteQuestButton != null && this.deleteQuestButton.visible) {
         this.deleteQuestButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      this.renderDeleteHoldProgress(gg);
      if (this.questSearchBox != null && this.questSearchBox.visible) {
         this.questSearchBox.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.createEntryButton != null && this.createEntryButton.visible) {
         this.createEntryButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.treeMoveButton != null && this.treeMoveButton.visible) {
         this.treeMoveButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.treeDeleteButton != null && this.treeDeleteButton.visible) {
         this.treeDeleteButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.treeConnectorButton != null && this.treeConnectorButton.visible) {
         this.treeConnectorButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.createPackButton != null && this.createPackButton.visible) {
         this.createPackButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.importQuestPackButton != null && this.importQuestPackButton.visible) {
         this.importQuestPackButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      if (this.saveButton != null && this.saveButton.visible) {
         this.saveButton.extractRenderState(gg, mouseX, mouseY, partialTick);
      }

      gg.pose().popMatrix();
      this.renderIconOverlays(gg);
      this.renderTypeMenu(gg, mouseX, mouseY);
      this.renderDropdownMenu(gg, mouseX, mouseY);
      this.renderItemPicker(gg, mouseX, mouseY);
      this.renderEmojiButtonIcon(gg);
      this.renderEmojiPicker(gg, mouseX, mouseY);
      if (!this.statusMessage.isBlank()) {
         int msgW = this.font.width(this.statusMessage);
         int msgX = (this.width - msgW) / 2;
         gg.text(this.font, this.statusMessage, msgX, this.topY + this.panelHeight + 8, QuestTextFormatting.opaque(this.statusColor), false);
      }

      this.renderSavedState(gg);
      this.renderIdSuggestions(gg, mouseX, mouseY);
      this.renderUnsavedChangesPopup(gg, mouseX, mouseY);
      if (!this.hasForegroundOverlay()) {
         if (this.leftList != null) {
            this.leftList.renderHoverTooltipOnTop(gg);
         }

         this.renderTabTooltip(gg, mouseX, mouseY);
         this.renderPendingEditorTooltip(gg);
      } else {
         this.pendingEditorTooltip = List.of();
      }

      gg.pose().popMatrix();
   }

   @Override
   protected void queueEditorTooltip(Component tooltip, int mouseX, int mouseY) {
      if (tooltip != null && !tooltip.getString().isBlank()) {
         this.queueEditorTooltip(List.of(tooltip), mouseX, mouseY);
      }
   }

   protected void queueEditorTooltip(List<Component> tooltip, int mouseX, int mouseY) {
      if (tooltip != null && !tooltip.isEmpty()) {
         List<Component> wrapped = new ArrayList<>();

         for (Component line : tooltip) {
            String remaining = line.getString();

            while (!remaining.isBlank()) {
               String part = this.font.plainSubstrByWidth(remaining, 160);
               int split = part.length() < remaining.length() ? part.lastIndexOf(32) : -1;
               if (split > 0) {
                  part = part.substring(0, split);
               }

               if (part.isBlank()) {
                  part = remaining.substring(0, Math.min(1, remaining.length()));
               }

               wrapped.add(Component.literal(part));
               remaining = remaining.substring(part.length()).trim();
            }
         }

         this.pendingEditorTooltip = wrapped;
         this.pendingEditorTooltipX = mouseX;
         this.pendingEditorTooltipY = mouseY;
      }
   }

   protected void renderPendingEditorTooltip(GuiGraphicsExtractor gg) {
      if (this.pendingEditorTooltip != null && !this.pendingEditorTooltip.isEmpty()) {
         gg.pose().pushMatrix();
         gg.nextStratum();
         QuestEditorTooltips.renderComponents(gg, this.font, this.pendingEditorTooltip, this.pendingEditorTooltipX, this.pendingEditorTooltipY);
         gg.pose().popMatrix();
         this.pendingEditorTooltip = List.of();
      }
   }

   protected void renderListPackBackground(GuiGraphicsExtractor graphics) {
      if (this.currentPack != null && !this.isTreePack() && this.isListSearchMode() && this.leftList != null && this.leftList.visible) {
         String categoryId = this.listBackgroundCategoryId();
         QuestEditorModels.CategoryData category = categoryId.isBlank() ? null : this.categoryData(categoryId);
         if (category == null) {
            List<QuestEditorModels.NamedEntry> categories = this.categoryEntries();
            if (!categories.isEmpty()) {
               category = this.categoryData(categories.getFirst().id);
            }
         }

         String background = category == null ? "" : category.background;
         float tileScale = category == null ? 0.5F : this.parseFloat(category.backgroundTileScale, 0.5F);
         boolean darkening = category != null && this.parseBool(category.backgroundDarkening, false);
         float opacity = category == null ? 0.0F : this.parseFloat(category.backgroundDarkeningOpacity, 0.45F);
         if (this.editorType == QuestEditorModels.EditorType.CATEGORY && this.catIdBox != null && categoryId.equals(this.safe(this.catIdBox.getValue()).trim())
            )
          {
            background = this.encodedCategoryBackground();
            tileScale = this.catBackgroundScaleSlider == null ? 0.5F : this.catBackgroundScaleSlider.getScale();
            opacity = this.catBackgroundOpacitySlider == null ? 0.0F : this.catBackgroundOpacitySlider.getOpacity();
            darkening = opacity > 0.0F;
         }

         QuestCategoryBackgroundRenderer.render(
            graphics, background, darkening, opacity, tileScale, this.leftX + 8, this.topY + 8, this.panelWidth - 17, this.panelHeight - 17
         );
      }
   }

   protected String listBackgroundCategoryId() {
      if (this.editorType == QuestEditorModels.EditorType.CATEGORY && this.catIdBox != null) {
         return this.safe(this.catIdBox.getValue()).trim();
      } else if (this.mode == QuestEditorModels.Mode.QUEST_LIST && !this.treeCategoryId.isBlank()) {
         return this.treeCategoryId;
      } else if (this.editorType == QuestEditorModels.EditorType.SUBCATEGORY && this.subCategoryBox != null) {
         return this.dropdownBoxValue(this.subCategoryBox);
      } else if (this.editorType == QuestEditorModels.EditorType.QUEST && this.questCategoryBox != null) {
         return this.dropdownBoxValue(this.questCategoryBox);
      } else if (this.currentPack == null || this.selectedEntryId.isBlank() || "__new__".equals(this.selectedEntryId)) {
         return "";
      } else if (this.mode == QuestEditorModels.Mode.CATEGORY_LIST) {
         return this.selectedEntryId;
      } else if (this.mode == QuestEditorModels.Mode.SUBCATEGORY_LIST) {
         QuestEditorModels.SubCategoryData subCategory = QuestEditorJsonFiles.loadSubCategory(this.currentPack, this.selectedEntryId);
         return subCategory == null ? "" : this.safe(subCategory.category).trim();
      } else if (this.mode == QuestEditorModels.Mode.QUEST_LIST) {
         QuestEditorModels.QuestEntryData quest = this.questListIndex().questDataByEntryId.get(this.selectedEntryId);
         return quest == null ? "" : this.safe(quest.category).trim();
      } else {
         return "";
      }
   }

   @Override
   protected void updateLeftPaneLayout() {
      if (this.leftList != null) {
         this.leftList.setBounds(this.pxLeft, this.py, this.leftPw, this.listH);
      }

      boolean showTree = this.mode == QuestEditorModels.Mode.QUEST_LIST && this.isTreePack();
      if (this.questTree != null) {
         this.questTree.setX(this.leftX + 8);
         this.questTree.setY(this.topY + 8);
         this.questTree.setWidth(this.panelWidth - 17);
         this.questTree.setHeight(this.panelHeight - 17);
         this.questTree.visible = showTree;
         this.questTree.active = showTree;
         if (this.questTree.tool() != this.treeTool) {
            this.questTree.setTool(this.treeTool);
         }
      }

      if (this.leftList != null) {
         this.leftList.visible = !showTree;
         this.leftList.active = !showTree;
      }

      if (this.backButton != null) {
         this.backButton.setX(this.leftX - 35 + 10);
         this.backButton.setY(this.topY + this.panelHeight - 17 - 6);
      }

      int barY = this.py + this.ph + 2;
      if (this.saveButton != null) {
         this.saveButton
            .setX(
               this.editorType == QuestEditorModels.EditorType.PACK_CREATE
                  ? this.pxRight + (this.pw - this.saveButton.getWidth()) / 2
                  : this.pxRight + this.pw - 68
            );
         this.saveButton.setY(barY);
      }

      if (this.createPackButton != null) {
         this.createPackButton.setX(this.pxLeft + 2);
         this.createPackButton.setY(barY);
         this.createPackButton.setWidth(this.leftPw - 20 - 4 - 4);
         this.createPackButton.visible = this.mode == QuestEditorModels.Mode.PACK_LIST;
         this.createPackButton.active = this.mode == QuestEditorModels.Mode.PACK_LIST;
      }

      if (this.importQuestPackButton != null && this.createPackButton != null) {
         this.importQuestPackButton.setX(this.createPackButton.getX() + this.createPackButton.getWidth() + 2);
         this.importQuestPackButton.setY(this.createPackButton.getY());
         this.importQuestPackButton.visible = this.mode == QuestEditorModels.Mode.PACK_LIST;
         this.importQuestPackButton.active = this.mode == QuestEditorModels.Mode.PACK_LIST;
      }

      boolean createEntryVisible = this.canCreateEntryInCurrentMode();
      if (this.createEntryButton != null) {
         this.createEntryButton.setX(this.isTreePack() ? this.pxLeft + 2 + 20 + 4 : this.pxLeft + 2);
         this.createEntryButton.setY(barY);
         this.createEntryButton.visible = createEntryVisible;
         this.createEntryButton.active = createEntryVisible;
      }

      if (this.treeMoveButton != null) {
         this.treeMoveButton.setX(this.pxLeft + 2);
         this.treeMoveButton.setY(barY);
         this.treeMoveButton.visible = showTree;
         this.treeMoveButton.active = showTree;
      }

      if (this.treeDeleteButton != null) {
         this.treeDeleteButton.setX(this.pxLeft + 2 + 48);
         this.treeDeleteButton.setY(barY);
         this.treeDeleteButton.visible = showTree;
         this.treeDeleteButton.active = showTree;
      }

      if (this.treeConnectorButton != null) {
         this.treeConnectorButton.setX(this.pxLeft + 2 + 72);
         this.treeConnectorButton.setY(barY);
         this.treeConnectorButton.visible = showTree;
         this.treeConnectorButton.active = showTree;
      }

      if (this.treeExpandButton != null) {
         this.treeExpandButton.setX(this.questTree.getX() + this.questTree.getWidth() - 40);
         this.treeExpandButton.setY(this.questTree.getY() + 3);
         boolean showExpand = showTree && Config.expandTreeToggle();
         this.treeExpandButton.visible = showExpand;
         this.treeExpandButton.active = showExpand;
      }

      if (this.originButton != null) {
         this.originButton.setX(this.pxRight + this.pw - 10 - 2);
         this.originButton.setTextures(this.questTreeOrigin ? ORIGIN_HOVER_TEX : ORIGIN_TEX, ORIGIN_HOVER_TEX);
      }

      if (this.questSearchBox != null) {
         boolean showQuestSearch = this.isListSearchMode() && this.currentPack != null && !this.isTreePack();
         int searchX = this.pxLeft + 2 + 20 + 4;
         this.questSearchBox.setX(searchX);
         this.questSearchBox.setY(barY);
         this.questSearchBox.setWidth(this.leftPw - 4 - 20 - 4);
         this.questSearchBox.visible = showQuestSearch;
         this.questSearchBox.active = showQuestSearch;
         this.questSearchBox.setHint(tr("search"));
      }

      this.layoutTabButtons();
   }

   protected boolean canCreateEntryInCurrentMode() {
      return this.mode == QuestEditorModels.Mode.CATEGORY_LIST
         || this.mode == QuestEditorModels.Mode.SUBCATEGORY_LIST
         || this.mode == QuestEditorModels.Mode.QUEST_LIST;
   }

   protected void layoutTabButtons() {
      this.layoutTabButton(this.categoriesTabButton, 0, 0);
      this.layoutTabButton(this.subCategoriesTabButton, 0, 0);
      this.layoutTabButton(this.questsTabButton, 0, 0);
   }

   protected boolean isTreeTooltipCovered(int mouseX, int mouseY) {
      if (!this.isHovered(this.treeMoveButton, mouseX, mouseY)
         && !this.isHovered(this.createEntryButton, mouseX, mouseY)
         && !this.isHovered(this.treeDeleteButton, mouseX, mouseY)
         && !this.isHovered(this.treeConnectorButton, mouseX, mouseY)
         && !this.isHovered(this.treeExpandButton, mouseX, mouseY)) {
         for (QuestEditorScreen.CategoryWorkspaceTab tab : this.categoryWorkspaceTabs) {
            if (this.isHovered(tab, mouseX, mouseY)) {
               return true;
            }
         }

         return this.isHovered(this.categoryWorkspaceUpButton, mouseX, mouseY) || this.isHovered(this.categoryWorkspaceDownButton, mouseX, mouseY);
      } else {
         return true;
      }
   }

   protected boolean isHovered(AbstractWidget widget, double mouseX, double mouseY) {
      return widget != null && widget.visible && widget.isMouseOver(mouseX, mouseY);
   }

   protected void layoutTabButton(QuestEditorRowControls.EditorTabButton button, int x, int y) {
      if (button != null) {
         button.setX(x);
         button.setY(y);
         button.visible = false;
         button.active = false;
      }
   }

   protected void renderSideTabs(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      if (this.categoriesTabButton != null && this.categoriesTabButton.visible) {
         this.categoriesTabButton.extractRenderState(gg, mouseX, mouseY, 0.0F);
      }

      if (this.subCategoriesTabButton != null && this.subCategoriesTabButton.visible) {
         this.subCategoriesTabButton.extractRenderState(gg, mouseX, mouseY, 0.0F);
      }

      if (this.questsTabButton != null && this.questsTabButton.visible) {
         this.questsTabButton.extractRenderState(gg, mouseX, mouseY, 0.0F);
      }
   }

   protected void renderTabTooltip(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      boolean directTooltipHovered = this.isHovered(this.categoriesTabButton, mouseX, mouseY)
         || this.isHovered(this.subCategoriesTabButton, mouseX, mouseY)
         || this.isHovered(this.questsTabButton, mouseX, mouseY)
         || this.isHovered(this.importQuestPackButton, mouseX, mouseY)
         || this.isHovered(this.createEntryButton, mouseX, mouseY)
         || this.isHovered(this.treeMoveButton, mouseX, mouseY)
         || this.isHovered(this.treeDeleteButton, mouseX, mouseY)
         || this.isHovered(this.treeConnectorButton, mouseX, mouseY)
         || this.isHovered(this.originButton, mouseX, mouseY)
         || this.isHovered(this.catLayoutSelector, mouseX, mouseY)
         || this.isHovered(this.duplicateButton, mouseX, mouseY)
         || this.isHovered(this.deleteQuestButton, mouseX, mouseY)
         || this.isHovered(this.backButton, mouseX, mouseY);
      if (directTooltipHovered) {
         this.pendingEditorTooltip = List.of();
      }

      if (this.categoriesTabButton != null && this.categoriesTabButton.visible && this.categoriesTabButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(Component.literal(this.categoriesTabButton.tooltip()), mouseX, mouseY);
      } else if (this.subCategoriesTabButton != null && this.subCategoriesTabButton.visible && this.subCategoriesTabButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(Component.literal(this.subCategoriesTabButton.tooltip()), mouseX, mouseY);
      } else if (this.questsTabButton != null && this.questsTabButton.visible && this.questsTabButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(Component.literal(this.questsTabButton.tooltip()), mouseX, mouseY);
      } else if (this.importQuestPackButton != null && this.importQuestPackButton.visible && this.importQuestPackButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(tr("tooltip.import_questpacks"), mouseX, mouseY);
      } else if (this.createEntryButton != null && this.createEntryButton.visible && this.createEntryButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(this.createEntryTooltip(), mouseX, mouseY);
      } else if (this.treeMoveButton != null && this.treeMoveButton.visible && this.treeMoveButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(tr("tooltip.tree_move"), mouseX, mouseY);
      } else if (this.treeDeleteButton != null && this.treeDeleteButton.visible && this.treeDeleteButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(tr("tooltip.tree_delete"), mouseX, mouseY);
      } else if (this.treeConnectorButton != null && this.treeConnectorButton.visible && this.treeConnectorButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(tr("tooltip.tree_connect"), mouseX, mouseY);
      } else if (this.originButton != null && this.originButton.visible && this.originButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(tr(this.questTreeOrigin ? "tooltip.tree_origin_selected" : "tooltip.tree_origin"), mouseX, mouseY);
      } else if (this.catLayoutSelector != null && this.catLayoutSelector.visible && this.catLayoutSelector.isMouseOver(mouseX, mouseY)) {
         Component tooltip = this.catLayoutSelector.hoveredTooltip(mouseX, mouseY);
         if (tooltip != null) {
            this.queueEditorTooltip(tooltip, mouseX, mouseY);
         }
      } else if (this.duplicateButton != null && this.duplicateButton.visible && this.duplicateButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(tr("tooltip.duplicate"), mouseX, mouseY);
      } else if (this.deleteQuestButton != null && this.deleteQuestButton.visible && this.deleteQuestButton.isMouseOver(mouseX, mouseY)) {
         this.queueEditorTooltip(this.deleteConfirmArmed ? tr("tooltip.hold_delete") : tr("tooltip.delete"), mouseX, mouseY);
      } else {
         if (this.backButton != null && this.backButton.visible && this.backButton.isMouseOver(mouseX, mouseY)) {
            this.queueEditorTooltip(tr("tooltip.back"), mouseX, mouseY);
         }
      }
   }

   protected boolean hasForegroundOverlay() {
      return this.isUnsavedChangesPopupOpen()
         || this.isItemPickerOpen()
         || this.popupMenus.hasOpenMenu()
         || this.emojiPickerOpen
         || this.suggestionBounds() != null;
   }

   protected boolean isUnsavedChangesPopupOpen() {
      return this.pendingTreeDeleteAction != null
         || this.pendingEditorExit
         || this.pendingBackNavigation
         || this.pendingDiscardMode != null && !this.pendingDiscardEntryId.isBlank();
   }

   protected void renderUnsavedChangesPopup(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      if (this.isUnsavedChangesPopupOpen()) {
         boolean confirmingTreeDelete = this.pendingTreeDeleteAction != null;
         String message = confirmingTreeDelete ? this.pendingTreeDeleteMessage : trs("popup.unsaved_changes");
         String save = confirmingTreeDelete ? "Delete" : trs("popup.save");
         String discard = confirmingTreeDelete ? "Cancel" : trs("popup.discard");
         int popupW = Math.max(116, this.font.width(message) + 22);
         int popupH = 48;
         int x = (this.width - popupW) / 2;
         int y = (this.height - popupH) / 2;
         gg.pose().pushMatrix();
         gg.nextStratum();
         gg.fill(0, 0, this.width, this.height, 1879048192);
         this.renderNineSlice(gg, UNSAVED_POPUP_BG_TEX, x, y, popupW, popupH, 20, 20, 5);
         int messageW = this.font.width(message);
         int messageGroupW = 8 + messageW;
         int messageX = x + (popupW - messageGroupW) / 2 + 4 + 4;
         int iconX = messageX - 4 - 4;
         int messageY = y + 10;
         int iconY = messageY + (9 - 11) / 2;
         gg.blit(RenderPipelines.GUI_TEXTURED, UNSAVED_EXCLAMATION_TEX, iconX, iconY, 0.0F, 0.0F, 4, 11, 4, 11);
         gg.text(this.font, message, messageX, messageY, -16777216, false);
         int gap = 18;
         int saveX = x + popupW / 2 - this.font.width(save) - gap / 2;
         int discardX = x + popupW / 2 + gap / 2;
         int actionY = y + 30;
         int saveColor = this.isInsideText(mouseX, mouseY, saveX, actionY, save) ? -14647264 : -16777216;
         int discardColor = this.isInsideText(mouseX, mouseY, discardX, actionY, discard) ? -6283232 : -16777216;
         gg.text(this.font, save, saveX, actionY, saveColor, false);
         gg.text(this.font, discard, discardX, actionY, discardColor, false);
         gg.pose().popMatrix();
      }
   }

   protected void renderNineSlice(GuiGraphicsExtractor gg, Identifier texture, int x, int y, int width, int height, int texW, int texH, int slice) {
      int centerTexW = texW - slice * 2;
      int centerTexH = texH - slice * 2;
      int centerW = Math.max(0, width - slice * 2);
      int centerH = Math.max(0, height - slice * 2);
      gg.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0F, 0.0F, slice, slice, texW, texH);
      gg.blit(RenderPipelines.GUI_TEXTURED, texture, x + slice + centerW, y, texW - slice, 0.0F, slice, slice, texW, texH);
      gg.blit(RenderPipelines.GUI_TEXTURED, texture, x, y + slice + centerH, 0.0F, texH - slice, slice, slice, texW, texH);
      gg.blit(RenderPipelines.GUI_TEXTURED, texture, x + slice + centerW, y + slice + centerH, texW - slice, texH - slice, slice, slice, texW, texH);
      if (centerW > 0) {
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, x + slice, y, slice, 0.0F, centerW, slice, centerTexW, slice, texW, texH);
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, x + slice, y + slice + centerH, slice, texH - slice, centerW, slice, centerTexW, slice, texW, texH);
      }

      if (centerH > 0) {
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, x, y + slice, 0.0F, slice, slice, centerH, slice, centerTexH, texW, texH);
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, x + slice + centerW, y + slice, texW - slice, slice, slice, centerH, slice, centerTexH, texW, texH);
      }

      if (centerW > 0 && centerH > 0) {
         gg.blit(RenderPipelines.GUI_TEXTURED, texture, x + slice, y + slice, slice, slice, centerW, centerH, centerTexW, centerTexH, texW, texH);
      }
   }

   protected boolean isInsideText(double mouseX, double mouseY, int x, int y, String text) {
      return mouseX >= x && mouseX <= x + this.font.width(text) && mouseY >= y && mouseY <= y + 9;
   }

   protected void renderPanelHeader(GuiGraphicsExtractor gg, int panelX, String title) {
      String rawText = this.safe(title);
      if (!rawText.isBlank()) {
         Component text = QuestTextFormatting.component(rawText, 4210752);
         int textW = this.font.width(text);
         int headerW = Math.max(22, textW + 10);
         int x = panelX + 5;
         int y = this.topY - 7;
         this.renderThreeSliceHeader(gg, x, y, headerW);
         gg.text(this.font, text, x + (headerW - textW) / 2, y + 4, -12566464, false);
      }
   }

   protected void renderThreeSliceHeader(GuiGraphicsExtractor gg, int x, int y, int width) {
      int middleW = Math.max(0, width - 6);
      gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x, y, 0.0F, 0.0F, 3, 10, 72, 10);
      if (middleW > 0) {
         for (int i = 0; i < middleW; i++) {
            gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x + 3 + i, y, 3.0F, 0.0F, 1, 10, 72, 10);
         }
      }

      gg.blit(RenderPipelines.GUI_TEXTURED, HEADER_TEX, x + 3 + middleW, y, 69.0F, 0.0F, 3, 10, 72, 10);
   }

   protected String panelHeaderTitle() {
      return switch (this.mode) {
         case PACK_LIST -> trs("header.quest_packs");
         case PACK_CREATE -> trs("header.create_pack");
         case CATEGORY_LIST -> trs("header.categories");
         case SUBCATEGORY_LIST -> trs("header.subcategories");
         case QUEST_LIST -> {
            QuestEditorModels.CategoryData category = this.categoryData(this.treeCategoryId);
            yield category != null && !this.safe(category.name).isBlank() ? category.name : trs("header.categories");
         }
         case PACK_MENU -> trs("header.quest_packs");
      };
   }

   protected void renderSavedState(GuiGraphicsExtractor gg) {
      if (this.editorType != QuestEditorModels.EditorType.NONE && this.saveButton != null && this.saveButton.visible) {
         String text = this.hasUnsavedEditorChanges() ? trs("state.unsaved") : trs("state.saved");
         int color = this.hasUnsavedEditorChanges() ? -8758752 : -11568561;
         int textW = this.font.width(text);
         int headerW = Math.max(22, textW + 10);
         int x = this.pxRight + this.pw - headerW - 2;
         int y = this.py - 9 - 8;
         this.renderThreeSliceHeader(gg, x, y, headerW);
         gg.text(this.font, text, x + (headerW - textW) / 2, y + 4, color, false);
      }
   }

   protected void renderIconOverlays(GuiGraphicsExtractor gg) {
      int clipLeft = this.pxRight + 2;
      int clipRight = this.pxRight + this.pw - 2;
      int clipTop = this.py;
      int clipBottom = this.py + this.ph;
      gg.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
      this.renderIconOverlay(gg, this.packIconPathBox);
      this.renderIconOverlay(gg, this.questIconBox);
      this.renderIconOverlay(gg, this.catIconBox);
      this.renderIconOverlay(gg, this.catBackgroundBox);
      this.renderIconOverlay(gg, this.subIconBox);
      gg.disableScissor();
   }

   protected void renderIconOverlay(GuiGraphicsExtractor gg, EditBox box) {
      if (box != null && box.visible) {
         if (box.getWidth() <= 20) {
            gg.fill(box.getX(), box.getY(), box.getX() + box.getWidth(), box.getY() + box.getHeight(), -8355712);
            gg.fill(box.getX() + 1, box.getY() + 1, box.getX() + box.getWidth() - 1, box.getY() + box.getHeight() - 1, -16777216);
         }

         if (box == this.catBackgroundBox) {
            this.renderCategoryBackgroundPreview(gg, box);
         } else {
            if (QuestEditorItemIcons.hasRenderableIcon(box.getValue())) {
               int iconX = box.getWidth() <= 20 ? box.getX() + 2 : box.getX() + box.getWidth() - 18;
               int iconY = box.getY() + (box.getHeight() - 16) / 2;
               QuestEditorItemIcons.renderIcon(gg, box.getValue(), iconX, iconY);
            }

            if (box.isFocused()) {
               String value = box.getValue();
               if (value != null && !value.isBlank()) {
                  String suggestion = this.suggestionCaches.computeIconSuggestion(value);
                  if (suggestion != null && !suggestion.isBlank()) {
                     String valueLower = value.toLowerCase(Locale.ROOT);
                     String suggestionLower = suggestion.toLowerCase(Locale.ROOT);
                     if (suggestionLower.startsWith(valueLower)) {
                        if (suggestion.length() > value.length()) {
                           String remainder = suggestion.substring(value.length());
                           int textX = box.getX() + 4 + this.font.width(value);
                           int textY = box.getY() + (box.getHeight() - 9) / 2 + 1;
                           gg.text(this.font, remainder, textX, textY, -8355712, false);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   protected void renderIdSuggestions(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      this.updateIdSuggestions();
      if (!this.activeIdSuggestions.isEmpty()) {
         QuestEditorSuggestionRenderer.render(
            new QuestEditorSuggestionRenderer.RenderRequest(
               gg,
               this.font,
               this.activeIdSuggestions,
               this.idSuggestionScroll,
               this.suggestionBounds(),
               this.pxRight + 1,
               this.py + 1,
               this.pxRight + this.pw - 1,
               this.py + this.ph - 1
            )
         );
      }
   }

   protected void updateIdSuggestions() {
      EditBox focused = this.focusedIdSuggestionField();
      ScaledMultiLineEditBox focusedMulti = this.focusedMultiIdSuggestionField();
      if (!this.suppressIdSuggestions && (focused != null || focusedMulti != null)) {
         Object source = focused != null ? focused : focusedMulti;
         String prefix = focused != null
            ? this.idSuggestionPrefix(focused).toLowerCase(Locale.ROOT)
            : this.multiLineSuggestionPrefix(focusedMulti).toLowerCase(Locale.ROOT);
         if (this.idSuggestionsDirty || !Objects.equals(this.lastIdSuggestionSource, source) || !Objects.equals(this.lastIdSuggestionPrefix, prefix)) {
            this.idSuggestionField = focused;
            this.idSuggestionMultiLineField = focusedMulti;
            this.lastIdSuggestionSource = source;
            this.lastIdSuggestionPrefix = prefix;
            this.idSuggestionsDirty = false;
            this.activeIdSuggestions.clear();
            List<String> all = focused != null ? this.idSuggestionValuesForField(focused) : this.idSuggestionValuesForMultiField(focusedMulti);
            if (!all.isEmpty()) {
               for (String id : all) {
                  if (id != null && !id.isBlank() && (prefix.isBlank() || this.matchesIdPrefix(id, prefix))) {
                     this.activeIdSuggestions.add(id);
                     if (this.activeIdSuggestions.size() >= 5000) {
                        break;
                     }
                  }
               }

               this.idSuggestionScroll = Mth.clamp(this.idSuggestionScroll, 0, Math.max(0, this.activeIdSuggestions.size() - 6));
            }
         }
      } else {
         this.clearIdSuggestions();
      }
   }

   protected void clearIdSuggestions() {
      this.idSuggestionField = null;
      this.idSuggestionMultiLineField = null;
      this.lastIdSuggestionSource = null;
      this.lastIdSuggestionPrefix = "";
      this.idSuggestionsDirty = true;
      this.activeIdSuggestions.clear();
   }

   @Override
   protected void invalidateIdSuggestions() {
      this.idSuggestionsDirty = true;
   }

   protected EditBox focusedIdSuggestionField() {
      if (this.packIconPathBox != null && this.packIconPathBox.visible && this.packIconPathBox.isFocused()) {
         return this.packIconPathBox;
      } else if (this.questIconBox != null && this.questIconBox.visible && this.questIconBox.isFocused()) {
         return this.questIconBox;
      } else if (this.catIconBox != null && this.catIconBox.visible && this.catIconBox.isFocused()) {
         return this.catIconBox;
      } else if (this.catBackgroundBox != null && this.catBackgroundBox.visible && this.catBackgroundBox.isFocused()) {
         return this.catBackgroundBox;
      } else if (this.subIconBox != null && this.subIconBox.visible && this.subIconBox.isFocused()) {
         return this.subIconBox;
      } else {
         return this.catDependencyBox != null && this.catDependencyBox.visible && this.catDependencyBox.isFocused() ? this.catDependencyBox : null;
      }
   }

   protected ScaledMultiLineEditBox focusedMultiIdSuggestionField() {
      for (ScaledMultiLineEditBox box : this.completionEntryBoxes) {
         if (box.visible && box.isFocused()) {
            return box;
         }
      }

      for (ScaledMultiLineEditBox box : this.rewardEntryBoxes) {
         if (box.visible && box.isFocused()) {
            return box;
         }
      }

      if (this.questCompletionBox != null && this.questCompletionBox.visible && this.questCompletionBox.isFocused()) {
         return this.questCompletionBox;
      } else {
         return this.questRewardBox != null && this.questRewardBox.visible && this.questRewardBox.isFocused() ? this.questRewardBox : null;
      }
   }

   protected String idSuggestionPrefix(EditBox field) {
      return field == null ? "" : this.safe(field.getValue()).trim();
   }

   protected List<String> idSuggestionValuesForField(EditBox field) {
      if (field == null) {
         return List.of();
      }

      if (this.isIconBox(field)) {
         return this.suggestionCaches.itemSuggestions();
      }

      if (field == this.catDependencyBox) {
         return this.questSuggestionCache;
      }

      if (field == this.subCategoryBox || field == this.questCategoryBox) {
         return this.categorySuggestionCache;
      }

      if (field == this.questSubCategoryBox) {
         String cat = this.dropdownBoxValue(this.questCategoryBox);
         if (!cat.isBlank()) {
            List<String> scoped = this.subCategoryByCategorySuggestion.get(cat.toLowerCase(Locale.ROOT));
            if (scoped != null && !scoped.isEmpty()) {
               return scoped;
            }
         }

         return this.subCategorySuggestionCache;
      } else {
         return List.of();
      }
   }

   protected List<String> idSuggestionValuesForMultiField(ScaledMultiLineEditBox field) {
      if (field == null) {
         return List.of();
      }

      if (this.isDependencyEntryField(field)) {
         return this.questPackDependencySuggestionCache;
      }

      QuestEditorModels.EntryRowKind rowKind = this.rowKindForField(field);
      if ((rowKind == QuestEditorModels.EntryRowKind.COMPLETION || rowKind == QuestEditorModels.EntryRowKind.REWARD)
         && QuestEditorEntryTypes.hasRowBrowser(rowKind, this.effectiveRowType(rowKind, field))) {
         return List.of();
      }

      QuestEditorModels.MultiLineEntryContext ctx = this.parseMultiLineEntryContext(field);
      if (ctx == null) {
         return List.of();
      }

      if (!ctx.hasTypeSeparator) {
         return this.isCompletionEntryField(field)
            ? (
               LevelUpCompat.isAvailable()
                  ? List.of("collect", "submit", "kill", "achieve", "effect", "observe", "check", "biome", "dimension", "xp", "levelup", "field")
                  : List.of("collect", "submit", "kill", "achieve", "effect", "observe", "check", "biome", "dimension", "xp", "field")
            )
            : (
               LevelUpCompat.isAvailable()
                  ? List.of("item", "xp", "levelup", "command", "loot", "advance", "toast")
                  : List.of("item", "xp", "command", "loot", "advance", "toast")
            );
      }

      return switch (ctx.type) {
         case "collect", "submit", "item" -> this.suggestionCaches.itemSuggestions();
         case "kill", "entity" -> this.suggestionCaches.entitySuggestions();
         case "effect" -> this.suggestionCaches.effectSuggestions();
         case "achieve", "advance", "advancement" -> this.suggestionCaches.advancementSuggestions();
         case "observe" -> this.suggestionCaches.observeSuggestions();
         case "check" -> List.of("understand");
         case "biome" -> this.suggestionCaches.biomeSuggestions();
         case "dimension" -> this.suggestionCaches.dimensionSuggestions();
         case "loot", "loottable" -> this.suggestionCaches.lootTableSuggestions(this.currentPack);
         case "xp", "exp" -> List.of("points", "levels");
         case "levelup" -> LevelUpCompat.isAvailable() ? List.of("xp", "levels") : List.of();
         case "field", "input" -> List.of("\"expected text\" \"input hint text\"");
         case "toast" -> List.of("\"Toast title\" \"Toast description\" minecraft:paper");
         case "icon" -> this.suggestionCaches.itemSuggestions();
         default -> List.of();
      };
   }

   protected boolean isCompletionEntryField(ScaledMultiLineEditBox field) {
      return field == this.questCompletionBox || this.completionEntryBoxes.contains(field);
   }

   protected boolean isRewardEntryField(ScaledMultiLineEditBox field) {
      return field == this.questRewardBox || this.rewardEntryBoxes.contains(field);
   }

   protected boolean isDependencyEntryField(ScaledMultiLineEditBox field) {
      return field == this.questDependenciesBox || this.dependencyEntryBoxes.contains(field);
   }

   protected QuestEditorModels.EntryRowKind rowKindForField(ScaledMultiLineEditBox field) {
      if (field == null) {
         return null;
      } else if (this.completionEntryBoxes.contains(field)) {
         return QuestEditorModels.EntryRowKind.COMPLETION;
      } else if (this.rewardEntryBoxes.contains(field)) {
         return QuestEditorModels.EntryRowKind.REWARD;
      } else {
         return this.dependencyEntryBoxes.contains(field) ? QuestEditorModels.EntryRowKind.DEPENDENCY : null;
      }
   }

   protected String multiLineSuggestionPrefix(ScaledMultiLineEditBox field) {
      if (field == null) {
         return "";
      }

      if (this.isDependencyEntryField(field)) {
         String value = this.safe(field.getValue());
         if (value.isEmpty()) {
            return "";
         }

         int cursor = Math.max(0, Math.min(field.getCursorPosition(), value.length()));
         int lineStart = cursor <= 0 ? 0 : value.lastIndexOf(10, Math.max(0, cursor - 1));
         lineStart = lineStart < 0 ? 0 : lineStart + 1;
         int lineEnd = value.indexOf(10, cursor);
         if (lineEnd < 0) {
            lineEnd = value.length();
         }

         lineStart = Math.max(0, Math.min(lineStart, value.length()));
         lineEnd = Math.max(lineStart, Math.min(lineEnd, value.length()));
         return lineStart >= value.length() ? "" : value.substring(lineStart, lineEnd).trim().toLowerCase(Locale.ROOT);
      } else {
         QuestEditorModels.MultiLineEntryContext ctx = this.parseMultiLineEntryContext(field);
         if (ctx == null) {
            return "";
         } else {
            return ctx.hasTypeSeparator ? ctx.idPrefix : ctx.typePrefix;
         }
      }
   }

   protected boolean matchesIdPrefix(String suggestion, String prefix) {
      if (suggestion != null && prefix != null) {
         String lowSuggestion = suggestion.toLowerCase(Locale.ROOT);
         String lowPrefix = prefix.toLowerCase(Locale.ROOT);
         if (lowSuggestion.startsWith(lowPrefix)) {
            return true;
         }

         int colon = lowSuggestion.indexOf(58);
         return colon >= 0 && colon + 1 < lowSuggestion.length() && lowSuggestion.substring(colon + 1).startsWith(lowPrefix);
      } else {
         return false;
      }
   }

   protected boolean clickIdSuggestion(double mouseX, double mouseY) {
      QuestEditorModels.SuggestionBounds bounds = this.suggestionBounds();
      if (bounds == null || this.activeIdSuggestions.isEmpty()) {
         return false;
      }

      if (!(mouseX < bounds.x) && !(mouseX > bounds.x + bounds.w) && !(mouseY < bounds.y) && !(mouseY > bounds.y + bounds.h)) {
         int idx = (int)((mouseY - bounds.y) / 8.0) + this.idSuggestionScroll;
         if (idx >= 0 && idx < this.activeIdSuggestions.size()) {
            if (this.idSuggestionField != null) {
               this.applyIdSuggestion(this.idSuggestionField, this.activeIdSuggestions.get(idx));
            } else if (this.idSuggestionMultiLineField != null) {
               this.applyMultiLineIdSuggestion(this.idSuggestionMultiLineField, this.activeIdSuggestions.get(idx));
            }

            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   protected boolean scrollIdSuggestions(double mouseX, double mouseY, double scrollY) {
      QuestEditorModels.SuggestionBounds bounds = this.suggestionBounds();
      if (bounds == null || this.activeIdSuggestions.isEmpty()) {
         return false;
      }

      if (!(mouseX < bounds.x) && !(mouseX > bounds.x + bounds.w) && !(mouseY < bounds.y) && !(mouseY > bounds.y + bounds.h)) {
         int max = Math.max(0, this.activeIdSuggestions.size() - 6);
         if (max <= 0) {
            return true;
         }

         int next = this.idSuggestionScroll - (int)Math.signum(scrollY);
         this.idSuggestionScroll = Mth.clamp(next, 0, max);
         return true;
      } else {
         return false;
      }
   }

   protected QuestEditorModels.SuggestionBounds suggestionBounds() {
      if ((this.idSuggestionField != null || this.idSuggestionMultiLineField != null) && !this.activeIdSuggestions.isEmpty()) {
         int x = this.idSuggestionField != null ? this.idSuggestionField.getX() : this.idSuggestionMultiLineField.getX();
         int yBase = this.idSuggestionField != null
            ? this.idSuggestionField.getY() + this.idSuggestionField.getHeight() + 1
            : this.idSuggestionMultiLineField.getY() + this.idSuggestionMultiLineField.getHeight() + 1;
         int w = this.idSuggestionField != null ? this.idSuggestionField.getWidth() : this.idSuggestionMultiLineField.getWidth();
         int rows = Math.min(6, this.activeIdSuggestions.size());
         int h = rows * 8;
         int panelTop = this.py + 1;
         int panelBottom = this.py + this.ph - 1;
         int y = yBase;
         if (y + h > panelBottom) {
            int above = (this.idSuggestionField != null ? this.idSuggestionField.getY() : this.idSuggestionMultiLineField.getY()) - h - 1;
            y = Math.max(panelTop, above);
         }

         return new QuestEditorModels.SuggestionBounds(x, y, w, Math.min(h, Math.max(0, panelBottom - y)));
      } else {
         return null;
      }
   }

   protected void applyIdSuggestion(EditBox field, String suggestion) {
      if (field != null && suggestion != null) {
         field.setValue(suggestion);
         field.setCursorPosition(field.getValue().length());
         field.setHighlightPos(field.getCursorPosition());
         field.setFocused(true);
         this.updateIdSuggestions();
      }
   }

   protected void applyMultiLineIdSuggestion(ScaledMultiLineEditBox field, String suggestion) {
      if (this.isDependencyEntryField(field)) {
         if (field != null && suggestion != null && !suggestion.isBlank()) {
            String value = this.safe(field.getValue());
            int cursor = Math.max(0, Math.min(field.getCursorPosition(), value.length()));
            int lineStart = cursor <= 0 ? 0 : value.lastIndexOf(10, Math.max(0, cursor - 1));
            lineStart = lineStart < 0 ? 0 : lineStart + 1;
            int lineEnd = value.indexOf(10, cursor);
            if (lineEnd < 0) {
               lineEnd = value.length();
            }

            lineStart = Math.max(0, Math.min(lineStart, value.length()));
            lineEnd = Math.max(lineStart, Math.min(lineEnd, value.length()));
            String next = value.substring(0, lineStart) + suggestion + value.substring(lineEnd);
            field.setValue(next);
            field.setCursorPosition(lineStart + suggestion.length());
            field.setFocused(true);
            this.entryRowsDirty = true;
            this.syncEntryBackingValues();
            this.updateIdSuggestions();
         }
      } else {
         QuestEditorModels.MultiLineEntryContext ctx = this.parseMultiLineEntryContext(field);
         if (field != null && ctx != null && suggestion != null && !suggestion.isBlank()) {
            String value = this.safe(field.getValue());
            String replacement = suggestion;
            if (ctx.hasTypeSeparator
               && field != null
               && (this.isCompletionEntryField(field) || this.isRewardEntryField(field))
               && (
                  ctx.type.equals("collect")
                     || ctx.type.equals("submit")
                     || ctx.type.equals("item")
                     || ctx.type.equals("kill")
                     || ctx.type.equals("entity")
                     || ctx.type.equals("effect")
                     || ctx.type.equals("achieve")
                     || ctx.type.equals("advance")
                     || ctx.type.equals("advancement")
                     || ctx.type.equals("icon")
               )) {
               replacement = QuestEditorEntryCodec.normalizeNamespacedId(suggestion, false);
            }

            String next;
            int nextCursor;
            if (!ctx.hasTypeSeparator) {
               next = value.substring(0, ctx.typeStart) + replacement + ": " + value.substring(ctx.typeEnd);
               nextCursor = ctx.typeStart + replacement.length() + 2;
            } else {
               next = value.substring(0, ctx.idStart) + replacement + value.substring(ctx.idEnd);
               nextCursor = ctx.idStart + replacement.length();
            }

            field.setValue(next);
            field.setCursorPosition(nextCursor);
            field.setFocused(true);
            this.entryRowsDirty = true;
            this.syncEntryBackingValues();
            this.updateIdSuggestions();
         }
      }
   }

   protected QuestEditorModels.MultiLineEntryContext parseMultiLineEntryContext(ScaledMultiLineEditBox field) {
      if (field == null) {
         return null;
      }

      try {
         String value = this.safe(field.getValue());
         int cursor = Math.max(0, Math.min(field.getCursorPosition(), value.length()));
         int lineStart = cursor <= 0 ? 0 : value.lastIndexOf(10, Math.max(0, cursor - 1));
         lineStart = lineStart < 0 ? 0 : lineStart + 1;
         int lineEnd = value.indexOf(10, cursor);
         if (lineEnd < 0) {
            lineEnd = value.length();
         }

         lineStart = Math.max(0, Math.min(lineStart, value.length()));
         lineEnd = Math.max(lineStart, Math.min(lineEnd, value.length()));
         String line = value.substring(lineStart, lineEnd);
         int localCursor = Math.max(0, Math.min(cursor - lineStart, line.length()));
         int firstNonWs = 0;

         while (firstNonWs < line.length() && Character.isWhitespace(line.charAt(firstNonWs))) {
            firstNonWs++;
         }

         firstNonWs = Math.max(0, Math.min(firstNonWs, line.length()));
         int colon = line.indexOf(58);
         if (colon >= 0 && localCursor > colon) {
            int safeColon = Math.max(0, Math.min(colon, line.length()));
            int typeStart = Math.min(firstNonWs, safeColon);
            int typeEnd = Math.max(typeStart, safeColon);
            String type = line.substring(typeStart, typeEnd).trim().toLowerCase(Locale.ROOT);
            if (this.isRewardEntryField(field) && "command".equals(type)) {
               String lineLower = line.toLowerCase(Locale.ROOT);
               int iconKey = lineLower.indexOf("icon:");
               if (iconKey >= 0) {
                  int iconStart = iconKey + "icon:".length();

                  while (iconStart < line.length() && Character.isWhitespace(line.charAt(iconStart))) {
                     iconStart++;
                  }

                  int iconEnd;
                  for (iconEnd = iconStart; iconEnd < line.length(); iconEnd++) {
                     char ch = line.charAt(iconEnd);
                     if (ch == '|' || Character.isWhitespace(ch)) {
                        break;
                     }
                  }

                  if (localCursor >= iconStart && localCursor <= iconEnd) {
                     int prefixEnd = Math.max(iconStart, Math.min(localCursor, iconEnd));
                     String idPrefix = line.substring(iconStart, prefixEnd).trim().toLowerCase(Locale.ROOT);
                     return new QuestEditorModels.MultiLineEntryContext(true, "icon", "", -1, -1, lineStart + iconStart, lineStart + iconEnd, idPrefix);
                  }
               }
            }

            int idStartLocal = Math.min(line.length(), safeColon + 1);

            while (idStartLocal < line.length() && Character.isWhitespace(line.charAt(idStartLocal))) {
               idStartLocal++;
            }

            int idEndLocal = idStartLocal;

            while (idEndLocal < line.length() && !Character.isWhitespace(line.charAt(idEndLocal))) {
               idEndLocal++;
            }

            int prefixEnd = Math.max(idStartLocal, Math.min(localCursor, idEndLocal));
            String idPrefix = line.substring(idStartLocal, prefixEnd).trim().toLowerCase(Locale.ROOT);
            return new QuestEditorModels.MultiLineEntryContext(true, type, "", -1, -1, lineStart + idStartLocal, lineStart + idEndLocal, idPrefix);
         } else {
            QuestEditorModels.EntryRowKind rowKind = this.rowKindForField(field);
            if (rowKind != null) {
               String fixedType = this.effectiveRowType(rowKind, field);
               int idStart = lineStart + firstNonWs;
               int idEnd = lineStart + line.length();
               int prefixEnd = Math.max(firstNonWs, Math.min(localCursor, line.length()));
               String idPrefix = line.substring(firstNonWs, prefixEnd).trim().toLowerCase(Locale.ROOT);
               return new QuestEditorModels.MultiLineEntryContext(true, fixedType, "", -1, -1, idStart, idEnd, idPrefix);
            } else {
               int prefixEnd = Math.max(firstNonWs, Math.min(localCursor, line.length()));
               String typePrefix = line.substring(firstNonWs, prefixEnd).trim().toLowerCase(Locale.ROOT);
               return new QuestEditorModels.MultiLineEntryContext(false, "", typePrefix, lineStart + firstNonWs, lineStart + prefixEnd, -1, -1, "");
            }
         }
      } catch (RuntimeException ignored) {
         return null;
      }
   }

   protected EditBox embeddedIconBoxForDisplayField(AbstractWidget widget) {
      if (widget == this.packNameBox) {
         return this.packIconPathBox;
      } else if (widget == this.catNameBox) {
         return this.catIconBox;
      } else if (widget == this.subNameBox) {
         return this.subIconBox;
      } else {
         return widget == this.questNameBox ? this.questIconBox : null;
      }
   }

   protected void renderEditorFields(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      this.backupRowHitboxes.clear();
      if (this.catBackgroundModeButton != null) {
         this.catBackgroundModeButton.visible = false;
         this.catBackgroundModeButton.active = false;
      }

      if (this.catBackgroundAssetButton != null) {
         this.catBackgroundAssetButton.visible = false;
         this.catBackgroundAssetButton.active = false;
      }

      if (this.entryRowsDirty) {
         this.normalizeEntryRows(QuestEditorModels.EntryRowKind.DEPENDENCY);
         this.normalizeEntryRows(QuestEditorModels.EntryRowKind.COMPLETION);
         this.normalizeEntryRows(QuestEditorModels.EntryRowKind.REWARD);
         this.syncEntryBackingValues();
         this.entryRowsDirty = false;
      }

      this.updateEntryRowFocusDisplays(QuestEditorModels.EntryRowKind.COMPLETION);
      this.updateEntryRowFocusDisplays(QuestEditorModels.EntryRowKind.REWARD);
      this.updateDynamicFieldSizes();
      this.updateInvalidFieldStyles();
      int contentHeight = this.contentHeight();
      int maxScroll = Math.max(0, contentHeight - this.ph);
      this.editorScroll = Math.max(0.0F, Math.min(this.editorScroll, maxScroll));
      int clipTop = this.py;
      int clipBottom = this.py + this.ph - 2;
      int yCursor = this.py - (int)this.editorScroll;
      if (this.originButton != null) {
         int originY = yCursor + 1;
         this.originButton.setX(this.pxRight + this.pw - 10 - 2);
         this.originButton.setY(originY);
         boolean showOrigin = this.editorType == QuestEditorModels.EditorType.QUEST
            && this.isTreePack()
            && originY + this.originButton.getHeight() > clipTop
            && originY < clipBottom;
         this.originButton.visible = showOrigin;
         this.originButton.active = showOrigin;
      }

      for (QuestEditorModels.FormField field : this.activeFields) {
         int labelY = yCursor;
         int boxY = labelY + 9 + 2;
         int boxX = this.pxRight + 2;
         int widgetWidth = this.pw - 4;
         boolean dependencyEntriesField = field.widget == this.questDependenciesBox;
         boolean completionEntriesField = field.widget == this.questCompletionBox;
         boolean rewardEntriesField = field.widget == this.questRewardBox;
         if (!dependencyEntriesField && !completionEntriesField && !rewardEntriesField) {
            field.widget.setX(boxX);
            field.widget.setY(boxY);
            EditBox embeddedIcon = this.embeddedIconBoxForDisplayField(field.widget);
            if (field.widget instanceof EditBox eb) {
               if (embeddedIcon != null) {
                  eb.setX(boxX + 22);
                  eb.setWidth(Math.max(10, widgetWidth - 22));
               } else if (eb instanceof QuestEditorRowControls.IconPickerBox) {
                  eb.setWidth(20);
               } else {
                  eb.setWidth(widgetWidth);
               }
            } else if (field.widget instanceof ScaledMultiLineEditBox mb) {
               mb.setWidth(widgetWidth);
            } else if (field.widget instanceof QuestEditorControls.ToggleButton tb) {
               tb.setSize(20, 20);
            } else if (field.widget instanceof QuestEditorScreen.CategoryLayoutSelector selector) {
               selector.setWidth(widgetWidth);
            } else if (field.widget instanceof QuestEditorScreen.CategorySubCategorySection section) {
               section.setWidth(widgetWidth);
            } else if (field.widget instanceof QuestEditorScreen.TreeBackgroundSelector selector) {
               selector.setWidth(widgetWidth);
            } else if (field.widget instanceof QuestEditorScreen.BackgroundScaleSlider slider) {
               slider.setWidth(widgetWidth);
            } else if (field.widget instanceof QuestEditorScreen.BackgroundOpacitySlider slider) {
               slider.setWidth(widgetWidth);
            } else if (field.widget instanceof QuestEditorScreen.FtbImportSection section) {
               section.setWidth(widgetWidth);
            } else if (field.widget instanceof QuestEditorScreen.MediaSelector selector) {
               selector.setWidth(widgetWidth);
            }
         }

         int widgetHeight;
         if (dependencyEntriesField || completionEntriesField || rewardEntriesField) {
            field.widget.visible = false;
            field.widget.active = false;
            QuestEditorModels.EntryRowKind rowKind = dependencyEntriesField
               ? QuestEditorModels.EntryRowKind.DEPENDENCY
               : (rewardEntriesField ? QuestEditorModels.EntryRowKind.REWARD : QuestEditorModels.EntryRowKind.COMPLETION);
            widgetHeight = this.layoutEntryRows(rowKind, boxX, boxY, widgetWidth, clipTop, clipBottom);
         } else if (field.widget == this.questOptionalToggle) {
            widgetHeight = this.renderInlineQuestFlags(gg, mouseX, mouseY, boxX, boxY, widgetWidth, clipTop, clipBottom);
         } else {
            widgetHeight = field.widget.getHeight();
            boolean inside = boxY + widgetHeight > clipTop && boxY < clipBottom;
            field.widget.visible = inside;
            field.widget.active = inside;
            if (field.widget == this.ftbImportSection && this.ftbImportRunning) {
               field.widget.active = false;
            }

            if (field.widget == this.questNameBox || field.widget == this.catNameBox || field.widget == this.subNameBox) {
               QuestEditorScreen.LanguageToggleButton languageButton = this.questNameLanguageButton;
               if (languageButton != null) {
                  languageButton.setPosition(boxX + widgetWidth - 14, boxY);
                  languageButton.setWidth(14);
                  languageButton.setHeight(20);
                  languageButton.visible = Config.multiLanguageQuests() && inside;
                  languageButton.active = Config.multiLanguageQuests() && inside;
               }
            }

            EditBox embeddedIcon = this.embeddedIconBoxForDisplayField(field.widget);
            if (embeddedIcon != null) {
               embeddedIcon.setX(boxX);
               embeddedIcon.setY(boxY);
               embeddedIcon.setWidth(20);
               embeddedIcon.visible = inside;
               embeddedIcon.active = inside;
            }

            if (field.widget == this.catBackgroundBox && this.catBackgroundModeButton != null && this.catBackgroundAssetButton != null) {
               int gap = 2;
               int assetWidth = 38;
               int modeX = boxX + 20 + gap;
               int modeWidth = Math.max(28, widgetWidth - 20 - assetWidth - gap * 2);
               this.catBackgroundModeButton.setPosition(modeX, boxY);
               this.catBackgroundModeButton.setWidth(modeWidth);
               this.catBackgroundModeButton.setHeight(20);
               this.catBackgroundModeButton.setMessage(tr(this.catBackgroundMode.translationKey));
               this.catBackgroundModeButton.visible = inside;
               this.catBackgroundModeButton.active = inside;
               this.catBackgroundAssetButton.setPosition(modeX + modeWidth + gap, boxY);
               this.catBackgroundAssetButton.setWidth(assetWidth);
               this.catBackgroundAssetButton.setHeight(20);
               this.catBackgroundAssetButton.setMessage(tr("browse"));
               this.catBackgroundAssetButton.visible = inside;
               this.catBackgroundAssetButton.active = inside;
            }

            if (inside && field.widget instanceof EditBox eb && this.isDropdownField(eb)) {
               boolean hovered = mouseX >= eb.getX() && mouseX <= eb.getX() + eb.getWidth() && mouseY >= eb.getY() && mouseY <= eb.getY() + eb.getHeight();
               boolean selected = this.isOpenDropdownField(eb);
               if (hovered || selected || eb.isFocused()) {
                  int x0 = eb.getX();
                  int y0 = eb.getY();
                  int x1 = x0 + eb.getWidth();
                  int y1 = y0 + eb.getHeight();
                  gg.fill(x0, y0, x1, y0 + 1, -1);
                  gg.fill(x0, y1 - 1, x1, y1, -1);
                  gg.fill(x0, y0, x0 + 1, y1, -1);
                  gg.fill(x1 - 1, y0, x1, y1, -1);
               }
            }
         }

         if (field.widget == this.questDescriptionBox) {
            this.layoutDescriptionFormatterButtons(boxX, labelY, boxY + widgetHeight + 3, widgetWidth, clipTop, clipBottom);
         } else if (field.widget == this.catNameBox || field.widget == this.subNameBox) {
            this.layoutTitleFormatterButtons(boxX, boxY + widgetHeight + 3, widgetWidth, clipTop, clipBottom);
         }

         int translationHeight = 0;
         if (field.widget == this.questNameBox || field.widget == this.catNameBox || field.widget == this.subNameBox) {
            int formatOffset = this.isFocusedTitleField(field.widget) ? 12 : 0;
            translationHeight = this.layoutTranslationRows(false, boxX, boxY + widgetHeight + formatOffset, widgetWidth, clipTop, clipBottom);
         } else if (field.widget == this.questDescriptionBox) {
            translationHeight = this.layoutTranslationRows(true, boxX, boxY + widgetHeight + 3 + 9, widgetWidth, clipTop, clipBottom);
         }

         if (labelY + 9 > clipTop && labelY < clipBottom) {
            gg.text(this.font, field.displayLabel, this.pxRight + 2, labelY, -1, false);
            String tooltip = this.tooltipForField(field);
            if (!tooltip.isBlank()) {
               int labelW = this.font.width(field.displayLabel);
               boolean hoverLabel = mouseX >= this.pxRight + 2 && mouseX <= this.pxRight + 2 + labelW && mouseY >= labelY && mouseY <= labelY + 9;
               boolean hoverWidget = mouseX >= boxX && mouseX <= boxX + (this.pw - 4) && mouseY >= boxY && mouseY <= boxY + widgetHeight;
               if (!this.isItemPickerOpen() && (hoverLabel || hoverWidget)) {
                  this.queueEditorTooltip(Component.literal(tooltip), mouseX, mouseY);
               }
            }
         }

         if (dependencyEntriesField) {
            for (QuestEditorControls.LockToggleButton lockButton : this.dependencyEntryLockButtons) {
               if (lockButton != null && lockButton.visible && lockButton.isMouseOver(mouseX, mouseY)) {
                  if (!this.isItemPickerOpen()) {
                     this.queueEditorTooltip(tr(this.dependencyLockState() ? "tooltip.dependency_lock_after" : "tooltip.dependency_lock_until"), mouseX, mouseY);
                  }
                  break;
               }
            }
         }

         if (!this.isItemPickerOpen()
            && this.catBackgroundModeButton != null
            && this.catBackgroundModeButton.visible
            && this.catBackgroundModeButton.isMouseOver(mouseX, mouseY)) {
            this.queueEditorTooltip(tr(switch (this.catBackgroundMode) {
               case TILEABLE -> "tooltip.background_tile_block";
               case CUSTOM_TILEABLE -> "tooltip.background_tile_asset";
               case FULL_IMAGE -> "tooltip.background_full_image";
            }), mouseX, mouseY);
         } else if (!this.isItemPickerOpen()
            && this.catBackgroundAssetButton != null
            && this.catBackgroundAssetButton.visible
            && this.catBackgroundAssetButton.isMouseOver(mouseX, mouseY)) {
            this.queueEditorTooltip(
               tr(
                  this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.TILEABLE
                     ? "tooltip.background_choose_block"
                     : "tooltip.background_choose_asset"
               ),
               mouseX,
               mouseY
            );
         }

         yCursor += 9 + 2 + widgetHeight + 6;
         if (field.widget == this.questDescriptionBox) {
            yCursor += 12;
         } else if (this.isFocusedTitleField(field.widget)) {
            yCursor += 12;
         }

         yCursor += translationHeight;
         if (this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS && field.widget == this.packNameBox && this.exportPackButton != null) {
            int exportX = boxX;
            int exportY = yCursor;
            this.exportPackButton.setX(exportX);
            this.exportPackButton.setY(exportY);
            this.exportPackButton.setWidth(this.pw - 4);
            this.exportPackButton.setHeight(20);
            this.exportPackButton.visible = true;
            this.exportPackButton.active = true;
            yCursor += this.exportPackButton.getHeight() + 6;
            this.renderPackBackups(gg, mouseX, mouseY, yCursor, clipTop, clipBottom);
         }
      }

      this.renderDependencyRowIcons(gg);
      int trackX = this.pxRight + this.pw + 4;
      int trackY = this.py - 3;
      int barH = 0;
      int barY = trackY;
      if (contentHeight > this.ph) {
         barH = Math.max(12, QuestPanelSlider.TRACK_HEIGHT * this.ph / contentHeight);
         float scrollRatio = maxScroll <= 0 ? 0.0F : this.editorScroll / maxScroll;
         barY = trackY + (int)((QuestPanelSlider.TRACK_HEIGHT - barH) * scrollRatio);
      }

      if (contentHeight > this.ph) {
         if (Config.sliderStyle().equals("classic")) {
            QuestPanelSlider.renderClassic(gg, trackX, trackY, barY, barH);
         } else {
            QuestPanelSlider.render(gg, trackX, trackY, barY, barH);
         }
      }
   }

   protected void renderPackBackups(GuiGraphicsExtractor gg, int mouseX, int mouseY, int yCursor, int clipTop, int clipBottom) {
      int x = this.pxRight + 2;
      int width = this.pw - 4;
      gg.enableScissor(x, clipTop, x + width, clipBottom);
      if (yCursor + 9 > clipTop && yCursor < clipBottom) {
         gg.text(this.font, Component.literal(trs("backup.heading")), x, yCursor, -1, false);
      }

      int rowY = yCursor + 9 + 2;
      if (this.packBackups.isEmpty()) {
         if (rowY + 9 > clipTop && rowY < clipBottom) {
            this.drawScaledText(gg, trs("backup.none"), x + 2, rowY + 1, -7303024, 0.7F);
         }

         gg.disableScissor();
      } else {
         for (QuestPackStorage.Snapshot snapshot : this.packBackups) {
            boolean visible = rowY + 18 > clipTop && rowY < clipBottom;
            if (visible) {
               boolean hovered = mouseX >= x && mouseX <= x + width && mouseY >= Math.max(rowY, clipTop) && mouseY <= Math.min(rowY + 18, clipBottom);
               int background = hovered ? -11184811 : -13290187;
               int border = hovered ? -1 : -8026747;
               gg.fill(x, rowY, x + width, rowY + 18, background);
               gg.fill(x, rowY, x + width, rowY + 1, border);
               gg.fill(x, rowY + 18 - 1, x + width, rowY + 18, border);
               gg.fill(x, rowY, x + 1, rowY + 18, border);
               gg.fill(x + width - 1, rowY, x + width, rowY + 18, border);
               String timestamp = BACKUP_DISPLAY_TIME.format(snapshot.createdAt());
               this.drawScaledText(gg, timestamp, x + 4, rowY + 3, -1, 0.65F);
               String reason = this.safe(snapshot.reason()).isBlank() ? "backup" : snapshot.reason();
               this.drawScaledText(gg, reason, x + 4, rowY + 11, -5592406, 0.5F);
               int hitY = Math.max(rowY, clipTop);
               int hitBottom = Math.min(rowY + 18, clipBottom);
               this.backupRowHitboxes.add(new QuestEditor.BackupRowHitbox(snapshot, x, hitY, width, hitBottom - hitY));
               if (hovered) {
                  this.queueEditorTooltip(Component.literal(trs("backup.restore_tooltip")), mouseX, mouseY);
               }
            }

            rowY += 20;
         }

         gg.disableScissor();
      }
   }

   protected void drawScaledText(GuiGraphicsExtractor gg, String text, int x, int y, int color, float scale) {
      gg.pose().pushMatrix();
      gg.pose().translate(x, y);
      gg.pose().scale(scale, scale);
      gg.text(this.font, text, 0, 0, QuestTextFormatting.opaque(color), false);
      gg.pose().popMatrix();
   }

   protected void renderEntryComponentOverlays(GuiGraphicsExtractor gg) {
      int clipLeft = this.pxRight + 2;
      int clipRight = this.pxRight + this.pw - 2;
      int clipTop = this.py;
      int clipBottom = this.py + this.ph;
      gg.enableScissor(clipLeft, clipTop, clipRight, clipBottom);
      this.renderEntryComponentOverlays(gg, this.completionEntryBoxes);
      this.renderEntryComponentOverlays(gg, this.rewardEntryBoxes);
      gg.disableScissor();
   }

   protected void renderEntryComponentOverlays(GuiGraphicsExtractor gg, List<ScaledMultiLineEditBox> boxes) {
      for (ScaledMultiLineEditBox box : boxes) {
         if (box != null && box.visible && box.isFocused()) {
            String components = this.safe(this.selectedItemComponentsByBox.get(box)).trim();
            if (!components.isBlank()) {
               String value = this.safe(box.getValue());
               int componentX = box.getX() + 3 + Math.round(this.font.width(value) * 0.5F) + 3;
               int componentY = box.getY() + 3;
               gg.pose().pushMatrix();
               gg.pose().translate(componentX, componentY);
               gg.pose().scale(0.5F, 0.5F);
               gg.text(this.font, components, 0, 0, -6250336, false);
               gg.pose().popMatrix();
            }
         }
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (!this.ensureEditorAccess()) {
         return true;
      }

      mouseX /= this.uiScale;
      mouseY /= this.uiScale;
      int categoryStripX = this.leftX - 35 + 4;
      int categoryStripBottom = this.py + 120 + 27;
      if (this.mode == QuestEditorModels.Mode.QUEST_LIST
         && this.isTreePack()
         && mouseX >= categoryStripX
         && mouseX < categoryStripX + 35
         && mouseY >= this.py - 16 - 3
         && mouseY < categoryStripBottom) {
         int direction = scrollY > 0.0 ? -1 : (scrollY < 0.0 ? 1 : 0);
         if (direction != 0) {
            this.scrollCategoryWorkspace(direction);
            return true;
         }
      }

      if (this.scrollTypeMenu(mouseX, mouseY, scrollY)) {
         return true;
      }

      if (this.scrollDropdownMenu(mouseX, mouseY, scrollY)) {
         return true;
      }

      if (this.scrollItemPicker(mouseX, mouseY, scrollY)) {
         return true;
      }

      if (this.scrollIdSuggestions(mouseX, mouseY, scrollY)) {
         return true;
      }

      if (this.scrollEntryFields(mouseX, mouseY, scrollY)) {
         return true;
      }

      if (mouseX >= this.pxRight && mouseX <= this.pxRight + this.pw && mouseY >= this.py && mouseY <= this.py + this.ph) {
         int contentHeight = this.contentHeight();
         if (contentHeight > this.ph) {
            this.editorScroll = Math.max(0.0F, Math.min(this.editorScroll - (float)scrollY * 12.0F, contentHeight - this.ph));
            return true;
         }
      }

      return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }

   protected boolean scrollEntryFields(double mouseX, double mouseY, double scrollY) {
      for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
         if (box != null && box.visible && box.isMouseOver(mouseX, mouseY) && box.mouseScrolled(mouseX, mouseY, 0.0, scrollY)) {
            return true;
         }
      }

      for (ScaledMultiLineEditBox box : this.completionEntryBoxes) {
         if (box != null && box.visible && box.isMouseOver(mouseX, mouseY) && box.mouseScrolled(mouseX, mouseY, 0.0, scrollY)) {
            return true;
         }
      }

      for (ScaledMultiLineEditBox box : this.rewardEntryBoxes) {
         if (box != null && box.visible && box.isMouseOver(mouseX, mouseY) && box.mouseScrolled(mouseX, mouseY, 0.0, scrollY)) {
            return true;
         }
      }

      for (QuestEditorScreen.TranslationRow row : this.questNameTranslationRows) {
         if (row.box.visible && row.box.isMouseOver(mouseX, mouseY) && row.box.mouseScrolled(mouseX, mouseY, 0.0, scrollY)) {
            return true;
         }
      }

      for (QuestEditorScreen.TranslationRow row : this.questDescriptionTranslationRows) {
         if (row.box.visible && row.box.isMouseOver(mouseX, mouseY) && row.box.mouseScrolled(mouseX, mouseY, 0.0, scrollY)) {
            return true;
         }
      }

      return false;
   }

   protected boolean isInsideSuggestionBox(double mouseX, double mouseY) {
      QuestEditorModels.SuggestionBounds bounds = this.suggestionBounds();
      return bounds == null ? false : mouseX >= bounds.x && mouseX <= bounds.x + bounds.w && mouseY >= bounds.y && mouseY <= bounds.y + bounds.h;
   }

   protected boolean isInsideSuggestionTargetField(double mouseX, double mouseY) {
      return this.isInsideBox(this.packIconPathBox, mouseX, mouseY)
         || this.isInsideBox(this.catIconBox, mouseX, mouseY)
         || this.isInsideBox(this.subIconBox, mouseX, mouseY)
         || this.isInsideBox(this.questIconBox, mouseX, mouseY)
         || this.isInsideBox(this.catBackgroundBox, mouseX, mouseY)
         || this.isInsideBox(this.catDependencyBox, mouseX, mouseY)
         || this.isInsideBox(this.subCategoryBox, mouseX, mouseY)
         || this.isInsideBox(this.questCategoryBox, mouseX, mouseY)
         || this.isInsideBox(this.questSubCategoryBox, mouseX, mouseY)
         || this.isInsideMultiBox(this.questCompletionBox, mouseX, mouseY)
         || this.isInsideMultiBox(this.questRewardBox, mouseX, mouseY)
         || this.isInsideMultiBox(this.questDependenciesBox, mouseX, mouseY)
         || this.anyVisibleMultiBoxContains(this.dependencyEntryBoxes, mouseX, mouseY)
         || this.anyVisibleMultiBoxContains(this.completionEntryBoxes, mouseX, mouseY)
         || this.anyVisibleMultiBoxContains(this.rewardEntryBoxes, mouseX, mouseY)
         || this.translationRowContains(this.questNameTranslationRows, mouseX, mouseY)
         || this.translationRowContains(this.questDescriptionTranslationRows, mouseX, mouseY);
   }

   protected boolean translationRowContains(List<QuestEditorScreen.TranslationRow> rows, double mouseX, double mouseY) {
      for (QuestEditorScreen.TranslationRow row : rows) {
         if (this.isInsideMultiBox(row.box, mouseX, mouseY)) {
            return true;
         }
      }

      return false;
   }

   protected boolean isInsideBox(EditBox box, double mouseX, double mouseY) {
      return box != null
         && box.visible
         && mouseX >= box.getX()
         && mouseX <= box.getX() + box.getWidth()
         && mouseY >= box.getY()
         && mouseY <= box.getY() + box.getHeight();
   }

   protected EditBox clickedVisibleIconBox(double mouseX, double mouseY) {
      EditBox[] boxes = new EditBox[]{this.packIconPathBox, this.catIconBox, this.catBackgroundBox, this.subIconBox, this.questIconBox};

      for (EditBox box : boxes) {
         if (this.isInsideBox(box, mouseX, mouseY)) {
            return box;
         }
      }

      return null;
   }

   protected boolean isInsideMultiBox(ScaledMultiLineEditBox box, double mouseX, double mouseY) {
      return box != null
         && box.visible
         && mouseX >= box.getX()
         && mouseX <= box.getX() + box.getWidth()
         && mouseY >= box.getY()
         && mouseY <= box.getY() + box.getHeight();
   }

   protected boolean anyVisibleMultiBoxContains(List<ScaledMultiLineEditBox> boxes, double mouseX, double mouseY) {
      if (boxes != null && !boxes.isEmpty()) {
         for (ScaledMultiLineEditBox box : boxes) {
            if (this.isInsideMultiBox(box, mouseX, mouseY)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   protected int contentHeight() {
      int total = 0;

      for (QuestEditorModels.FormField field : this.activeFields) {
         total += 9 + 2 + this.fieldHeight(field) + 6;
         if (this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS && field.widget == this.packNameBox) {
            total += 26;
            total += this.backupSectionHeight();
         }
      }

      return total;
   }

   protected int backupSectionHeight() {
      int rowsHeight = this.packBackups.isEmpty() ? 9 : this.packBackups.size() * 20 - 2;
      return 9 + 2 + rowsHeight + 6;
   }

   protected int fieldHeight(QuestEditorModels.FormField field) {
      if (field == null || field.widget == null) {
         return 0;
      } else if (field.widget == this.questDependenciesBox) {
         return this.entryRowsHeight(QuestEditorModels.EntryRowKind.DEPENDENCY);
      } else if (field.widget == this.questCompletionBox) {
         return this.entryRowsHeight(QuestEditorModels.EntryRowKind.COMPLETION);
      } else if (field.widget == this.questRewardBox) {
         return this.entryRowsHeight(QuestEditorModels.EntryRowKind.REWARD);
      } else if (field.widget == this.questNameBox || field.widget == this.catNameBox || field.widget == this.subNameBox) {
         int formatHeight = this.isFocusedTitleField(field.widget) ? 12 : 0;
         return field.widget.getHeight() + formatHeight + this.translationRowsHeight(false);
      } else if (field.widget == this.questOptionalToggle) {
         return 31;
      } else if (field.widget instanceof ScaledMultiLineEditBox mb) {
         int baseHeight = this.computeMultilineHeight(mb, 30);
         return field.widget == this.questDescriptionBox ? baseHeight + 3 + 9 + this.translationRowsHeight(true) : baseHeight;
      } else {
         return field.widget.getHeight();
      }
   }

   protected void updateDynamicFieldSizes() {
      for (QuestEditorModels.FormField field : this.activeFields) {
         if (field.widget != this.questDependenciesBox
            && field.widget != this.questCompletionBox
            && field.widget != this.questRewardBox
            && field.widget instanceof ScaledMultiLineEditBox mb) {
            mb.setWidth(this.pw - 4);
            mb.setHeight(this.computeMultilineHeight(mb, 30));
         }
      }
   }

   protected void updateInvalidFieldStyles() {
      QuestEditorModels.ValidationSnapshot snapshot = this.currentValidationSnapshot();
      this.setIdFieldColor(this.questIdBox, snapshot.invalidQuestId);
      this.setIdFieldColor(this.questNameBox, snapshot.invalidQuestName);
      this.setIdFieldColor(this.catDependencyBox, snapshot.invalidCategoryDependency);
      this.setIdFieldColor(this.subCategoryBox, snapshot.invalidParentCategory);
      this.setIdFieldColor(this.questCategoryBox, snapshot.invalidQuestCategory);
      this.setIdFieldColor(this.questSubCategoryBox, snapshot.invalidQuestSubCategory);
      this.setEntryRowsColor(QuestEditorModels.EntryRowKind.DEPENDENCY, snapshot.invalidQuestDependencies);
      this.setEntryRowsColor(QuestEditorModels.EntryRowKind.COMPLETION, snapshot.invalidCompletionEntries);
      this.setEntryRowsColor(QuestEditorModels.EntryRowKind.REWARD, snapshot.invalidRewardEntries);
   }

   protected QuestEditorModels.ValidationSnapshot currentValidationSnapshot() {
      QuestEditorValidation.ValidationRequest request = new QuestEditorValidation.ValidationRequest();
      request.previousSnapshot = this.validationSnapshot;
      request.editorType = this.editorType;
      request.hasCurrentPack = this.currentPack != null;
      request.packName = this.currentPack == null ? "" : this.currentPack.name;
      request.editingPathString = this.safe(this.editingPath == null ? "" : this.editingPath.toString());
      request.editingPath = this.editingPath;
      request.questId = this.safe(this.questIdBox == null ? "" : this.questIdBox.getValue()).trim();
      request.questName = this.safe(this.questNameBox == null ? "" : this.questNameBox.getValue()).trim();
      request.categoryDependency = this.safe(this.catDependencyBox == null ? "" : this.catDependencyBox.getValue()).trim();
      request.parentCategory = this.dropdownBoxValue(this.subCategoryBox);
      request.questCategory = this.dropdownBoxValue(this.questCategoryBox);
      request.questSubCategory = this.dropdownBoxValue(this.questSubCategoryBox);
      request.parentQuestCategory = this.dropdownBoxValue(this.questCategoryBox);
      request.dependencyRaw = this.entryRowsToRaw(QuestEditorModels.EntryRowKind.DEPENDENCY);
      request.completionRaw = this.entryRowsToRaw(QuestEditorModels.EntryRowKind.COMPLETION).trim();
      request.rewardRaw = this.entryRowsToRaw(QuestEditorModels.EntryRowKind.REWARD).trim();
      request.categoryIdCache = this.categoryIdCache;
      request.subCategoryIdCache = this.subCategoryIdCache;
      request.questIdCache = this.questIdCache;
      request.questPackDependencySuggestionCache = this.questPackDependencySuggestionCache;
      request.invalidQuestIdOverride = this.editorType == QuestEditorModels.EditorType.QUEST
         && (request.questId.isBlank() || this.isDuplicateQuestId(request.questId));
      request.questEntries = List.of();
      request.errorHandler = this::setError;
      this.validationSnapshot = QuestEditorValidation.currentSnapshot(request);
      return this.validationSnapshot;
   }

   protected void setIdFieldColor(EditBox box, boolean invalid) {
      if (box != null) {
         if (this.isDropdownField(box)) {
            this.applyDropdownTextColor(box, invalid);
         } else {
            box.setTextColor(invalid ? -49088 : -2039584);
         }
      }
   }

   @Override
   protected void applyDropdownTextColor(EditBox box, boolean invalid) {
      if (box != null) {
         int color = invalid ? -49088 : -1;
         box.setTextColor(color);
         box.setTextColorUneditable(color);
      }
   }

   protected void setJsonFieldColor(ScaledMultiLineEditBox box, boolean invalid) {
      if (box != null) {
         box.setTextColor(invalid ? -49088 : -2039584);
      }
   }

   protected String tooltipForField(QuestEditorModels.FormField field) {
      if (field == null || field.widget == null) {
         return "";
      } else if (field.widget == this.questIdBox && this.isInvalidQuestIdField()) {
         return trs(this.isDuplicateQuestId(this.safe(this.questIdBox.getValue()).trim()) ? "error.quest_id_exists" : "error.quest_id_required");
      } else if (field.widget == this.questNameBox && this.isInvalidQuestNameField()) {
         return trs("error.quest_name_required");
      } else if (field.widget == this.catDependencyBox && this.isInvalidCategoryDependency()) {
         return trs("error.invalid_quest_id");
      } else if (field.widget == this.subCategoryBox && this.isInvalidParentCategory()) {
         return trs("error.invalid_id");
      } else if (field.widget == this.questCategoryBox && this.isInvalidQuestCategory()) {
         return this.dropdownBoxValue(this.questCategoryBox).isBlank() ? trs("error.quest_category_required") : trs("error.invalid_id");
      } else if (field.widget == this.questSubCategoryBox && this.isInvalidQuestSubCategory()) {
         return trs("error.invalid_id");
      } else if (field.widget == this.questDependenciesBox && this.isInvalidQuestDependencies()) {
         return trs("error.invalid_id");
      } else {
         return field.tooltip == null ? "" : field.tooltip;
      }
   }

   protected boolean isInvalidQuestIdField() {
      if (this.editorType != QuestEditorModels.EditorType.QUEST) {
         return false;
      }

      String questId = this.safe(this.questIdBox == null ? "" : this.questIdBox.getValue()).trim();
      return questId.isBlank() || this.isDuplicateQuestId(questId);
   }

   protected boolean isInvalidQuestNameField() {
      return this.editorType != QuestEditorModels.EditorType.QUEST
         ? false
         : this.safe(this.questNameBox == null ? "" : this.questNameBox.getValue()).trim().isBlank();
   }

   protected int renderInlineQuestFlags(GuiGraphicsExtractor gg, int mouseX, int mouseY, int x, int y, int width, int clipTop, int clipBottom) {
      QuestEditorControls.ToggleButton[] toggles = new QuestEditorControls.ToggleButton[]{
         this.questOptionalToggle, this.questRepeatableToggle, this.questAutoCompleteToggle, this.questHiddenUnderDependencyToggle
      };
      String[] titles = new String[]{trs("flag.optional"), trs("flag.repeatable"), trs("flag.redeem"), trs("flag.hidden")};
      String[][] tooltips = new String[][]{
         {trs("flag.optional"), trs("tooltip.flag_optional")},
         {trs("flag.repeatable"), trs("tooltip.flag_repeatable")},
         {trs("flag.redeem"), trs("tooltip.flag_redeem")},
         {trs("flag.hidden_dependency"), trs("tooltip.flag_hidden")}
      };
      int segmentGap = 3;
      int segmentWidth = Math.max(20, (width - segmentGap * 3) / 4);
      int totalHeight = 31;
      boolean inside = y + totalHeight > clipTop && y < clipBottom;

      for (int i = 0; i < toggles.length; i++) {
         QuestEditorControls.ToggleButton toggle = toggles[i];
         if (toggle != null) {
            int segmentX = x + i * (segmentWidth + segmentGap);
            int toggleX = segmentX + (segmentWidth - 20) / 2;
            int toggleY = y + 8 + 3;
            toggle.setX(toggleX);
            toggle.setY(toggleY);
            toggle.setSize(20, 20);
            toggle.visible = inside;
            toggle.active = inside;
            if (inside && y + 8 > clipTop && y < clipBottom) {
               float scale = 0.55F;
               int maxUnscaledWidth = Math.max(1, (int)Math.floor(segmentWidth / scale));
               String clippedTitle = this.font.plainSubstrByWidth(titles[i], maxUnscaledWidth);
               int labelW = (int)Math.ceil(this.font.width(clippedTitle) * scale);
               gg.enableScissor(this.pxRight + 2, clipTop, this.pxRight + this.pw - 2, clipBottom);
               gg.pose().pushMatrix();
               gg.pose().scale(scale, scale);
               float inv = 1.0F / scale;
               gg.text(this.font, clippedTitle, (int)((segmentX + (segmentWidth - labelW) / 2) * inv), (int)(y * inv), -1, false);
               gg.pose().popMatrix();
               gg.disableScissor();
            }

            boolean hovered = mouseX >= segmentX && mouseX <= segmentX + segmentWidth && mouseY >= y && mouseY <= y + totalHeight;
            if (!this.isItemPickerOpen() && hovered) {
               this.queueEditorTooltip(List.of(Component.literal(tooltips[i][0]), Component.literal(tooltips[i][1])), mouseX, mouseY);
            }
         }
      }

      return totalHeight;
   }

   protected boolean isInvalidCategoryDependency() {
      return this.isMissingQuestId(this.safe(this.catDependencyBox == null ? "" : this.catDependencyBox.getValue()));
   }

   protected boolean isInvalidParentCategory() {
      return this.isMissingCategoryId(this.dropdownBoxValue(this.subCategoryBox));
   }

   protected boolean isInvalidQuestCategory() {
      String value = this.dropdownBoxValue(this.questCategoryBox);
      return value.isBlank() || this.isMissingCategoryId(value);
   }

   protected boolean isInvalidQuestSubCategory() {
      return this.isMissingSubCategoryId(this.dropdownBoxValue(this.questSubCategoryBox));
   }

   protected boolean isInvalidQuestDependencies() {
      return QuestEditorValidation.computeInvalidQuestDependencies(
         String.join("\n", this.collectDependencyEntries()), this.currentPack != null, this.questPackDependencySuggestionCache
      );
   }

   protected boolean isInvalidCompletionEntries() {
      String raw = this.safe(this.questCompletionBox == null ? "" : this.questCompletionBox.getValue()).trim();
      return raw.isBlank() ? false : QuestEditorEntryCodec.parseCompletionEntries(raw, false, this::setError) == null;
   }

   protected boolean isInvalidRewardEntries() {
      String raw = this.safe(this.questRewardBox == null ? "" : this.questRewardBox.getValue()).trim();
      return raw.isBlank() ? false : QuestEditorEntryCodec.parseRewardEntries(raw, false, this::setError) == null;
   }

   protected boolean isMissingCategoryId(String raw) {
      return QuestEditorValidation.isMissingCategoryId(raw, this.currentPack != null, this.categoryIdCache);
   }

   protected boolean isMissingQuestId(String raw) {
      return QuestEditorValidation.isMissingQuestId(raw, this.currentPack != null, this.questIdCache);
   }

   @Override
   protected void setDropdownBoxValue(EditBox box, String value) {
      if (box != null) {
         String normalized = this.normalizeDropdownValue(value);
         box.setValue(normalized.isBlank() ? trs("none") : normalized);
      }
   }

   @Override
   protected String dropdownBoxValue(EditBox box) {
      return this.normalizeDropdownValue(this.safe(box == null ? "" : box.getValue()));
   }

   protected String normalizeDropdownValue(String raw) {
      String value = this.safe(raw).trim();
      return !value.equalsIgnoreCase("none") && !value.equalsIgnoreCase(trs("none")) ? value : "";
   }

   protected boolean isDropdownField(EditBox box) {
      return box == this.subCategoryBox || box == this.questCategoryBox || box == this.questSubCategoryBox;
   }

   protected boolean isOpenDropdownField(EditBox box) {
      return this.popupMenus.isOpenDropdownField(box, this.subCategoryBox, this.questCategoryBox, this.questSubCategoryBox);
   }

   protected boolean isMissingSubCategoryId(String raw) {
      return QuestEditorValidation.isMissingSubCategoryId(raw, this.dropdownBoxValue(this.questCategoryBox), this.currentPack != null, this.subCategoryIdCache);
   }

   @Override
   protected boolean isDuplicateQuestId(String questIdRaw) {
      if (this.currentPack == null) {
         return false;
      }

      String questId = this.safe(questIdRaw).trim();
      if (questId.isBlank()) {
         return false;
      }

      if (!this.localQuestIdCacheReady) {
         return QuestEditorValidation.isDuplicateQuestId(questId, true, this.cachedQuestEntriesOrLoad(), this.editingPath);
      }

      int count = this.questIdCountCache.getOrDefault(questId, 0);
      boolean editingCurrentQuest = this.editingPath != null
         && this.questPathsByIdCache.getOrDefault(questId, Set.of()).stream().anyMatch(path -> QuestEditorValidation.samePath(this.editingPath, path));
      return editingCurrentQuest ? count > 1 : count > 0;
   }

   protected boolean isDuplicateQuestIdAcrossPack(String questIdRaw) {
      return QuestEditorValidation.isDuplicateQuestIdAcrossPack(questIdRaw, this.currentPack != null, this.cachedQuestEntriesOrLoad());
   }

   protected Iterable<QuestEditorModels.NamedEntry> cachedQuestEntriesOrLoad() {
      if (this.currentPack != null && this.questListIndexCache != null && Objects.equals(this.questListIndexPackRoot, this.currentPack.root)) {
         List<QuestEditorModels.NamedEntry> entries = new ArrayList<>(this.questListIndexCache.items.size());

         for (QuestEditorModels.QuestListItem item : this.questListIndexCache.items) {
            if (item != null && item.entry != null) {
               entries.add(item.entry);
            }
         }

         return entries;
      } else {
         return this.currentPack == null ? List.of() : QuestEditorJsonFiles.listQuestEntries(this.currentPack);
      }
   }

   protected void refreshPackIdCaches() {
      this.refreshPackIdCaches(null);
   }

   @Override
   protected void refreshPackIdCaches(QuestEditorModels.QuestListIndex questIndex) {
      this.validationSnapshot = null;
      this.invalidateIdSuggestions();
      this.categoryIdCache.clear();
      this.subCategoryIdCache.clear();
      this.questIdCache.clear();
      this.questIdCountCache.clear();
      this.questPathsByIdCache.clear();
      this.localQuestIdCacheReady = false;
      this.questIconByIdCache.clear();
      this.categorySuggestionCache.clear();
      this.subCategorySuggestionCache.clear();
      this.questSuggestionCache.clear();
      this.questPackDependencySuggestionCache.clear();
      this.subCategoryByCategorySuggestion.clear();
      this.suggestionCaches.clearPackScopedCaches();
      Set<String> questPackDependencySuggestions = new LinkedHashSet<>();
      if (questIndex != null) {
         this.categoryIdCache.addAll(questIndex.categoryIds);
         this.subCategoryIdCache.addAll(questIndex.subCategoryIds);
         this.questIdCache.addAll(questIndex.questIds);

         for (QuestEditorModels.QuestListItem item : questIndex.items) {
            if (item != null && item.entry != null && item.entry.id != null && !item.entry.id.isBlank()) {
               this.cacheLocalQuestEntry(item.entry);
               if (item.entry.icon != null && !item.entry.icon.isBlank()) {
                  this.questIconByIdCache.put(item.entry.id, item.entry.icon);
               }
            }
         }

         for (String key : questIndex.subCategoryNames.keySet()) {
            int split = key.indexOf("::");
            String category = split >= 0 ? key.substring(0, split) : "";
            String id = split >= 0 ? key.substring(split + 2) : key;
            if (!id.isBlank()) {
               this.addSubCategorySuggestion(id, category);
            }
         }

         for (String id : questIndex.questIds) {
            if (id != null && !id.isBlank()) {
               questPackDependencySuggestions.add(id);
            }
         }
      } else if (this.currentPack != null) {
         List<QuestEditorModels.NamedEntry> localCategoryEntries = QuestEditorJsonFiles.listCategoryEntries(this.currentPack);
         List<QuestEditorModels.NamedEntry> localSubCategoryEntries = QuestEditorJsonFiles.listSubCategoryEntries(this.currentPack);
         List<QuestEditorModels.NamedEntry> localQuestEntries = QuestEditorJsonFiles.listQuestEntries(this.currentPack);

         for (QuestEditorModels.NamedEntry entry : localCategoryEntries) {
            if (entry != null && entry.id != null && !"all".equalsIgnoreCase(entry.id.trim()) && entry != null && entry.id != null && !entry.id.isBlank()) {
               this.categoryIdCache.add(entry.id);
            }
         }

         for (QuestEditorModels.NamedEntry entry : localSubCategoryEntries) {
            if (entry != null && entry.id != null && !entry.id.isBlank()) {
               this.subCategoryIdCache.add(entry.id);
               QuestEditorModels.SubCategoryData data = QuestEditorJsonFiles.loadSubCategory(entry.path, entry.id);
               String category = data == null ? "" : this.safe(data.category).trim();
               if (!category.isBlank()) {
                  this.subCategoryIdCache.add(category + "::" + entry.id);
               }

               this.addSubCategorySuggestion(entry.id, category);
            }
         }

         for (QuestEditorModels.NamedEntry entry : localQuestEntries) {
            if (entry != null && entry.id != null && !entry.id.isBlank()) {
               this.cacheLocalQuestEntry(entry);
               this.questIdCache.add(entry.id);
               questPackDependencySuggestions.add(entry.id);
               if (entry.icon != null && !entry.icon.isBlank()) {
                  this.questIconByIdCache.put(entry.id, entry.icon);
               }
            }
         }
      }

      List<String> localSubCategories = this.sortedIds(this.subCategoryIdCache);
      List<String> localQuests = this.sortedIds(questPackDependencySuggestions);
      this.questPackDependencySuggestionCache.addAll(localQuests);

      for (String localSub : localSubCategories) {
         if (!this.subCategorySuggestionCache.contains(localSub)) {
            this.subCategorySuggestionCache.add(localSub);
         }
      }

      for (QuestData.Quest q : QuestData.all()) {
         if (q != null && q.id != null && !q.id.isBlank()) {
            this.questIdCache.add(q.id);
            if (q.icon != null && !q.icon.isBlank()) {
               this.questIconByIdCache.putIfAbsent(q.id, q.icon);
            }
         }
      }

      this.categorySuggestionCache.addAll(this.sortedIds(this.categoryIdCache));
      this.questSuggestionCache.addAll(this.sortedIds(this.questIdCache));
      this.localQuestIdCacheReady = true;
   }

   protected void cacheLocalQuestEntry(QuestEditorModels.NamedEntry entry) {
      if (entry != null && entry.id != null && !entry.id.isBlank()) {
         this.questIdCountCache.merge(entry.id, 1, Integer::sum);
         if (entry.path != null) {
            this.questPathsByIdCache.computeIfAbsent(entry.id, ignored -> new HashSet<>()).add(entry.path.toAbsolutePath().normalize());
         }
      }
   }

   protected void layoutDescriptionFormatterButtons(int startX, int undoY, int formatY, int width, int clipTop, int clipBottom) {
      boolean visible = this.editorType == QuestEditorModels.EditorType.QUEST && this.questDescriptionBox != null && this.questDescriptionBox.visible;
      this.layoutDescriptionButtonGroup(startX, undoY, width, clipTop, clipBottom, visible, true);
      this.layoutDescriptionButtonGroup(startX, formatY, width, clipTop, clipBottom, visible, false);
      if (this.questDescriptionLanguageButton != null) {
         QuestEditorControls.TextInsertButton emojiButton = this.descriptionFormatButtons
            .stream()
            .filter(button -> "__emoji__".equals(button.insertText()))
            .findFirst()
            .orElse(null);
         boolean languageVisible = visible && Config.multiLanguageQuests() && emojiButton != null;
         if (languageVisible) {
            this.questDescriptionLanguageButton.setPosition(emojiButton.getX() - 16, emojiButton.getY());
            this.questDescriptionLanguageButton.setWidth(14);
            this.questDescriptionLanguageButton.setHeight(14);
         }

         this.questDescriptionLanguageButton.visible = languageVisible;
         this.questDescriptionLanguageButton.active = languageVisible;
      }
   }

   protected void layoutTitleFormatterButtons(int startX, int y, int width, int clipTop, int clipBottom) {
      boolean visible = this.focusedTitleFormatBox() != null && y + 9 > clipTop && y < clipBottom;
      int totalWidth = 0;
      int count = 0;

      for (QuestEditorControls.TextInsertButton button : this.descriptionFormatButtons) {
         if (!this.isDescriptionUndoRedoButton(button)) {
            totalWidth += button.getWidth();
            count++;
         }
      }

      totalWidth += Math.max(0, count - 1) * 1;
      int x = startX + Math.max(0, width - totalWidth);

      for (QuestEditorControls.TextInsertButton button : this.descriptionFormatButtons) {
         if (!this.isDescriptionUndoRedoButton(button)) {
            button.setX(x);
            button.setY(y);
            button.visible = visible;
            button.active = visible;
            x += button.getWidth() + 1;
         }
      }
   }

   protected boolean isFocusedTitleField(AbstractWidget widget) {
      return (widget == this.catNameBox || widget == this.subNameBox) && widget != null && widget.isFocused();
   }

   protected void layoutDescriptionButtonGroup(int startX, int y, int width, int clipTop, int clipBottom, boolean baseVisible, boolean undoRedo) {
      boolean visible = baseVisible && y + 9 > clipTop && y < clipBottom;
      int totalWidth = 0;
      int count = 0;

      for (QuestEditorControls.TextInsertButton button : this.descriptionFormatButtons) {
         if (this.isDescriptionUndoRedoButton(button) == undoRedo) {
            totalWidth += button.getWidth();
            count++;
         }
      }

      totalWidth += Math.max(0, count - 1) * 1;
      if (!undoRedo && Config.multiLanguageQuests()) {
         totalWidth += 16;
      }

      int x = startX + Math.max(0, width - totalWidth);

      for (QuestEditorControls.TextInsertButton button : this.descriptionFormatButtons) {
         if (this.isDescriptionUndoRedoButton(button) == undoRedo) {
            if (!undoRedo && Config.multiLanguageQuests() && "__emoji__".equals(button.insertText())) {
               x += 16;
            }

            button.setX(x);
            button.setY("__emoji__".equals(button.insertText()) ? y - 2 : y);
            button.visible = visible;
            button.active = visible && this.descriptionFormatButtonActive(button);
            x += button.getWidth() + 1;
         }
      }
   }

   protected boolean isDescriptionUndoRedoButton(QuestEditorControls.TextInsertButton button) {
      if (button == null) {
         return false;
      }

      String action = button.insertText();
      return "__emoji__".equals(action) || "__undo__".equals(action) || "__redo__".equals(action);
   }

   protected boolean descriptionFormatButtonActive(QuestEditorControls.TextInsertButton button) {
      if (button == null) {
         return false;
      } else {
         String action = button.insertText();
         if ("__emoji__".equals(action)) {
            return true;
         } else if ("__undo__".equals(action)) {
            return this.questDescriptionBox != null && this.questDescriptionBox.canUndo();
         } else {
            return !"__redo__".equals(action) ? true : this.questDescriptionBox != null && this.questDescriptionBox.canRedo();
         }
      }
   }

   protected List<String> sortedIds(Set<String> ids) {
      List<String> out = new ArrayList<>();
      if (ids != null && !ids.isEmpty()) {
         out.addAll(ids);
         out.sort(String::compareToIgnoreCase);
         return out;
      } else {
         return out;
      }
   }

   protected void addSubCategorySuggestion(String subId, String categoryId) {
      if (subId != null && !subId.isBlank()) {
         if (!this.subCategorySuggestionCache.contains(subId)) {
            this.subCategorySuggestionCache.add(subId);
         }

         String key = this.safe(categoryId).trim().toLowerCase(Locale.ROOT);
         if (!key.isBlank()) {
            List<String> scoped = this.subCategoryByCategorySuggestion.computeIfAbsent(key, k -> new ArrayList<>());
            if (!scoped.contains(subId)) {
               scoped.add(subId);
            }
         }
      }
   }

   protected int computeMultilineHeight(ScaledMultiLineEditBox box, int minHeight) {
      int lines = Math.max(1, box.getLineCount());
      double lineHeight = box.getLineHeight();
      int content = (int)Math.ceil(lines * lineHeight) + 8;
      int maxHeight = Math.max(minHeight, this.ph - (9 + 2 + 6 + 6));
      return Math.max(minHeight, Math.min(maxHeight, content));
   }

   @Override
   protected void updateBackButtonVisibility() {
      if (this.backButton != null) {
         this.backButton.visible = true;
         this.backButton.active = true;
         boolean showQuestActions = this.editorType == QuestEditorModels.EditorType.QUEST
            || this.editorType == QuestEditorModels.EditorType.CATEGORY
            || this.editorType == QuestEditorModels.EditorType.SUBCATEGORY
            || this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS
            || this.mode == QuestEditorModels.Mode.PACK_MENU && this.currentPack != null;
         if (this.duplicateButton != null) {
            this.duplicateButton.visible = showQuestActions;
            this.duplicateButton.active = showQuestActions;
         }

         if (this.deleteQuestButton != null) {
            this.deleteQuestButton.visible = showQuestActions;
            this.deleteQuestButton.active = showQuestActions;
         }

         if (this.exportPackButton != null) {
            boolean showExport = this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS && this.currentPack != null;
            this.exportPackButton.visible = showExport;
            this.exportPackButton.active = showExport;
         }

         if (this.questSearchBox != null) {
            boolean visible = this.isListSearchMode() && this.currentPack != null && !this.isTreePack();
            this.questSearchBox.visible = visible;
            this.questSearchBox.active = visible;
            this.questSearchBox.setHint(tr("search"));
         }
      }
   }

   @Override
   protected void goBack() {
      this.flushCategoryBackgroundAutosave();
      if (this.hasUnsavedEditorChanges()) {
         this.clearPendingDiscardState();
         this.pendingBackNavigation = true;
         this.statusMessage = "";
         this.statusColor = 16765056;
      } else {
         this.performBackNavigation();
      }
   }

   protected void performBackNavigation() {
      this.pendingBackNavigation = false;
      if (this.returnToParentOnBack) {
         this.exitEditor();
      } else {
         switch (this.mode) {
            case PACK_LIST:
               if (this.editorType == QuestEditorModels.EditorType.PACK_OPTIONS) {
                  this.selectedEntryId = "";
                  this.clearEditor();
                  this.refreshLeftList();
               } else {
                  this.exitEditor();
               }
               break;
            case PACK_CREATE:
            case PACK_MENU:
               this.setMode(QuestEditorModels.Mode.PACK_LIST);
               break;
            case CATEGORY_LIST:
            case SUBCATEGORY_LIST:
            case QUEST_LIST:
               this.setMode(QuestEditorModels.Mode.PACK_LIST);
         }
      }
   }

   protected void exitEditor() {
      if (!this.closingEditor) {
         if (this.ensureEditorAccess()) {
            this.flushCategoryBackgroundAutosave();
            this.closingEditor = true;
            clearPendingInitState();
            this.applyStagedChangesOnClose();
            Minecraft.getInstance().gui.setScreen(this.parent);
         }
      }
   }

   protected void requestExitEditor() {
      if (!this.hasUnsavedEditorChanges()) {
         this.exitEditor();
      } else {
         this.clearPendingDiscardState();
         this.pendingEditorExit = true;
         this.statusMessage = "";
         this.statusColor = 16765056;
      }
   }

   public void onClose() {
      this.exitEditor();
   }

   public void resize(int width, int height) {
      this.closeTransientMenus();
      this.pendingState = this.captureState();
      super.resize(width, height);
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void tick() {
      if (this.ensureEditorAccess()) {
         super.tick();
         this.tickCategoryBackgroundAutosave();
      }
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (!this.ensureEditorAccess()) {
         return true;
      }

      double mouseX = event.x() / this.uiScale;
      double mouseY = event.y() / this.uiScale;
      int button = event.button();
      MouseButtonEvent scaledEvent = new MouseButtonEvent(mouseX, mouseY, event.buttonInfo());
      if (this.isUnsavedChangesPopupOpen()) {
         return this.handleUnsavedChangesPopupClick(mouseX, mouseY, button);
      }

      if (this.emojiPickerOpen) {
         return this.clickEmojiPicker(mouseX, mouseY, button);
      }

      if (this.isItemPickerOpen()) {
         if (button == 1) {
            this.clickItemPicker(mouseX, mouseY, scaledEvent, doubleClick);
         }

         return true;
      } else if (this.popupMenus.hasOpenMenu()) {
         if (button == 1 && !this.clickTypeMenu(mouseX, mouseY)) {
            this.clickDropdownMenu(mouseX, mouseY);
         }

         return true;
      } else {
         if (button == 1 && this.clickCategoryDisplayField(mouseX, mouseY, scaledEvent, doubleClick)) {
            return true;
         }

         if (button == 1 && this.clickPackBackup(mouseX, mouseY)) {
            return true;
         }

         if (button == 1 && this.clickTitleFormatterButton(mouseX, mouseY, scaledEvent)) {
            return true;
         }

         if (button == 1
            && this.questNameLanguageButton != null
            && this.questNameLanguageButton.visible
            && this.questNameLanguageButton.active
            && this.questNameLanguageButton.isMouseOver(mouseX, mouseY)) {
            this.questNameLanguageButton.onPress(scaledEvent);
            return true;
         }

         if (button == 1 && this.saveButton != null && this.saveButton.visible && this.saveButton.active && this.saveButton.isMouseOver(mouseX, mouseY)) {
            this.saveButton.onPress(scaledEvent);
            return true;
         }

         if (button == 1) {
            if (this.catBackgroundModeButton != null
               && this.catBackgroundModeButton.visible
               && this.catBackgroundModeButton.active
               && this.catBackgroundModeButton.isMouseOver(mouseX, mouseY)) {
               this.catBackgroundModeButton.onPress(scaledEvent);
               return true;
            }

            if (this.catBackgroundAssetButton != null
               && this.catBackgroundAssetButton.visible
               && this.catBackgroundAssetButton.active
               && this.catBackgroundAssetButton.isMouseOver(mouseX, mouseY)) {
               this.catBackgroundAssetButton.onPress(scaledEvent);
               return true;
            }

            EditBox clickedIconBox = this.clickedVisibleIconBox(mouseX, mouseY);
            if (clickedIconBox != null) {
               this.openIconItemPicker(clickedIconBox);
               return true;
            }
         }

         if (button == 1) {
            if (!this.isInsideSuggestionBox(mouseX, mouseY) && !this.isInsideSuggestionTargetField(mouseX, mouseY)) {
               this.suppressIdSuggestions = true;
               this.clearIdSuggestions();
            } else {
               this.suppressIdSuggestions = false;
               this.invalidateIdSuggestions();
            }
         }

         if (button == 1
            && this.deleteConfirmArmed
            && (this.deleteQuestButton == null || !this.deleteQuestButton.visible || !this.deleteQuestButton.isMouseOver(mouseX, mouseY))) {
            this.disarmDeleteConfirm();
         }

         boolean clickedToolbar = button == 1 && this.clickToolbarButtons(mouseX, mouseY, scaledEvent);
         boolean clickedLeftList = button == 1 && this.leftList != null && this.leftList.visible && this.leftList.isMouseOver(mouseX, mouseY);
         if (button == 1 && this.pendingDiscardMode != null && !clickedToolbar && !clickedLeftList) {
            this.clearPendingDiscardState();
         }

         if (clickedToolbar) {
            return true;
         }

         if (button == 1 && this.clickIdSuggestion(mouseX, mouseY)) {
            return true;
         }

         if (this.clickDependencyRows(mouseX, mouseY, scaledEvent, doubleClick)) {
            return true;
         }

         if (button == 1 && this.clickDropdownFields(mouseX, mouseY)) {
            return true;
         }

         if (button == 1 && !this.isInsideSuggestionTargetField(mouseX, mouseY)) {
            this.clearEntryTextFocus();
         }

         if (button == 1
            && this.questTree != null
            && this.questTree.visible
            && this.questTree.isMouseOver(mouseX, mouseY)
            && this.questTree.tool() == QuestEditorTreeWidget.Tool.NONE
            && !this.questTree.hasNodeAt(mouseX, mouseY)
            && !this.treeCategoryId.isBlank()
            && this.currentPack != null) {
            this.openCurrentCategorySettings();
         }

         return super.mouseClicked(scaledEvent, doubleClick);
      }
   }

   protected boolean clickCategoryDisplayField(double mouseX, double mouseY, MouseButtonEvent event, boolean doubleClick) {
      EditBox[] fields = new EditBox[]{this.catNameBox, this.subNameBox};
      for (EditBox field : fields) {
         if (field != null && field.visible && field.active && field.isMouseOver(mouseX, mouseY)) {
            field.mouseClicked(event, doubleClick);
            field.setFocused(true);
            this.setFocused(field);
            return true;
         }
      }

      return false;
   }

   protected boolean clickTitleFormatterButton(double mouseX, double mouseY, InputWithModifiers input) {
      EditBox target = this.focusedTitleFormatBox();
      if (target == null) {
         if (this.questDescriptionBox != null && this.questDescriptionBox.isFocused()) {
            for (QuestEditorControls.TextInsertButton formatButton : this.descriptionFormatButtons) {
               if (formatButton.visible && formatButton.active && formatButton.isMouseOver(mouseX, mouseY)) {
                  formatButton.onPress(input);
                  this.setFocused(this.questDescriptionBox);
                  return true;
               }
            }
         }

         return false;
      }

      for (QuestEditorControls.TextInsertButton formatButton : this.descriptionFormatButtons) {
         if (formatButton.visible && formatButton.active && formatButton.isMouseOver(mouseX, mouseY)) {
            formatButton.onPress(input);
            this.setFocused(target);
            return true;
         }
      }

      return false;
   }

   protected boolean clickPackBackup(double mouseX, double mouseY) {
      if (this.editorType != QuestEditorModels.EditorType.PACK_OPTIONS) {
         return false;
      }

      for (QuestEditor.BackupRowHitbox hitbox : this.backupRowHitboxes) {
         if (hitbox.contains(mouseX, mouseY)) {
            this.confirmRestoreBackup(hitbox.snapshot());
            return true;
         }
      }

      return false;
   }

   protected boolean handleUnsavedChangesPopupClick(double mouseX, double mouseY, int button) {
      if (button != 1) {
         return true;
      }

      boolean confirmingTreeDelete = this.pendingTreeDeleteAction != null;
      boolean exitingEditor = this.pendingEditorExit;
      boolean navigatingBack = this.pendingBackNavigation;
      String save = confirmingTreeDelete ? "Delete" : trs("popup.save");
      String discard = confirmingTreeDelete ? "Cancel" : trs("popup.discard");
      String message = confirmingTreeDelete ? this.pendingTreeDeleteMessage : trs("popup.unsaved_changes");
      int popupW = Math.max(116, this.font.width(message) + 22);
      int popupH = 48;
      int x = (this.width - popupW) / 2;
      int y = (this.height - popupH) / 2;
      int gap = 18;
      int actionY = y + 30;
      int saveX = x + popupW / 2 - this.font.width(save) - gap / 2;
      int discardX = x + popupW / 2 + gap / 2;
      if (this.isInsideText(mouseX, mouseY, saveX, actionY, save)) {
         if (confirmingTreeDelete) {
            Runnable action = this.pendingTreeDeleteAction;
            this.pendingTreeDeleteAction = null;
            this.pendingTreeDeleteMessage = "";
            action.run();
            return true;
         }

         this.saveCurrent();
         if (!this.hasUnsavedEditorChanges()) {
            if (exitingEditor) {
               this.pendingEditorExit = false;
               this.exitEditor();
            } else if (navigatingBack) {
               this.performBackNavigation();
            } else {
               this.continuePendingDiscardNavigation();
            }
         }

         return true;
      } else if (this.isInsideText(mouseX, mouseY, discardX, actionY, discard)) {
         if (confirmingTreeDelete) {
            this.pendingTreeDeleteAction = null;
            this.pendingTreeDeleteMessage = "";
            return true;
         }

         if (exitingEditor) {
            this.pendingEditorExit = false;
            this.exitEditor();
         } else if (navigatingBack) {
            this.performBackNavigation();
         } else {
            this.continuePendingDiscardNavigation();
         }

         return true;
      } else {
         return true;
      }
   }

   protected void continuePendingDiscardNavigation() {
      QuestEditorModels.EditorEntry entry = this.pendingDiscardEntry;
      if (entry == null && this.leftList != null) {
         entry = this.leftList.entryById(this.pendingDiscardEntryId);
      }

      if (entry == null) {
         this.clearPendingDiscardState();
      } else {
         this.handleLeftClick(entry);
      }
   }

   protected boolean clickEmojiPicker(double mouseX, double mouseY, int button) {
      if (button != 1) {
         return true;
      }

      int cell = 18;
      int pickerW = 81;
      int pickerH = 112;
      int x = this.pxRight + this.pw + 11;
      int y = this.py;
      if (!(mouseX < x) && !(mouseX >= x + pickerW) && !(mouseY < y) && !(mouseY >= y + pickerH)) {
         List<String> emojis = QuestEditorEmojis.names();
         int maxPage = Math.max(0, (emojis.size() - 1) / 20);
         if (mouseY >= y + 99) {
            if (mouseX < x + 24) {
               this.emojiPickerPage = Math.max(0, this.emojiPickerPage - 1);
            } else if (mouseX > x + pickerW - 24) {
               this.emojiPickerPage = Math.min(maxPage, this.emojiPickerPage + 1);
            }

            return true;
         } else {
            if (mouseY < y + 10) {
               return true;
            }

            int col = (int)((mouseX - (x + 4)) / cell);
            int row = (int)((mouseY - (y + 10)) / cell);
            if (col >= 0 && col < 4 && row >= 0 && row < 5) {
               int index = this.emojiPickerPage * 4 * 5 + row * 4 + col;
               if (index >= 0 && index < emojis.size() && this.questDescriptionBox != null) {
                  this.questDescriptionBox.insertText(QuestEditorEmojis.text(emojis.get(index)));
                  this.setFocused(this.questDescriptionBox);
                  this.markCurrentEditorUnsaved();
               }

               return true;
            } else {
               return true;
            }
         }
      } else {
         this.emojiPickerOpen = false;
         return true;
      }
   }

   protected void renderEmojiButtonIcon(GuiGraphicsExtractor gg) {
      for (QuestEditorControls.TextInsertButton button : this.descriptionFormatButtons) {
         if ("__emoji__".equals(button.insertText()) && button.visible) {
            gg.blit(RenderPipelines.GUI_TEXTURED, EMOJI_BUTTON_TEX, button.getX() + 1, button.getY() + 1, 0.0F, 0.0F, 10, 10, 10, 10);
            return;
         }
      }
   }

   protected void renderEmojiPicker(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      if (this.emojiPickerOpen) {
         int cell = 18;
         int width = 81;
         int height = 112;
         int x = this.pxRight + this.pw + 11;
         int y = this.py;
         gg.pose().pushMatrix();
         gg.nextStratum();
         gg.blit(RenderPipelines.GUI_TEXTURED, EMOJI_GUI_TEX, x, y, 0.0F, 0.0F, width, height, width, height);
         gg.centeredText(this.font, tr("emoji_picker"), x + width / 2, y + 1, -1);
         List<String> emojis = QuestEditorEmojis.names();
         int start = this.emojiPickerPage * 4 * 5;

         for (int i = 0; i < 20 && start + i < emojis.size(); i++) {
            int px = x + 4 + i % 4 * cell;
            int py = y + 10 + i / 4 * cell;
            gg.blit(RenderPipelines.GUI_TEXTURED, QuestEditorEmojis.texture(emojis.get(start + i)), px + 1, py + 1, 0.0F, 0.0F, 16, 16, 16, 16);
         }

         int maxPage = Math.max(0, (emojis.size() - 1) / 20);
         gg.text(this.font, "<", x + 8, y + 101, this.emojiPickerPage > 0 ? -16777216 : -12303292, false);
         gg.text(this.font, ">", x + width - 12, y + 101, this.emojiPickerPage < maxPage ? -16777216 : -12303292, false);
         gg.pose().popMatrix();
      }
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (!this.ensureEditorAccess()) {
         return true;
      } else {
         double mouseX = event.x() / this.uiScale;
         double mouseY = event.y() / this.uiScale;
         int button = event.button();
         MouseButtonEvent scaledEvent = new MouseButtonEvent(mouseX, mouseY, event.buttonInfo());
         if (button == 1 && this.deleteHoldActive) {
            this.deleteHoldActive = false;
            return true;
         } else if (this.popupMenus.mouseReleased(button)) {
            return true;
         } else {
            return super.mouseReleased(scaledEvent);
         }
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
      if (!this.ensureEditorAccess()) {
         return true;
      }

      MouseButtonEvent scaledEvent = new MouseButtonEvent(event.x() / this.uiScale, event.y() / this.uiScale, event.buttonInfo());
      if (this.popupMenus.mouseDragged(scaledEvent.x(), scaledEvent.y(), event.button(), this::dropdownOptions)) {
         return true;
      }
      return super.mouseDragged(scaledEvent, dragX / this.uiScale, dragY / this.uiScale);
   }

   protected void clearEntryTextFocus() {
      for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
         box.setFocused(false);
      }

      for (ScaledMultiLineEditBox box : this.completionEntryBoxes) {
         box.setFocused(false);
      }

      for (ScaledMultiLineEditBox box : this.rewardEntryBoxes) {
         box.setFocused(false);
      }

      for (QuestEditorRowControls.EntryCountBox box : this.completionEntryCountBoxes) {
         box.setFocused(false);
      }

      for (QuestEditorRowControls.EntryCountBox box : this.rewardEntryCountBoxes) {
         box.setFocused(false);
      }
   }

   protected QuestEditorRowControls.EntryCountBox focusedEntryCountBox() {
      for (QuestEditorRowControls.EntryCountBox box : this.completionEntryCountBoxes) {
         if (box != null && box.visible && box.active && box.isFocused()) {
            return box;
         }
      }

      for (QuestEditorRowControls.EntryCountBox box : this.rewardEntryCountBoxes) {
         if (box != null && box.visible && box.active && box.isFocused()) {
            return box;
         }
      }

      return null;
   }

   protected boolean clickDependencyRows(double mouseX, double mouseY, MouseButtonEvent event, boolean doubleClick) {
      if (event.button() != 1) {
         return false;
      }

      if (this.editorType != QuestEditorModels.EditorType.QUEST) {
         return false;
      }

      if (this.clickRowControls(QuestEditorModels.EntryRowKind.COMPLETION, mouseX, mouseY, event, doubleClick)) {
         return true;
      }

      if (this.clickRowControls(QuestEditorModels.EntryRowKind.REWARD, mouseX, mouseY, event, doubleClick)) {
         return true;
      }

      if (this.dependencyEntryBoxes.isEmpty()) {
         return false;
      }

      for (QuestEditorRowControls.EntryRemoveButton removeButton : this.dependencyEntryRemoveButtons) {
         if (removeButton != null && removeButton.visible && removeButton.active && removeButton.isMouseOver(mouseX, mouseY)) {
            return removeButton.mouseClicked(event, doubleClick);
         }
      }

      for (QuestEditorControls.LockToggleButton lockButton : this.dependencyEntryLockButtons) {
         if (lockButton != null && lockButton.visible && lockButton.active && lockButton.isMouseOver(mouseX, mouseY)) {
            if (!lockButton.mouseClicked(event, doubleClick)) {
               return false;
            }

            this.setDependencyLockState(lockButton.isOn());
            return true;
         }
      }

      for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
         if (box != null && box.visible && box.active && box.isMouseOver(mouseX, mouseY)) {
            box.mouseClicked(event, doubleClick);
            box.setFocused(true);
            this.openDependencyDropdownRow = box;
            this.openDropdownMenu(QuestEditorModels.DropdownMenuTarget.QUEST_DEPENDENCY, box);
            return true;
         }
      }

      return false;
   }

   protected boolean clickRowControls(QuestEditorModels.EntryRowKind kind, double mouseX, double mouseY, MouseButtonEvent event, boolean doubleClick) {
      for (QuestEditorRowControls.EntryCountBox countBox : this.entryCountBoxes(kind)) {
         if (countBox != null && countBox.visible && countBox.active && countBox.isMouseOver(mouseX, mouseY)) {
            this.clearEntryTextFocus();
            countBox.mouseClicked(event, doubleClick);
            countBox.setFocused(true);
            countBox.selectAllText();
            return true;
         }
      }

      for (QuestEditorRowControls.EntryItemPickerButton pickerButton : this.entryItemPickerButtons(kind)) {
         if (pickerButton != null && pickerButton.visible && pickerButton.active && pickerButton.isMouseOver(mouseX, mouseY)) {
            this.clearEntryTextFocus();
            pickerButton.onPress(event);
            return true;
         }
      }

      for (QuestEditorRowControls.EntryTypeButton typeButton : this.entryTypeButtons(kind)) {
         if (typeButton != null && typeButton.visible && typeButton.active && typeButton.isMouseOver(mouseX, mouseY)) {
            this.clearEntryTextFocus();
            typeButton.onPress(event);
            return true;
         }
      }

      for (QuestEditorRowControls.EntryRemoveButton removeButton : this.entryRemoveButtons(kind)) {
         if (removeButton != null && removeButton.visible && removeButton.active && removeButton.isMouseOver(mouseX, mouseY)) {
            this.clearEntryTextFocus();
            return removeButton.mouseClicked(event, doubleClick);
         }
      }

      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);

      for (int i = 0; i < rows.size(); i++) {
         ScaledMultiLineEditBox box = rows.get(i);
         if (box != null && box.visible && box.active && box.isMouseOver(mouseX, mouseY)) {
            this.clearEntryTextFocus();
            if (box.mouseClicked(event, doubleClick)) {
               return true;
            }

            box.setFocused(true);
            return true;
         }
      }

      return false;
   }

   protected boolean clickDropdownFields(double mouseX, double mouseY) {
      if (this.editorType == QuestEditorModels.EditorType.SUBCATEGORY && this.isInsideBox(this.subCategoryBox, mouseX, mouseY)) {
         this.openDropdownMenu(QuestEditorModels.DropdownMenuTarget.SUBCATEGORY_PARENT, this.subCategoryBox);
         return true;
      } else if (this.editorType == QuestEditorModels.EditorType.QUEST && this.isInsideBox(this.questCategoryBox, mouseX, mouseY)) {
         this.openDropdownMenu(QuestEditorModels.DropdownMenuTarget.QUEST_CATEGORY, this.questCategoryBox);
         return true;
      } else if (this.editorType == QuestEditorModels.EditorType.QUEST
         && !this.dropdownBoxValue(this.questCategoryBox).isBlank()
         && this.isInsideBox(this.questSubCategoryBox, mouseX, mouseY)) {
         this.openDropdownMenu(QuestEditorModels.DropdownMenuTarget.QUEST_SUBCATEGORY, this.questSubCategoryBox);
         return true;
      } else {
         return false;
      }
   }

   protected boolean clickToolbarButtons(double mouseX, double mouseY, InputWithModifiers input) {
      if (this.treeExpandButton != null && this.treeExpandButton.visible && this.treeExpandButton.active && this.treeExpandButton.isMouseOver(mouseX, mouseY)) {
         this.treeExpandButton.onPress(input);
         return true;
      } else if (this.createPackButton != null
         && this.createPackButton.visible
         && this.createPackButton.active
         && this.createPackButton.isMouseOver(mouseX, mouseY)) {
         this.createPackButton.onPress(input);
         return true;
      } else if (this.createEntryButton != null
         && this.createEntryButton.visible
         && this.createEntryButton.active
         && this.createEntryButton.isMouseOver(mouseX, mouseY)) {
         this.createEntryButton.onPress(input);
         return true;
      } else if (this.treeMoveButton != null && this.treeMoveButton.visible && this.treeMoveButton.active && this.treeMoveButton.isMouseOver(mouseX, mouseY)) {
         this.treeMoveButton.onPress();
         return true;
      } else if (this.treeDeleteButton != null
         && this.treeDeleteButton.visible
         && this.treeDeleteButton.active
         && this.treeDeleteButton.isMouseOver(mouseX, mouseY)) {
         this.treeDeleteButton.onPress();
         return true;
      } else if (this.treeConnectorButton != null
         && this.treeConnectorButton.visible
         && this.treeConnectorButton.active
         && this.treeConnectorButton.isMouseOver(mouseX, mouseY)) {
         this.treeConnectorButton.onPress();
         return true;
      } else if (this.importQuestPackButton != null
         && this.importQuestPackButton.visible
         && this.importQuestPackButton.active
         && this.importQuestPackButton.isMouseOver(mouseX, mouseY)) {
         this.importQuestPackButton.onPress(input);
         return true;
      } else if (this.categoriesTabButton != null
         && this.categoriesTabButton.visible
         && this.categoriesTabButton.active
         && this.categoriesTabButton.isMouseOver(mouseX, mouseY)) {
         this.categoriesTabButton.onPress(input);
         return true;
      } else if (this.subCategoriesTabButton != null
         && this.subCategoriesTabButton.visible
         && this.subCategoriesTabButton.active
         && this.subCategoriesTabButton.isMouseOver(mouseX, mouseY)) {
         this.subCategoriesTabButton.onPress(input);
         return true;
      } else if (this.questsTabButton != null
         && this.questsTabButton.visible
         && this.questsTabButton.active
         && this.questsTabButton.isMouseOver(mouseX, mouseY)) {
         this.questsTabButton.onPress(input);
         return true;
      } else if (this.exportPackButton != null
         && this.exportPackButton.visible
         && this.exportPackButton.active
         && this.exportPackButton.isMouseOver(mouseX, mouseY)) {
         this.exportPackButton.onPress(input);
         return true;
      } else if (this.backButton != null && this.backButton.visible && this.backButton.active && this.backButton.isMouseOver(mouseX, mouseY)) {
         this.backButton.onPress(input);
         return true;
      } else if (this.duplicateButton != null
         && this.duplicateButton.visible
         && this.duplicateButton.active
         && this.duplicateButton.isMouseOver(mouseX, mouseY)) {
         this.duplicateButton.onPress(input);
         return true;
      } else if (this.deleteQuestButton != null
         && this.deleteQuestButton.visible
         && this.deleteQuestButton.active
         && this.deleteQuestButton.isMouseOver(mouseX, mouseY)) {
         this.handleDeleteButtonPress();
         return true;
      } else {
         return false;
      }
   }

   public boolean keyPressed(KeyEvent event) {
      if (!this.ensureEditorAccess()) {
         return true;
      }

      int keyCode = event.key();
      if (this.popupMenus.keyPressed(keyCode, this::dropdownOptions)) {
         return true;
      }

      if (this.categorySubCategorySection != null && this.categorySubCategorySection.keyPressed(event)) {
         return true;
      }

      if (!this.isInputCaptured() && this.questTree != null && this.questTree.visible && this.questTree.keyPressed(event)) {
         if (this.treeTool != this.questTree.tool()) {
            this.setTreeTool(this.questTree.tool());
         }

         return true;
      } else {
         if (this.itemPickerSearchBox != null
            && this.itemPickerSearchBox.active
            && this.itemPickerSearchBox.isFocused()
            && this.itemPickerSearchBox.keyPressed(event)) {
            this.itemPickerPage = 0;
            return true;
         }

         QuestEditorRowControls.EntryCountBox focusedCountBox = this.focusedEntryCountBox();
         if (focusedCountBox != null && focusedCountBox.keyPressed(event)) {
            return true;
         }

         if (keyCode == 41 && this.isItemPickerOpen()) {
            this.closeItemPicker();
            return true;
         }

         if (keyCode == 41) {
            if (this.pendingTreeDeleteAction != null) {
               this.pendingTreeDeleteAction = null;
               this.pendingTreeDeleteMessage = "";
               return true;
            }

            if (this.isUnsavedChangesPopupOpen()) {
               return true;
            }

            this.requestExitEditor();
            return true;
         } else {
            this.suppressIdSuggestions = false;

            for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
               if (box != null && box.visible && box.active && box.isFocused() && box.keyPressed(event)) {
                  return true;
               }
            }

            for (ScaledMultiLineEditBox box : this.completionEntryBoxes) {
               if (box != null && box.visible && box.active && box.isFocused() && box.keyPressed(event)) {
                  return true;
               }
            }

            for (ScaledMultiLineEditBox box : this.rewardEntryBoxes) {
               if (box != null && box.visible && box.active && box.isFocused() && box.keyPressed(event)) {
                  return true;
               }
            }

            if (keyCode == 43) {
               if (!this.activeIdSuggestions.isEmpty() && (this.idSuggestionField != null || this.idSuggestionMultiLineField != null)) {
                  String suggestion = this.activeIdSuggestions.get(0);
                  if (this.idSuggestionField != null) {
                     this.applyIdSuggestion(this.idSuggestionField, suggestion);
                  } else if (this.idSuggestionMultiLineField != null) {
                     this.applyMultiLineIdSuggestion(this.idSuggestionMultiLineField, suggestion);
                  }

                  return true;
               }

               EditBox focused = this.focusedEditBox();
               if (focused != null) {
                  String suggestion = this.suggestionCaches.computeIconSuggestion(focused.getValue());
                  if (suggestion != null && !suggestion.isBlank()) {
                     focused.setValue(suggestion);
                     focused.setCursorPosition(suggestion.length());
                     return true;
                  }
               }
            }

            return super.keyPressed(event);
         }
      }
   }

   public boolean charTyped(CharacterEvent event) {
      if (!this.ensureEditorAccess()) {
         return true;
      }

      char codePoint = (char)event.codepoint();
      if (this.popupMenus.charTyped(codePoint, this::dropdownOptions)) {
         return true;
      }

      if (this.categorySubCategorySection != null && this.categorySubCategorySection.charTyped(event)) {
         return true;
      }

      if (this.itemPickerSearchBox != null
         && this.itemPickerSearchBox.active
         && this.itemPickerSearchBox.isFocused()
         && this.itemPickerSearchBox.charTyped(event)) {
         this.itemPickerPage = 0;
         return true;
      }

      QuestEditorRowControls.EntryCountBox focusedCountBox = this.focusedEntryCountBox();
      if (focusedCountBox != null && focusedCountBox.charTyped(event)) {
         return true;
      }

      this.suppressIdSuggestions = false;

      for (ScaledMultiLineEditBox box : this.dependencyEntryBoxes) {
         if (box != null && box.visible && box.active && box.isFocused() && box.charTyped(event)) {
            return true;
         }
      }

      for (ScaledMultiLineEditBox box : this.completionEntryBoxes) {
         if (box != null && box.visible && box.active && box.isFocused() && box.charTyped(event)) {
            return true;
         }
      }

      for (ScaledMultiLineEditBox box : this.rewardEntryBoxes) {
         if (box != null && box.visible && box.active && box.isFocused() && box.charTyped(event)) {
            return true;
         }
      }

      return super.charTyped(event);
   }

   @Override
   protected void openTypeMenu(QuestEditorModels.EntryRowKind kind, int row, int x, int y, int w) {
      this.popupMenus.openTypeMenu(kind, row, x, y, w);
   }

   protected boolean clickTypeMenu(double mouseX, double mouseY) {
      return this.popupMenus.clickTypeMenu(mouseX, mouseY, (kind, selection) -> this.setRowType(kind, selection.row(), selection.type()));
   }

   protected void renderTypeMenu(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      this.popupMenus.renderTypeMenu(gg, this.font, mouseX, mouseY);
   }

   protected boolean scrollTypeMenu(double mouseX, double mouseY, double delta) {
      return this.popupMenus.scrollTypeMenu(mouseX, mouseY, delta);
   }

   @Override
   protected void openDropdownMenu(QuestEditorModels.DropdownMenuTarget target, AbstractWidget box) {
      this.popupMenus.openDropdownMenu(target, box, this.py, this.ph, this::dropdownOptions);
   }

   protected boolean clickDropdownMenu(double mouseX, double mouseY) {
      boolean handled = this.popupMenus.clickDropdownMenu(mouseX, mouseY, this::dropdownOptions, this::applyDropdownSelection);
      if (!this.popupMenus.hasOpenMenu()) {
         this.openTranslationLanguageRow = null;
         this.openDependencyDropdownRow = null;
      }

      return handled;
   }

   protected void renderDropdownMenu(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      this.popupMenus.renderDropdownMenu(gg, this.font, mouseX, mouseY, this::dropdownOptions);
   }

   protected boolean scrollDropdownMenu(double mouseX, double mouseY, double delta) {
      return this.popupMenus.scrollDropdownMenu(mouseX, mouseY, delta, this::dropdownOptions);
   }

   protected List<String> dropdownOptions(QuestEditorModels.DropdownMenuTarget target) {
      if (target != QuestEditorModels.DropdownMenuTarget.QUEST_NAME_LANGUAGE && target != QuestEditorModels.DropdownMenuTarget.QUEST_DESCRIPTION_LANGUAGE) {
         if (target != QuestEditorModels.DropdownMenuTarget.QUEST_DEPENDENCY) {
            List<String> out = new ArrayList<>();
            out.add(trs("none"));
            if (target != QuestEditorModels.DropdownMenuTarget.SUBCATEGORY_PARENT && target != QuestEditorModels.DropdownMenuTarget.QUEST_CATEGORY) {
               String categoryId = this.dropdownBoxValue(this.questCategoryBox);
               if (categoryId.isBlank()) {
                  return out;
               }

               String key = categoryId.toLowerCase(Locale.ROOT);

               for (String id : this.subCategoryByCategorySuggestion.getOrDefault(key, List.of())) {
                  if (id != null && !id.isBlank() && !out.contains(id)) {
                     out.add(id);
                  }
               }

               return out;
            } else {
               for (String id : this.categorySuggestionCache) {
                  if (id != null && !id.isBlank() && !"all".equalsIgnoreCase(id.trim()) && !out.contains(id)) {
                     out.add(id);
                  }
               }

               return out;
            }
         } else {
            String prefix = this.multiLineSuggestionPrefix(this.openDependencyDropdownRow);
            List<String> dependencies = new ArrayList<>();

            for (String id : this.questPackDependencySuggestionCache) {
               if (id != null && !id.isBlank() && !id.equals(this.questIdBox.getValue()) && (prefix.isBlank() || this.matchesIdPrefix(id, prefix))) {
                  dependencies.add(id);
               }
            }

            return dependencies;
         }
      } else {
         return QUEST_LANGUAGE_CODES;
      }
   }

   protected void applyDropdownSelection(QuestEditorModels.DropdownMenuTarget target, String value) {
      String normalized = this.normalizeDropdownValue(value);
      switch (target) {
         case SUBCATEGORY_PARENT:
            this.setDropdownBoxValue(this.subCategoryBox, normalized);
            break;
         case QUEST_CATEGORY:
            String previous = this.dropdownBoxValue(this.questCategoryBox);
            this.setDropdownBoxValue(this.questCategoryBox, normalized);
            if (!Objects.equals(previous, normalized)) {
               this.setDropdownBoxValue(this.questSubCategoryBox, "");
            }

            if (this.editorType == QuestEditorModels.EditorType.QUEST) {
               this.applyQuestEditorFields();
            }
            break;
         case QUEST_SUBCATEGORY:
            this.setDropdownBoxValue(this.questSubCategoryBox, normalized);
            break;
         case QUEST_DEPENDENCY:
            if (this.openDependencyDropdownRow != null) {
               this.applyMultiLineIdSuggestion(this.openDependencyDropdownRow, value);
            }

            this.openDependencyDropdownRow = null;
            break;
         case QUEST_NAME_LANGUAGE:
         case QUEST_DESCRIPTION_LANGUAGE:
            if (this.openTranslationLanguageRow != null) {
               this.openTranslationLanguageRow.locale = this.normalizeLanguageCode(value);
               this.openTranslationLanguageRow.language.setTooltip(Tooltip.create(Component.literal(this.openTranslationLanguageRow.locale)));
            }

            this.openTranslationLanguageRow = null;
         case PREFERRED_LANGUAGE:
      }
   }

   protected void setRowType(QuestEditorModels.EntryRowKind kind, int row, String type) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      if (row >= 0 && row < rows.size()) {
         ScaledMultiLineEditBox box = rows.get(row);
         String normalized = QuestEditorEntryTypes.normalize(kind, type);
         String current = this.safe(box.getValue());
         QuestEditorModels.ParsedEntry parsed = this.rowParsedBody(kind, box, current);
         this.entryTypeByBox.put(box, normalized);
         if (QuestEditorEntryTypes.pickerModeForType(kind, normalized) == QuestEditorModels.PickerMode.NONE) {
            this.selectedItemIdByBox.remove(box);
            this.selectedItemIdsByBox.remove(box);
            this.selectedItemComponentsByBox.remove(box);
         }

         this.entryCountByBox.putIfAbsent(box, 1);
         if (this.usesCompactEntryBody(kind, normalized)) {
            String display = this.entryRowDisplayValue(kind, normalized, parsed, current);
            if (!current.equals(display)) {
               box.setValue(display);
               box.setCursorPosition(Math.min(box.getCursorPosition(), display.length()));
            }
         }

         this.entryRowsDirty = true;
         this.syncEntryBackingValues();
      }
   }

   @Override
   protected boolean isItemPickerOpen() {
      return this.itemPickerIconTarget != null || this.itemPickerKind != null && this.itemPickerRow >= 0;
   }

   protected boolean itemPickerAllowsTags() {
      if (this.pickerMode == QuestEditorModels.PickerMode.ITEMS
         && this.itemPickerIconTarget == null
         && this.itemPickerKind == QuestEditorModels.EntryRowKind.COMPLETION) {
         List<ScaledMultiLineEditBox> rows = this.entryRows(this.itemPickerKind);
         if (this.itemPickerRow >= 0 && this.itemPickerRow < rows.size()) {
            String type = this.effectiveRowType(this.itemPickerKind, rows.get(this.itemPickerRow));
            return "collect".equals(type) || "submit".equals(type) || "item".equals(type);
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @Override
   protected void openIconItemPicker(EditBox target) {
      if (target != null) {
         this.itemPickerIconTarget = target;
         this.itemPickerKind = null;
         this.itemPickerRow = -1;
         this.pickerMode = QuestEditorModels.PickerMode.ITEMS;
         this.itemPickerTab = target == this.catBackgroundBox && this.catBackgroundMode != QuestEditorScreen.CategoryBackgroundMode.TILEABLE
            ? QuestEditorModels.ItemPickerTab.CUSTOM
            : QuestEditorModels.ItemPickerTab.CREATIVE;
         this.itemPickerPage = 0;
         if (this.itemPickerSearchBox == null) {
            this.itemPickerSearchBox = new EditBox(this.font, 0, 0, 146, 12, tr("search_picker"));
            this.itemPickerSearchBox.setMaxLength(128);
            this.itemPickerSearchBox.setBordered(false);
            this.itemPickerSearchBox.setResponder(value -> {
               this.itemPickerSearchQuery = this.safe(value);
               this.itemPickerPage = 0;
               this.invalidateTagPageCache();
            });
            this.addRenderableWidget(this.itemPickerSearchBox);
         }

         this.itemPickerSearchBox.setValue("");
         this.itemPickerSearchBox.setFocused(true);
         this.itemPickerSearchBox.visible = true;
         this.itemPickerSearchBox.active = true;
      }
   }

   @Override
   protected void openItemPicker(QuestEditorModels.EntryRowKind kind, int row) {
      if (row >= 0 && row < this.entryRows(kind).size()) {
         String type = this.effectiveRowType(kind, this.entryRows(kind).get(row));
         QuestEditorModels.PickerMode mode = QuestEditorEntryTypes.pickerModeForType(kind, type);
         if (mode != QuestEditorModels.PickerMode.NONE) {
            this.itemPickerIconTarget = null;
            this.itemPickerKind = kind;
            this.itemPickerRow = row;
            this.pickerMode = mode;
            if (!this.itemPickerAllowsTags() && this.itemPickerTab == QuestEditorModels.ItemPickerTab.TAGS) {
               this.itemPickerTab = QuestEditorModels.ItemPickerTab.CREATIVE;
            }

            this.itemPickerPage = 0;
            if (this.itemPickerSearchBox == null) {
               this.itemPickerSearchBox = new EditBox(this.font, 0, 0, 146, 12, tr("search_picker"));
               this.itemPickerSearchBox.setMaxLength(128);
               this.itemPickerSearchBox.setBordered(false);
               this.itemPickerSearchBox.setResponder(value -> {
                  this.itemPickerSearchQuery = this.safe(value);
                  this.itemPickerPage = 0;
                  this.invalidateTagPageCache();
               });
               this.addRenderableWidget(this.itemPickerSearchBox);
            }

            this.itemPickerPendingSelection.clear();
            this.itemPickerOriginalSelection.clear();
            List<String> existing = this.selectedIdsForRow(this.entryRows(kind).get(row));
            this.itemPickerOriginalSelection.addAll(existing);
            this.itemPickerPendingSelection.addAll(existing);
            this.itemPickerMultiSelect = (mode == QuestEditorModels.PickerMode.ITEMS || mode == QuestEditorModels.PickerMode.MOBS) && existing.size() > 1;
            this.itemPickerSearchBox.setValue("");
            this.itemPickerSearchBox.setFocused(true);
            this.itemPickerSearchBox.visible = true;
            this.itemPickerSearchBox.active = true;
            this.itemPickerSearchQuery = "";
            this.invalidateTagPageCache();
         }
      }
   }

   @Override
   protected void closeItemPicker() {
      this.itemPickerKind = null;
      this.itemPickerRow = -1;
      this.itemPickerIconTarget = null;
      this.itemPickerMultiSelect = false;
      this.itemPickerPendingSelection.clear();
      this.itemPickerOriginalSelection.clear();
      if (this.itemPickerSearchBox != null) {
         this.itemPickerSearchBox.visible = false;
         this.itemPickerSearchBox.active = false;
         this.itemPickerSearchBox.setFocused(false);
      }
   }

   protected boolean clickItemPicker(double mouseX, double mouseY, MouseButtonEvent event, boolean doubleClick) {
      if (!this.isItemPickerOpen()) {
         return false;
      }

      int x = this.itemPickerX();
      int y = this.itemPickerY();
      int closeX = this.pickerCloseX(x);
      int closeY = this.pickerCloseY(y);
      if (mouseX >= closeX && mouseX <= closeX + 13 && mouseY >= closeY && mouseY <= closeY + 13) {
         this.closeItemPicker();
         return true;
      }

      if (this.isItemPickerMultiToggleAvailable()) {
         if (QuestEditorItemPickerRenderer.isPointWithin(mouseX, mouseY, x + 6, y + 112 + 4, 86, 16)) {
            if (this.itemPickerMultiSelect && this.itemPickerPendingSelection.size() > 1) {
               this.itemPickerMultiSelect = true;
               this.statusMessage = trs("status.reduce_selection_before_disable");
               this.statusColor = 16744576;
            } else {
               this.itemPickerMultiSelect = !this.itemPickerMultiSelect;
               if (this.itemPickerMultiSelect && this.itemPickerPendingSelection.isEmpty()) {
                  this.itemPickerPendingSelection.addAll(this.itemPickerOriginalSelection);
               }
            }

            return true;
         }

         if (QuestEditorItemPickerRenderer.isPointWithin(mouseX, mouseY, x + 172 - 62, y + 112 + 4, 56, 16)) {
            if (!this.itemPickerPendingSelection.isEmpty()) {
               this.applyItemPickerMultiSelection();
               this.closeItemPicker();
            }

            return true;
         }
      }

      if (this.itemPickerSearchBox != null && this.itemPickerSearchBox.isMouseOver(mouseX, mouseY)) {
         return this.itemPickerSearchBox.mouseClicked(event, doubleClick);
      }

      if ((this.pickerMode == QuestEditorModels.PickerMode.ITEMS || this.itemPickerIconTarget != null) && this.clickPickerSideTab(mouseX, mouseY, x, y)) {
         return true;
      }

      if (this.itemPickerIconTarget != null
         && this.itemPickerTab == QuestEditorModels.ItemPickerTab.CUSTOM
         && QuestEditorItemPickerRenderer.isPointWithin(mouseX, mouseY, x + 24, y + 112 + 4, 124, 16)) {
         this.openCustomAssetsDirectory();
         return true;
      }

      if (!(mouseX < x) && !(mouseX > x + 172) && !(mouseY < y) && !(mouseY > y + 112)) {
         int gridX = x + 5;
         int gridY = y + 19;
         if (mouseX >= gridX && mouseX < x + 163 && mouseY >= gridY && mouseY < y + 95) {
            int col = (int)((mouseX - gridX) / 18.0);
            int row = (int)((mouseY - gridY) / 18.0);
            int idx = row * 9 + col;
            QuestEditorModels.PickerPageData page = this.currentPickerPageData();
            List<ItemStack> items = page.items();
            List<String> ids = page.ids();
            if (idx >= 0 && idx < items.size()) {
               if (this.itemPickerMultiSelect && this.isItemPickerMultiToggleAvailable()) {
                  String selectedId = idx < ids.size() ? ids.get(idx) : this.pickerSelectionId(items.get(idx));
                  this.togglePendingItemPickerSelection(selectedId);
                  return true;
               }

               if (this.pickerMode == QuestEditorModels.PickerMode.ITEMS
                  && this.itemPickerTab == QuestEditorModels.ItemPickerTab.TAGS
                  && this.itemPickerAllowsTags()) {
                  if (idx < ids.size()) {
                     this.applyPickedItemTag(ids.get(idx));
                  }
               } else if (this.pickerMode == QuestEditorModels.PickerMode.MOBS) {
                  if (idx < ids.size()) {
                     this.applyPickedMob(ids.get(idx));
                  }
               } else if (this.itemPickerIconTarget != null && this.itemPickerTab == QuestEditorModels.ItemPickerTab.EFFECTS) {
                  if (idx < ids.size()) {
                     String id = ids.get(idx);
                     this.applyPickedIcon(id.startsWith("boundless:emoji/") ? id : "boundless:effect/" + id.replace(':', '/'));
                  }
               } else if (this.itemPickerIconTarget == null || this.itemPickerTab != QuestEditorModels.ItemPickerTab.CUSTOM) {
                  this.applyPickedItem(items.get(idx));
               } else if (idx < ids.size()) {
                  this.applyPickedIcon(ids.get(idx));
               }

               this.closeItemPicker();
            }

            return true;
         } else {
            return true;
         }
      } else {
         this.closeItemPicker();
         return true;
      }
   }

   protected boolean scrollItemPicker(double mouseX, double mouseY, double delta) {
      if (!this.isItemPickerOpen()) {
         return false;
      } else {
         int x = this.itemPickerX();
         int y = this.itemPickerY();
         if (!(mouseX < x) && !(mouseX > x + 172) && !(mouseY < y) && !(mouseY > y + 112)) {
            int pageSize = 36;
            int resultCount = this.currentPickerPageData().totalCount();
            int maxPage = Math.max(0, (resultCount - 1) / pageSize);
            this.itemPickerPage = Mth.clamp(this.itemPickerPage - (delta > 0.0 ? 1 : -1), 0, maxPage);
            return true;
         } else {
            return false;
         }
      }
   }

   protected void renderItemPicker(GuiGraphicsExtractor gg, int mouseX, int mouseY) {
      if (this.isItemPickerOpen()) {
         QuestEditorItemPickerRenderer.render(
            new QuestEditorItemPickerRenderer.RenderRequest(
               gg,
               this.font,
               this.itemPickerSearchBox,
               this.width,
               this.height,
               mouseX,
               mouseY,
               this.pickerMode,
               this.itemPickerTab,
               this.itemPickerIconTarget != null,
               this.itemPickerAllowsTags(),
               this.isItemPickerMultiToggleAvailable(),
               this.itemPickerMultiSelect,
               this.itemPickerPendingSelection,
               this.currentPickerPageData(),
               this.suggestionCaches.effectSuggestions(),
               this::pickerSelectionId,
               this.itemPickerIconTarget == this.catBackgroundBox && this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.TILEABLE,
               this.itemPickerIconTarget == this.catBackgroundBox && this.catBackgroundMode != QuestEditorScreen.CategoryBackgroundMode.TILEABLE
            )
         );
      }
   }

   protected boolean isItemPickerMultiToggleAvailable() {
      return (this.pickerMode == QuestEditorModels.PickerMode.ITEMS || this.pickerMode == QuestEditorModels.PickerMode.MOBS)
         && (
            this.itemPickerKind == QuestEditorModels.EntryRowKind.COMPLETION
               || this.itemPickerKind == QuestEditorModels.EntryRowKind.REWARD && this.pickerMode == QuestEditorModels.PickerMode.ITEMS
         );
   }

   protected void togglePendingItemPickerSelection(String id) {
      String normalized = this.safe(id).trim();
      if (!normalized.isBlank()) {
         if (this.itemPickerPendingSelection.contains(normalized)) {
            this.itemPickerPendingSelection.remove(normalized);
         } else {
            this.itemPickerPendingSelection.add(normalized);
         }
      }
   }

   protected void applyItemPickerMultiSelection() {
      if (this.isItemPickerOpen() && this.itemPickerKind != null) {
         List<ScaledMultiLineEditBox> rows = this.entryRows(this.itemPickerKind);
         if (this.itemPickerRow >= 0 && this.itemPickerRow < rows.size()) {
            ScaledMultiLineEditBox box = rows.get(this.itemPickerRow);
            List<String> acceptedIds = new ArrayList<>(this.itemPickerPendingSelection);
            if (!acceptedIds.isEmpty()) {
               this.selectedItemIdByBox.put(box, QuestItemSpec.stripComponents(acceptedIds.get(0)));
               this.selectedItemIdsByBox.put(box, List.copyOf(acceptedIds));
               this.selectedItemComponentsByBox.remove(box);
               box.setValue(this.displayNameForEntrySelection(this.itemPickerKind, box, acceptedIds));
               box.setFocused(true);
               this.entryRowsDirty = true;
               this.syncEntryBackingValues();
            }
         }
      }
   }

   protected void invalidateTagPageCache() {
      this.itemPickerData.invalidate();
   }

   protected int itemPickerX() {
      return QuestEditorItemPickerRenderer.pickerX(this.width);
   }

   protected int itemPickerY() {
      return QuestEditorItemPickerRenderer.pickerY(this.height);
   }

   protected boolean clickPickerSideTab(double mouseX, double mouseY, int pickerX, int pickerY) {
      if (this.itemPickerIconTarget != null) {
         if (this.itemPickerIconTarget == this.catBackgroundBox) {
            QuestEditorModels.ItemPickerTab allowedTab = this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.TILEABLE
               ? QuestEditorModels.ItemPickerTab.CREATIVE
               : QuestEditorModels.ItemPickerTab.CUSTOM;
            boolean overTab = QuestEditorItemPickerRenderer.isMouseOverSideTab(mouseX, mouseY, pickerX, pickerY, allowedTab, false);
            if (overTab) {
               this.itemPickerTab = allowedTab;
            }

            return overTab;
         } else {
            if (QuestEditorItemPickerRenderer.isMouseOverSideTab(mouseX, mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CREATIVE, false)) {
               this.itemPickerTab = QuestEditorModels.ItemPickerTab.CREATIVE;
            } else if (QuestEditorItemPickerRenderer.isMouseOverSideTab(mouseX, mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.EFFECTS, false)) {
               this.itemPickerTab = QuestEditorModels.ItemPickerTab.EFFECTS;
            } else {
               if (!QuestEditorItemPickerRenderer.isMouseOverSideTab(mouseX, mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CUSTOM, false)) {
                  return false;
               }

               this.itemPickerTab = QuestEditorModels.ItemPickerTab.CUSTOM;
            }

            this.itemPickerPage = 0;
            this.itemPickerSearchQuery = "";
            if (this.itemPickerSearchBox != null) {
               this.itemPickerSearchBox.setValue("");
            }

            if (this.itemPickerTab == QuestEditorModels.ItemPickerTab.CUSTOM) {
               this.statusMessage = trs("status.custom_assets_help");
               this.statusColor = -1;
            } else if (this.statusColor == -1) {
               this.statusMessage = "";
            }

            return true;
         }
      } else if (QuestEditorItemPickerRenderer.isMouseOverSideTab(
         mouseX, mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.CREATIVE, this.itemPickerAllowsTags()
      )) {
         this.itemPickerTab = QuestEditorModels.ItemPickerTab.CREATIVE;
         this.itemPickerPage = 0;
         return true;
      } else if (this.itemPickerAllowsTags()
         && QuestEditorItemPickerRenderer.isMouseOverSideTab(mouseX, mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.TAGS, true)) {
         this.itemPickerTab = QuestEditorModels.ItemPickerTab.TAGS;
         this.itemPickerPage = 0;
         return true;
      } else if (QuestEditorItemPickerRenderer.isMouseOverSideTab(
         mouseX, mouseY, pickerX, pickerY, QuestEditorModels.ItemPickerTab.INVENTORY, this.itemPickerAllowsTags()
      )) {
         this.itemPickerTab = QuestEditorModels.ItemPickerTab.INVENTORY;
         this.itemPickerPage = 0;
         return true;
      } else {
         return false;
      }
   }

   protected int pickerCloseX(int pickerX) {
      return QuestEditorItemPickerRenderer.closeX(pickerX);
   }

   protected int pickerCloseY(int pickerY) {
      return QuestEditorItemPickerRenderer.closeY(pickerY);
   }

   protected String pickerSelectionId(ItemStack stack) {
      return this.itemPickerData.pickerSelectionId(stack, this.pickerMode, this.itemPickerTab, this.minecraft);
   }

   protected QuestEditorModels.PickerPageData currentPickerPageData() {
      if (this.itemPickerIconTarget == this.catBackgroundBox && this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.TILEABLE) {
         String query = this.safe(this.itemPickerSearchQuery).trim().toLowerCase(Locale.ROOT);
         List<String> ids = new ArrayList<>();
         Set<String> seenTextures = new HashSet<>();

         for (String id : this.suggestionCaches.itemSuggestions()) {
            Identifier resource = Identifier.tryParse(id);
            if (resource != null
               && (query.isBlank() || id.contains(query))
               && BuiltInRegistries.ITEM.getOptional(resource).orElse(null) instanceof BlockItem blockItem) {
               Block block = blockItem.getBlock();
               if (this.isFullBackgroundBlock(block)) {
                  TextureAtlasSprite sprite = this.minecraft.getModelManager().getBlockStateModelSet().getParticleMaterial(block.defaultBlockState()).sprite();
                  if (seenTextures.add(sprite.contents().name().toString())) {
                     Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
                     if (blockId != null) {
                        ids.add(blockId.toString());
                     }
                  }
               }
            }
         }

         int pageSize = 36;
         int maxPage = Math.max(0, (ids.size() - 1) / pageSize);
         this.itemPickerPage = Mth.clamp(this.itemPickerPage, 0, maxPage);
         int start = Math.min(ids.size(), this.itemPickerPage * pageSize);
         int end = Math.min(ids.size(), start + pageSize);
         List<ItemStack> items = new ArrayList<>();

         for (int index = start; index < end; index++) {
            items.add(new ItemStack((ItemLike)BuiltInRegistries.ITEM.getOptional(Identifier.parse(ids.get(index))).orElseThrow()));
         }

         return new QuestEditorModels.PickerPageData(ids.size(), items, ids.subList(start, end));
      } else if (this.itemPickerIconTarget != null && this.itemPickerTab == QuestEditorModels.ItemPickerTab.CUSTOM) {
         List<String> ids = QuestEditorCustomIcons.ids();
         String query = this.safe(this.itemPickerSearchQuery).toLowerCase(Locale.ROOT);
         ids = ids.stream().filter(idx -> query.isBlank() || idx.contains(query)).toList();
         int start = Math.min(ids.size(), this.itemPickerPage * 9 * 4);
         int end = Math.min(ids.size(), start + 36);
         List<ItemStack> items = new ArrayList<>();

         for (int i = start; i < end; i++) {
            items.add(new ItemStack(Items.PAPER));
         }

         return new QuestEditorModels.PickerPageData(ids.size(), items, ids.subList(start, end));
      } else if (this.itemPickerIconTarget != null && this.itemPickerTab == QuestEditorModels.ItemPickerTab.EFFECTS) {
         String query = this.safe(this.itemPickerSearchQuery).trim().toLowerCase(Locale.ROOT);
         List<String> ids = new ArrayList<>();

         for (String id : this.suggestionCaches.effectSuggestions()) {
            if (query.isBlank() || id.contains(query)) {
               ids.add(id);
            }
         }

         for (String name : QuestEditorEmojis.names()) {
            if (query.isBlank() || name.contains(query)) {
               ids.add(QuestEditorEmojis.iconId(name));
            }
         }

         int start = Math.min(ids.size(), this.itemPickerPage * 9 * 4);
         int end = Math.min(ids.size(), start + 36);
         List<ItemStack> items = new ArrayList<>();

         for (int i = start; i < end; i++) {
            String id = ids.get(i);
            items.add(id.startsWith("boundless:emoji/") ? new ItemStack(Items.PAPER) : QuestEditorItemIcons.effectIconStack(id));
         }

         return new QuestEditorModels.PickerPageData(ids.size(), items, ids.subList(start, end));
      } else {
         QuestEditorModels.PickerMode activeMode = this.itemPickerIconTarget != null && this.itemPickerTab == QuestEditorModels.ItemPickerTab.EFFECTS
            ? QuestEditorModels.PickerMode.EFFECTS
            : this.pickerMode;
         QuestEditorItemPickerData.PickerPageResult result = this.itemPickerData
            .currentPickerPageData(
               new QuestEditorItemPickerData.PickerPageRequest(
                  activeMode, this.itemPickerTab, this.itemPickerPage, this.itemPickerSearchQuery, 36, this.suggestionCaches, this.minecraft
               )
            );
         this.itemPickerPage = result.page();
         return result.data();
      }
   }

   protected boolean isFullBackgroundBlock(Block block) {
      if (block == null) {
         return false;
      }

      BlockState state = block.defaultBlockState();
      return !state.isAir() && state.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && state.getRenderShape() != RenderShape.INVISIBLE;
   }

   protected void applyPickedItem(ItemStack picked) {
      if (this.isItemPickerOpen()) {
         if (this.itemPickerIconTarget != null) {
            if (picked != null && !picked.isEmpty()) {
               Identifier id;
               if (this.itemPickerIconTarget == this.catBackgroundBox) {
                  if (this.catBackgroundMode != QuestEditorScreen.CategoryBackgroundMode.TILEABLE) {
                     return;
                  }

                  if (!(picked.getItem() instanceof BlockItem blockItem)) {
                     this.setError(trs("error.background_must_be_block"));
                     return;
                  }

                  id = BuiltInRegistries.BLOCK.getKey(blockItem.getBlock());
               } else {
                  id = BuiltInRegistries.ITEM.getKey(picked.getItem());
               }

               if (id != null) {
                  if (this.itemPickerIconTarget == this.stickerIconPickerTarget) {
                     if (this.questTree != null) {
                        this.questTree.addIconSticker(this.pendingStickerIconX, this.pendingStickerIconY, id.toString());
                     }
                  } else {
                     this.itemPickerIconTarget.setValue(id.toString());
                     this.itemPickerIconTarget.setCursorPosition(id.toString().length());
                     if (this.itemPickerIconTarget == this.catBackgroundBox) {
                        this.applyCategoryEditorFields();
                        this.queueCategoryBackgroundAutosave(true);
                     } else {
                        this.markCurrentEditorUnsaved();
                     }
                  }
               }
            }
         } else {
            List<ScaledMultiLineEditBox> rows = this.entryRows(this.itemPickerKind);
            if (this.itemPickerRow >= 0 && this.itemPickerRow < rows.size() && picked != null && !picked.isEmpty()) {
               ScaledMultiLineEditBox box = rows.get(this.itemPickerRow);
               String id;
               if (this.pickerMode == QuestEditorModels.PickerMode.EFFECTS) {
                  id = QuestEditorItemIcons.effectIdFromStack(picked, this.suggestionCaches.effectSuggestions());
               } else if (this.pickerMode == QuestEditorModels.PickerMode.MOBS) {
                  id = QuestEditorItemIcons.mobIdFromStack(picked, this.suggestionCaches.entitySuggestions());
               } else {
                  id = BuiltInRegistries.ITEM.getKey(picked.getItem()).toString();
               }

               if (id != null && !id.isBlank()) {
                  this.selectedItemIdByBox.put(box, id);
                  if (this.pickerMode == QuestEditorModels.PickerMode.ITEMS && this.itemPickerTab == QuestEditorModels.ItemPickerTab.INVENTORY) {
                     String components = this.safe(
                           QuestItemSpec.describeStackComponents(
                              picked, this.minecraft != null && this.minecraft.level != null ? this.minecraft.level.registryAccess() : null
                           )
                        )
                        .trim();
                     if (!components.isBlank() && !"{}".equals(components)) {
                        this.selectedItemComponentsByBox.put(box, components);
                     } else {
                        this.selectedItemComponentsByBox.remove(box);
                     }

                     this.selectedItemIdsByBox.put(box, List.of(this.pickerSelectionId(picked)));
                  } else {
                     this.selectedItemComponentsByBox.remove(box);
                     this.selectedItemIdsByBox.put(box, List.of(id));
                  }

                  String itemName = picked.getHoverName().getString();

                  String value = switch (this.pickerMode) {
                     case MOBS -> itemName + " 1";
                     case EFFECTS -> itemName;
                     default -> itemName;
                  };
                  if (QuestEditorEntryTypes.rowHasCount(this.itemPickerKind, this.effectiveRowType(this.itemPickerKind, box))) {
                     this.entryCountByBox.put(box, Math.max(1, picked.getCount()));
                  }

                  box.setValue(value);
                  box.setFocused(true);
                  this.entryRowsDirty = true;
                  this.syncEntryBackingValues();
               }
            }
         }
      }
   }

   protected void applyPickedIcon(String id) {
      if (this.itemPickerIconTarget != null && id != null && !id.isBlank()) {
         if (this.itemPickerIconTarget == this.stickerIconPickerTarget) {
            if (this.questTree != null) {
               this.questTree.addIconSticker(this.pendingStickerIconX, this.pendingStickerIconY, id);
            }
         } else if (this.itemPickerIconTarget != this.catBackgroundBox) {
            this.itemPickerIconTarget.setValue(id);
            this.itemPickerIconTarget.setCursorPosition(id.length());
            this.markCurrentEditorUnsaved();
         } else if (this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.TILEABLE) {
            this.setError(trs("error.background_must_be_full_block"));
         } else {
            this.itemPickerIconTarget.setValue(id);
            this.itemPickerIconTarget.setCursorPosition(id.length());
            this.applyCategoryEditorFields();
            this.queueCategoryBackgroundAutosave(true);
         }
      }
   }

   protected void openCustomAssetsDirectory() {
      try {
         Files.createDirectories(QuestEditorCustomIcons.directory());
         Blaze3D.openUri(QuestEditorCustomIcons.directory().toUri());
      } catch (Exception e) {
         this.setError(trs("error.open_assets_folder_failed"));
      }
   }

   protected void applyPickedItemTag(String tagId) {
      if (this.isItemPickerOpen()) {
         String normalized = QuestEditorEntryCodec.normalizeNamespacedId(tagId, true);
         if (!normalized.isBlank() && normalized.startsWith("#")) {
            if (this.itemPickerIconTarget != null) {
               this.itemPickerIconTarget.setValue(normalized);
               this.itemPickerIconTarget.setCursorPosition(normalized.length());
               this.markCurrentEditorUnsaved();
            } else {
               List<ScaledMultiLineEditBox> rows = this.entryRows(this.itemPickerKind);
               if (this.itemPickerRow >= 0 && this.itemPickerRow < rows.size()) {
                  ScaledMultiLineEditBox box = rows.get(this.itemPickerRow);
                  this.selectedItemIdByBox.put(box, normalized);
                  this.selectedItemIdsByBox.put(box, List.of(normalized));
                  this.selectedItemComponentsByBox.remove(box);
                  if (QuestEditorEntryTypes.rowHasCount(this.itemPickerKind, this.effectiveRowType(this.itemPickerKind, box))) {
                     this.entryCountByBox.put(box, 1);
                  }

                  box.setValue(normalized);
                  box.setFocused(true);
                  this.entryRowsDirty = true;
                  this.syncEntryBackingValues();
               }
            }
         }
      }
   }

   protected void applyPickedMob(String mobId) {
      if (this.isItemPickerOpen()) {
         List<ScaledMultiLineEditBox> rows = this.entryRows(this.itemPickerKind);
         if (this.itemPickerRow >= 0 && this.itemPickerRow < rows.size()) {
            if (mobId != null && !mobId.isBlank()) {
               ScaledMultiLineEditBox box = rows.get(this.itemPickerRow);
               this.selectedItemIdByBox.put(box, mobId);
               this.selectedItemIdsByBox.put(box, List.of(mobId));
               this.selectedItemComponentsByBox.remove(box);
               this.entryCountByBox.put(box, 1);
               box.setValue(QuestEditorItemIcons.mobDisplayNameForMobId(mobId).getString());
               box.setFocused(true);
               this.entryRowsDirty = true;
               this.syncEntryBackingValues();
            }
         }
      }
   }

   @Override
   protected ItemStack selectedItemForRow(QuestEditorModels.EntryRowKind kind, int row) {
      List<ScaledMultiLineEditBox> rows = this.entryRows(kind);
      if (row >= 0 && row < rows.size()) {
         ScaledMultiLineEditBox box = rows.get(row);
         String type = this.effectiveRowType(kind, box);
         String idPart = this.safe(this.selectedItemIdByBox.get(box)).trim();
         if (idPart.isBlank()) {
            QuestEditorModels.ParsedEntry parsed = QuestEditorEntryCodec.parseEntry(this.composeEntryRowLine(kind, box));
            if (parsed == null || parsed.id.isBlank()) {
               return ItemStack.EMPTY;
            }

            idPart = QuestItemSpec.stripComponents(parsed.id.trim().split(" +")[0]);
         }

         return QuestEditorItemIcons.selectedItemStack(idPart, type, this.itemPickerData.itemTagIconItemCache());
      } else {
         return ItemStack.EMPTY;
      }
   }

   protected boolean isIconBox(EditBox box) {
      return box == this.packIconPathBox || box == this.questIconBox || box == this.catIconBox || box == this.catBackgroundBox || box == this.subIconBox;
   }

   protected EditBox focusedEditBox() {
      if (this.packIconPathBox != null && this.packIconPathBox.isFocused()) {
         return this.packIconPathBox;
      } else if (this.questIconBox != null && this.questIconBox.isFocused()) {
         return this.questIconBox;
      } else if (this.catIconBox != null && this.catIconBox.isFocused()) {
         return this.catIconBox;
      } else if (this.catBackgroundBox != null && this.catBackgroundBox.isFocused()) {
         return this.catBackgroundBox;
      } else {
         return this.subIconBox != null && this.subIconBox.isFocused() ? this.subIconBox : null;
      }
   }

   protected static int parseInt(String raw, int fallback) {
      try {
         return Integer.parseInt((raw == null ? "" : raw).trim());
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   @Override
   protected void selectQuestMediaFile() {
      try {
         Files.createDirectories(Config.questMediaRoot());
         String selected = QuestNativeDialogs.openFile(
            "Select quest image or looping GIF", Config.questMediaRoot(), List.of("*.png", "*.jpg", "*.jpeg", "*.gif")
         );
         if (selected == null || selected.isBlank()) {
            return;
         }

         Path source = Path.of(selected).toAbsolutePath().normalize();
         String fileName = source.getFileName() == null ? "quest-media.png" : source.getFileName().toString();
         Path target = Config.questMediaRoot().resolve(fileName).normalize();
         if (!target.startsWith(Config.questMediaRoot().normalize())) {
            throw new IOException("Invalid media path");
         }

         if (!source.equals(target.toAbsolutePath().normalize())) {
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
         }

         this.questMediaSelector.setValue(fileName);
         QuestMediaRenderer.clear();
         this.markCurrentEditorUnsaved();
         this.statusMessage = trs("status.media_copied");
         this.statusColor = 10551200;
      } catch (Exception exception) {
         this.setError(trs("error.import_media_failed"));
      }
   }

   protected void renderCategoryBackgroundPreview(GuiGraphicsExtractor gg, EditBox box) {
      int iconX = box.getX() + 2;
      int iconY = box.getY() + (box.getHeight() - 16) / 2;
      if (this.catBackgroundMode == QuestEditorScreen.CategoryBackgroundMode.TILEABLE) {
         Identifier id = Identifier.tryParse(this.safe(box.getValue()).trim());
         if (id != null) {
            Block block = (Block)BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            if (block != null) {
               TextureAtlasSprite sprite = this.minecraft.getModelManager().getBlockStateModelSet().getParticleMaterial(block.defaultBlockState()).sprite();
               gg.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, iconX, iconY, 16, 16);
            }
         }
      } else {
         Identifier texture = QuestEditorCustomIcons.texture(this.safe(box.getValue()).trim());
         if (texture != null) {
            gg.blit(RenderPipelines.GUI_TEXTURED, texture, iconX, iconY, 0.0F, 0.0F, 16, 16, 16, 16);
         }
      }
   }

   static final class BackgroundOpacitySlider extends AbstractSliderButton {
      private final Runnable onChange;

      BackgroundOpacitySlider(int x, int y, int width, int height, float opacity, Runnable onChange) {
         super(x, y, width, height, Component.empty(), Math.max(0.0, Math.min(1.0, opacity)));
         this.onChange = onChange;
         this.updateMessage();
      }

      float getOpacity() {
         return (float)this.value;
      }

      void setOpacity(float opacity) {
         this.value = Math.max(0.0, Math.min(1.0, opacity));
         this.updateMessage();
      }

      protected void updateMessage() {
         this.setMessage(Component.literal(Math.round(this.value * 100.0) + "%"));
      }

      protected void applyValue() {
         this.onChange.run();
      }
   }

   static final class BackgroundScaleSlider extends AbstractSliderButton {
      private static final float MIN_SCALE = 0.1F;
      private static final float MAX_SCALE = 2.0F;
      private final Runnable onChange;

      BackgroundScaleSlider(int x, int y, int width, int height, float scale, Runnable onChange) {
         super(x, y, width, height, Component.empty(), normalizedValue(scale));
         this.onChange = onChange;
         this.updateMessage();
      }

      float getScale() {
         return 0.1F + (float)this.value * 1.9F;
      }

      void setScale(float scale) {
         this.value = normalizedValue(scale);
         this.updateMessage();
      }

      private static double normalizedValue(float scale) {
         float clamped = Math.max(0.1F, Math.min(2.0F, scale));
         return (clamped - 0.1F) / 1.9F;
      }

      protected void updateMessage() {
         this.setMessage(Component.literal(Math.round(this.getScale() * 100.0F) + "%"));
      }

      protected void applyValue() {
         this.onChange.run();
      }
   }

   enum CategoryBackgroundMode {
      TILEABLE("background.tile_block"),
      CUSTOM_TILEABLE("background.tile_asset"),
      FULL_IMAGE("background.full_image");

      final String translationKey;

      CategoryBackgroundMode(String translationKey) {
         this.translationKey = translationKey;
      }
   }

   static final class CategoryLayoutSelector extends AbstractWidget {
      private final Font font;
      private final Runnable onChange;
      private boolean treeLayout;

      CategoryLayoutSelector(Font font, Runnable onChange) {
         super(0, 0, 1, 22, Component.empty());
         this.font = font;
         this.onChange = onChange;
      }

      boolean isTreeLayout() {
         return this.treeLayout;
      }

      void setTreeLayout(boolean treeLayout) {
         this.treeLayout = treeLayout;
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (this.active && this.visible && button == 1 && this.isMouseOver(mouseX, mouseY)) {
            int buttonY = this.getY() + 1;
            int halfWidth = Math.max(1, (this.getWidth() - 3) / 2);
            if (!(mouseY < buttonY) && !(mouseY > buttonY + 20)) {
               boolean nextTree = mouseX > this.getX() + halfWidth + 3;
               if (this.treeLayout != nextTree) {
                  this.treeLayout = nextTree;
                  this.onChange.run();
               }

               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         int buttonY = this.getY() + 1;
         int halfWidth = Math.max(1, (this.getWidth() - 3) / 2);
         this.renderChoice(graphics, this.getX(), buttonY, halfWidth, Component.translatable("ui.boundless.editor.layout.list").getString(), !this.treeLayout);
         this.renderChoice(
            graphics, this.getX() + halfWidth + 3, buttonY, halfWidth, Component.translatable("ui.boundless.editor.layout.tree").getString(), this.treeLayout
         );
      }

      private void renderChoice(GuiGraphicsExtractor graphics, int x, int y, int width, String label, boolean selected) {
         Identifier sprite = Identifier.withDefaultNamespace(selected ? "widget/button" : "widget/button_disabled");
         graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, 20);
         graphics.text(this.font, label, x + (width - this.font.width(label)) / 2, y + 6, selected ? -1 : -8355712, false);
      }

      Component hoveredTooltip(double mouseX, double mouseY) {
         int halfWidth = Math.max(1, (this.getWidth() - 3) / 2);
         int buttonY = this.getY() + 1;
         return !(mouseY < buttonY) && !(mouseY > buttonY + 20)
            ? Component.translatable(mouseX <= this.getX() + halfWidth ? "ui.boundless.editor.tooltip.layout_list" : "ui.boundless.editor.tooltip.layout_tree")
            : null;
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   static final class CategoryScrollButton extends AbstractWidget {
      private final boolean up;
      private final IntConsumer onScroll;
      private final Identifier upTexture;
      private final Identifier upHoverTexture;
      private final Identifier downTexture;
      private final Identifier downHoverTexture;

      CategoryScrollButton(
         int x,
         int y,
         boolean up,
         int size,
         IntConsumer onScroll,
         Identifier upTexture,
         Identifier upHoverTexture,
         Identifier downTexture,
         Identifier downHoverTexture
      ) {
         super(x, y, size, size, Component.empty());
         this.up = up;
         this.onScroll = onScroll;
         this.upTexture = upTexture;
         this.upHoverTexture = upHoverTexture;
         this.downTexture = downTexture;
         this.downHoverTexture = downHoverTexture;
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (this.active && this.visible && button == 1 && this.isMouseOver(mouseX, mouseY)) {
            this.onScroll.accept(this.up ? -1 : 1);
            return true;
         } else {
            return false;
         }
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         Identifier texture = this.up
            ? (this.isMouseOver(mouseX, mouseY) ? this.upHoverTexture : this.upTexture)
            : (this.isMouseOver(mouseX, mouseY) ? this.downHoverTexture : this.downTexture);
         graphics.blit(
            RenderPipelines.GUI_TEXTURED, texture, this.getX(), this.getY(), 0.0F, 0.0F, this.getWidth(), this.getHeight(), this.getWidth(), this.getHeight()
         );
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   static final class CategorySubCategorySection extends AbstractWidget {
      private static final int ROW_HEIGHT = 28;
      private static final int ROW_GAP = 2;
      private static final int EDITOR_HEIGHT = 70;
      private static final int MOVE_SIZE = 14;
      private static final Identifier MOVE_UP = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_up.png");
      private static final Identifier MOVE_UP_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_up_highlighted.png");
      private static final Identifier MOVE_DOWN = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_down.png");
      private static final Identifier MOVE_DOWN_HOVER = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/move_down_highlighted.png");
      private final Font font;
      private final Consumer<QuestEditorModels.SubCategoryData> onSave;
      private final Consumer<QuestEditorModels.SubCategoryData> onDelete;
      private final BiConsumer<QuestEditorModels.SubCategoryData, QuestEditorModels.MoveDirection> onMove;
      private final EditBox nameBox;
      private final QuestEditorControls.ToggleButton defaultOpenToggle;
      private List<QuestEditorModels.SubCategoryData> entries = List.of();
      private QuestEditorModels.SubCategoryData editing;

      CategorySubCategorySection(
         Font font,
         Consumer<QuestEditorModels.SubCategoryData> onSave,
         Consumer<QuestEditorModels.SubCategoryData> onDelete,
         BiConsumer<QuestEditorModels.SubCategoryData, QuestEditorModels.MoveDirection> onMove
      ) {
         super(0, 0, 1, 28, Component.empty());
         this.font = font;
         this.onSave = onSave;
         this.onDelete = onDelete;
         this.onMove = onMove;
         this.nameBox = new EditBox(font, 0, 0, 1, 18, Component.translatable("ui.boundless.editor.field.display"));
         this.nameBox.setMaxLength(128);
         this.defaultOpenToggle = new QuestEditorControls.ToggleButton(0, 0, 20, 20, true);
      }

      void setEntries(List<QuestEditorModels.SubCategoryData> entries) {
         String editingId = this.editing == null ? "" : value(this.editing.id);
         boolean newEntry = this.editing != null && this.editing.path == null;
         this.entries = entries == null ? List.of() : List.copyOf(entries);
         if (!editingId.isBlank()) {
            this.editing = this.entries.stream().filter(entry -> editingId.equals(entry.id)).findFirst().orElse(null);
            if (this.editing != null) {
               this.loadEditor(this.editing);
            }
         } else if (!newEntry) {
            this.editing = null;
         }

         this.updateHeight();
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (this.active && this.visible && button == 1 && this.isMouseOver(mouseX, mouseY)) {
            int y = this.getY();

            for (QuestEditorModels.SubCategoryData entry : this.entries) {
               if (mouseY >= y && mouseY <= y + 28) {
                  int moveX = this.getX() + this.getWidth() - 14 - 3;
                  if (mouseX >= moveX && mouseX <= moveX + 14) {
                     if (mouseY < y + 14.0) {
                        this.onMove.accept(entry, QuestEditorModels.MoveDirection.UP);
                     } else {
                        this.onMove.accept(entry, QuestEditorModels.MoveDirection.DOWN);
                     }

                     return true;
                  }

                  if (this.editing != null && value(this.editing.id).equals(value(entry.id))) {
                     this.editing = null;
                  } else {
                     this.loadEditor(entry);
                  }

                  this.updateHeight();
                  return true;
               }

               y += 30;
               if (this.isEditing(entry)) {
                  if (this.handleEditorClick(mouseX, mouseY, y, event, doubleClick)) {
                     return true;
                  }

                  y += 72;
               }
            }

            if (this.editing != null && this.editing.path == null) {
               if (this.handleEditorClick(mouseX, mouseY, y, event, doubleClick)) {
                  return true;
               }

               y += 72;
            }

            if (!(mouseY < y) && !(mouseY > y + 28)) {
               QuestEditorModels.SubCategoryData created = new QuestEditorModels.SubCategoryData();
               created.defaultOpen = "true";
               this.loadEditor(created);
               this.updateHeight();
               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         int y = this.getY();

         for (QuestEditorModels.SubCategoryData entry : this.entries) {
            this.renderButton(graphics, mouseX, mouseY, y, safeLabel(entry.name, entry.id));
            y += 30;
            if (this.isEditing(entry)) {
               this.renderEditor(graphics, mouseX, mouseY, y);
               y += 72;
            }
         }

         if (this.editing != null && this.editing.path == null) {
            this.renderEditor(graphics, mouseX, mouseY, y);
            y += 72;
         }

         this.renderButton(graphics, mouseX, mouseY, y, Component.translatable("ui.boundless.editor.create_new_subcategory").getString());
      }

      private void renderButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int y, String label) {
         boolean hovered = mouseX >= this.getX() && mouseX <= this.getX() + this.getWidth() && mouseY >= y && mouseY <= y + 28;
         graphics.blitSprite(
            RenderPipelines.GUI_TEXTURED,
            Identifier.withDefaultNamespace(hovered ? "widget/button_highlighted" : "widget/button"),
            this.getX(),
            y,
            this.getWidth(),
            28
         );
         Component clipped = QuestTextFormatting.componentByWidth(label, 16777215, this.font, Math.max(1, this.getWidth() - 14 - 10));
         graphics.text(this.font, clipped, this.getX() + 4, y + 10, -1, false);
         if (!Component.translatable("ui.boundless.editor.create_new_subcategory").getString().equals(label)) {
            int moveX = this.getX() + this.getWidth() - 14 - 3;
            boolean hoverUp = mouseX >= moveX && mouseX <= moveX + 14 && mouseY >= y && mouseY <= y + 14;
            boolean hoverDown = mouseX >= moveX && mouseX <= moveX + 14 && mouseY >= y + 14 && mouseY <= y + 28;
            graphics.blit(RenderPipelines.GUI_TEXTURED, hoverUp ? MOVE_UP_HOVER : MOVE_UP, moveX, y, 0.0F, 0.0F, 14, 14, 14, 14);
            graphics.blit(RenderPipelines.GUI_TEXTURED, hoverDown ? MOVE_DOWN_HOVER : MOVE_DOWN, moveX, y + 14, 0.0F, 0.0F, 14, 14, 14, 14);
         }
      }

      private void renderEditor(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int y) {
         this.nameBox.setX(this.getX());
         this.nameBox.setY(y + 10);
         this.nameBox.setWidth(this.getWidth());
         this.nameBox.extractRenderState(graphics, mouseX, mouseY, 0.0F);
         graphics.text(this.font, Component.translatable("ui.boundless.editor.field.display"), this.getX(), y, -3092272, false);
         int toggleY = y + 31;
         graphics.text(this.font, Component.translatable("ui.boundless.editor.field.default_open"), this.getX(), toggleY + 6, -3092272, false);
         this.defaultOpenToggle.setX(this.getX() + this.getWidth() - 20);
         this.defaultOpenToggle.setY(toggleY);
         this.defaultOpenToggle.extractRenderState(graphics, mouseX, mouseY, 0.0F);
         int buttonY = y + 51;
         int buttonWidth = Math.max(1, (this.getWidth() - 2) / 2);
         this.renderSmallButton(graphics, mouseX, mouseY, this.getX(), buttonY, buttonWidth, Component.translatable("ui.boundless.editor.save").getString());
         this.renderSmallButton(
            graphics,
            mouseX,
            mouseY,
            this.getX() + buttonWidth + 2,
            buttonY,
            buttonWidth,
            Component.translatable("ui.boundless.editor.tooltip.delete").getString()
         );
      }

      private void renderSmallButton(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x, int y, int width, String label) {
         boolean hovered = mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + 18;
         graphics.blitSprite(
            RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace(hovered ? "widget/button_highlighted" : "widget/button"), x, y, width, 18
         );
         graphics.centeredText(this.font, label, x + width / 2, y + 5, -1);
      }

      private boolean handleEditorClick(double mouseX, double mouseY, int y, MouseButtonEvent event, boolean doubleClick) {
         if (mouseY < y || mouseY > y + 70) {
            return false;
         }

         if (this.nameBox.mouseClicked(event, doubleClick)) {
            return true;
         }

         if (this.defaultOpenToggle.isMouseOver(mouseX, mouseY)) {
            this.defaultOpenToggle.onPress(event);
            return true;
         }

         int buttonY = y + 51;
         if (mouseY >= buttonY && mouseY <= buttonY + 18) {
            int buttonWidth = Math.max(1, (this.getWidth() - 2) / 2);
            this.editing.name = this.nameBox.getValue();
            this.editing.defaultOpen = Boolean.toString(this.defaultOpenToggle.isOn());
            if (mouseX <= this.getX() + buttonWidth) {
               this.onSave.accept(this.editing);
            } else if (this.editing.path == null) {
               this.editing = null;
               this.updateHeight();
            } else {
               this.onDelete.accept(this.editing);
            }

            return true;
         } else {
            return true;
         }
      }

      private void loadEditor(QuestEditorModels.SubCategoryData entry) {
         this.editing = copy(entry);
         this.nameBox.setValue(value(this.editing.name));
         this.defaultOpenToggle.setState(!"false".equalsIgnoreCase(value(this.editing.defaultOpen)));
      }

      private boolean isEditing(QuestEditorModels.SubCategoryData entry) {
         return this.editing != null && this.editing.path != null && Objects.equals(this.editing.path, entry.path);
      }

      private void updateHeight() {
         int rowsHeight = this.entries.size() * 30;
         int editorHeight = this.editing == null ? 0 : 72;
         this.setHeight(rowsHeight + editorHeight + 28);
      }

      public boolean keyPressed(KeyEvent event) {
         return this.editing != null && this.nameBox.isFocused() && this.nameBox.keyPressed(event);
      }

      public boolean charTyped(CharacterEvent event) {
         return this.editing != null && this.nameBox.isFocused() && this.nameBox.charTyped(event);
      }

      private static QuestEditorModels.SubCategoryData copy(QuestEditorModels.SubCategoryData source) {
         QuestEditorModels.SubCategoryData copy = new QuestEditorModels.SubCategoryData();
         copy.path = source.path;
         copy.id = value(source.id);
         copy.category = value(source.category);
         copy.name = value(source.name);
         copy.nameTranslations = source.nameTranslations == null ? Map.of() : Map.copyOf(source.nameTranslations);
         copy.icon = value(source.icon);
         copy.order = value(source.order);
         copy.defaultOpen = value(source.defaultOpen);
         return copy;
      }

      private static String value(String raw) {
         return raw == null ? "" : raw;
      }

      private static String safeLabel(String name, String id) {
         return name != null && !name.isBlank() ? name : (id == null ? "" : id);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   protected final class CategoryWorkspaceTab extends AbstractWidget {
      protected final QuestEditorModels.NamedEntry category;

      CategoryWorkspaceTab(QuestEditorModels.NamedEntry category, int y) {
         super(QuestEditorScreen.this.leftX - 35 + 4, y, 35, 27, Component.empty());
         this.category = category;
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (!this.active || !this.visible || button != 1 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
         } else if (this.category != null) {
            QuestEditorScreen.this.flushCategoryBackgroundAutosave();
            QuestEditorScreen.this.selectTreeCategory(this.category);
            return true;
         } else if (QuestEditorScreen.this.hasUnsavedEditorChanges()) {
            QuestEditorScreen.this.setError(QuestEditor.trs("error.save_before_navigation"));
            return true;
         } else {
            QuestEditorScreen.this.flushCategoryBackgroundAutosave();
            QuestEditorScreen.this.showCategoryEditor(new QuestEditorModels.CategoryData(), null);
            return true;
         }
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor gg, int mouseX, int mouseY, float partialTick) {
         boolean selected = this.category != null && this.category.id.equals(QuestEditorScreen.this.treeCategoryId);
         int x = this.getX() + (selected ? 0 : 1);
         gg.blit(
            RenderPipelines.GUI_TEXTURED,
            selected
               ? Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab_selected.png")
               : Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/tab.png"),
            x,
            this.getY(),
            0.0F,
            0.0F,
            35,
            27,
            35,
            27
         );
         if (this.category == null) {
            Identifier plus = Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/tree/button-zoom-in.png");
            gg.pose().pushMatrix();
            gg.pose().translate(x + 12, this.getY() + 8);
            gg.pose().scale(1.5F, 1.5F);
            gg.blit(RenderPipelines.GUI_TEXTURED, plus, 0, 0, 0.0F, 0.0F, 7, 7, 7, 7);
            gg.pose().popMatrix();
            if (this.isMouseOver(mouseX, mouseY)) {
               QuestEditorScreen.this.queueEditorTooltip(QuestEditor.tr("tooltip.create_category_tree"), mouseX, mouseY);
            }
         } else {
            ItemStack icon = QuestEditorItemIcons.iconStackFromId(this.category.icon);
            if (!icon.isEmpty()) {
               gg.item(icon, x + 9, this.getY() + 5);
            }

            if (this.isMouseOver(mouseX, mouseY)) {
               QuestEditorScreen.this.queueEditorTooltip(Component.literal(this.category.name), mouseX, mouseY);
            }
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   static final class FtbImportSection extends AbstractWidget {
      private static final int BUTTON_HEIGHT = 20;
      private final Font font;
      private final Runnable onImport;
      private final BooleanSupplier running;

      FtbImportSection(Font font, Runnable onImport, BooleanSupplier running) {
         super(0, 0, 1, 138, Component.empty());
         this.font = font;
         this.onImport = onImport;
         this.running = running;
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (this.active && this.visible && button == 1 && this.isButtonHovered(mouseX, mouseY)) {
            this.onImport.run();
            return true;
         } else {
            return false;
         }
      }

      public boolean isMouseOver(double mouseX, double mouseY) {
         return this.isButtonHovered(mouseX, mouseY);
      }

      private boolean isButtonHovered(double mouseX, double mouseY) {
         return mouseX >= this.getX() && mouseX <= this.getX() + this.getWidth() && mouseY >= this.getY() && mouseY <= this.getY() + 20;
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         Identifier sprite = !this.active
            ? Identifier.withDefaultNamespace("widget/button_disabled")
            : (
               this.isButtonHovered(mouseX, mouseY)
                  ? Identifier.withDefaultNamespace("widget/button_highlighted")
                  : Identifier.withDefaultNamespace("widget/button")
            );
         graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(), this.getWidth(), 20);
         Component label = Component.translatable(this.running.getAsBoolean() ? "ui.boundless.editor.import.running" : "ui.boundless.editor.import.action");
         graphics.text(this.font, label, this.getX() + (this.getWidth() - this.font.width(label)) / 2, this.getY() + 6, this.active ? -1 : -8355712, false);
         int lineY = this.getY() + 20 + 6;
         Component description = Component.translatable("ui.boundless.editor.import.description");

         for (FormattedCharSequence line : this.font.split(description, Math.max(20, this.getWidth()))) {
            if (lineY + 9 > this.getY() + this.getHeight()) {
               break;
            }

            graphics.text(this.font, line, this.getX(), lineY, -6250336, false);
            lineY += 9;
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   protected final class LanguageToggleButton extends AbstractButton {
      protected final boolean description;

      protected LanguageToggleButton(boolean description) {
         super(0, 0, 14, 20, Component.empty());
         this.description = description;
         this.visible = false;
         this.active = false;
         this.setTooltip(Tooltip.create(QuestEditor.tr("tooltip.edit_translations")));
      }

      protected void setVisible(boolean visible) {
         this.visible = visible;
         this.active = visible;
      }

      public void onPress(InputWithModifiers input) {
         if (this.description) {
            QuestEditorScreen.this.questDescriptionTranslationsOpen = !QuestEditorScreen.this.questDescriptionTranslationsOpen;
         } else {
            QuestEditorScreen.this.questNameTranslationsOpen = !QuestEditorScreen.this.questNameTranslationsOpen;
         }

         QuestEditorScreen.this.ensureTrailingTranslationRow(this.description);
      }

      protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         boolean selected = this.description ? QuestEditorScreen.this.questDescriptionTranslationsOpen : QuestEditorScreen.this.questNameTranslationsOpen;
         int color = !this.isMouseOver(mouseX, mouseY) && !selected ? -6250336 : -1;
         graphics.blit(
            RenderPipelines.GUI_TEXTURED,
            QuestEditorScreen.LANGUAGE_ICON,
            this.getX() + (this.width - 9) / 2,
            this.getY() + (this.height - 9) / 2,
            0.0F,
            0.0F,
            9,
            9,
            9,
            9,
            color
         );
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   static final class MediaSelector extends AbstractWidget {
      private final Font font;
      private final Runnable onBrowse;
      private final Runnable onClear;
      private String value = "";

      MediaSelector(Font font, Runnable onBrowse, Runnable onClear) {
         super(0, 0, 1, 20, Component.empty());
         this.font = font;
         this.onBrowse = onBrowse;
         this.onClear = onClear;
      }

      String value() {
         return this.value;
      }

      void setValue(String value) {
         this.value = value == null ? "" : value;
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (!this.visible || !this.active || !this.isMouseOver(mouseX, mouseY)) {
            return false;
         }

         if (button == 3) {
            this.setValue("");
            this.onClear.run();
            return true;
         }

         if (button != 1) {
            return false;
         }

         this.onBrowse.run();
         return true;
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         Identifier sprite = this.isMouseOver(mouseX, mouseY)
            ? Identifier.withDefaultNamespace("widget/button_highlighted")
            : Identifier.withDefaultNamespace("widget/button");
         graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(), this.getWidth(), this.getHeight());
         String label = Component.translatable("ui.boundless.editor.browse").getString();
         String clipped = this.font.plainSubstrByWidth(label, Math.max(1, this.getWidth() - 8));
         graphics.text(this.font, clipped, this.getX() + 4, this.getY() + 6, -1, false);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   static final class ScaledIconButton extends AbstractButton {
      private Identifier texture;
      private Identifier hoverTexture;
      private final Runnable onPress;

      ScaledIconButton(int x, int y, int size, Identifier texture, Identifier hoverTexture, Runnable onPress) {
         super(x, y, size, size, Component.empty());
         this.texture = texture;
         this.hoverTexture = hoverTexture;
         this.onPress = onPress;
      }

      void setTextures(Identifier texture, Identifier hoverTexture) {
         this.texture = texture;
         this.hoverTexture = hoverTexture;
      }

      public void onPress(InputWithModifiers input) {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         Identifier selectedTexture = this.isMouseOver(mouseX, mouseY) ? this.hoverTexture : this.texture;
         graphics.pose().pushMatrix();
         graphics.pose().translate(this.getX(), this.getY());
         graphics.pose().scale(0.5F, 0.5F);
         graphics.blit(RenderPipelines.GUI_TEXTURED, selectedTexture, 0, 0, 0.0F, 0.0F, 20, 20, 20, 20);
         graphics.pose().popMatrix();
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   protected final class TranslationLanguageButton extends AbstractButton {
      protected final QuestEditorScreen.TranslationRow row;

      protected TranslationLanguageButton(QuestEditorScreen.TranslationRow row) {
         super(0, 0, 12, 12, Component.empty());
         this.row = row;
         this.setTooltip(Tooltip.create(Component.literal(row.locale)));
      }

      public void onPress(InputWithModifiers input) {
         QuestEditorScreen.this.openTranslationLanguageRow = this.row;
         QuestEditorScreen.this.openDropdownMenu(
            this.row.description ? QuestEditorModels.DropdownMenuTarget.QUEST_DESCRIPTION_LANGUAGE : QuestEditorModels.DropdownMenuTarget.QUEST_NAME_LANGUAGE,
            this.row.box
         );
      }

      protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         String text = this.row.locale.length() <= 2 ? this.row.locale : this.row.locale.substring(0, 2);
         boolean hovered = this.isMouseOver(mouseX, mouseY);
         int border = !hovered && !this.isFocused() ? -7697782 : -1;
         graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, !hovered && !this.isFocused() ? -16777216 : -15724528);
         graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, border);
         graphics.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, border);
         graphics.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, border);
         graphics.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, border);
         float scale = 0.5F;
         int textWidth = Math.round(QuestEditorScreen.this.font.width(text) * scale);
         int textHeight = Math.round(9.0F * scale);
         graphics.pose().pushMatrix();
         graphics.pose().translate(this.getX() + (this.width - textWidth) / 2.0F, this.getY() + (this.height - textHeight) / 2.0F);
         graphics.pose().scale(scale, scale);
         graphics.text(QuestEditorScreen.this.font, text, 0, 0, hovered ? -1 : -256, false);
         graphics.pose().popMatrix();
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   protected final class TranslationRemoveButton extends AbstractButton {
      protected final QuestEditorScreen.TranslationRow row;

      protected TranslationRemoveButton(QuestEditorScreen.TranslationRow row) {
         super(0, 0, 10, 14, Component.literal("X"));
         this.row = row;
      }

      public void onPress(InputWithModifiers input) {
         QuestEditorScreen.this.removeTranslationRow(this.row);
      }

      protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         graphics.fill(
            this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isMouseOver(mouseX, mouseY) ? -1436935654 : -1439034862
         );
         graphics.text(QuestEditorScreen.this.font, "X", this.getX() + 2, this.getY() + (this.height - 9) / 2, -43691, false);
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   protected final class TranslationRow {
      protected final boolean description;
      protected String locale;
      protected final ScaledMultiLineEditBox box;
      protected final QuestEditorScreen.TranslationLanguageButton language;
      protected final QuestEditorScreen.TranslationRemoveButton remove;

      protected TranslationRow(boolean description, String locale) {
         this.description = description;
         this.locale = locale;
         this.box = new ScaledMultiLineEditBox(
            QuestEditorScreen.this.font,
            0,
            0,
            80,
            14,
            QuestEditor.tr(description ? "translation.description" : "translation.title"),
            Component.empty(),
            0.5F,
            false
         );
         this.box.setCharacterLimit(description ? 32768 : 512);
         this.box.setValueListener(value -> QuestEditorScreen.this.ensureTrailingTranslationRow(description));
         this.language = QuestEditorScreen.this.new TranslationLanguageButton(this);
         this.remove = QuestEditorScreen.this.new TranslationRemoveButton(this);
         QuestEditorScreen.this.addRenderableWidget(this.box);
         QuestEditorScreen.this.addRenderableWidget(this.language);
         QuestEditorScreen.this.addRenderableWidget(this.remove);
         this.setVisible(false);
      }

      protected int height() {
         if (!this.description) {
            return 14;
         }

         int content = (int)Math.ceil(Math.max(1, this.box.getLineCount()) * Math.max(1.0, this.box.getLineHeight())) + 4;
         return Math.max(14, Math.min(64, content));
      }

      protected void setVisible(boolean visible) {
         this.box.visible = visible;
         this.box.active = visible;
         this.language.visible = visible;
         this.language.active = visible;
         this.remove.visible = visible;
         this.remove.active = visible;
      }

      protected void removeWidgets() {
         QuestEditorScreen.this.removeWidget(this.box);
         QuestEditorScreen.this.removeWidget(this.language);
         QuestEditorScreen.this.removeWidget(this.remove);
      }
   }

   static final class TreeBackgroundSelector extends AbstractWidget {
      private static final String[] VALUES = new String[]{"circle", "diamond", "rounded_square", "square"};
      private final BooleanSupplier hasUnsavedChanges;
      private final BiConsumer<String, Boolean> onChange;
      private String background = "square";

      TreeBackgroundSelector(BooleanSupplier hasUnsavedChanges, BiConsumer<String, Boolean> onChange) {
         super(0, 0, 1, 34, Component.empty());
         this.hasUnsavedChanges = hasUnsavedChanges;
         this.onChange = onChange;
      }

      void setBackground(String background) {
         this.background = normalize(background);
      }

      String background() {
         return this.background;
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (this.active && this.visible && button == 1 && this.isMouseOver(mouseX, mouseY)) {
            int buttonWidth = Math.max(1, (this.getWidth() - 6) / 4);
            int index = (int)((mouseX - this.getX()) / (buttonWidth + 2));
            int buttonX = this.getX() + index * (buttonWidth + 2);
            if (index < 0 || index >= VALUES.length || mouseX > buttonX + buttonWidth || mouseY < this.getY() + 1 || mouseY > this.getY() + 33) {
               return false;
            }

            if (this.background.equals(VALUES[index])) {
               return true;
            }

            boolean alreadyUnsaved = this.hasUnsavedChanges.getAsBoolean();
            this.background = VALUES[index];
            this.onChange.accept(this.background, alreadyUnsaved);
            return true;
         } else {
            return false;
         }
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         int buttonWidth = Math.max(1, (this.getWidth() - 6) / 4);

         for (int index = 0; index < VALUES.length; index++) {
            int x = this.getX() + index * (buttonWidth + 2);
            int y = this.getY() + 1;
            boolean selected = this.background.equals(VALUES[index]);
            boolean hovered = mouseX >= x && mouseX <= x + buttonWidth && mouseY >= y && mouseY <= y + 32;
            Identifier buttonTexture = Identifier.withDefaultNamespace(!selected && !hovered ? "widget/button" : "widget/button_highlighted");
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, buttonTexture, x, y, buttonWidth, 32);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x + (buttonWidth - 20) / 2.0F, y + 6);
            graphics.pose().scale(0.625F, 0.625F);
            graphics.blit(
               RenderPipelines.GUI_TEXTURED,
               Identifier.fromNamespaceAndPath("boundless", "textures/gui/sprites/editor/tree/" + VALUES[index].replace('_', '-') + "-incomplete.png"),
               0,
               0,
               0.0F,
               0.0F,
               32,
               32,
               32,
               32
            );
            graphics.pose().popMatrix();
         }
      }

      private static String normalize(String value) {
         String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);

         return switch (normalized) {
            case "circle", "diamond", "rounded_square", "square" -> normalized;
            default -> "square";
         };
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }

   static final class TreeToolButton extends AbstractWidget {
      private final QuestEditorTreeWidget.Tool tool;
      private final Runnable onPress;
      private final Identifier deleteTexture;
      private final Identifier deleteSelectedTexture;
      private boolean selected;

      TreeToolButton(QuestEditorTreeWidget.Tool tool, Runnable onPress, int size, Identifier deleteTexture, Identifier deleteSelectedTexture) {
         super(0, 0, size, size, Component.empty());
         this.tool = tool;
         this.onPress = onPress;
         this.deleteTexture = deleteTexture;
         this.deleteSelectedTexture = deleteSelectedTexture;
      }

      void setSelected(boolean selected) {
         this.selected = selected;
      }

      void onPress() {
         if (this.onPress != null) {
            this.onPress.run();
         }
      }

      public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
         double mouseX = event.x();
         double mouseY = event.y();
         int button = event.button();
         if (this.active && this.visible && button == 1 && this.isMouseOver(mouseX, mouseY)) {
            this.onPress();
            return true;
         } else {
            return false;
         }
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
         Identifier background = !this.selected && !this.isMouseOver(mouseX, mouseY)
            ? Identifier.withDefaultNamespace("widget/button")
            : Identifier.withDefaultNamespace("widget/button_highlighted");
         graphics.blitSprite(RenderPipelines.GUI_TEXTURED, background, this.getX(), this.getY(), this.getWidth(), this.getHeight());
         if (this.tool != QuestEditorTreeWidget.Tool.DELETE) {
            int iconSize = 9;
            int iconX = this.getX() + (this.getWidth() - iconSize) / 2;
            int iconY = this.getY() + (this.getHeight() - iconSize) / 2;
            graphics.blit(RenderPipelines.GUI_TEXTURED, this.deleteTexture, iconX, iconY, 0.0F, 0.0F, iconSize, iconSize, iconSize, iconSize);
         } else {
            Identifier texture = !this.selected && !this.isMouseOver(mouseX, mouseY) ? this.deleteTexture : this.deleteSelectedTexture;
            graphics.blit(
               RenderPipelines.GUI_TEXTURED,
               texture,
               this.getX(),
               this.getY(),
               0.0F,
               0.0F,
               this.getWidth(),
               this.getHeight(),
               this.getWidth(),
               this.getHeight()
            );
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput narration) {
      }
   }
}
