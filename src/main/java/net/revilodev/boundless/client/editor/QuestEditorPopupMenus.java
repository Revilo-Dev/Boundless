package net.revilodev.boundless.client.editor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.Mth;
import net.revilodev.boundless.client.QuestPanelSlider;

public final class QuestEditorPopupMenus {
   private static final int ENTRY_ROW_H = 14;
   private static final int ID_SUGGESTION_BG_COLOR = -16777216;
   private static final int ID_SUGGESTION_TEXT_COLOR = -256;
   private static final int ID_SUGGESTION_BORDER_COLOR = -1;
   private static final int ID_SUGGESTION_SCROLL_TRACK_COLOR = -13882324;
   private static final int ID_SUGGESTION_SCROLL_THUMB_COLOR = -1;
   private static final int ID_SUGGESTION_SCROLL_W = 1;
   private QuestEditorModels.EntryRowKind openTypeMenuKind;
   private int openTypeMenuRow = -1;
   private int openTypeMenuX;
   private int openTypeMenuY;
   private int openTypeMenuW;
   private int openTypeMenuH;
   private int openTypeMenuScroll = 0;
   private QuestEditorModels.DropdownMenuTarget openDropdownTarget;
   private int openDropdownX;
   private int openDropdownY;
   private int openDropdownW;
   private int openDropdownH;
   private int openDropdownScroll = 0;
   private String openDropdownQuery = "";
   private boolean draggingDropdownScrollbar;
   private final Map<QuestEditorModels.DropdownMenuTarget, Integer> savedDropdownScrolls = new EnumMap<>(QuestEditorModels.DropdownMenuTarget.class);

   public void close() {
      this.openTypeMenuKind = null;
      this.openTypeMenuRow = -1;
      this.openTypeMenuScroll = 0;
      this.openDropdownTarget = null;
      this.openDropdownScroll = 0;
      this.openDropdownQuery = "";
      this.draggingDropdownScrollbar = false;
   }

   public boolean hasOpenMenu() {
      return this.openTypeMenuKind != null && this.openTypeMenuRow >= 0 || this.openDropdownTarget != null;
   }

   public void openTypeMenu(QuestEditorModels.EntryRowKind kind, int row, int x, int y, int width) {
      this.openTypeMenuKind = kind;
      this.openTypeMenuRow = row;
      this.openTypeMenuX = x;
      this.openTypeMenuY = y + 14;
      this.openTypeMenuW = Math.max(56, width + 10);
      this.openTypeMenuH = menuHeight(QuestEditorEntryTypes.entryTypeOptions(kind).size());
      this.openTypeMenuScroll = 0;
   }

   public boolean clickTypeMenu(double mouseX, double mouseY, BiConsumer<QuestEditorModels.EntryRowKind, QuestEditorPopupMenus.TypeSelection> selectionHandler) {
      if (this.openTypeMenuKind != null && this.openTypeMenuRow >= 0) {
         if (!(mouseX < this.openTypeMenuX + 1)
            && !(mouseX >= this.openTypeMenuX + this.openTypeMenuW - 1)
            && !(mouseY < this.openTypeMenuY + 1)
            && !(mouseY >= this.openTypeMenuY + this.openTypeMenuH - 1)) {
            int index = this.openTypeMenuScroll + rowAt(mouseY, this.openTypeMenuY);
            List<String> options = QuestEditorEntryTypes.entryTypeOptions(this.openTypeMenuKind);
            if (index >= 0 && index < options.size() && selectionHandler != null) {
               selectionHandler.accept(this.openTypeMenuKind, new QuestEditorPopupMenus.TypeSelection(this.openTypeMenuRow, options.get(index)));
            }

            this.openTypeMenuKind = null;
            this.openTypeMenuRow = -1;
            return true;
         } else {
            this.openTypeMenuKind = null;
            this.openTypeMenuRow = -1;
            return false;
         }
      } else {
         return false;
      }
   }

   public void renderTypeMenu(GuiGraphicsExtractor gg, Font font, int mouseX, int mouseY) {
      if (this.openTypeMenuKind != null && this.openTypeMenuRow >= 0) {
         List<String> options = QuestEditorEntryTypes.entryTypeOptions(this.openTypeMenuKind);
         this.renderMenu(
            gg, font, mouseX, mouseY, this.openTypeMenuX, this.openTypeMenuY, this.openTypeMenuW, this.openTypeMenuH, this.openTypeMenuScroll, options
         );
      }
   }

