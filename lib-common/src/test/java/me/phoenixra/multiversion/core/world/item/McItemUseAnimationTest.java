package me.phoenixra.multiversion.core.world.item;

import net.minecraft.world.item.ItemUseAnimation;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class McItemUseAnimationTest {
    @Test
    void everyVanillaConstantGoesThereAndBack() {
        for (ItemUseAnimation animation : ItemUseAnimation.values()) {
            McItemUseAnimation mc = McItemUseAnimation.fromVanilla(animation);
            assertNotEquals(McItemUseAnimation.CUSTOM, mc, animation.name());
            assertEquals(animation, mc.toVanilla());
        }
    }

    @Test
    void onlyTheMissingConstantsHaveNoVanillaOne() {
        long withVanilla = Arrays.stream(McItemUseAnimation.values()).filter(mc -> mc.toVanilla() != null).count();
        assertEquals(ItemUseAnimation.values().length, withVanilla);
        assertNull(McItemUseAnimation.CUSTOM.toVanilla());
        //? if <1.21.4 {
        /*assertNull(McItemUseAnimation.BUNDLE.toVanilla());
        *///?}
    }

    @Test
    void tridentAndSpear() {
        //? if >=1.21.11 {
        assertEquals(McItemUseAnimation.TRIDENT, McItemUseAnimation.fromVanilla(ItemUseAnimation.TRIDENT));
        assertEquals(McItemUseAnimation.SPEAR, McItemUseAnimation.fromVanilla(ItemUseAnimation.SPEAR));
        //?} else {
        /*assertEquals(McItemUseAnimation.TRIDENT, McItemUseAnimation.fromVanilla(ItemUseAnimation.SPEAR));
        assertNull(McItemUseAnimation.SPEAR.toVanilla());
        *///?}
    }
}
