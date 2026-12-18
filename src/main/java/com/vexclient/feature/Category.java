package com.vexclient.feature;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

/**
 * The bubbles around the radial menu, in clockwise order starting from the top.
 */
public enum Category {
    SETTINGS("Settings", Items.COMPARATOR),
    HUD("HUD", Items.ITEM_FRAME),
    COMBAT("Combat", Items.DIAMOND_SWORD),
    VISUALS("Visuals", Items.ENDER_EYE),
    BASE_FINDING("Base Finding", Items.COMPASS),
    WORLD("World", Items.OAK_SAPLING),
    MOVEMENT("Movement", Items.IRON_BOOTS),
    CLIENT("Client", Items.GRASS_BLOCK),
    GAMBLE("Gamble", Items.EMERALD);

    public final String label;
    public final Item icon;

    Category(String label, Item icon) {
        this.label = label;
        this.icon = icon;
    }
}
