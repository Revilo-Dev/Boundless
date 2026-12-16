package net.revilodev.boundless.client.editor;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;

final class ScaledTextField {
   private final Font font;
   private final List<ScaledTextField.StringView> displayLines = new ArrayList<>();
   private int width;
   private final boolean colorTokenAwareDeletion;
   private String value = "";
   private int cursor;
   private int selectCursor;
   private boolean selecting;
   private boolean singleLine;
   private int characterLimit = Integer.MAX_VALUE;
   private Consumer<String> valueListener = ignored -> {};
   private Runnable cursorListener = () -> {};
   private final Deque<ScaledTextField.HistoryState> undoHistory = new ArrayDeque<>();
   private final Deque<ScaledTextField.HistoryState> redoHistory = new ArrayDeque<>();
   private boolean restoringHistory = false;

   ScaledTextField(Font font, int width, boolean colorTokenAwareDeletion) {
      this.font = font;
      this.width = width;
      this.colorTokenAwareDeletion = colorTokenAwareDeletion;
      this.setValue("");
   }

   public void setWidth(int width) {
      int next = Math.max(1, width);
      if (this.width != next) {
         this.width = next;
         this.reflowDisplayLines();
         this.cursorListener.run();
      }
   }

   public int characterLimit() {
      return this.characterLimit;
   }

   public void setCharacterLimit(int characterLimit) {
      if (characterLimit < 0) {
         throw new IllegalArgumentException("Character limit cannot be negative");
      }

      this.characterLimit = characterLimit;
   }

   public boolean hasCharacterLimit() {
      return this.characterLimit != Integer.MAX_VALUE;
   }

   public void setValueListener(Consumer<String> valueListener) {
      this.valueListener = valueListener == null ? ignored -> {} : valueListener;
   }

   public void setCursorListener(Runnable cursorListener) {
      this.cursorListener = cursorListener == null ? () -> {} : cursorListener;
   }

   void setSingleLine(boolean singleLine) {
      this.singleLine = singleLine;
      if (singleLine && (this.value.indexOf('\n') >= 0 || this.value.indexOf('\r') >= 0)) {
         this.setValue(this.value);
      }
   }

   public void setValue(String fullText) {
      String next = fullText == null ? "" : fullText;
      this.value = this.truncateFullText(this.normalizeLineBreaks(next));
      this.cursor = this.value.length();
      this.selectCursor = this.cursor;
      this.clearHistory();
      this.onValueChange();
   }

   public String value() {
      return this.value;
   }

   public void insertText(String text) {
      if (!text.isEmpty() || this.hasSelection()) {
         this.pushUndoState();
         String filtered = this.truncateInsertionText(StringUtil.filterText(this.normalizeLineBreaks(text), !this.singleLine));
         ScaledTextField.StringView selected = this.getSelected();
         int len = this.value.length();
         int begin = Mth.clamp(selected.beginIndex, 0, len);
         int end = Mth.clamp(selected.endIndex, begin, len);
         this.value = new StringBuilder(this.value).replace(begin, end, filtered).toString();
         this.cursor = begin + filtered.length();
         this.selectCursor = this.cursor;
         this.onValueChange();
      }
   }

   public void deleteText(int length) {
      if (!this.hasSelection()) {
         if (this.colorTokenAwareDeletion && length < 0) {
            int tokenStart = this.findColorTokenStartBeforeCursor();
            if (tokenStart >= 0) {
               this.selectCursor = tokenStart;
               this.insertText("");
               return;
            }
         } else if (this.colorTokenAwareDeletion && length > 0) {
            int tokenEnd = this.findColorTokenEndAtCursor();
            if (tokenEnd >= 0) {
               this.selectCursor = tokenEnd;
               this.insertText("");
               return;
            }
         }

         this.selectCursor = Mth.clamp(this.cursor + length, 0, this.value.length());
      }

      this.insertText("");
   }

   public int cursor() {
      return this.cursor;
   }

   public boolean canUndo() {
      return !this.undoHistory.isEmpty();
   }

   public boolean canRedo() {
      return !this.redoHistory.isEmpty();
   }

   public void undo() {
      this.restoreFromHistory(this.undoHistory, this.redoHistory);
   }

   public void redo() {
      this.restoreFromHistory(this.redoHistory, this.undoHistory);
   }

   public void clearHistory() {
      this.undoHistory.clear();
      this.redoHistory.clear();
   }

