package net.revilodev.boundless.client.editor;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractScrollWidget;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;
import net.revilodev.boundless.client.GuiTextColors;
import net.revilodev.boundless.client.QuestPanelSlider;
import net.revilodev.boundless.client.QuestTextFormatting;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

// scaled multi line edit box
public final class ScaledMultiLineEditBox extends AbstractScrollWidget {
    // The outer widget stays at GUI scale; the backing field works in scaled text pixels.
    private static final int CURSOR_INSERT_COLOR = 0xFFFFFFFF;
    private static final int TEXT_COLOR = -2039584;
    private static final int PLACEHOLDER_TEXT_COLOR = -857677600;
    private static final int CURSOR_BLINK_INTERVAL_MS = 300;
    private final Font font;
    private Component placeholder;
    private final ScaledTextField textField;
    private final float textScale;
    private final double lineHeight;
    private final boolean allowColorFormatting;
    private int leftContentInset;
    private int rightContentInset;
    private boolean leftContentClickThrough;
    private boolean singleLine;
    private String pendingFormat = "";
    private long focusedTime = Util.getMillis();
    private int textColor = TEXT_COLOR;

    public ScaledMultiLineEditBox(Font font, int x, int y, int width, int height, Component placeholder, Component message, float textScale, boolean allowColorFormatting) {
        super(x, y, width, height, message);
        this.font = font;
        this.placeholder = placeholder;
        this.textScale = textScale <= 0f ? 1f : textScale;
        this.lineHeight = 9.0 * this.textScale;
        this.allowColorFormatting = allowColorFormatting;
        int fieldWidth = Math.max(20, Math.round((width - this.totalInnerPadding()) / this.textScale));
        this.textField = new ScaledTextField(font, fieldWidth, allowColorFormatting);
        this.textField.setCursorListener(this::scrollToCursor);
    }

    public void setCharacterLimit(int characterLimit) {
        this.textField.setCharacterLimit(characterLimit);
    }

    @Override
    public void setWidth(int width) {
        // Reflow the backing field whenever the visible widget changes width.
        super.setWidth(width);
        float safeScale = this.textScale <= 0f ? 1f : this.textScale;
        this.textField.setWidth(Math.max(20, Math.round((width - this.totalInnerPadding() - leftContentInset - rightContentInset) / safeScale)));
        this.setScrollAmount(Mth.clamp(this.scrollAmount(), 0.0, Math.max(0.0, this.getInnerHeight() - (this.height - this.totalInnerPadding()))));
    }

    public void setLeftContentInset(int leftContentInset) {
        setLeftContentInset(leftContentInset, false);
    }

    public void setLeftContentInset(int leftContentInset, boolean clickThrough) {
        this.leftContentInset = Math.max(0, leftContentInset);
        this.leftContentClickThrough = clickThrough;
        setWidth(getWidth());
    }

    public void setValueListener(Consumer<String> valueListener) {
        this.textField.setValueListener(valueListener);
    }

    public void setRightContentInset(int inset) {
        rightContentInset = Math.max(0, inset);
        setWidth(getWidth());
    }

    public void setValue(String fullText) {
        pendingFormat = "";
        this.textField.setValue(singleLine ? singleLineText(fullText) : fullText);
    }

    public void setPlaceholder(Component placeholder) {
        this.placeholder = placeholder == null ? Component.empty() : placeholder;
    }

    public void insertText(String text) {
        this.textField.insertText(singleLine ? singleLineText(text) : text);
    }

    public void setSingleLine(boolean singleLine) {
        this.singleLine = singleLine;
        if (singleLine) setValue(getValue());
    }

    /** Inserts formatting around the selected text, leaving the cursor inside empty markers. */
    public void wrapSelection(String prefix, String suffix) {
        pendingFormat = "";
        this.textField.wrapSelection(prefix, suffix);
    }

    public boolean cancelPendingFormat() {
        if (pendingFormat.isEmpty()) return false;
        pendingFormat = "";
        return true;
    }

    public boolean canUndo() {
        return this.textField.canUndo();
    }

    public boolean canRedo() {
        return this.textField.canRedo();
    }

    public void undo() {
        this.textField.undo();
    }

    public void redo() {
        this.textField.redo();
    }

    public void clearHistory() {
        this.textField.clearHistory();
    }

    public void setTextColor(int color) {
        this.textColor = color;
    }

    public String getValue() {
        return this.textField.value();
    }

    public int getCursorPosition() {
        return this.textField.cursor();
    }

    public void setCursorPosition(int cursor) {
        this.textField.seekCursor(Whence.ABSOLUTE, Mth.clamp(cursor, 0, this.textField.value().length()));
    }

    public int getLineCount() {
        return this.textField.getLineCount();
    }

    public double getLineHeight() {
        return this.lineHeight;
    }

