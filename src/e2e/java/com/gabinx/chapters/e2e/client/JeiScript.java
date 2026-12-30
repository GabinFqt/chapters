package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.RecipeSlots;
import com.gabinx.chapters.stage.LockResolver;
import dev.ftb.mods.ftblibrary.integration.stages.StageHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import static com.gabinx.chapters.e2e.client.HarnessSteps.add;
import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.command;
import static com.gabinx.chapters.e2e.client.HarnessSteps.expect;
import static com.gabinx.chapters.e2e.client.HarnessSteps.id;
import static com.gabinx.chapters.e2e.client.HarnessSteps.mark;
import static com.gabinx.chapters.e2e.client.HarnessSteps.pause;
import static com.gabinx.chapters.e2e.client.HarnessSteps.row;
import static com.gabinx.chapters.e2e.client.HarnessSteps.settle;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;
import static com.gabinx.chapters.e2e.client.ViewerLog.addedCount;
import static com.gabinx.chapters.e2e.client.ViewerLog.countAdded;
import static com.gabinx.chapters.e2e.client.ViewerLog.countRemoved;
import static com.gabinx.chapters.e2e.client.ViewerLog.refreshMillis;
import static com.gabinx.chapters.e2e.client.WorldTrips.rejoin;
import static com.gabinx.chapters.e2e.client.WorldTrips.reloadAndWait;
import static com.gabinx.chapters.e2e.client.WorldTrips.respawn;

/** The JEI rows of the flags protocol, and what the client predicts and shows on its own. */
final class JeiScript {
    /** Quartz still in the inventory, read on the server thread. {@code -1} until the first read lands. */
    private static final AtomicInteger serverQuartzCount = new AtomicInteger(-1);
    /** Quartz item entities near the player, read on the server thread. */
    private static final AtomicInteger serverQuartzDrops = new AtomicInteger(-1);

    private JeiScript() {
    }