   public void setSelecting(boolean selecting) {
      this.selecting = selecting;
   }

   public ScaledTextField.StringView getSelected() {
      int len = this.value.length();
      int start = Mth.clamp(Math.min(this.selectCursor, this.cursor), 0, len);
      int end = Mth.clamp(Math.max(this.selectCursor, this.cursor), start, len);
      return new ScaledTextField.StringView(start, end);
   }

   public int getLineCount() {
      return this.displayLines.size();
   }

   public int getLineAtCursor() {
      for (int i = 0; i < this.displayLines.size(); i++) {
         ScaledTextField.StringView line = this.displayLines.get(i);
         if (this.cursor >= line.beginIndex && this.cursor <= line.endIndex) {
            return i;
         }
      }

      return -1;
   }

   public ScaledTextField.StringView getLineView(int lineNumber) {
      return this.displayLines.isEmpty() ? ScaledTextField.StringView.EMPTY : this.displayLines.get(Mth.clamp(lineNumber, 0, this.displayLines.size() - 1));
   }

   public void seekCursor(Whence whence, int position) {
      int previous = this.cursor;
      switch (whence) {
         case ABSOLUTE:
            this.cursor = position;
            break;
         case RELATIVE:
            this.cursor += position;
            break;
         case END:
            this.cursor = this.value.length() + position;
      }

      this.cursor = Mth.clamp(this.cursor, 0, this.value.length());
      this.cursor = this.normalizeEmojiCursor(this.cursor, this.cursor >= previous);
      this.cursor = this.normalizeColorTokenCursor(this.cursor, this.cursor >= previous);
      this.cursorListener.run();
      if (!this.selecting) {
         this.selectCursor = this.cursor;
      }
   }

   public void seekCursorLine(int offset) {
      if (offset != 0) {
         int width = this.visualWidth(this.value.substring(this.getCursorLineView().beginIndex, this.cursor)) + 2;
         ScaledTextField.StringView line = this.getCursorLineView(offset);
         int length = this.indexAtVisualWidth(this.value.substring(line.beginIndex, line.endIndex), width);
         this.seekCursor(Whence.ABSOLUTE, line.beginIndex + length);
      }
   }

   public void seekCursorToPoint(double x, double y) {
      if (this.displayLines.isEmpty()) {
         this.seekCursor(Whence.ABSOLUTE, 0);
      } else {
         int xi = Mth.floor(x);
         int yi = Mth.floor(y / 9.0);
         ScaledTextField.StringView line = this.displayLines.get(Mth.clamp(yi, 0, this.displayLines.size() - 1));
         int length = this.indexAtVisualWidth(this.value.substring(line.beginIndex, line.endIndex), xi);
         this.seekCursor(Whence.ABSOLUTE, line.beginIndex + length);
      }
   }