    public void scrollToTop() {
        this.setScrollAmount(0.0);
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(NarratedElementType.TITLE, Component.translatable("gui.narrate.editBox", this.getMessage(), this.getValue()));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Cursor placement and selection belong to the backing text field.
        if (!this.visible || !this.active) return false;
        if (this.leftContentClickThrough && mouseX < this.getX() + this.leftContentInset) return false;
        if (rightContentInset > 0 && mouseX >= getX() + width - rightContentInset) return false;
        if (this.withinContentAreaPoint(mouseX, mouseY) && button == 0) {
            cancelPendingFormat();
            this.setFocused(true);
            this.textField.setSelecting(Screen.hasShiftDown());
            this.seekCursorScreen(mouseX, mouseY);
            return true;
        }
        if (this.getHeight() <= 32) return false;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!this.visible || !this.active) return false;
        if (this.getHeight() <= 32) {
            if (this.withinContentAreaPoint(mouseX, mouseY) && button == 0) {
                this.textField.setSelecting(true);
                this.seekCursorScreen(mouseX, mouseY);
                this.textField.setSelecting(Screen.hasShiftDown());
                return true;
            }
            return false;
        }
        if (super.mouseDragged(mouseX, mouseY, button, dragX, dragY)) {
            return true;
        } else if (this.withinContentAreaPoint(mouseX, mouseY) && button == 0) {
            this.textField.setSelecting(true);
            this.seekCursorScreen(mouseX, mouseY);
            this.textField.setSelecting(Screen.hasShiftDown());
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean enter = keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER;
        if (enter && !pendingFormat.isEmpty()) {
            String code = pendingFormat;
            cancelPendingFormat();
            if (code.length() == 2) wrapSelection(code, "/x");
            else insertText(code);
            return true;
        }
        if ((keyCode == GLFW.GLFW_KEY_BACKSPACE || keyCode == GLFW.GLFW_KEY_ESCAPE) && cancelPendingFormat()) return true;
        if (singleLine && enter) return true;
        if (singleLine && Screen.isPaste(keyCode)) {
            insertText(Minecraft.getInstance().keyboardHandler.getClipboard());
            return true;
        }
        boolean handled = this.textField.keyPressed(keyCode);
        if (handled) cancelPendingFormat();
        return handled;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.visible && this.isFocused() && StringUtil.isAllowedChatCharacter(codePoint)) {
            if (allowColorFormatting) {
                if (pendingFormat.equals("/") && isColorTokenCode(codePoint)) {
                    pendingFormat += Character.toLowerCase(codePoint);
                    return true;
                }
                if (!pendingFormat.isEmpty()) {
                    String literal = pendingFormat.length() == 2 ? "/" + pendingFormat : pendingFormat;
                    cancelPendingFormat();
                    insertText(literal + codePoint);
                    return true;
                }
                if (codePoint == '/' && !atWebAddress()) {
                    pendingFormat = "/";
                    return true;
                }
            }
            this.textField.insertText(Character.toString(codePoint));
            return true;
        }
        return false;
    }

    private boolean atWebAddress() {
        String text = getValue();
        int end = getCursorPosition();
        int start = end;
        while (start > 0 && !Character.isWhitespace(text.charAt(start - 1)) && text.charAt(start - 1) != '('
                && text.charAt(start - 1) != ')') start--;
        return text.startsWith("https://", start) && end >= start + 8
                || text.startsWith("http://", start) && end >= start + 7;
    }

    private static String singleLineText(String text) {
        return text == null ? "" : text.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ');
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (!this.visible || !this.active || !this.isMouseOver(mouseX, mouseY)) return false;
        double maxScroll = Math.max(0.0, this.getInnerHeight() - (this.height - this.totalInnerPadding()));
        if (maxScroll <= 0.0) return false;
        this.setScrollAmount(Mth.clamp(this.scrollAmount() - (deltaY * this.lineHeight), 0.0, maxScroll));
        return true;
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // The stock scroll widget supplies clipping and the scrollbar around scaled text.
        if (!this.visible) return;
        this.renderBackground(guiGraphics);
        guiGraphics.enableScissor(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1 - rightContentInset, this.getY() + this.height - 1);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0, -this.scrollAmount(), 0.0);
        guiGraphics.pose().scale(this.textScale, this.textScale, 1.0f);
        this.renderContents(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.pose().popPose();
        guiGraphics.disableScissor();
        this.renderDecorations(guiGraphics);
    }

    @Override
    protected void renderBackground(GuiGraphics guiGraphics) {
        int border = this.isFocused() ? 0xFFFFFFFF : 0xFF8A8A8A;
        guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0xFF000000);
        guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + 1, border);
        guiGraphics.fill(this.getX(), this.getY() + this.height - 1, this.getX() + this.width, this.getY() + this.height, border);
        guiGraphics.fill(this.getX(), this.getY(), this.getX() + 1, this.getY() + this.height, border);
        guiGraphics.fill(this.getX() + this.width - 1, this.getY(), this.getX() + this.width, this.getY() + this.height, border);
    }

    @Override
    protected void renderContents(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        String text = this.textField.value();
        float safeScale = this.textScale <= 0f ? 1f : this.textScale;
        float invScale = 1.0f / safeScale;
        int baseX = Math.round((this.getX() + this.innerPadding() + this.leftContentInset) * invScale);
        double contentY = textContentY();
        int baseY = Math.round((float) (contentY * invScale));
        int wrapWidth = Math.max(1, Math.round((this.width - this.totalInnerPadding() - leftContentInset - rightContentInset) * invScale));

        if (text.isEmpty() && !this.isFocused()) {
            guiGraphics.drawWordWrap(this.font, this.placeholder, baseX, baseY, wrapWidth, PLACEHOLDER_TEXT_COLOR);
            return;
        }

        int cursor = this.textField.cursor();
        boolean showCursor = this.isFocused() && (Util.getMillis() - this.focusedTime) / CURSOR_BLINK_INTERVAL_MS % 2L == 0L;
        boolean cursorInText = cursor < text.length();
        int drawX = baseX;
        int activeColor = this.textColor;
        double lineScreenY = contentY;
        double lastLineScreenY = lineScreenY;
        int cursorRenderX = -1;
        int cursorRenderY = -1;

        for (ScaledTextField.StringView line : this.textField.iterateLines()) {
            boolean visible = this.withinContentAreaTopBottom((int) lineScreenY, (int) (lineScreenY + this.lineHeight));
            String lineText = text.substring(line.beginIndex(), line.endIndex());
            int lineInitialColor = activeColor;
            if (visible) {
                int drawY = Math.round((float) (lineScreenY * invScale));
                long lineRender = drawFormattedString(guiGraphics, lineText, baseX, drawY, activeColor);
                drawX = unpackEndX(lineRender);
                activeColor = unpackFinalColor(lineRender);
                if (cursor >= line.beginIndex() && cursor <= line.endIndex()) {
                    cursorRenderX = cursorXForLine(text, line, cursor, baseX, lineInitialColor);
                    cursorRenderY = drawY;
                }
            } else {
                activeColor = unpackFinalColor(drawFormattedString(null, lineText, baseX, 0, activeColor));
            }

            lastLineScreenY = lineScreenY;
            lineScreenY += this.lineHeight;
        }

        if (showCursor && !cursorInText
                && this.withinContentAreaTopBottom((int) lastLineScreenY, (int) (lastLineScreenY + this.lineHeight))) {
            int drawY = Math.round((float) (lastLineScreenY * invScale));
            cursorRenderX = drawX;
            cursorRenderY = drawY;
        }

        if (this.textField.hasSelection()) {
            ScaledTextField.StringView selected = this.textField.getSelected();
            int startX = baseX;
            int maxLineWidth = Math.max(1, Math.round((this.width - this.innerPadding() - this.leftContentInset) * invScale));
            double selScreenY = contentY;

            for (ScaledTextField.StringView line : this.textField.iterateLines()) {
                if (selected.beginIndex() > line.endIndex()) {
                    selScreenY += this.lineHeight;
                    continue;
                }
                if (line.beginIndex() > selected.endIndex()) break;

                if (this.withinContentAreaTopBottom((int) selScreenY, (int) (selScreenY + this.lineHeight))) {
                    int offset = this.textField.visualWidth(
                            text.substring(line.beginIndex(), Math.max(selected.beginIndex(), line.beginIndex()))
                    );
                    int endWidth;
                    if (selected.endIndex() > line.endIndex()) {
                        endWidth = maxLineWidth;
                    } else {
                        endWidth = this.textField.visualWidth(text.substring(line.beginIndex(), selected.endIndex()));
                    }
                    int drawY = Math.round((float) (selScreenY * invScale));
                    this.renderHighlight(guiGraphics, startX + offset, drawY, startX + endWidth, drawY + this.font.lineHeight);
                }
                selScreenY += this.lineHeight;
            }
        }
        if (!pendingFormat.isEmpty() && cursorRenderX >= 0 && cursorRenderY >= 0) {
            guiGraphics.drawString(font, pendingFormat, cursorRenderX, cursorRenderY, 0xFFFFFFFF, false);
        } else if (showCursor && cursorRenderX >= 0 && cursorRenderY >= 0) {
            renderCursor(guiGraphics, cursorRenderX, cursorRenderY);
        }
    }

    @Override
    protected void renderDecorations(GuiGraphics guiGraphics) {
        int viewport = height - totalInnerPadding();
        int content = getInnerHeight();
        if (!allowColorFormatting || height <= 32 || viewport <= 0 || content <= viewport) return;
        int track = height - 4;
        int thumb = Math.min(track, Math.max(10, track * viewport / content));
        int top = getY() + 2 + (int) ((track - thumb) * scrollAmount() / (content - viewport));
        QuestPanelSlider.render(guiGraphics, getX() + width - 4, getY() + 2, track, top, thumb);
    }

    @Override
    public int getInnerHeight() {
        return Math.max(1, (int) Math.ceil(this.lineHeight * this.textField.getLineCount()));
    }

    @Override
    protected boolean scrollbarVisible() {
        return (double) this.textField.getLineCount() > this.getDisplayableLineCount()
                && this.getMaxScrollAmount() > 0;
    }

    @Override
    protected double scrollRate() {
        return this.lineHeight / 2.0;
    }

    private void renderHighlight(GuiGraphics guiGraphics, int minX, int minY, int maxX, int maxY) {
        guiGraphics.fill(RenderType.guiTextHighlight(), minX, minY, maxX, maxY, -16776961);
    }

    private void renderCursor(GuiGraphics guiGraphics, int x, int y) {
        guiGraphics.fill(x, y - 1, x + 1, y + 1 + this.font.lineHeight, CURSOR_INSERT_COLOR);
    }

    private int cursorXForLine(String fullText, ScaledTextField.StringView line, int cursor, int baseX, int initialColor) {
        int boundedCursor = Mth.clamp(cursor, line.beginIndex(), line.endIndex());
        String beforeCursor = fullText.substring(line.beginIndex(), boundedCursor);
        return unpackEndX(drawFormattedString(null, beforeCursor, baseX, 0, initialColor));
    }

    private void scrollToCursor() {
        if (this.lineHeight <= 0.0) return;
        if (this.textField.getLineCount() <= 0) {
            this.setScrollAmount(0.0);
            return;
        }
        double scroll = this.scrollAmount();
        ScaledTextField.StringView line = this.textField.getLineView((int) (scroll / this.lineHeight));
        int cursorLine = this.textField.getLineAtCursor();
        if (cursorLine < 0) {
            this.setScrollAmount(0.0);
            return;
        }
        if (this.textField.cursor() <= line.beginIndex()) {
            scroll = (double) cursorLine * this.lineHeight;
        } else {
            ScaledTextField.StringView lastVisible = this.textField.getLineView((int) ((scroll + (double) this.height) / this.lineHeight) - 1);
            if (this.textField.cursor() > lastVisible.endIndex()) {
                scroll = (double) cursorLine * this.lineHeight - this.height + this.lineHeight + this.totalInnerPadding();
            }
        }

        this.setScrollAmount(scroll);
    }

    private double getDisplayableLineCount() {
        return this.lineHeight <= 0.0 ? 0.0 : (double) (this.height - this.totalInnerPadding()) / this.lineHeight;
    }

    private long drawFormattedString(GuiGraphics guiGraphics, String text, int x, int y, int initialColor) {
        // ampersand color tokens are rendered here instead of being stored as Minecraft styles
        if (!this.allowColorFormatting) {
            return packRenderResult(drawTextWithEmojis(guiGraphics, text, x, y, initialColor), initialColor);
        }
        int drawX = x;
        int color = initialColor;
        boolean bold = false;
        boolean italic = false;
        boolean encrypted = false;
        boolean highlight = false;
        StringBuilder segment = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (QuestTextFormatting.isEscapedSlash(text, i)) {
                segment.append('/');
                i++;
                continue;
            }
            if (startsWithColorToken(text, i)) {
                if (!segment.isEmpty()) {
                    if (guiGraphics != null) {
                        drawX = drawStyledSegment(guiGraphics, segment.toString(), drawX, y, color, bold, italic, encrypted, highlight);
                    } else {
                        drawX += this.font.width(segment.toString());
                    }
                    segment.setLength(0);
                }
                char code = Character.toLowerCase(text.charAt(i + 1));
                if (code == 'l') {
                    bold = !bold;
                } else if (code == 'i') {
                    italic = !italic;
                } else if (code == 'e') {
                    encrypted = !encrypted;
                } else if (code == 'h') {
                    highlight = !highlight;
                } else if (code == 'x') {
                    color = this.textColor & 0xFFFFFF;
                    bold = false;
                    italic = false;
                    encrypted = false;
                    highlight = false;
                } else {
                    color = GuiTextColors.token(code, this.textColor);
                }
                i += 1;
                continue;
            }
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
            if (emojiEnd >= 0) {
                if (!segment.isEmpty()) {
                    if (guiGraphics != null) {
                        drawX = drawStyledSegment(guiGraphics, segment.toString(), drawX, y, color, bold, italic, encrypted, highlight);
                    } else {
                        drawX += this.font.width(segment.toString());
                    }
                    segment.setLength(0);
                }
                drawX = drawEmoji(guiGraphics, text.substring(i + 1, emojiEnd), drawX, y);
                i = emojiEnd;
                continue;
            }
            segment.append(text.charAt(i));
        }
        if (!segment.isEmpty()) {
            if (guiGraphics != null) {
                drawX = drawStyledSegment(guiGraphics, segment.toString(), drawX, y, color, bold, italic, encrypted, highlight);
            } else {
                drawX += this.font.width(segment.toString());
            }
        }
        return packRenderResult(drawX, color);
    }

    private int drawTextWithEmojis(GuiGraphics guiGraphics, String text, int x, int y, int color) {
        int drawX = x;
        int segmentStart = 0;
        for (int i = 0; i < text.length(); i++) {
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, i);
            if (emojiEnd < 0) continue;
            if (i > segmentStart) {
                String segment = text.substring(segmentStart, i);
                drawX = guiGraphics != null ? guiGraphics.drawString(this.font, segment, drawX, y, color, false) : drawX + this.font.width(segment);
            }
            drawX = drawEmoji(guiGraphics, text.substring(i + 1, emojiEnd), drawX, y);
            i = emojiEnd;
            segmentStart = i + 1;
        }
        if (segmentStart < text.length()) {
            String segment = text.substring(segmentStart);
            drawX = guiGraphics != null ? guiGraphics.drawString(this.font, segment, drawX, y, color, false) : drawX + this.font.width(segment);
        }
        return drawX;
    }

    private int drawEmoji(GuiGraphics guiGraphics, String name, int x, int y) {
        int size = QuestEditorEmojis.glyphSize();
        QuestEditorEmojis.render(guiGraphics, name, x, y, size);
        return x + size;
    }

    private int drawStyledSegment(GuiGraphics guiGraphics, String text, int x, int y, int color,
                                  boolean bold, boolean italic, boolean encrypted, boolean highlight) {
        if (!highlight || text == null || text.isEmpty()) {
            return guiGraphics.drawString(
                    this.font,
                    Component.literal(text).withStyle(Style.EMPTY.withColor(color).withBold(bold).withItalic(italic).withObfuscated(encrypted)),
                    x,
                    y,
                    color,
                    false
            );
        }
        int drawX = x;
        int length = Math.max(1, text.length());
        float phase = (Util.getMillis() % 1800L) / 1800.0f;
        for (int i = 0; i < text.length(); i++) {
            String ch = String.valueOf(text.charAt(i));
            float position = i / (float) length;
            float distance = Math.abs(position - phase);
            distance = Math.min(distance, 1.0f - distance);
            float shine = Mth.clamp(1.0f - distance / 0.22f, 0.0f, 1.0f);
            int shineColor = lightenColor(color, 44 + Math.round(110.0f * shine));
            drawX = guiGraphics.drawString(
                    this.font,
                    Component.literal(ch).withStyle(Style.EMPTY.withColor(shineColor).withBold(bold).withItalic(italic).withObfuscated(encrypted)),
                    drawX,
                    y,
                    shineColor,
                    false
            );
        }
        return drawX;
    }

    private int lightenColor(int color, int amount) {
        int r = Math.min(255, ((color >>> 16) & 0xFF) + amount);
        int g = Math.min(255, ((color >>> 8) & 0xFF) + amount);
        int b = Math.min(255, (color & 0xFF) + amount);
        return (r << 16) | (g << 8) | b;
    }

    private boolean startsWithColorToken(String text, int index) {
        return index + 1 < text.length()
                && text.charAt(index) == '/'
                && isColorTokenCode(text.charAt(index + 1));
    }

    private boolean isColorTokenCode(char code) {
        return switch (Character.toLowerCase(code)) {
            case 'w', 'r', 'g', 'b', 'y', 'o', 'a', 'p', 'x', 'l', 'i', 'e', 'h' -> true;
            default -> false;
        };
    }

    private long packRenderResult(int endX, int finalColor) {
        return (((long) endX) << 32) | (finalColor & 0xFFFFFFFFL);
    }

    private int unpackEndX(long packed) {
        return (int) (packed >> 32);
    }

    private int unpackFinalColor(long packed) {
        return (int) packed;
    }

    private void seekCursorScreen(double mouseX, double mouseY) {
        // Convert screen coordinates back into the scaled text field's coordinate space.
        double safeScale = this.textScale <= 0f ? 1.0 : this.textScale;
        double d0 = (mouseX - (double) this.getX() - (double) this.innerPadding() - this.leftContentInset) / safeScale;
        double d1 = (mouseY - textContentY() + this.scrollAmount()) / safeScale;
        this.textField.seekCursorToPoint(d0, d1);
    }

    private double textContentY() {
        if (!singleLine) return this.getY() + this.innerPadding();
        return this.getY() + Math.max(1.0, (this.height - this.lineHeight) / 2.0);
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (focused) {
            this.focusedTime = Util.getMillis();
        } else {
            cancelPendingFormat();
        }
    }
}

