package com.gabinx.chapters.e2e;

import net.minecraft.resources.ResourceLocation;

/** Stage ids from {@code src/e2e/resources/data/chapters/chapters/stages}. */
public final class E2eStages {
    public static final ResourceLocation SOFT_AMETHYST = id("e2e_soft_amethyst");
    public static final ResourceLocation TEASE_QUARTZ = id("e2e_tease_quartz");
    public static final ResourceLocation FULL_PRISMARINE = id("e2e_full_prismarine");
    public static final ResourceLocation PLANKS = id("e2e_planks");
    public static final ResourceLocation RECIPE_SPYGLASS = id("e2e_recipe_spyglass");
    /** Three ladders in one craft, which stack: seven sticks. */
    public static final ResourceLocation RECIPE_LADDER = id("e2e_recipe_ladder");
    public static final ResourceLocation LAVA_NO_TRANSFER = id("e2e_lava_no_transfer");
    public static final ResourceLocation WATER_TRANSFER = id("e2e_water_transfer");
    public static final ResourceLocation END_TRAVEL = id("e2e_end_travel");
    //? if <26 {
    public static final ResourceLocation END_TAG = id("e2e_end_tag");
    //?}
    public static final ResourceLocation OR_A = id("e2e_or_a");
    public static final ResourceLocation OR_B = id("e2e_or_b");
    public static final ResourceLocation USE = id("e2e_use");
    public static final ResourceLocation BIG = id("e2e_big");
    /** Smithing, stonecutting and Crafter recipes by id, the green dye item for furnaces and splash potions. */
    public static final ResourceLocation STATIONS = id("e2e_stations");

    public static final ResourceLocation NETHER_TRAVEL = id("e2e_nether_travel");

    /** Arrows: no pickup, but they may stay in the inventory. */
    public static final ResourceLocation ARROWS = id("e2e_arrows");

    /** Requires {@link #RULES_FIRST}. Has item components, a recipe type, an exclusion and the kind of {@link E2eExtension}. */
    public static final ResourceLocation RULES = id("e2e_rules");
    public static final ResourceLocation RULES_FIRST = id("e2e_rules_first");

    /** Cows and goats, with every flag. Mooshrooms are in the tag and left out. */
    public static final ResourceLocation BEASTS = id("e2e_beasts");
    /** Pillagers, the only mob of patrols and of the first wave of a raid. */
    public static final ResourceLocation RAIDERS = id("e2e_raiders");
    /** Echo shards, raw gold and ancient debris, with {@code preventLoot}. The loot table of the same name has a shard. */
    public static final ResourceLocation TREASURE = id("e2e_treasure");
    /** Blocks, whose items stay free. */
    public static final ResourceLocation BLOCKS = id("e2e_blocks");
    /** The screens of hoppers and shulker boxes. */
    public static final ResourceLocation SCREENS = id("e2e_screens");

    /** Desert pyramids, villages but the snowy ones, and igloos, whose chests open and are empty. */
    public static final ResourceLocation STRUCTURES = id("e2e_structures");

    /** Outposts, which nobody without it may walk into. */
    public static final ResourceLocation OUTPOST = id("e2e_outpost");
    /** Phantom membranes. Turtle scutes become rabbit hides in loot, and ghast tears turtle scutes, so hides too. */
    public static final ResourceLocation TRADES = id("e2e_trades");

    /** Given by an advancement of the same name, a killed rabbit, the Nether, or a disc fragment. */
    public static final ResourceLocation EARNED = id("e2e_earned");
    /** Given by a goat horn, and requires {@link #EARNED}. */
    public static final ResourceLocation EARNED_NEXT = id("e2e_earned_next");
    /** Of the whole server, and given by a killed turtle. Locks nautilus shells. */
    public static final ResourceLocation SERVER = id("e2e_server");
    /** Locks the frost walker enchantment. */
    public static final ResourceLocation ENCHANT = id("e2e_enchant");

    /** Each has one smelting and one crafting recipe. Those of both take the same ingredient, a disc fragment. */
    public static final ResourceLocation TWIN_A = id("e2e_twin_a");
    public static final ResourceLocation TWIN_B = id("e2e_twin_b");

    private E2eStages() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters", path);
    }
}