   public boolean scrollTypeMenu(double mouseX, double mouseY, double delta) {
      if (this.openTypeMenuKind == null || this.openTypeMenuRow < 0) {
         return false;
      } else if (!(mouseX < this.openTypeMenuX)
         && !(mouseX > this.openTypeMenuX + this.openTypeMenuW)
         && !(mouseY < this.openTypeMenuY)
         && !(mouseY > this.openTypeMenuY + this.openTypeMenuH)) {
         List<String> options = QuestEditorEntryTypes.entryTypeOptions(this.openTypeMenuKind);
         int visible = Math.min(5, options.size());
         int maxStart = Math.max(0, options.size() - visible);
         this.openTypeMenuScroll = Mth.clamp(this.openTypeMenuScroll - (delta > 0.0 ? 1 : -1), 0, maxStart);
         return true;
      } else {
         return true;
      }
   }

   public void openDropdownMenu(
      QuestEditorModels.DropdownMenuTarget target,
      AbstractWidget box,
      int panelY,
      int panelHeight,
      Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider
   ) {
      if (target != null && box != null && optionsProvider != null) {
         List<String> options = optionsProvider.apply(target);
         if (!options.isEmpty()) {
            this.openDropdownTarget = target;
            this.openDropdownQuery = "";
            this.openDropdownX = box.getX();
            this.openDropdownW = Math.max(70, box.getWidth());
            this.openDropdownH = menuHeight(options.size());
            int preferredBelowY = box.getY() + box.getHeight();
            int preferredAboveY = box.getY() - this.openDropdownH;
            this.openDropdownY = preferredBelowY;
            if (preferredBelowY + this.openDropdownH > panelY + panelHeight && preferredAboveY >= panelY) {
               this.openDropdownY = preferredAboveY;
            }

            int maxStart = Math.max(0, options.size() - Math.min(5, options.size()));
            this.openDropdownScroll = Mth.clamp(this.savedDropdownScroll(target), 0, maxStart);
         }
      }
   }

   public boolean clickDropdownMenu(
      double mouseX,
      double mouseY,
      Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider,
      BiConsumer<QuestEditorModels.DropdownMenuTarget, String> selectionHandler
   ) {
      if (this.openDropdownTarget == null) {
         return false;
      }

      if (!(mouseX < this.openDropdownX + 1)
         && !(mouseX >= this.openDropdownX + this.openDropdownW - 1)
         && !(mouseY < this.openDropdownY + 1)
         && !(mouseY >= this.openDropdownY + this.openDropdownH - 1)) {
         if (this.isOverDropdownScrollbar(mouseX, mouseY, optionsProvider)) {
            this.draggingDropdownScrollbar = true;
            this.setDropdownScrollFromMouse(mouseY, optionsProvider);
            return true;
         }
         List<String> options = this.filteredDropdownOptions(optionsProvider);
         int index = this.openDropdownScroll + rowAt(mouseY, this.openDropdownY);
         if (index >= 0 && index < options.size() && selectionHandler != null) {
            selectionHandler.accept(this.openDropdownTarget, options.get(index));
         }

         this.rememberDropdownScroll(this.openDropdownTarget, this.openDropdownScroll);
         this.openDropdownTarget = null;
         this.openDropdownQuery = "";
         return true;
      } else {
         this.rememberDropdownScroll(this.openDropdownTarget, this.openDropdownScroll);
         this.openDropdownTarget = null;
         this.openDropdownQuery = "";
         return false;
      }
   }

   public void renderDropdownMenu(
      GuiGraphicsExtractor gg, Font font, int mouseX, int mouseY, Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider
   ) {
      if (this.openDropdownTarget != null && optionsProvider != null) {
         List<String> options = this.filteredDropdownOptions(optionsProvider);
         this.openDropdownH = menuHeight(options.size());
         this.openDropdownScroll = Mth.clamp(this.openDropdownScroll, 0, Math.max(0, options.size() - visibleRows(options.size())));
         this.renderMenu(
            gg, font, mouseX, mouseY, this.openDropdownX, this.openDropdownY, this.openDropdownW, this.openDropdownH, this.openDropdownScroll, options
         );
      }
   }