// Backing model for editing, wrapping, selection, and undo history.
final class ScaledTextField {
    private final Font font;
    private final List<StringView> displayLines = new ArrayList<>();
    private int width;
    private final boolean colorTokenAwareDeletion;
    private String value = "";
    private int cursor;
    private int selectCursor;
    private boolean selecting;
    private int characterLimit = Integer.MAX_VALUE;
    private Consumer<String> valueListener = ignored -> {
    };
    private Runnable cursorListener = () -> {
    };
    private final Deque<HistoryState> undoHistory = new ArrayDeque<>();
    private final Deque<HistoryState> redoHistory = new ArrayDeque<>();
    private boolean restoringHistory = false;

    ScaledTextField(Font font, int width, boolean colorTokenAwareDeletion) {
        this.font = font;
        this.width = width;
        this.colorTokenAwareDeletion = colorTokenAwareDeletion;
        this.setValue("");
    }

    public void setWidth(int width) {
        int next = Math.max(1, width);
        if (this.width == next) return;
        this.width = next;
        this.reflowDisplayLines();
        this.cursorListener.run();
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
        this.valueListener = valueListener == null ? ignored -> {
        } : valueListener;
    }

    public void setCursorListener(Runnable cursorListener) {
        this.cursorListener = cursorListener == null ? () -> {
        } : cursorListener;
    }

