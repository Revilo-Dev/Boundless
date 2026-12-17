package net.revilodev.boundless.client.editor;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Whence;
import net.minecraft.network.chat.Component;
import net.revilodev.boundless.client.editor.QuestEditorModels.DropdownMenuTarget;
import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CompactEditorChecks {
    private final Font font = new Font(null, false) {
        @Override
        public int width(String text) {
            return 6 * text.length();
        }
    };

    @Test
    void replacingASelectionAtTheCharacterLimitKeepsTheNewText() {
        ScaledTextField field = new ScaledTextField(font, 200, false);
        field.setCharacterLimit(5);
        field.setValue("First");
        field.setSelecting(true);
        field.seekCursor(Whence.ABSOLUTE, 0);
        field.insertText("Other");
        assertEquals("Other", field.value());
    }

    @Test
    void compactNameTurnsAWindowsLineBreakIntoOneSpace() {
        var box = new ScaledMultiLineEditBox(font, 0, 0, 100, 16, Component.empty(), Component.empty(), 0.5f, false);
        box.setSingleLine(true);
        box.insertText("First\r\nDraft");
        assertEquals("First Draft", box.getValue());
    }

    @Test
    void typedFormattingDoesNotChangeTheValueUntilEnter() {
        var box = new ScaledMultiLineEditBox(font, 0, 0, 100, 16, Component.empty(), Component.empty(), 0.5f, true);
        box.setSingleLine(true);
        box.setValue("Name");
        box.setFocused(true);
        box.charTyped('/', 0);
        box.charTyped('e', 0);
        assertEquals("Name", box.getValue());
        assertTrue(box.keyPressed(GLFW.GLFW_KEY_ENTER, 0, 0));
        assertEquals("Name/e", box.getValue());
    }

    @Test
    void resetStripsSelectedFormattingAndPreservesEscapedSlashes() {
        ScaledTextField field = new ScaledTextField(font, 200, true);
        field.setValue("/aFirst /e//x/x");
        field.setSelecting(true);
        field.seekCursor(Whence.ABSOLUTE, 0);
        field.wrapSelection("/x", "/x");
        assertEquals("First //x", field.value());
        field.wrapSelection("/x", "/x");
        assertEquals("First //x/x", field.value());
    }

    @Test
    void settingsDropdownCanDragToAndSelectItsLastChoice() {
        QuestEditorPopupMenus menus = new QuestEditorPopupMenus();
        var anchor = Button.builder(Component.empty(), button -> {}).bounds(20, 20, 100, 20).build();
        List<String> options = List.of("0.5", "0.6", "0.7", "0.8", "0.9", "1.0");
        AtomicReference<String> choice = new AtomicReference<>();
        menus.openDropdownMenu(DropdownMenuTarget.CONFIG_SETTING, anchor, 0, 166, target -> options);

        assertTrue(menus.clickDropdownMenu(118, 42, target -> options, (target, value) -> choice.set(value)));
        assertTrue(menus.dragDropdownScrollbar(111, target -> options));
        assertTrue(menus.releaseDropdownScrollbar());
        assertTrue(menus.clickDropdownMenu(30, 100, target -> options, (target, value) -> choice.set(value)));
        assertEquals("1.0", choice.get());
    }
}