   public boolean scrollDropdownMenu(double mouseX, double mouseY, double delta, Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      if (this.openDropdownTarget == null) {
         return false;
      } else if (!(mouseX < this.openDropdownX)
         && !(mouseX > this.openDropdownX + this.openDropdownW)
         && !(mouseY < this.openDropdownY)
         && !(mouseY > this.openDropdownY + this.openDropdownH)) {
         List<String> options = this.filteredDropdownOptions(optionsProvider);
         int visible = Math.min(5, options.size());
         int maxStart = Math.max(0, options.size() - visible);
         this.openDropdownScroll = Mth.clamp(this.openDropdownScroll - (delta > 0.0 ? 1 : -1), 0, maxStart);
         this.rememberDropdownScroll(this.openDropdownTarget, this.openDropdownScroll);
         return true;
      } else {
         return true;
      }
   }

   public boolean charTyped(char codePoint, Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      if (this.isLanguageDropdown() && Character.isLetterOrDigit(codePoint)) {
         this.openDropdownQuery = this.openDropdownQuery + Character.toLowerCase(codePoint);
         this.refreshFilteredDropdown(optionsProvider);
         return true;
      } else {
         return false;
      }
   }

   public boolean keyPressed(int keyCode, Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      if (!this.isLanguageDropdown()) {
         return false;
      } else if (keyCode == 42 && !this.openDropdownQuery.isEmpty()) {
         this.openDropdownQuery = this.openDropdownQuery.substring(0, this.openDropdownQuery.length() - 1);
         this.refreshFilteredDropdown(optionsProvider);
         return true;
      } else {
         return false;
      }
   }

   public boolean isOpenDropdownField(EditBox box, EditBox subCategoryBox, EditBox questCategoryBox, EditBox questSubCategoryBox) {
      if (box != null && this.openDropdownTarget != null) {
         return switch (this.openDropdownTarget) {
            case SUBCATEGORY_PARENT -> box == subCategoryBox;
            case QUEST_CATEGORY -> box == questCategoryBox;
            case QUEST_SUBCATEGORY -> box == questSubCategoryBox;
            case QUEST_DEPENDENCY, QUEST_NAME_LANGUAGE, QUEST_DESCRIPTION_LANGUAGE, PREFERRED_LANGUAGE,
               SETTINGS_FILTER, SETTINGS_BOOK_POSITION, SETTINGS_BOOK_SIDE, SETTINGS_TEXT_SCALE, SETTINGS_ICON_SCALE,
               SETTINGS_SLIDER_STYLE, SETTINGS_DESCRIPTION_ALIGNMENT -> false;
         };
      } else {
         return false;
      }
   }

   private void renderMenu(GuiGraphicsExtractor gg, Font font, int mouseX, int mouseY, int x, int y, int width, int height, int scroll, List<String> options) {
      gg.pose().pushMatrix();
      gg.nextStratum();
      gg.fill(x, y, x + width, y + height, -16777216);
      gg.fill(x, y, x + width, y + 1, -1);
      gg.fill(x, y + height - 1, x + width, y + height, -1);
      gg.fill(x, y, x + 1, y + height, -1);
      gg.fill(x + width - 1, y, x + width, y + height, -1);
      int visible = visibleRows(options.size());
      int start = Mth.clamp(scroll, 0, Math.max(0, options.size() - visible));
      int end = Math.min(options.size(), start + visible);

      for (int i = start; i < end; i++) {
         int row = i - start;
         int rowY = y + 1 + row * 14;
         boolean hovered = mouseX >= x + 1 && mouseX < x + width - 1 && mouseY >= rowY && mouseY < rowY + 14;
         if (hovered) {
            gg.fill(x + 1, rowY, x + width - 1, rowY + 14, -13816531);
         }

         gg.text(font, options.get(i), x + 3, rowY + 2, -256, false);
      }

      if (options.size() > visible) {
         this.renderScrollThumb(gg, x, y, width, height, scroll, visible, options.size());
      }

      gg.pose().popMatrix();
   }