    public void setValue(String fullText) {
        String next = fullText == null ? "" : fullText;
        this.value = this.truncateFullText(next);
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
            pushUndoState();
            String filtered = this.truncateInsertionText(StringUtil.filterText(text, true));
            StringView selected = this.getSelected();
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
        restoreFromHistory(this.undoHistory, this.redoHistory);
    }

    public void redo() {
        restoreFromHistory(this.redoHistory, this.undoHistory);
    }

    public void clearHistory() {
        this.undoHistory.clear();
        this.redoHistory.clear();
    }

    public void setSelecting(boolean selecting) {
        this.selecting = selecting;
    }

    public StringView getSelected() {
        int len = this.value.length();
        int start = Mth.clamp(Math.min(this.selectCursor, this.cursor), 0, len);
        int end = Mth.clamp(Math.max(this.selectCursor, this.cursor), start, len);
        return new StringView(start, end);
    }

    public int getLineCount() {
        return this.displayLines.size();
    }

    public int getLineAtCursor() {
        for (int i = 0; i < this.displayLines.size(); i++) {
            StringView line = this.displayLines.get(i);
            if (this.cursor >= line.beginIndex && this.cursor <= line.endIndex) {
                return i;
            }
        }
        return -1;
    }

    public StringView getLineView(int lineNumber) {
        if (this.displayLines.isEmpty()) return StringView.EMPTY;
        return this.displayLines.get(Mth.clamp(lineNumber, 0, this.displayLines.size() - 1));
    }