    static void build() {
        // Items leave JEI at once, their recipes over the next ticks.
        until("0.recipes", () -> !ModInternals.jeiBusy(), 200,
                "recipes of locked content should be hidden soon after joining");
        until("0.unlisted", () -> !ModInternals.jeiChecking(), 600,
                "every locked item should have been asked for");
        check("12A.3", () -> !JeiProbes.unlistedRecipeVisible(),
                "a recipe that JEI only gives for one item should be hidden with this item");
        JeiFallbackScript.build();
        // Visible even while locked (hideInJei false).
        check("1A.1", () -> JeiProbes.itemVisible(Items.AMETHYST_SHARD), "amethyst shard should be visible");
        check("2A.1", () -> JeiProbes.itemVisible(Items.QUARTZ), "quartz should be visible");
        // Real server tick, not the harness settle() that posts PlayerTickEvent by hand.
        add(minecraft -> {
            serverQuartzCount.set(-1);
            serverQuartzDrops.set(-1);
            return true;
        });
        // The world is a creative one, and no lock stops a creative player. Back to creative at 13.1.
        command("gamemode survival");
        command("give @s minecraft:quartz 16");
        until("2A.2-real", JeiScript::quartzDroppedByServerTick, 80, "the server tick should drop locked quartz");
        check("3A.1", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && !JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "prismarine shard should be hidden");
        check("4A.3", () -> !JeiProbes.itemVisible(Items.BIRCH_PLANKS), "birch planks should be hidden");
        check("4A.4", () -> !JeiProbes.itemVisible(Items.OAK_PLANKS), "oak planks should be hidden");
        check("4A.5", () -> !JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should be hidden while the output is locked");
        check("4A.6", JeiProbes::otherModsRecipeStillHidden, "the oak planks recipe should be hidden by the e2e plugin");
        check("12A.1", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.DIAMOND_BYPRODUCT),
                "a machine recipe with a locked by-product should be hidden");
        check("12A.2", () -> JeiProbes.machineRecipeVisible(E2eJeiPlugin.FREE),
                "a machine recipe without locked outputs should be visible");
        check("2A.3", JeiProbes::quartzSmeltingVisible, "a hideInJei false item should keep its smelting recipe");
        check("5A.3", () -> !JeiProbes.spyglassRecipeVisible(), "spyglass recipe should be hidden");
        check("6A.1", () -> !JeiProbes.fluidVisible(Fluids.LAVA)
                && !JeiProbes.itemVisible(Items.LAVA_BUCKET), "lava and lava bucket should be hidden");
        check("7A.1", () -> !JeiProbes.fluidVisible(Fluids.WATER)
                && !JeiProbes.itemVisible(Items.WATER_BUCKET), "water and water bucket should be hidden");
        check("8A.1", () -> !JeiProbes.potionVisible(Potions.STRENGTH) && JeiProbes.potionVisible(Potions.SWIFTNESS),
                "only the potion that the stage names should be hidden");
        check("8A.2", () -> !JeiProbes.brewingVisible(Potions.STRENGTH) && JeiProbes.brewingVisible(Potions.SWIFTNESS),
                "only the brewing recipes of the locked potion should be hidden");
        check("8A.3", () -> !JeiProbes.bookVisible(Enchantments.FROST_WALKER, 1) && !JeiProbes.bookVisible(Enchantments.FROST_WALKER, 2)
                && JeiProbes.bookVisible(Enchantments.UNBREAKING, 1), "only the books of the locked enchantment should be hidden");
        check("8A.4", () -> RecipeSlots.isLocked(JeiProbes.book(Enchantments.FROST_WALKER, 1))
                && !RecipeSlots.isLocked(JeiProbes.book(Enchantments.UNBREAKING, 1)), "and have the padlock where a slot shows them");
        // The server does not send the hand back after a refused use: a predicted success would leave a ghost bucket.
        check("7A.2-place", () -> clientRefusesBucket(Items.WATER_BUCKET, Blocks.STONE),
                "the client should not predict that locked water is poured");
        check("7A.2-fill", () -> clientRefusesBucket(Items.BUCKET, Blocks.WATER),
                "the client should not predict that locked water is picked up");

        SlotScript.build("jei", JeiSlot::new);

        // The client predicts preventUse from the synced index. Creative is exempt, so check it in survival.
        command("gamemode creative");
        command("item replace entity @s weapon.mainhand with minecraft:sponge");
        settle();
        check("13.0", () -> !clientRefusesBucket(Items.WATER_BUCKET, Blocks.STONE),
                "creative should not predict a refused bucket either");
        check("13.1", () -> !heldItemUseLocked(), "creative should not predict a locked use");
        command("gamemode survival");
        settle();
        check("13.2", JeiScript::heldItemUseLocked, "the client should predict that the locked item is refused");
        check("14.1-tooltip", () -> tooltipHas(Items.SPONGE, "chapters.tooltip.locked_by"),
                "the tooltip of a locked item should name its stage");
        check("14.1-jade", () -> JadeProbes.saysLocked(Blocks.SPONGE), "Jade should say that a sponge is locked");
        check("14.2-jade", () -> !JadeProbes.saysLocked(Blocks.STONE), "Jade should say nothing about stone");
        check("14.2-tooltip", () -> !tooltipHas(Items.STICK, "chapters.tooltip.locked"),
                "the tooltip of a free item should have no line of ours");
        check("15.1-place", () -> !clientPlaces(Items.REDSTONE_TORCH),
                "the client should not predict that a locked block is placed");
        check("15.2-place", () -> clientPlaces(Items.TORCH), "the client should place a free block on its own");
        check("15.3-break", () -> clientHitRefused(Blocks.REDSTONE_TORCH),
                "the client should not start to break a locked block");
        check("15.5-break", () -> !clientHitRefused(Blocks.TORCH), "the client should start to break a free block");
        check("15.4-tooltip", () -> tooltipHas(Items.REDSTONE_TORCH, "chapters.tooltip.block_locked_by"),
                "the tooltip of a free item should say that its block is locked");
        // What a Stage Barrier of FTB Quests asks on the client before it lets the player through.
        check("13.4", () -> !barrierOpensFor("chapters:e2e_use"), "a barrier should be closed without the stage");
        command("chapters add @s chapters:e2e_use");
        settle();
        check("13.5", () -> barrierOpensFor("chapters:e2e_use"), "a barrier should open for a player with the stage");
        check("13.3", () -> !heldItemUseLocked(), "the unlocked item should be usable on the client");
        command("chapters remove @s chapters:e2e_use");
        command("gamemode creative");
        command("item replace entity @s weapon.mainhand with minecraft:air");
        settle();

        mark();
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        check("3B.1", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "prismarine should reappear without a restart");
        check("12B.3", JeiProbes::unlistedRecipeVisible, "the recipe that JEI only gives for prismarine should be back");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();
        check("3C.1", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine should hide again");

        mark();
        command("chapters add @s chapters:e2e_planks");
        settle();
        check("4B.2", () -> JeiProbes.itemVisible(Items.OAK_PLANKS) && JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "oak and birch should both be visible");
        check("4B.3", () -> JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should be visible once the output is unlocked");
        check("4B.4", JeiProbes::otherModsRecipeStillHidden,
                "unlocking oak planks should not reveal a recipe that another mod hid");
        expect("11D.1", lines -> countAdded(lines, "ItemStack") == 1 && addedCount(lines, "ItemStack") > 1,
                "one added ItemStack line, count greater than 1");
        mark();
        command("chapters remove @s chapters:e2e_planks");
        settle();
        expect("11D.2", lines -> countRemoved(lines, "ItemStack") == 1, "one removed ItemStack line");
        check("4C.1", () -> !JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should hide again");

        mark();
        command("chapters add @s chapters:e2e_water_transfer");
        settle();
        check("7B.2", () -> JeiProbes.fluidVisible(Fluids.WATER)
                && JeiProbes.itemVisible(Items.WATER_BUCKET), "water and the bucket should be visible");
        expect("11D.3", lines -> countAdded(lines, "ItemStack") == 1 && countAdded(lines, "FluidStack") == 1,
                "one added ItemStack line and one added FluidStack line");
        mark();
        command("chapters remove @s chapters:e2e_water_transfer");
        settle();
        expect("11D.4", lines -> countRemoved(lines, "ItemStack") == 1 && countRemoved(lines, "FluidStack") == 1,
                "one removed line per type");
        check("11D.5", () -> !JeiProbes.itemVisible(Items.BIRCH_PLANKS)
                && !JeiProbes.fluidVisible(Fluids.WATER)
                && !JeiProbes.itemVisible(Items.WATER_BUCKET), "planks, water, and the bucket should be hidden");

        mark();
        command("chapters add @s chapters:e2e_lava_no_transfer");
        settle();
        check("6B.1", () -> JeiProbes.fluidVisible(Fluids.LAVA)
                && JeiProbes.itemVisible(Items.LAVA_BUCKET), "lava and the bucket should be visible");
        command("chapters remove @s chapters:e2e_lava_no_transfer");
        settle();
        check("6C.1", () -> !JeiProbes.fluidVisible(Fluids.LAVA)
                && !JeiProbes.itemVisible(Items.LAVA_BUCKET), "lava and the bucket should hide again");

        mark();
        command("chapters add @s chapters:e2e_recipe_spyglass");
        settle();
        check("5B.2", JeiProbes::spyglassRecipeVisible, "spyglass recipe should be visible");
        command("chapters remove @s chapters:e2e_recipe_spyglass");
        settle();
        check("5C.1", () -> !JeiProbes.spyglassRecipeVisible(), "spyglass recipe should hide again");

        command("chapters add @s chapters:e2e_rules_first");
        command("chapters add @s chapters:e2e_rules");
        settle();
        check("8B.1", () -> JeiProbes.potionVisible(Potions.STRENGTH) && JeiProbes.brewingVisible(Potions.STRENGTH),
                "the potion and its brewing recipes should be back with the stage");
        command("chapters add @s chapters:e2e_enchant");
        settle();
        check("8B.3", () -> !RecipeSlots.isLocked(JeiProbes.book(Enchantments.FROST_WALKER, 1)), "without a padlock");
        check("8B.2", () -> JeiProbes.bookVisible(Enchantments.FROST_WALKER, 2), "the books should be back with the stage");
        command("chapters remove @s chapters:e2e_rules");
        command("chapters remove @s chapters:e2e_rules_first");
        settle();
        check("8C.1", () -> !JeiProbes.potionVisible(Potions.STRENGTH) && !JeiProbes.brewingVisible(Potions.STRENGTH)
                && JeiProbes.potionVisible(Potions.SWIFTNESS), "the potion should hide again");

        // Two stages lock the same item. Hiding it must wait until both are gone.
        check("9.1", () -> !JeiProbes.itemVisible(Items.DIAMOND)
                && !JeiProbes.craftingRecipeVisible(id("diamond"), Items.DIAMOND),
                "diamond and its recipe should be hidden with neither stage");
        command("chapters add @s chapters:e2e_or_a");
        settle();
        check("9.2", () -> JeiProbes.itemVisible(Items.DIAMOND)
                && JeiProbes.craftingRecipeVisible(id("diamond"), Items.DIAMOND),
                "owning or_a should reveal diamond");
        check("12B.1", () -> JeiProbes.machineRecipeVisible(E2eJeiPlugin.DIAMOND_BYPRODUCT),
                "unlocking the by-product should reveal the machine recipe");
        check("12B.2", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.TWO_LOCKED),
                "a machine recipe should stay hidden while its other output is locked");
        command("chapters add @s chapters:e2e_or_b");
        settle();
        command("chapters remove @s chapters:e2e_or_a");
        settle();
        check("9.3", () -> JeiProbes.itemVisible(Items.DIAMOND), "or_b alone should keep diamond visible");
        command("chapters remove @s chapters:e2e_or_b");
        settle();
        check("9.4", () -> !JeiProbes.itemVisible(Items.DIAMOND), "removing the last stage should hide diamond");
        check("12C.1", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.DIAMOND_BYPRODUCT),
                "locking the by-product again should hide the machine recipe");

        // The same recipe is held by two locks. The other unlock order, then both.
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        check("12C.2", () -> !JeiProbes.machineRecipeVisible(E2eJeiPlugin.TWO_LOCKED),
                "prismarine alone should not reveal a recipe that also makes diamond");
        command("chapters add @s chapters:e2e_or_a");
        settle();
        check("12C.3", () -> JeiProbes.machineRecipeVisible(E2eJeiPlugin.TWO_LOCKED),
                "the recipe should be visible once both outputs are unlocked");
        command("chapters remove @s chapters:e2e_or_a");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        // Respawn with the stages (11A), then without them (11B).
        command("chapters add @s chapters:e2e_full_prismarine");
        command("chapters add @s chapters:e2e_planks");
        settle();
        check("11A.1", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "unlocked items should be visible before dying");
        for (String respawnId : new String[] {"11A.2", "11A.8a", "11A.8b"}) {
            respawn(respawnId);
        }
        check("11A.3", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "unlocked items should stay visible after respawn");
        check("11A.4", () -> JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "birch planks recipe should be visible");
        //? if <26 {
        command("gamerule keepInventory true");
        //?} else {
        /*command("gamerule keep_inventory true");
        *///?}
        pause(10);
        check("11A.9-rule", JeiScript::keepInventoryOn, "keepInventory should be on before the kill");
        respawn("11A.9");
        check("11A.9b", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "keepInventory respawn should keep JEI");
        //? if <26 {
        command("gamerule keepInventory false");
        //?} else {
        /*command("gamerule keep_inventory false");
        *///?}

        command("chapters remove @s chapters:e2e_full_prismarine");
        command("chapters remove @s chapters:e2e_planks");
        settle();
        check("11B.1", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && !JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "locks should hide the items again");
        respawn("11B.2");
        check("11B.3", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && !JeiProbes.itemVisible(Items.BIRCH_PLANKS),
                "respawn should not reveal locked items");

        // End exit uses the same server path as respawn.
        command("chapters add @s chapters:e2e_end_travel");
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        mark();
        // forceload takes block coordinates. Chunk 0,0 is not the portal at x=100.
        command("execute in minecraft:the_end run forceload add 80 -16 112 16");
        pause(40);
        command("execute in minecraft:the_end run fill 98 79 -2 102 79 2 minecraft:obsidian");
        command("execute in minecraft:the_end run setblock 100 80 0 minecraft:end_portal");
        pause(10);
        command("execute in minecraft:the_end run tp @s 100.5 80.5 0.5");
        until("11C.1", WorldTrips::backInOverworld, 600, "should return to the Overworld");
        check("11C.2", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine should stay visible after leaving the End");
        pause(40);
        expect("11C.3", ViewerLog::noIngredientLines, "leaving the End should not touch JEI ingredients");
        command("chapters remove @s chapters:e2e_end_travel");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        mark();
        reloadAndWait("11E.1");
        expect("11E.2", ViewerLog::reloadLogOk, "at most one removed line per type, no added lines, no count of 1");
        check("11E.3", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD)
                && !JeiProbes.itemListed(Items.PRISMARINE_SHARD)
                && !JeiProbes.itemVisible(Items.BIRCH_PLANKS)
                && !JeiProbes.fluidVisible(Fluids.WATER),
                "locked items should stay hidden after reload");
        check("11E.4", () -> JeiProbes.itemVisible(Items.QUARTZ) && JeiProbes.itemVisible(Items.AMETHYST_SHARD),
                "hideInJei false items should stay visible");
        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        mark();
        reloadAndWait("11E.5a");
        check("11E.5", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.itemListed(Items.PRISMARINE_SHARD),
                "an owned item should stay visible across reload");
        expect("11E.5b", lines -> countAdded(lines, "ItemStack") == 0, "reload should not add ingredients");
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        rejoin("11F.1");
        expect("11F.2", ViewerLog::reloadLogOk, "rejoin should remove at most once per type and add nothing");
        check("11F.3", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "prismarine should be hidden after rejoin");

        command("chapters add @s chapters:e2e_full_prismarine");
        settle();
        command("chapters add @s chapters:e2e_planks");
        settle();
        rejoin("10.3-rejoin");
        check("10.3", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD), "the stage should still be owned after rejoin");
        check("10.3-recipe", () -> JeiProbes.craftingRecipeVisible(id("birch_planks"), Items.BIRCH_PLANKS),
                "an owned recipe should stay visible after rejoin");
        command("chapters remove @s chapters:e2e_planks");
        settle();
        command("chapters remove @s chapters:e2e_full_prismarine");
        settle();

        mark();
        command("chapters add @s chapters:e2e_big");
        until("11I.1", () -> JeiProbes.itemVisible(Items.WHITE_WOOL), 600, "big stage should reveal wool");
        expect("11I.2", lines -> countAdded(lines, "ItemStack") == 1 && addedCount(lines, "ItemStack") > 1,
                "one added ItemStack line for the whole stage");
        add(minecraft -> {
            String ms = refreshMillis(LogTap.sinceMark());
            row("11I.3", ms != null, ms == null ? "missing Recipe viewer refresh line" : "refresh " + ms + " ms");
            return true;
        });
        check("11I.4", () -> JeiProbes.itemVisible(Items.WHITE_WOOL)
                && JeiProbes.itemVisible(Items.RED_BED)
                && JeiProbes.itemVisible(Items.WHITE_BANNER), "wool, bed, and banner should be visible");
        check("11I.5", () -> JeiProbes.craftingRecipeVisible(id("red_bed"), Items.RED_BED),
                "red bed recipe should be visible");
        mark();
        command("chapters remove @s chapters:e2e_big");
        settle();
        expect("11I.6", lines -> countRemoved(lines, "ItemStack") == 1, "one removed ItemStack line");
        check("11I.6b", () -> !JeiProbes.itemVisible(Items.WHITE_WOOL) && !JeiProbes.itemVisible(Items.RED_BED),
                "wool and beds should hide again");
        add(minecraft -> {
            String ms = refreshMillis(LogTap.sinceMark());
            row("11I.7", ms != null, ms == null ? "missing remove refresh line" : "remove " + ms + " ms");
            return true;
        });
        for (int cycle = 2; cycle <= 3; cycle++) {
            int n = cycle;
            mark();
            command("chapters add @s chapters:e2e_big");
            until("11I.8-add-" + n, () -> JeiProbes.itemVisible(Items.WHITE_WOOL), 600, "cycle add");
            mark();
            command("chapters remove @s chapters:e2e_big");
            until("11I.8-remove-" + n, () -> !JeiProbes.itemVisible(Items.WHITE_WOOL), 600, "cycle remove");
        }
        command("chapters add @s chapters:e2e_planks");
        command("chapters add @s chapters:e2e_big");
        settle();
        command("chapters remove @s chapters:e2e_big");
        settle();
        check("11I.9", () -> JeiProbes.itemVisible(Items.BIRCH_PLANKS) && !JeiProbes.itemVisible(Items.WHITE_WOOL),
                "planks stay visible when only the big stage is removed");
        ViewerTiming.build("jei", JeiProbes::itemVisible, () -> !ModInternals.jeiBusy(), Items.WHITE_WOOL);
    }

