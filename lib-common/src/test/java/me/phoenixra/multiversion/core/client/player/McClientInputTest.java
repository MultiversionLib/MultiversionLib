//~ client_input
package me.phoenixra.multiversion.core.client.player;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McClientInputTest {
    private static final List<BiConsumer<ClientInput, Boolean>> SETTERS = List.of(McClientInput::setForward,
            McClientInput::setBackward, McClientInput::setLeft, McClientInput::setRight, McClientInput::setJump,
            McClientInput::setShift);

    @Test
    void eachSetterChangesItsKeyOnly() {
        for (int i = 0; i < SETTERS.size(); i++) {
            ClientInput input = new ClientInput();
            SETTERS.get(i).accept(input, true);
            List<Boolean> expected = new ArrayList<>(Collections.nCopies(SETTERS.size(), false));
            expected.set(i, true);
            assertEquals(expected, keys(input), "setter " + i);
            SETTERS.get(i).accept(input, false);
            assertEquals(Collections.nCopies(SETTERS.size(), false), keys(input), "setter " + i);
        }
    }

    @Test
    void makeJump() {
        ClientInput input = new ClientInput();
        McClientInput.makeJump(input);
        assertEquals(List.of(false, false, false, false, true, false), keys(input));
    }

    @Test
    void setMoveVector() {
        ClientInput input = new ClientInput();
        McClientInput.setMoveVector(input, new Vec2(0.5F, -1F));
        assertEquals(0.5F, input.getMoveVector().x);
        assertEquals(-1F, input.getMoveVector().y);
    }

    //? if >=1.21.2 {
    @Test
    void settersKeepSprint() {
        ClientInput input = new ClientInput();
        input.keyPresses = new net.minecraft.world.entity.player.Input(false, false, false, false, false, false, true);
        SETTERS.forEach(setter -> setter.accept(input, true));
        assertTrue(input.keyPresses.sprint());
    }
    //?}

    private static List<Boolean> keys(ClientInput input) {
        return List.of(McClientInput.forward(input), McClientInput.backward(input), McClientInput.left(input),
                McClientInput.right(input), McClientInput.jump(input), McClientInput.shift(input));
    }
}