   public boolean keyPressed(KeyEvent event) {
      int keyCode = event.key();
      this.selecting = event.hasShiftDown();
      if (event.isSelectAll()) {
         this.cursor = this.value.length();
         this.selectCursor = 0;
         return true;
      }

      if (event.hasControlDown() && keyCode == InputConstants.KEY_Z) {
         this.undo();
         return true;
      }

      if (event.hasControlDown() && keyCode == InputConstants.KEY_Y) {
         this.redo();
         return true;
      }

      if (event.isCopy()) {
         Minecraft.getInstance().keyboardHandler.setClipboard(this.getSelectedText());
         return true;
      }

      if (event.isPaste()) {
         this.insertText(Minecraft.getInstance().keyboardHandler.getClipboard());
         return true;
      }

      if (event.isCut()) {
         Minecraft.getInstance().keyboardHandler.setClipboard(this.getSelectedText());
         this.insertText("");
         return true;
      }

      switch (keyCode) {
         case InputConstants.KEY_RETURN:
         case InputConstants.KEY_NUMPADENTER:
            if (!this.singleLine) {
               this.insertText("\n");
            }
            return true;
         case InputConstants.KEY_BACKSPACE:
            if (event.hasControlDown()) {
               ScaledTextField.StringView word = this.getPreviousWord();
               this.deleteText(word.beginIndex - this.cursor);
            } else {
               this.deleteText(-1);
            }

            return true;
         case InputConstants.KEY_DELETE:
            if (event.hasControlDown()) {
               ScaledTextField.StringView word = this.getNextWord();
               this.deleteText(word.beginIndex - this.cursor);
            } else {
               this.deleteText(1);
            }

            return true;
         case InputConstants.KEY_RIGHT:
            if (event.hasControlDown()) {
               ScaledTextField.StringView word = this.getNextWord();
               this.seekCursor(Whence.ABSOLUTE, word.beginIndex);
            } else {
               this.seekCursor(Whence.RELATIVE, 1);
            }

            return true;
         case InputConstants.KEY_LEFT:
            if (event.hasControlDown()) {
               ScaledTextField.StringView word = this.getPreviousWord();
               this.seekCursor(Whence.ABSOLUTE, word.beginIndex);
            } else {
               this.seekCursor(Whence.RELATIVE, -1);
            }

            return true;
         case InputConstants.KEY_DOWN:
            if (!event.hasControlDown()) {
               this.seekCursorLine(1);
            }

            return true;
         case InputConstants.KEY_UP:
            if (!event.hasControlDown()) {
               this.seekCursorLine(-1);
            }

            return true;
         case InputConstants.KEY_PAGEUP:
            this.seekCursor(Whence.ABSOLUTE, 0);
            return true;
         case InputConstants.KEY_PAGEDOWN:
            this.seekCursor(Whence.END, 0);
            return true;
         case InputConstants.KEY_HOME:
            if (event.hasControlDown()) {
               this.seekCursor(Whence.ABSOLUTE, 0);
            } else {
               this.seekCursor(Whence.ABSOLUTE, this.getCursorLineView().beginIndex);
            }

            return true;
         case InputConstants.KEY_END:
            if (event.hasControlDown()) {
               this.seekCursor(Whence.END, 0);
            } else {
               this.seekCursor(Whence.ABSOLUTE, this.getCursorLineView().endIndex);
            }

            return true;
         default:
            return false;
      }
   }

   public Iterable<ScaledTextField.StringView> iterateLines() {
      return this.displayLines;
   }

   public boolean hasSelection() {
      return this.selectCursor != this.cursor;
   }

   private String getSelectedText() {
      ScaledTextField.StringView selected = this.getSelected();
      return this.value.substring(selected.beginIndex, selected.endIndex);
   }

   private ScaledTextField.StringView getCursorLineView() {
      return this.getCursorLineView(0);
   }

   private ScaledTextField.StringView getCursorLineView(int offset) {
      if (this.displayLines.isEmpty()) {
         return ScaledTextField.StringView.EMPTY;
      } else {
         int line = this.getLineAtCursor();
         if (line < 0) {
            throw new IllegalStateException("Cursor is not within text (cursor = " + this.cursor + ", length = " + this.value.length() + ")");
         } else {
            return this.displayLines.get(Mth.clamp(line + offset, 0, this.displayLines.size() - 1));
         }
      }
   }

   private ScaledTextField.StringView getPreviousWord() {
      if (this.value.isEmpty()) {
         return ScaledTextField.StringView.EMPTY;
      }

      int i = Mth.clamp(this.cursor, 0, this.value.length() - 1);

      while (i > 0 && Character.isWhitespace(this.value.charAt(i - 1))) {
         i--;
      }

      while (i > 0 && !Character.isWhitespace(this.value.charAt(i - 1))) {
         i--;
      }

      return new ScaledTextField.StringView(i, this.getWordEndPosition(i));
   }

   private ScaledTextField.StringView getNextWord() {
      if (this.value.isEmpty()) {
         return ScaledTextField.StringView.EMPTY;
      }

      int i = Mth.clamp(this.cursor, 0, this.value.length() - 1);

      while (i < this.value.length() && !Character.isWhitespace(this.value.charAt(i))) {
         i++;
      }

      while (i < this.value.length() && Character.isWhitespace(this.value.charAt(i))) {
         i++;
      }

      return new ScaledTextField.StringView(i, this.getWordEndPosition(i));
   }

   private int getWordEndPosition(int cursor) {
      int i = cursor;

      while (i < this.value.length() && !Character.isWhitespace(this.value.charAt(i))) {
         i++;
      }

      return i;
   }

   private int findColorTokenStartBeforeCursor() {
      if (this.cursor >= 2 && this.cursor <= this.value.length()) {
         int start = this.cursor - 2;
         return this.isColorTokenAt(start) && this.cursor == start + 2 ? start : -1;
      } else {
         return -1;
      }
   }

