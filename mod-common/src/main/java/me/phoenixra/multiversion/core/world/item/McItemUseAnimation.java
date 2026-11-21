package me.phoenixra.multiversion.core.world.item;

import me.phoenixra.multiversion.framework.Replica;
import net.minecraft.world.item.ItemUseAnimation;
import org.jetbrains.annotations.Nullable;

/**
 * Cross-version replica of {@link ItemUseAnimation}, which 1.21.2 renamed.
 */
@Replica
public enum McItemUseAnimation {
    NONE,
    EAT,
    DRINK,
    BLOCK,
    BOW,
    /**
     * The trident's, named {@code SPEAR} before 1.21.11.
     */
    TRIDENT,
    CROSSBOW,
    SPYGLASS,
    TOOT_HORN,
    BRUSH,
    /**
     * From 1.21.4.
     */
    BUNDLE,
    /**
     * The spears', from 1.21.11.
     */
    SPEAR,
    /**
     * Any animation the library doesn't know, such as the {@code CUSTOM} that Forge and NeoForge add before 1.21.2.
     */
    CUSTOM;

    /**
     * The constant for {@code animation}, or {@link #CUSTOM} when the library doesn't know it.
     */
    public static McItemUseAnimation fromVanilla(ItemUseAnimation animation) {
        return switch (animation) {
            case NONE -> NONE;
            case EAT -> EAT;
            case DRINK -> DRINK;
            case BLOCK -> BLOCK;
            case BOW -> BOW;
            //? if >=1.21.11 {
            case TRIDENT -> TRIDENT;
            case SPEAR -> SPEAR;
            //?} else {
            /*case SPEAR -> TRIDENT;
            *///?}
            case CROSSBOW -> CROSSBOW;
            case SPYGLASS -> SPYGLASS;
            case TOOT_HORN -> TOOT_HORN;
            case BRUSH -> BRUSH;
            //? if >=1.21.4 {
            case BUNDLE -> BUNDLE;
            //?}
            default -> CUSTOM;
        };
    }

    /**
     * The running version's constant, or null when it has none: {@link #BUNDLE} before 1.21.4, {@link #SPEAR} before
     * 1.21.11, and {@link #CUSTOM}.
     */
    @Nullable
    public ItemUseAnimation toVanilla() {
        return switch (this) {
            case NONE -> ItemUseAnimation.NONE;
            case EAT -> ItemUseAnimation.EAT;
            case DRINK -> ItemUseAnimation.DRINK;
            case BLOCK -> ItemUseAnimation.BLOCK;
            case BOW -> ItemUseAnimation.BOW;
            //? if >=1.21.11 {
            case TRIDENT -> ItemUseAnimation.TRIDENT;
            case SPEAR -> ItemUseAnimation.SPEAR;
            //?} else {
            /*case TRIDENT -> ItemUseAnimation.SPEAR;
            case SPEAR -> null;
            *///?}
            case CROSSBOW -> ItemUseAnimation.CROSSBOW;
            case SPYGLASS -> ItemUseAnimation.SPYGLASS;
            case TOOT_HORN -> ItemUseAnimation.TOOT_HORN;
            case BRUSH -> ItemUseAnimation.BRUSH;
            //? if >=1.21.4 {
            case BUNDLE -> ItemUseAnimation.BUNDLE;
            //?} else {
            /*case BUNDLE -> null;
            *///?}
            case CUSTOM -> null;
        };
    }
}