    public void seekCursor(Whence whence, int position) {
        int previous = this.cursor;
        switch (whence) {
            case ABSOLUTE -> this.cursor = position;
            case RELATIVE -> this.cursor += position;
            case END -> this.cursor = this.value.length() + position;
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
            StringView line = this.getCursorLineView(offset);
            int length = this.indexAtVisualWidth(this.value.substring(line.beginIndex, line.endIndex), width);
            this.seekCursor(Whence.ABSOLUTE, line.beginIndex + length);
        }
    }

    public void seekCursorToPoint(double x, double y) {
        if (this.displayLines.isEmpty()) {
            this.seekCursor(Whence.ABSOLUTE, 0);
            return;
        }
        int xi = Mth.floor(x);
        int yi = Mth.floor(y / 9.0);
        StringView line = this.displayLines.get(Mth.clamp(yi, 0, this.displayLines.size() - 1));
        int length = this.indexAtVisualWidth(this.value.substring(line.beginIndex, line.endIndex), xi);
        this.seekCursor(Whence.ABSOLUTE, line.beginIndex + length);
    }

    public boolean keyPressed(int keyCode) {
        this.selecting = Screen.hasShiftDown();
        if (Screen.isSelectAll(keyCode)) {
            this.cursor = this.value.length();
            this.selectCursor = 0;
            return true;
        } else if (Screen.hasControlDown() && keyCode == GLFW.GLFW_KEY_Z) {
            this.undo();
            return true;
        } else if (Screen.hasControlDown() && keyCode == GLFW.GLFW_KEY_Y) {
            this.redo();
            return true;
        } else if (Screen.isCopy(keyCode)) {
            Minecraft.getInstance().keyboardHandler.setClipboard(this.getSelectedText());
            return true;
        } else if (Screen.isPaste(keyCode)) {
            this.insertText(Minecraft.getInstance().keyboardHandler.getClipboard());
            return true;
        } else if (Screen.isCut(keyCode)) {
            Minecraft.getInstance().keyboardHandler.setClipboard(this.getSelectedText());
            this.insertText("");
            return true;
        } else {
            switch (keyCode) {
                case 257, 335 -> {
                    this.insertText("\n");
                    return true;
                }
                case 259 -> {
                    if (Screen.hasControlDown()) {
                        StringView word = this.getPreviousWord();
                        this.deleteText(word.beginIndex - this.cursor);
                    } else {
                        this.deleteText(-1);
                    }
                    return true;
                }
                case 261 -> {
                    if (Screen.hasControlDown()) {
                        StringView word = this.getNextWord();
                        this.deleteText(word.beginIndex - this.cursor);
                    } else {
                        this.deleteText(1);
                    }
                    return true;
                }
                case 262 -> {
                    if (Screen.hasControlDown()) {
                        StringView word = this.getNextWord();
                        this.seekCursor(Whence.ABSOLUTE, word.beginIndex);
                    } else {
                        this.seekCursor(Whence.RELATIVE, 1);
                    }
                    return true;
                }
                case 263 -> {
                    if (Screen.hasControlDown()) {
                        StringView word = this.getPreviousWord();
                        this.seekCursor(Whence.ABSOLUTE, word.beginIndex);
                    } else {
                        this.seekCursor(Whence.RELATIVE, -1);
                    }
                    return true;
                }
                case 264 -> {
                    if (!Screen.hasControlDown()) {
                        this.seekCursorLine(1);
                    }
                    return true;
                }
                case 265 -> {
                    if (!Screen.hasControlDown()) {
                        this.seekCursorLine(-1);
                    }
                    return true;
                }
                case 266 -> {
                    this.seekCursor(Whence.ABSOLUTE, 0);
                    return true;
                }
                case 267 -> {
                    this.seekCursor(Whence.END, 0);
                    return true;
                }
                case 268 -> {
                    if (Screen.hasControlDown()) {
                        this.seekCursor(Whence.ABSOLUTE, 0);
                    } else {
                        this.seekCursor(Whence.ABSOLUTE, this.getCursorLineView().beginIndex);
                    }
                    return true;
                }
                case 269 -> {
                    if (Screen.hasControlDown()) {
                        this.seekCursor(Whence.END, 0);
                    } else {
                        this.seekCursor(Whence.ABSOLUTE, this.getCursorLineView().endIndex);
                    }
                    return true;
                }
                default -> {
                    return false;
                }
            }
        }
    }

