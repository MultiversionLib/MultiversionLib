//~ client_input
package me.phoenixra.multiversion.core.client.player;

import me.phoenixra.multiversion.framework.Facade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

/**
 * Cross-version facade over {@link ClientInput}. The local player's input, its key presses and the move vector
 * <p>
 * Sprint is left out: before 1.21.2 the player reads the sprint key directly, so the input has no sprint to read or
 * set. Reading the move vector needs no facade: vanilla's {@code getMoveVector()} exists on every version.
 */
@Facade
public final class McClientInput {
    private McClientInput() {
    }

    /**
     * The local player's input, or null when there is no player.
     */
    @Nullable
    public static ClientInput getClientInput() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? null : player.input;
    }


    public static boolean forward(ClientInput self) {
        //? if >=1.21.2 {
        return self.keyPresses.forward();
        //?} else {
        /*return self.up;
        *///?}
    }

    public static boolean backward(ClientInput self) {
        //? if >=1.21.2 {
        return self.keyPresses.backward();
        //?} else {
        /*return self.down;
        *///?}
    }

    public static boolean left(ClientInput self) {
        //? if >=1.21.2 {
        return self.keyPresses.left();
        //?} else {
        /*return self.left;
        *///?}
    }

    public static boolean right(ClientInput self) {
        //? if >=1.21.2 {
        return self.keyPresses.right();
        //?} else {
        /*return self.right;
        *///?}
    }

    public static boolean jump(ClientInput self) {
        //? if >=1.21.2 {
        return self.keyPresses.jump();
        //?} else {
        /*return self.jumping;
        *///?}
    }

    public static boolean shift(ClientInput self) {
        //? if >=1.21.2 {
        return self.keyPresses.shift();
        //?} else {
        /*return self.shiftKeyDown;
        *///?}
    }

    public static void setForward(ClientInput self, boolean forward) {
        //? if >=1.21.2 {
        var keys = self.keyPresses;
        self.keyPresses = new net.minecraft.world.entity.player.Input(
                forward, keys.backward(), keys.left(), keys.right(), keys.jump(), keys.shift(), keys.sprint());
        //?} else {
        /*self.up = forward;
        *///?}
    }

    public static void setBackward(ClientInput self, boolean backward) {
        //? if >=1.21.2 {
        var keys = self.keyPresses;
        self.keyPresses = new net.minecraft.world.entity.player.Input(
                keys.forward(), backward, keys.left(), keys.right(), keys.jump(), keys.shift(), keys.sprint());
        //?} else {
        /*self.down = backward;
        *///?}
    }

    public static void setLeft(ClientInput self, boolean left) {
        //? if >=1.21.2 {
        var keys = self.keyPresses;
        self.keyPresses = new net.minecraft.world.entity.player.Input(
                keys.forward(), keys.backward(), left, keys.right(), keys.jump(), keys.shift(), keys.sprint());
        //?} else {
        /*self.left = left;
        *///?}
    }

    public static void setRight(ClientInput self, boolean right) {
        //? if >=1.21.2 {
        var keys = self.keyPresses;
        self.keyPresses = new net.minecraft.world.entity.player.Input(
                keys.forward(), keys.backward(), keys.left(), right, keys.jump(), keys.shift(), keys.sprint());
        //?} else {
        /*self.right = right;
        *///?}
    }

    public static void setJump(ClientInput self, boolean jump) {
        //? if >=1.21.2 {
        var keys = self.keyPresses;
        self.keyPresses = new net.minecraft.world.entity.player.Input(
                keys.forward(), keys.backward(), keys.left(), keys.right(), jump, keys.shift(), keys.sprint());
        //?} else {
        /*self.jumping = jump;
        *///?}
    }

    public static void setShift(ClientInput self, boolean shift) {
        //? if >=1.21.2 {
        var keys = self.keyPresses;
        self.keyPresses = new net.minecraft.world.entity.player.Input(
                keys.forward(), keys.backward(), keys.left(), keys.right(), keys.jump(), shift, keys.sprint());
        //?} else {
        /*self.shiftKeyDown = shift;
        *///?}
    }

    public static void makeJump(ClientInput self) {
        //? if >=1.21.2 {
        self.makeJump();
        //?} else {
        /*self.jumping = true;
        *///?}
    }

    /**
     * Sets what vanilla's {@code getMoveVector()} returns: x is the sideways impulse, y the forward one. From 1.21.5
     * the field is protected, so the library's access widener opens it.
     */
    public static void setMoveVector(ClientInput self, Vec2 moveVector) {
        //? if >=1.21.5 {
        self.moveVector = moveVector;
        //?} else {
        /*self.leftImpulse = moveVector.x;
        self.forwardImpulse = moveVector.y;
        *///?}
    }
}
