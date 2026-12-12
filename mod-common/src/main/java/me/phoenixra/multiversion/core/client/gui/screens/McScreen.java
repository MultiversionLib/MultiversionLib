package me.phoenixra.multiversion.core.client.gui.screens;

import me.phoenixra.multiversion.framework.Adapter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
//? if >=1.21.9 {
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
//?} else {
/*import net.minecraft.Util;
*///?}
//? if <26.1 {
/*import net.minecraft.client.Minecraft;
*///?}
//? if <26.3 {
/*import org.lwjgl.glfw.GLFW;
*///?}

/**
 * Cross-version adapter for {@link Screen}.
 */
@Adapter
public abstract class McScreen extends Screen {
    //? if >=1.20.2 && <1.21.6 {
    /*// Vanilla's render() draws the background itself there, which the adapter has drawn already
    private boolean contentsPass;
    *///?}
    //? if <1.21.9 {
    /*private long lastClickTime;
    private int lastClickButton;
    private char highSurrogate;
    *///?}

    protected McScreen(Component title) {
        super(title);
        //? if <1.21.11 {
        /*this.minecraft = Minecraft.getInstance();
        this.font = this.minecraft.font;
        *///?}
    }

    // ------- Hooks -------

    // From 26.4 vanilla reads the mouse and the partial tick from graphics, so these defaults ignore the parameters
    protected void mcRenderBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        //? if >=26.4 {
        /*super.extractBackground(graphics);
        *///?} elif >=26.1 {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        //?} elif >=1.20.2 {
        /*super.renderBackground(graphics, mouseX, mouseY, partialTick);
        *///?} else {
        /*super.renderBackground(graphics);
        *///?}
    }

    protected void mcRenderContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        //? if >=26.4 {
        /*super.extractRenderState(graphics);
        *///?} elif >=26.1 {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        //?} else {
        /*super.render(graphics, mouseX, mouseY, partialTick);
        *///?}
    }

    protected boolean mcMouseClicked(double mouseX, double mouseY, int button, int modifiers, boolean doubleClick) {
        //? if >=1.21.9 {
        return super.mouseClicked(mouseEvent(mouseX, mouseY, button, modifiers), doubleClick);
        //?} else {
        /*return super.mouseClicked(mouseX, mouseY, button);
        *///?}
    }

    protected boolean mcMouseReleased(double mouseX, double mouseY, int button, int modifiers) {
        //? if >=1.21.9 {
        return super.mouseReleased(mouseEvent(mouseX, mouseY, button, modifiers));
        //?} else {
        /*return super.mouseReleased(mouseX, mouseY, button);
        *///?}
    }

    protected boolean mcMouseDragged(double mouseX, double mouseY, int button, int modifiers,
                                     double dragX, double dragY) {
        //? if >=1.21.9 {
        return super.mouseDragged(mouseEvent(mouseX, mouseY, button, modifiers), dragX, dragY);
        //?} else {
        /*return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        *///?}
    }

    protected boolean mcMouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        //? if >=1.20.2 {
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        //?} else {
        /*return super.mouseScrolled(mouseX, mouseY, scrollY);
        *///?}
    }

    /**
     * {@code layoutKey} is the key that the keyboard layout gives, which shortcuts such as copy and paste read: 26.3's
     * {@code keycode}. Before 26.3 shortcuts read {@code key} itself, so it is {@code key} again.
     */
    protected boolean mcKeyPressed(int key, int layoutKey, int modifiers) {
        //? if >=1.21.9 {
        return super.keyPressed(keyEvent(key, layoutKey, modifiers));
        //?} else {
        /*return super.keyPressed(key, GLFW.glfwGetKeyScancode(key), modifiers);
        *///?}
    }

    /**
     * {@code layoutKey} as in {@link #mcKeyPressed(int, int, int)}.
     */
    protected boolean mcKeyReleased(int key, int layoutKey, int modifiers) {
        //? if >=1.21.9 {
        return super.keyReleased(keyEvent(key, layoutKey, modifiers));
        //?} else {
        /*return super.keyReleased(key, GLFW.glfwGetKeyScancode(key), modifiers);
        *///?}
    }

    protected boolean mcCharTyped(int codePoint) {
        //? if >=1.21.9 {
        return super.charTyped(characterEvent(codePoint));
        //?} else {
        /*boolean handled = false;
        int modifiers = currentModifiers();
        for (char half : Character.toChars(codePoint)) {
            handled |= super.charTyped(half, modifiers);
        }
        return handled;
        *///?}
    }

    // ------- Vanilla's methods, forwarded to the hooks -------

    //? if >=26.4 {
    /*@Override
    public final void extractBackground(GuiGraphicsExtractor graphics) {
        mcRenderBackground(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics) {
        mcRenderContents(graphics, graphics.mouseX(), graphics.mouseY(), graphics.partialTicks());
    }
    *///?} elif >=26.1 {
    @Override
    public final void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        mcRenderBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        mcRenderContents(graphics, mouseX, mouseY, partialTick);
    }
    //?} elif >=1.21.6 {
    /*@Override
    public final void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mcRenderBackground(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mcRender(graphics, mouseX, mouseY, partialTick);
    }
    *///?} elif >=1.20.2 {
    /*@Override
    public final void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!contentsPass) {
            mcRenderBackground(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mcRenderBackground(graphics, mouseX, mouseY, partialTick);
        contentsPass = true;
        try {
            mcRender(graphics, mouseX, mouseY, partialTick);
        } finally {
            contentsPass = false;
        }
    }
    *///?} else {
    /*@Override
    public final void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        mcRenderBackground(graphics, mouseX, mouseY, partialTick);
        mcRender(graphics, mouseX, mouseY, partialTick);
    }
    *///?}

    //? if >=1.21.9 {
    @Override
    public final boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return mcMouseClicked(event.x(), event.y(), event.button(), event.modifiers(), doubleClick);
    }

    @Override
    public final boolean mouseReleased(MouseButtonEvent event) {
        return mcMouseReleased(event.x(), event.y(), event.button(), event.modifiers());
    }

    @Override
    public final boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return mcMouseDragged(event.x(), event.y(), event.button(), event.modifiers(), dragX, dragY);
    }

    @Override
    public final boolean keyPressed(KeyEvent event) {
        return mcKeyPressed(event.key(), layoutKey(event), event.modifiers());
    }

    @Override
    public final boolean keyReleased(KeyEvent event) {
        return mcKeyReleased(event.key(), layoutKey(event), event.modifiers());
    }

    @Override
    public final boolean charTyped(CharacterEvent event) {
        return mcCharTyped(event.codepoint());
    }
    //?} else {
    /*@Override
    public final boolean mouseClicked(double mouseX, double mouseY, int button) {
        long now = Util.getMillis();
        boolean doubleClick = now - lastClickTime < 250 && lastClickButton == button;
        if (mcMouseClicked(mouseX, mouseY, button, currentModifiers(), doubleClick)) {
            lastClickTime = now;
            lastClickButton = button;
            return true;
        }
        return false;
    }

    @Override
    public final boolean mouseReleased(double mouseX, double mouseY, int button) {
        return mcMouseReleased(mouseX, mouseY, button, currentModifiers());
    }

    @Override
    public final boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return mcMouseDragged(mouseX, mouseY, button, currentModifiers(), dragX, dragY);
    }

    @Override
    public final boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return mcKeyPressed(keyCode, keyCode, modifiers);
    }

    @Override
    public final boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        return mcKeyReleased(keyCode, keyCode, modifiers);
    }

    @Override
    public final boolean charTyped(char character, int modifiers) {
        if (Character.isHighSurrogate(character)) {
            highSurrogate = character;
            return false;
        }
        int codePoint = highSurrogate != 0 && Character.isLowSurrogate(character)
                ? Character.toCodePoint(highSurrogate, character)
                : character;
        highSurrogate = 0;
        return mcCharTyped(codePoint);
    }
    *///?}

    //? if >=1.20.2 {
    @Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return mcMouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    //?} else {
    /*@Override
    public final boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return mcMouseScrolled(mouseX, mouseY, 0, delta);
    }
    *///?}

    // ------- Vanilla's events, for the hooks' defaults -------

    //? if >=1.21.9 {
    private static MouseButtonEvent mouseEvent(double mouseX, double mouseY, int button, int modifiers) {
        return new MouseButtonEvent(mouseX, mouseY, new MouseButtonInfo(button, modifiers));
    }
    //?}

    //? if >=26.3 {
    private static int layoutKey(KeyEvent event) {
        return event.keycode();
    }

    private static KeyEvent keyEvent(int key, int layoutKey, int modifiers) {
        //? if >=26.4 {
        /*return new KeyEvent(key, layoutKey, modifiers, false);
        *///?} else {
        return new KeyEvent(key, layoutKey, modifiers);
        //?}
    }
    //?} elif >=1.21.9 {
    /*// Before 26.3 the event carries the scancode instead, and shortcuts read the key itself
    private static int layoutKey(KeyEvent event) {
        return event.key();
    }

    private static KeyEvent keyEvent(int key, int layoutKey, int modifiers) {
        return new KeyEvent(key, GLFW.glfwGetKeyScancode(key), modifiers);
    }
    *///?}

    //? if >=26.1 {
    private CharacterEvent characterEvent(int codePoint) {
        return new CharacterEvent(codePoint);
    }
    //?} elif >=1.21.9 {
    /*private CharacterEvent characterEvent(int codePoint) {
        return new CharacterEvent(codePoint, currentModifiers());
    }
    *///?}

    //? if >=1.21.9 && <26.1 {
    /*// The modifier keys held now, as GLFW's bits. Package-private, so the tests can replace it
    int currentModifiers() {
        Minecraft minecraft = Minecraft.getInstance();
        return modifiers(minecraft.hasShiftDown(), minecraft.hasControlDown(), minecraft.hasAltDown());
    }
    *///?} elif <1.21.9 {
    /*// The modifier keys held now, as GLFW's bits. Package-private, so the tests can replace it
    int currentModifiers() {
        return modifiers(Screen.hasShiftDown(), Screen.hasControlDown(), Screen.hasAltDown());
    }
    *///?}

    //? if <26.1 {
    /*private static int modifiers(boolean shift, boolean control, boolean alt) {
        return (shift ? GLFW.GLFW_MOD_SHIFT : 0) | (control ? GLFW.GLFW_MOD_CONTROL : 0) | (alt ? GLFW.GLFW_MOD_ALT : 0);
    }
    *///?}
}