    public Iterable<StringView> iterateLines() {
        return this.displayLines;
    }

    public boolean hasSelection() {
        return this.selectCursor != this.cursor;
    }

    private String getSelectedText() {
        StringView selected = this.getSelected();
        return this.value.substring(selected.beginIndex, selected.endIndex);
    }

    private StringView getCursorLineView() {
        return this.getCursorLineView(0);
    }

    private StringView getCursorLineView(int offset) {
        if (this.displayLines.isEmpty()) {
            return StringView.EMPTY;
        }
        int line = this.getLineAtCursor();
        if (line < 0) {
            throw new IllegalStateException("Cursor is not within text (cursor = " + this.cursor + ", length = " + this.value.length() + ")");
        }
        return this.displayLines.get(Mth.clamp(line + offset, 0, this.displayLines.size() - 1));
    }

    private StringView getPreviousWord() {
        if (this.value.isEmpty()) {
            return StringView.EMPTY;
        }
        int i = Mth.clamp(this.cursor, 0, this.value.length() - 1);
        while (i > 0 && Character.isWhitespace(this.value.charAt(i - 1))) {
            i--;
        }
        while (i > 0 && !Character.isWhitespace(this.value.charAt(i - 1))) {
            i--;
        }
        return new StringView(i, this.getWordEndPosition(i));
    }

