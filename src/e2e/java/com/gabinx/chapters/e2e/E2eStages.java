package com.gabinx.chapters.e2e;

import net.minecraft.resources.Identifier;

/** Stage ids from {@code src/e2e/resources/data/chapters/chapters/stages}. */
public final class E2eStages {
    public static final Identifier SOFT_AMETHYST = id("e2e_soft_amethyst");
    public static final Identifier TEASE_QUARTZ = id("e2e_tease_quartz");
    public static final Identifier FULL_PRISMARINE = id("e2e_full_prismarine");
    public static final Identifier PLANKS = id("e2e_planks");
    public static final Identifier RECIPE_SPYGLASS = id("e2e_recipe_spyglass");
    public static final Identifier LAVA_NO_TRANSFER = id("e2e_lava_no_transfer");
    public static final Identifier WATER_TRANSFER = id("e2e_water_transfer");
    public static final Identifier END_TRAVEL = id("e2e_end_travel");
    public static final Identifier OR_A = id("e2e_or_a");
    public static final Identifier OR_B = id("e2e_or_b");
    public static final Identifier USE = id("e2e_use");
    public static final Identifier BIG = id("e2e_big");
    /** Smithing, stonecutting and Crafter recipes by id, the green dye item for furnaces and splash potions. */
    public static final Identifier STATIONS = id("e2e_stations");

    public static final Identifier NETHER_TRAVEL = id("e2e_nether_travel");

    /** Arrows: no pickup, but they may stay in the inventory. */
    public static final Identifier ARROWS = id("e2e_arrows");

    /** Requires {@link #RULES_FIRST}. Has item components, a recipe type, an exclusion and the kind of {@link E2eExtension}. */
    public static final Identifier RULES = id("e2e_rules");
    public static final Identifier RULES_FIRST = id("e2e_rules_first");

    /** Cows and goats, with every flag. Mooshrooms are in the tag and left out. */
    public static final Identifier BEASTS = id("e2e_beasts");
    /** Echo shards, raw gold and ancient debris, with {@code preventLoot}. The loot table of the same name has a shard. */
    public static final Identifier TREASURE = id("e2e_treasure");
    /** Blocks, whose items stay free. */
    public static final Identifier BLOCKS = id("e2e_blocks");
    /** The screens of hoppers and shulker boxes. */
    public static final Identifier SCREENS = id("e2e_screens");

    /** Desert pyramids, villages but the snowy ones, and igloos, whose chests open and are empty. */
    public static final Identifier STRUCTURES = id("e2e_structures");

    private E2eStages() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("chapters", path);
    }
}