   private int findColorTokenEndAtCursor() {
      if (this.cursor >= 0 && this.cursor + 2 <= this.value.length()) {
         return this.isColorTokenAt(this.cursor) ? this.cursor + 2 : -1;
      } else {
         return -1;
      }
   }

   private boolean isColorTokenAt(int index) {
      if (index < 0 || index + 1 >= this.value.length()) {
         return false;
      }

      if (this.value.charAt(index) != '/') {
         return false;
      }

      char code = Character.toLowerCase(this.value.charAt(index + 1));
      return code == 'w'
         || code == 'r'
         || code == 'g'
         || code == 'b'
         || code == 'y'
         || code == 'o'
         || code == 'a'
         || code == 'p'
         || code == 'x'
         || code == 'l'
         || code == 'i'
         || code == 'e'
         || code == 'h';
   }

   private void onValueChange() {
      this.reflowDisplayLines();
      this.valueListener.accept(this.value);
      this.cursorListener.run();
   }

   private void pushUndoState() {
      if (!this.restoringHistory) {
         ScaledTextField.HistoryState current = this.snapshot();
         if (this.undoHistory.isEmpty() || !this.undoHistory.peekLast().sameAs(current)) {
            this.undoHistory.addLast(current);

            while (this.undoHistory.size() > 100) {
               this.undoHistory.removeFirst();
            }

            this.redoHistory.clear();
         }
      }
   }

   private void restoreFromHistory(Deque<ScaledTextField.HistoryState> source, Deque<ScaledTextField.HistoryState> target) {
      if (!source.isEmpty()) {
         ScaledTextField.HistoryState current = this.snapshot();
         target.addLast(current);
         ScaledTextField.HistoryState next = source.removeLast();
         this.restoringHistory = true;
         this.value = next.value;
         this.cursor = Mth.clamp(next.cursor, 0, this.value.length());
         this.selectCursor = Mth.clamp(next.selectCursor, 0, this.value.length());
         this.restoringHistory = false;
         this.onValueChange();
      }
   }

   private ScaledTextField.HistoryState snapshot() {
      return new ScaledTextField.HistoryState(this.value, this.cursor, this.selectCursor);
   }

   private void reflowDisplayLines() {
      this.displayLines.clear();
      if (this.value.isEmpty()) {
         this.displayLines.add(ScaledTextField.StringView.EMPTY);
      } else {
         int safeWidth = Math.max(1, this.width);
         int lineStart = 0;
         int lineWidth = 0;
         int lastSpace = -1;
         int index = 0;

         while (index < this.value.length()) {
            char current = this.value.charAt(index);
            if (current == '\n') {
               this.displayLines.add(new ScaledTextField.StringView(lineStart, index));
               lineStart = ++index;
               lineWidth = 0;
               lastSpace = -1;
            } else if (this.colorTokenAwareDeletion && this.isColorTokenAt(index)) {
               index += 2;
            } else {
               int emojiEnd = QuestEditorEmojis.tokenEnd(this.value, index);
               int nextIndex = emojiEnd >= 0 ? emojiEnd + 1 : index + Character.charCount(this.value.codePointAt(index));
               int glyphWidth = emojiEnd >= 0 ? QuestEditorEmojis.glyphSize() : this.font.width(this.value.substring(index, nextIndex));
               if (lineWidth + glyphWidth > safeWidth && index > lineStart) {
                  if (lastSpace >= lineStart) {
                     this.displayLines.add(new ScaledTextField.StringView(lineStart, lastSpace));
                     index = lastSpace + 1;
                  } else {
                     this.displayLines.add(new ScaledTextField.StringView(lineStart, index));
                  }

                  lineStart = index;
                  lineWidth = 0;
                  lastSpace = -1;
               } else {
                  lineWidth += glyphWidth;
                  if (Character.isWhitespace(current)) {
                     lastSpace = index;
                  }

                  index = nextIndex;
               }
            }
         }

         if (lineStart < this.value.length()) {
            this.displayLines.add(new ScaledTextField.StringView(lineStart, this.value.length()));
         }

         if (this.value.charAt(this.value.length() - 1) == '\n') {
            this.displayLines.add(new ScaledTextField.StringView(this.value.length(), this.value.length()));
         }

         if (this.displayLines.isEmpty()) {
            this.displayLines.add(new ScaledTextField.StringView(0, this.value.length()));
         }
      }
   }