    private StringView getNextWord() {
        if (this.value.isEmpty()) {
            return StringView.EMPTY;
        }
        int i = Mth.clamp(this.cursor, 0, this.value.length() - 1);
        while (i < this.value.length() && !Character.isWhitespace(this.value.charAt(i))) {
            i++;
        }
        while (i < this.value.length() && Character.isWhitespace(this.value.charAt(i))) {
            i++;
        }
        return new StringView(i, this.getWordEndPosition(i));
    }

    private int getWordEndPosition(int cursor) {
        int i = cursor;
        while (i < this.value.length() && !Character.isWhitespace(this.value.charAt(i))) {
            i++;
        }
        return i;
    }

    private int findColorTokenStartBeforeCursor() {
        if (this.cursor < 2 || this.cursor > this.value.length()) return -1;
        int start = this.cursor - 2;
        return isColorTokenAt(start) && this.cursor == start + 2 ? start : -1;
    }

    private int findColorTokenEndAtCursor() {
        if (this.cursor < 0 || this.cursor + 2 > this.value.length()) return -1;
        return isColorTokenAt(this.cursor) ? this.cursor + 2 : -1;
    }

    private boolean isColorTokenAt(int index) {
        if (index < 0 || index + 1 >= this.value.length()) return false;
        if (this.value.charAt(index) != '/') return false;
        char code = Character.toLowerCase(this.value.charAt(index + 1));
        return code == 'w' || code == 'r' || code == 'g' || code == 'b'
                || code == 'y' || code == 'o' || code == 'a' || code == 'p' || code == 'x'
                || code == 'l' || code == 'i' || code == 'e' || code == 'h';
    }

    private void onValueChange() {
        this.reflowDisplayLines();
        this.valueListener.accept(this.value);
        this.cursorListener.run();
    }

    private void pushUndoState() {
        if (this.restoringHistory) return;
        HistoryState current = snapshot();
        if (!this.undoHistory.isEmpty() && this.undoHistory.peekLast().sameAs(current)) return;
        this.undoHistory.addLast(current);
        while (this.undoHistory.size() > 100) {
            this.undoHistory.removeFirst();
        }
        this.redoHistory.clear();
    }

    private void restoreFromHistory(Deque<HistoryState> source, Deque<HistoryState> target) {
        if (source.isEmpty()) return;
        HistoryState current = snapshot();
        target.addLast(current);
        HistoryState next = source.removeLast();
        this.restoringHistory = true;
        this.value = next.value;
        this.cursor = Mth.clamp(next.cursor, 0, this.value.length());
        this.selectCursor = Mth.clamp(next.selectCursor, 0, this.value.length());
        this.restoringHistory = false;
        this.onValueChange();
    }

    private HistoryState snapshot() {
        return new HistoryState(this.value, this.cursor, this.selectCursor);
    }

    private void reflowDisplayLines() {
        // wrapped views retain source offsets so cursor movement still uses the full string
        this.displayLines.clear();
        if (this.value.isEmpty()) {
            this.displayLines.add(StringView.EMPTY);
        } else {
            int safeWidth = Math.max(1, this.width);
            int lineStart = 0;
            int lineWidth = 0;
            int lastSpace = -1;
            for (int index = 0; index < this.value.length();) {
                char current = this.value.charAt(index);
                if (current == '\n') {
                    this.displayLines.add(new StringView(lineStart, index));
                    index++;
                    lineStart = index;
                    lineWidth = 0;
                    lastSpace = -1;
                    continue;
                }
                if (this.colorTokenAwareDeletion && isColorTokenAt(index)) {
                    index += 2;
                    continue;
                }
                int emojiEnd = QuestEditorEmojis.tokenEnd(this.value, index);
                int nextIndex = emojiEnd >= 0 ? emojiEnd + 1 : index + Character.charCount(this.value.codePointAt(index));
                int glyphWidth = emojiEnd >= 0 ? QuestEditorEmojis.glyphSize() : this.font.width(this.value.substring(index, nextIndex));
                if (lineWidth + glyphWidth > safeWidth && index > lineStart) {
                    if (lastSpace >= lineStart) {
                        this.displayLines.add(new StringView(lineStart, lastSpace));
                        index = lastSpace + 1;
                    } else {
                        this.displayLines.add(new StringView(lineStart, index));
                    }
                    lineStart = index;
                    lineWidth = 0;
                    lastSpace = -1;
                    continue;
                }
                lineWidth += glyphWidth;
                if (Character.isWhitespace(current)) lastSpace = index;
                index = nextIndex;
            }
            if (lineStart < this.value.length()) this.displayLines.add(new StringView(lineStart, this.value.length()));
            if (this.value.charAt(this.value.length() - 1) == '\n') {
                this.displayLines.add(new StringView(this.value.length(), this.value.length()));
            }
            if (this.displayLines.isEmpty()) {
                this.displayLines.add(new StringView(0, this.value.length()));
            }
        }
    }

