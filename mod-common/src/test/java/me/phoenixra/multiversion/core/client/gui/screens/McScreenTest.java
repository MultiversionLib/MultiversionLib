package me.phoenixra.multiversion.core.client.gui.screens;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.junit.jupiter.api.Test;
//? if >=1.21.9 {
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
//?}

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McScreenTest {
    @Test
    void mouseEvents() {
        TestScreen screen = TestScreen.create();
        //? if >=1.21.9 {
        screen.mouseClicked(new MouseButtonEvent(1, 2, new MouseButtonInfo(0, 4)), false);
        screen.mouseReleased(new MouseButtonEvent(1, 2, new MouseButtonInfo(0, 4)));
        screen.mouseDragged(new MouseButtonEvent(1, 2, new MouseButtonInfo(0, 4)), 3, 4);
        //?} else {
        /*screen.mouseClicked(1, 2, 0);
        screen.mouseReleased(1, 2, 0);
        screen.mouseDragged(1, 2, 0, 3, 4);
        *///?}
        assertEquals(List.of("clicked 1.0 2.0 0 4", "mouseReleased 1.0 2.0 0 4", "dragged 1.0 2.0 0 4 3.0 4.0"),
                screen.calls);
    }

    @Test
    void doubleClick() {
        TestScreen screen = TestScreen.create();
        //? if >=1.21.9 {
        screen.mouseClicked(new MouseButtonEvent(1, 2, new MouseButtonInfo(0, 0)), true);
        assertTrue(screen.doubleClick);
        screen.mouseClicked(new MouseButtonEvent(1, 2, new MouseButtonInfo(0, 0)), false);
        assertFalse(screen.doubleClick);
        //?} else {
        /*screen.mouseClicked(1, 2, 0);
        screen.mouseClicked(1, 2, 0);
        assertTrue(screen.doubleClick, "the same button again at once");
        screen.mouseClicked(1, 2, 1);
        assertFalse(screen.doubleClick, "another button");
        *///?}
    }

    @Test
    void keyEvents() {
        TestScreen screen = TestScreen.create();
        //? if >=26.4 {
        /*screen.keyPressed(new KeyEvent(41, 27, 3, false));
        screen.keyReleased(new KeyEvent(41, 27, 3, false));
        assertEquals(List.of("pressed 41 27 3", "keyReleased 41 27 3"), screen.calls);
        *///?} elif >=26.3 {
        screen.keyPressed(new KeyEvent(41, 27, 3));
        screen.keyReleased(new KeyEvent(41, 27, 3));
        assertEquals(List.of("pressed 41 27 3", "keyReleased 41 27 3"), screen.calls);
        //?} elif >=1.21.9 {
        /*screen.keyPressed(new KeyEvent(256, 9, 1));
        screen.keyReleased(new KeyEvent(256, 9, 1));
        assertEquals(List.of("pressed 256 256 1", "keyReleased 256 256 1"), screen.calls);
        *///?} else {
        /*screen.keyPressed(256, 9, 1);
        screen.keyReleased(256, 9, 1);
        assertEquals(List.of("pressed 256 256 1", "keyReleased 256 256 1"), screen.calls);
        *///?}
    }

    @Test
    void characterAboveFfffArrivesWhole() {
        TestScreen screen = TestScreen.create();
        //? if >=26.1 {
        screen.charTyped(new CharacterEvent(0x1F600));
        screen.charTyped(new CharacterEvent('a'));
        //?} elif >=1.21.9 {
        /*screen.charTyped(new CharacterEvent(0x1F600, 0));
        screen.charTyped(new CharacterEvent('a', 0));
        *///?} else {
        /*for (char half : Character.toChars(0x1F600)) {
            screen.charTyped(half, 0);
        }
        screen.charTyped('a', 0);
        *///?}
        assertEquals(List.of("typed " + 0x1F600, "typed " + (int) 'a'), screen.calls);
    }

    @Test
    void scroll() {
        TestScreen screen = TestScreen.create();
        //? if >=1.20.2 {
        screen.mouseScrolled(1, 2, 3, 4);
        assertEquals(List.of("scrolled 1.0 2.0 3.0 4.0"), screen.calls);
        //?} else {
        /*screen.mouseScrolled(1, 2, 4);
        assertEquals(List.of("scrolled 1.0 2.0 0.0 4.0"), screen.calls);
        *///?}
    }

    @Test
    void backgroundOnceBeforeContents() {
        TestScreen screen = TestScreen.create();
        // What the game calls each frame
        //? if >=26.4 {
        /*GuiGraphicsExtractor graphics = allocate(TestExtractor.class);
        screen.extractBackground(graphics);
        screen.extractRenderState(graphics);
        *///?} elif >=26.1 {
        screen.extractBackground(null, 0, 0, 0);
        screen.extractRenderState(null, 0, 0, 0);
        //?} elif >=1.21.6 {
        /*screen.renderBackground(null, 0, 0, 0);
        screen.render(null, 0, 0, 0);
        *///?} else {
        /*screen.render(null, 0, 0, 0);
        *///?}
        assertEquals(List.of("background", "contents"), screen.calls);
    }

    static class TestScreen extends McScreen {
        List<String> calls;
        boolean doubleClick;

        TestScreen() {
            super(null);
        }

        // Screen's constructor needs a running client from 1.21.11, so the tests make the screen without one
        static TestScreen create() {
            TestScreen screen = allocate(TestScreen.class);
            screen.calls = new ArrayList<>();
            return screen;
        }

        @Override
        protected void mcRenderBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            calls.add("background");
        }

        @Override
        protected void mcRenderContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            calls.add("contents");
            //? if >=1.20.2 && <1.21.6 {
            /*// As vanilla's render() does there
            renderBackground(graphics, mouseX, mouseY, partialTick);
            *///?}
        }

        @Override
        protected boolean mcMouseClicked(double mouseX, double mouseY, int button, int modifiers, boolean doubleClick) {
            calls.add("clicked " + mouseX + " " + mouseY + " " + button + " " + modifiers);
            this.doubleClick = doubleClick;
            return true;
        }

        @Override
        protected boolean mcMouseReleased(double mouseX, double mouseY, int button, int modifiers) {
            calls.add("mouseReleased " + mouseX + " " + mouseY + " " + button + " " + modifiers);
            return true;
        }

        @Override
        protected boolean mcMouseDragged(double mouseX, double mouseY, int button, int modifiers,
                                         double dragX, double dragY) {
            calls.add("dragged " + mouseX + " " + mouseY + " " + button + " " + modifiers + " " + dragX + " " + dragY);
            return true;
        }

        @Override
        protected boolean mcMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            calls.add("scrolled " + mouseX + " " + mouseY + " " + scrollX + " " + scrollY);
            return true;
        }

        @Override
        protected boolean mcKeyPressed(int key, int layoutKey, int modifiers) {
            calls.add("pressed " + key + " " + layoutKey + " " + modifiers);
            return true;
        }

        @Override
        protected boolean mcKeyReleased(int key, int layoutKey, int modifiers) {
            calls.add("keyReleased " + key + " " + layoutKey + " " + modifiers);
            return true;
        }

        @Override
        protected boolean mcCharTyped(int codePoint) {
            calls.add("typed " + codePoint);
            return true;
        }

        //? if <26.1 {
        /*@Override
        int currentModifiers() {
            return 4;
        }
        *///?}
    }

    //? if >=26.4 {
    /*// The extractor's constructor and partialTicks() need a running client; allocate() skips the constructor
    static class TestExtractor extends GuiGraphicsExtractor {
        TestExtractor() {
            super(null, null, 0, 0);
        }

        @Override
        public float partialTicks() {
            return 0;
        }
    }
    *///?}

    // An instance whose constructors never ran
    static <T> T allocate(Class<T> type) {
        try {
            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field field = unsafeClass.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return type.cast(unsafeClass.getMethod("allocateInstance", Class.class).invoke(field.get(null), type));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