   private void renderScrollThumb(GuiGraphicsExtractor gg, int x, int y, int width, int height, int scroll, int visible, int total) {
      int trackX0 = x + width - 1 - 1;
      int trackY0 = y + 1;
      int trackH = height - 2;
      gg.fill(trackX0, trackY0, trackX0 + 1, trackY0 + trackH, -13882324);
      int maxStart = total - visible;
      int thumbH = Math.max(6, trackH * visible / total);
      int thumbTravel = Math.max(0, trackH - thumbH);
      int thumbY = trackY0 + (maxStart <= 0 ? 0 : scroll * thumbTravel / maxStart);
      QuestPanelSlider.renderThumb(gg, trackX0, thumbY, Math.max(1, thumbH));
   }

   public boolean mouseDragged(double mouseX, double mouseY, int button, Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      if (button == 1 && this.draggingDropdownScrollbar && this.openDropdownTarget != null) {
         this.setDropdownScrollFromMouse(mouseY, optionsProvider);
         return true;
      }

      return false;
   }

   public boolean mouseReleased(int button) {
      if (button == 1 && this.draggingDropdownScrollbar) {
         this.draggingDropdownScrollbar = false;
         return true;
      }

      return false;
   }

   private boolean isOverDropdownScrollbar(double mouseX, double mouseY, Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      if (this.openDropdownTarget == null || mouseX < this.openDropdownX + this.openDropdownW - 4 || mouseX >= this.openDropdownX + this.openDropdownW) {
         return false;
      }

      List<String> options = this.filteredDropdownOptions(optionsProvider);
      return options.size() > visibleRows(options.size())
         && mouseY >= this.openDropdownY + 1
         && mouseY < this.openDropdownY + this.openDropdownH - 1;
   }

   private void setDropdownScrollFromMouse(double mouseY, Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      List<String> options = this.filteredDropdownOptions(optionsProvider);
      int visible = visibleRows(options.size());
      int trackTop = this.openDropdownY + 1;
      int trackHeight = Math.max(1, this.openDropdownH - 2);
      int thumbH = Math.max(6, trackHeight * visible / Math.max(1, options.size()));
      int maxStart = Math.max(0, options.size() - visible);
      float ratio = (float)(mouseY - trackTop - thumbH / 2.0) / Math.max(1, trackHeight - thumbH);
      this.openDropdownScroll = Mth.clamp(Math.round(ratio * maxStart), 0, maxStart);
      this.rememberDropdownScroll(this.openDropdownTarget, this.openDropdownScroll);
   }

   private int savedDropdownScroll(QuestEditorModels.DropdownMenuTarget target) {
      return this.savedDropdownScrolls.getOrDefault(target, 0);
   }

   private void rememberDropdownScroll(QuestEditorModels.DropdownMenuTarget target, int scroll) {
      if (target != null) {
         this.savedDropdownScrolls.put(target, Math.max(0, scroll));
      }
   }

   private boolean isLanguageDropdown() {
      return this.openDropdownTarget == QuestEditorModels.DropdownMenuTarget.QUEST_NAME_LANGUAGE
         || this.openDropdownTarget == QuestEditorModels.DropdownMenuTarget.QUEST_DESCRIPTION_LANGUAGE
         || this.openDropdownTarget == QuestEditorModels.DropdownMenuTarget.PREFERRED_LANGUAGE;
   }

   private List<String> filteredDropdownOptions(Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      if (this.openDropdownTarget != null && optionsProvider != null) {
         List<String> options = optionsProvider.apply(this.openDropdownTarget);
         if (this.isLanguageDropdown() && !this.openDropdownQuery.isBlank()) {
            String query = this.openDropdownQuery.toLowerCase(Locale.ROOT);
            List<String> filtered = new ArrayList<>();

            for (String option : options) {
               if (option != null && option.toLowerCase(Locale.ROOT).contains(query)) {
                  filtered.add(option);
               }
            }

            return filtered;
         } else {
            return options;
         }
      } else {
         return List.of();
      }
   }

   private void refreshFilteredDropdown(Function<QuestEditorModels.DropdownMenuTarget, List<String>> optionsProvider) {
      List<String> options = this.filteredDropdownOptions(optionsProvider);
      this.openDropdownScroll = 0;
      this.openDropdownH = menuHeight(options.size());
   }

   private static int visibleRows(int size) {
      return Math.min(5, Math.max(0, size));
   }

   private static int menuHeight(int size) {
      return visibleRows(size) * 14 + 2;
   }

   private static int rowAt(double mouseY, int menuY) {
      return (int)((mouseY - menuY - 1.0) / 14.0);
   }

   public record TypeSelection(int row, String type) {
   }
}