    public void wrapSelection(String prefix, String suffix) {
        String safePrefix = prefix == null ? "" : prefix;
        String safeSuffix = suffix == null ? "" : suffix;
        StringView selected = this.getSelected();
        String selectedText = this.value.substring(selected.beginIndex, selected.endIndex);
        if (selectedText.isEmpty()) {
            this.insertText(safePrefix);
            return;
        }
        if ("/x".equalsIgnoreCase(safePrefix)) {
            this.insertText(QuestTextFormatting.removeFormatting(selectedText));
            return;
        }
        this.insertText(safePrefix + selectedText + safeSuffix);
        this.seekCursor(Whence.RELATIVE, -safeSuffix.length());
    }

    int visualWidth(String text) {
        int width = 0;
        for (int index = 0; index < text.length();) {
            if (this.colorTokenAwareDeletion && isColorTokenAt(text, index)) {
                index += 2;
                continue;
            }
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, index);
            if (emojiEnd >= 0) {
                width += QuestEditorEmojis.glyphSize();
                index = emojiEnd + 1;
                continue;
            }
            int nextIndex = index + Character.charCount(text.codePointAt(index));
            width += this.font.width(text.substring(index, nextIndex));
            index = nextIndex;
        }
        return width;
    }

    private int indexAtVisualWidth(String text, int targetWidth) {
        int width = 0;
        for (int index = 0; index < text.length();) {
            if (this.colorTokenAwareDeletion && isColorTokenAt(text, index)) {
                index += 2;
                continue;
            }
            int emojiEnd = QuestEditorEmojis.tokenEnd(text, index);
            int nextIndex = emojiEnd >= 0 ? emojiEnd + 1 : index + Character.charCount(text.codePointAt(index));
            int glyphWidth = emojiEnd >= 0 ? QuestEditorEmojis.glyphSize() : this.font.width(text.substring(index, nextIndex));
            if (width + glyphWidth > targetWidth) {
                return emojiEnd >= 0 && targetWidth - width >= glyphWidth / 2 ? nextIndex : index;
            }
            width += glyphWidth;
            index = nextIndex;
        }
        return text.length();
    }

    private int normalizeEmojiCursor(int position, boolean forward) {
        for (int index = 0; index < this.value.length();) {
            int emojiEnd = QuestEditorEmojis.tokenEnd(this.value, index);
            if (emojiEnd >= 0) {
                if (position > index && position <= emojiEnd) return forward ? emojiEnd + 1 : index;
                index = emojiEnd + 1;
            } else {
                index += Character.charCount(this.value.codePointAt(index));
            }
        }
        return position;
    }

    private int normalizeColorTokenCursor(int position, boolean forward) {
        if (!this.colorTokenAwareDeletion) return position;
        for (int index = 0; index + 1 < this.value.length(); index++) {
            if (isColorTokenAt(index) && position == index + 1) {
                return forward ? index + 2 : index;
            }
        }
        return position;
    }

    private boolean isColorTokenAt(String text, int index) {
        if (index < 0 || index + 1 >= text.length() || text.charAt(index) != '/') return false;
        char code = Character.toLowerCase(text.charAt(index + 1));
        return code == 'w' || code == 'r' || code == 'g' || code == 'b'
                || code == 'y' || code == 'o' || code == 'a' || code == 'p' || code == 'x'
                || code == 'l' || code == 'i' || code == 'e' || code == 'h';
    }

    private String truncateFullText(String fullText) {
        return this.hasCharacterLimit() ? StringUtil.truncateStringIfNecessary(fullText, this.characterLimit, false) : fullText;
    }

    private String truncateInsertionText(String text) {
        if (this.hasCharacterLimit()) {
            var selection = this.getSelected();
            int allowed = this.characterLimit - this.value.length() + selection.endIndex - selection.beginIndex;
            return StringUtil.truncateStringIfNecessary(text, allowed, false);
        }
        return text;
    }

    static record StringView(int beginIndex, int endIndex) {
        static final StringView EMPTY = new StringView(0, 0);
    }

    private static record HistoryState(String value, int cursor, int selectCursor) {
        boolean sameAs(HistoryState other) {
            return other != null
                    && Objects.equals(this.value, other.value)
                    && this.cursor == other.cursor
                    && this.selectCursor == other.selectCursor;
        }
    }
}
