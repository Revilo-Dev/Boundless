package net.revilodev.boundless.client.editor;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.events.AbstractContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ScaledMultiLineEditBoxTest {
    private final Font font = new Font(null) {
        @Override
        public int width(String text) {
            return text.codePointCount(0, text.length()) * 6;
        }
    };

    @Test
    void focusedDescriptionCapturesTyping() {
        ScaledMultiLineEditBox box = box();
        AbstractContainerEventHandler screen = container(box);
        screen.setFocused(box);

        assertTrue(box.capturesInput());
        assertTrue(screen.charTyped(new CharacterEvent('a')));
        assertEquals("a", box.getValue());

        box.visible = false;
        assertFalse(box.capturesInput());
        box.visible = true;
        box.active = false;
        assertFalse(box.capturesInput());
        box.active = true;
        screen.setFocused(null);
        assertFalse(box.capturesInput());
    }

    @Test
    void sdlKeysMoveDeleteAndInsertLines() {
        ScaledMultiLineEditBox box = box();
        box.setFocused(true);
        box.setValue("abc");

        assertTrue(box.keyPressed(key(InputConstants.KEY_BACKSPACE)));
        assertEquals("ab", box.getValue());
        assertTrue(box.keyPressed(key(InputConstants.KEY_HOME)));
        assertTrue(box.keyPressed(key(InputConstants.KEY_DELETE)));
        assertEquals("b", box.getValue());
        assertTrue(box.keyPressed(key(InputConstants.KEY_RIGHT)));
        assertEquals(1, box.getCursorPosition());
        assertTrue(box.keyPressed(key(InputConstants.KEY_RETURN)));
        assertEquals("b\n", box.getValue());
        assertTrue(box.keyPressed(key(InputConstants.KEY_UP)));
        assertEquals(0, box.getCursorPosition());
        assertTrue(box.keyPressed(key(InputConstants.KEY_DOWN)));
        assertEquals(2, box.getCursorPosition());
    }

    @Test
    void compactNameKeepsPastedTextOnOneLineAndAcceptsReplacementAtTheLimit() {
        ScaledMultiLineEditBox box = box();
        box.setSingleLine(true);
        box.setCharacterLimit(11);
        box.setFocused(true);

        box.insertText("First\r\nDraft");
        assertTrue(box.keyPressed(key(InputConstants.KEY_RETURN)));
        assertEquals("First Draft", box.getValue());

        assertTrue(box.keyPressed(new KeyEvent(InputConstants.KEY_A, 'a', InputConstants.MOD_CONTROL)));
        box.insertText("Second\nRow");
        assertEquals("Second Row", box.getValue());
    }

    @Test
    void colorToolbarPreservesEditingAndDeletesWholeTokens() {
        ScaledMultiLineEditBox box = box();
        AbstractContainerEventHandler screen = container(box);
        screen.setFocused(box);
        box.setValue("abc");
        assertTrue(box.keyPressed(key(InputConstants.KEY_HOME)));
        assertTrue(box.keyPressed(new KeyEvent(InputConstants.KEY_END, 0, InputConstants.MOD_SHIFT)));
        QuestEditorControls.TextInsertButton color = new QuestEditorControls.TextInsertButton(
                0, 0, 9, "", "/r", 0, 1.0F, code -> box.wrapSelection(code, "/x"));

        color.onPress(key(InputConstants.KEY_RETURN));

        assertFalse(color.shouldTakeFocusAfterInteraction());
        assertTrue(box.capturesInput());
        assertEquals("/rabc/x", box.getValue());
        assertTrue(screen.charTyped(new CharacterEvent('d')));
        assertEquals("/rabcd/x", box.getValue());
        box.setCursorPosition(box.getValue().length());
        assertTrue(box.keyPressed(key(InputConstants.KEY_BACKSPACE)));
        assertEquals("/rabcd", box.getValue());
        box.setCursorPosition(0);
        assertTrue(box.keyPressed(key(InputConstants.KEY_DELETE)));
        assertEquals("abcd", box.getValue());
    }

    private ScaledMultiLineEditBox box() {
        return new ScaledMultiLineEditBox(font, 0, 0, 200, 30, Component.empty(), Component.empty(), 0.5F, true);
    }

    private static AbstractContainerEventHandler container(ScaledMultiLineEditBox box) {
        return new AbstractContainerEventHandler() {
            @Override
            public List<? extends GuiEventListener> children() {
                return List.of(box);
            }
        };
    }

    private static KeyEvent key(int code) {
        return new KeyEvent(code, 0, 0);
    }
}