    private static boolean quartzDroppedByServerTick() {
        Minecraft minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        if (server == null || minecraft.player == null) {
            return false;
        }
        UUID uuid = minecraft.player.getUUID();
        server.submit(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player == null) {
                serverQuartzCount.set(-1);
                serverQuartzDrops.set(0);
                return;
            }
            serverQuartzCount.set(player.getInventory().countItem(Items.QUARTZ));
            serverQuartzDrops.set(player.level().getEntitiesOfClass(
                    ItemEntity.class,
                    player.getBoundingBox().inflate(8),
                    entity -> entity.getItem().is(Items.QUARTZ)).size());
        });
        // Inventory empty before the give is not a pass: a drop entity has to exist.
        return serverQuartzCount.get() == 0 && serverQuartzDrops.get() > 0;
    }

    private static boolean keepInventoryOn() {
        Minecraft minecraft = Minecraft.getInstance();
        var server = minecraft.getSingleplayerServer();
        //? if <26 {
        return server != null && server.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
        //?} else {
        /*return server != null && Boolean.TRUE.equals(server.getGameRules().get(GameRules.KEEP_INVENTORY));
        *///?}
    }

    private static boolean tooltipHas(Item item, String key) {
        Minecraft minecraft = Minecraft.getInstance();
        return new ItemStack(item)
                .getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL).stream()
                .anyMatch(line -> line.getContents() instanceof TranslatableContents text && text.getKey().startsWith(key));
    }

    private static boolean heldItemUseLocked() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getMainHandItem().is(Items.SPONGE)
                && LockResolver.isUseLocked(player, player.getMainHandItem());
    }

    private static boolean barrierOpensFor(String stage) {
        return StageHelper.INSTANCE.getProvider().has(Minecraft.getInstance().player, stage);
    }

    /** Places a block on the client alone, on a stone that only the client sees. */
    private static boolean clientPlaces(Item item) {
        return onClientBlock(Blocks.STONE, pos -> {
            Minecraft minecraft = Minecraft.getInstance();
            BlockPos above = pos.above();
            BlockState before = minecraft.level.getBlockState(above);
            BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(above), Direction.UP, pos, false);
            try {
                minecraft.level.setBlock(above, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                item.useOn(new UseOnContext(
                        minecraft.level, minecraft.player, InteractionHand.MAIN_HAND, new ItemStack(item), hit));
                return !minecraft.level.getBlockState(above).isAir();
            } finally {
                minecraft.level.setBlock(above, before, Block.UPDATE_CLIENTS);
            }
        });
    }

    /** With an empty hand: the script holds a locked sponge, and no hit goes through with a locked item. */
    private static boolean clientHitRefused(Block block) {
        LocalPlayer player = Minecraft.getInstance().player;
        ItemStack held = player.getMainHandItem();
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            return onClientBlock(block, pos -> CommonHooks.onLeftClickBlock(player, pos, Direction.UP,
                    ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK).isCanceled());
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
    }

    /** Asks with {@code block} next to the player, where only the client sees it, and puts the old block back. */
    private static boolean onClientBlock(Block block, Predicate<BlockPos> question) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = minecraft.player.blockPosition().east(2);
        BlockState before = minecraft.level.getBlockState(pos);
        try {
            minecraft.level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            return question.test(pos);
        } finally {
            minecraft.level.setBlock(pos, before, Block.UPDATE_CLIENTS);
        }
    }

    /** Uses a bucket on the client alone, on a block under the player's eyes that only the client sees. */
    private static boolean clientRefusesBucket(Item bucket, Block target) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        BlockPos pos = player.blockPosition();
        BlockState before = minecraft.level.getBlockState(pos);
        ItemStack held = player.getMainHandItem();
        float pitch = player.getXRot();
        try {
            minecraft.level.setBlock(pos, target.defaultBlockState(), Block.UPDATE_CLIENTS);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bucket));
            player.setXRot(90.0F);
            //? if <26 {
            return bucket.use(minecraft.level, player, InteractionHand.MAIN_HAND).getResult() == InteractionResult.FAIL;
            //?} else {
            /*return bucket.use(minecraft.level, player, InteractionHand.MAIN_HAND) == InteractionResult.FAIL;
            *///?}
        } finally {
            player.setXRot(pitch);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
            minecraft.level.setBlock(pos, before, Block.UPDATE_CLIENTS);
        }
    }
}