   public void wrapSelection(String prefix, String suffix) {
      String safePrefix = prefix == null ? "" : prefix;
      String safeSuffix = suffix == null ? "" : suffix;
      ScaledTextField.StringView selected = this.getSelected();
      String selectedText = this.value.substring(selected.beginIndex, selected.endIndex);
      this.selecting = false;
      if (selectedText.isEmpty()) {
         this.insertText(safePrefix);
      } else {
         this.insertText(safePrefix + selectedText + safeSuffix);
         this.seekCursor(Whence.RELATIVE, -safeSuffix.length());
      }
   }

   int visualWidth(String text) {
      int width = 0;
      int index = 0;

      while (index < text.length()) {
         if (this.colorTokenAwareDeletion && this.isColorTokenAt(text, index)) {
            index += 2;
         } else {
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, index);
            if (emojiEnd >= 0) {
               width += QuestEditorEmojis.glyphSize();
               index = emojiEnd + 1;
            } else {
               int nextIndex = index + Character.charCount(text.codePointAt(index));
               width += this.font.width(text.substring(index, nextIndex));
               index = nextIndex;
            }
         }
      }

      return width;
   }

   private int indexAtVisualWidth(String text, int targetWidth) {
      int width = 0;
      int index = 0;

      while (index < text.length()) {
         if (this.colorTokenAwareDeletion && this.isColorTokenAt(text, index)) {
            index += 2;
         } else {
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, index);
            int nextIndex = emojiEnd >= 0 ? emojiEnd + 1 : index + Character.charCount(text.codePointAt(index));
            int glyphWidth = emojiEnd >= 0 ? QuestEditorEmojis.glyphSize() : this.font.width(text.substring(index, nextIndex));
            if (width + glyphWidth > targetWidth) {
               return emojiEnd >= 0 && targetWidth - width >= glyphWidth / 2 ? nextIndex : index;
            }

            width += glyphWidth;
            index = nextIndex;
         }
      }

      return text.length();
   }

   private int normalizeEmojiCursor(int position, boolean forward) {
      int index = 0;

      while (index < this.value.length()) {
         int emojiEnd = QuestEditorEmojis.tokenEnd(this.value, index);
         if (emojiEnd >= 0) {
            if (position > index && position <= emojiEnd) {
               return forward ? emojiEnd + 1 : index;
            }

            index = emojiEnd + 1;
         } else {
            index += Character.charCount(this.value.codePointAt(index));
         }
      }

      return position;
   }

   private int normalizeColorTokenCursor(int position, boolean forward) {
      if (!this.colorTokenAwareDeletion) {
         return position;
      }

      for (int index = 0; index + 1 < this.value.length(); index++) {
         if (this.isColorTokenAt(index) && position == index + 1) {
            return forward ? index + 2 : index;
         }
      }

      return position;
   }

   private boolean isColorTokenAt(String text, int index) {
      if (index >= 0 && index + 1 < text.length() && text.charAt(index) == '/') {
         char code = Character.toLowerCase(text.charAt(index + 1));
         return code == 'w'
            || code == 'r'
            || code == 'g'
            || code == 'b'
            || code == 'y'
            || code == 'o'
            || code == 'a'
            || code == 'p'
            || code == 'x'
            || code == 'l'
            || code == 'i'
            || code == 'e'
            || code == 'h';
      } else {
         return false;
      }
   }

   private String normalizeLineBreaks(String text) {
      return this.singleLine ? text.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ') : text;
   }

   private String truncateFullText(String fullText) {
      return this.hasCharacterLimit() ? StringUtil.truncateStringIfNecessary(fullText, this.characterLimit, false) : fullText;
   }

   private String truncateInsertionText(String text) {
      if (this.hasCharacterLimit()) {
         ScaledTextField.StringView selection = this.getSelected();
         int allowed = this.characterLimit - this.value.length() + selection.endIndex - selection.beginIndex;
         return StringUtil.truncateStringIfNecessary(text, allowed, false);
      } else {
         return text;
      }
   }

   private record HistoryState(String value, int cursor, int selectCursor) {
      boolean sameAs(ScaledTextField.HistoryState other) {
         return other != null && Objects.equals(this.value, other.value) && this.cursor == other.cursor && this.selectCursor == other.selectCursor;
      }
   }

   record StringView(int beginIndex, int endIndex) {
      static final ScaledTextField.StringView EMPTY = new ScaledTextField.StringView(0, 0);
   }
}
