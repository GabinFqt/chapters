package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundMerchantOffersPacket;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** {@code preventTrade} and {@code lootReplacement}, with the items of {@link E2eStages#TRADES}. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class TradeGameTests {
    private static final BlockPos SPOT = new BlockPos(3, 1, 3);
    private static final Item LOCKED = Items.PHANTOM_MEMBRANE;
    /** One of each: 40 turtle scutes, a ghast tear, a stick and a phantom membrane. */
    private static final ResourceKey<LootTable> SWAPS =
            ResourceKey.create(Registries.LOOT_TABLE, E2eStages.TREASURE.withPath("e2e_swaps"));

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void villager_hidesLockedTradesFromThisPlayerOnly(GameTestHelper helper) {
        assertHidesLockedTrades(helper, EntityType.VILLAGER);
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void wanderingTrader_hidesLockedTradesFromThisPlayerOnly(GameTestHelper helper) {
        assertHidesLockedTrades(helper, EntityType.WANDERING_TRADER);
    }

    private static void assertHidesLockedTrades(GameTestHelper helper, EntityType<? extends AbstractVillager> type) {
        E2eSupport.prepare(helper);
        AbstractVillager trader = helper.spawnWithNoFreeWill(type, SPOT);
        MerchantOffers offers = trader.getOffers();
        offers.clear();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(LOCKED), 9, 1, 0));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD), Optional.of(new ItemCost(LOCKED)), new ItemStack(Items.BOOK), 9, 1, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.STICK), 9, 1, 0));

        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        ServerPlayer player = joined.player();
        //? if <26 {
        player.interactOn(trader, InteractionHand.MAIN_HAND);
        //?} else {
        /*player.interactOn(trader, InteractionHand.MAIN_HAND, trader.position());
        *///?}
        helper.assertValueEqual(sentOffers(joined), List.of(Items.STICK), "offers for a player without the stage");
        AbstractContainerMenu menu = player.containerMenu;

        // The first trade of their list is the third one of the trader.
        E2eSupport.give(player, Items.EMERALD, 5);
        player.connection.handleSelectTrade(new ServerboundSelectTradePacket(0));
        helper.assertTrue(menu.getSlot(2).getItem().is(Items.STICK), "the first trade that is shown, was " + menu.getSlot(2).getItem());
        menu.getSlot(1).set(new ItemStack(LOCKED));
        helper.assertFalse(menu.getSlot(2).getItem().is(Items.BOOK), "a trade that costs a locked item, without the list");
        menu.getSlot(1).set(ItemStack.EMPTY);

        E2eSupport.grant(player, E2eStages.TRADES);
        helper.assertValueEqual(sentOffers(joined), List.of(LOCKED, Items.BOOK, Items.STICK), "offers once the stage has come");
        E2eSupport.revoke(player, E2eStages.TRADES);
        helper.assertValueEqual(sentOffers(joined), List.of(Items.STICK), "offers once it has gone");
        player.closeContainer();

        E2ePlayers.Joined builder = E2ePlayers.join(helper, true);
        //? if <26 {
        builder.player().interactOn(trader, InteractionHand.MAIN_HAND);
        //?} else {
        /*builder.player().interactOn(trader, InteractionHand.MAIN_HAND, trader.position());
        *///?}
        helper.assertValueEqual(sentOffers(builder), List.of(LOCKED, Items.BOOK, Items.STICK), "offers in creative");
        builder.player().closeContainer();
        helper.assertTrue(trader.getOffers().size() == 3, "the trader should keep its offers");
        trader.discard();
        helper.succeed();
    }

    /** What the last list that went to the client sells, {@code null} when none went. */
    @Nullable
    private static List<Item> sentOffers(E2ePlayers.Joined joined) {
        joined.channel().runPendingTasks();
        List<Item> last = null;
        Object message;
        while ((message = joined.channel().readOutbound()) != null) {
            if (message instanceof ClientboundMerchantOffersPacket packet) {
                last = packet.getOffers().stream().map(offer -> offer.getResult().getItem()).toList();
            }
        }
        return last;
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void piglin_givesNothingLocked(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Piglin piglin = helper.spawnWithNoFreeWill(EntityType.PIGLIN, SPOT);
        Map<Item, Integer> all = Map.of(Items.STICK, 1, LOCKED, 1, Items.TURTLE_SCUTE, 40, Items.GHAST_TEAR, 1);
        helper.assertValueEqual(barter(helper, piglin), all, "a barter with nobody in sight");
        piglin.getBrain().setMemory(MemoryModuleType.NEAREST_VISIBLE_PLAYER, player);
        helper.assertValueEqual(barter(helper, piglin), Map.of(Items.STICK, 1, Items.RABBIT_HIDE, 41), "a barter without the stage");
        E2eSupport.grant(player, E2eStages.TRADES);
        helper.assertValueEqual(barter(helper, piglin), all, "a barter with the stage");
        piglin.discard();
        helper.succeed();
    }


    /** As {@code PiglinAi} rolls its own table. */
    private static Map<Item, Integer> barter(GameTestHelper helper, Piglin piglin) {
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(SWAPS);
        return amounts(table.getRandomItems(new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.THIS_ENTITY, piglin)
                .create(LootContextParamSets.PIGLIN_BARTER)));
    }

    /** The membrane is locked too, but nothing asks to take it out of loot. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void chest_givesTheReplacementOfALockedItem(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.assertValueEqual(chest(helper, player), Map.of(Items.STICK, 1, LOCKED, 1, Items.RABBIT_HIDE, 41), "a chest without the stage");
        E2eSupport.grant(player, E2eStages.TRADES);
        helper.assertValueEqual(chest(helper, player),
                Map.of(Items.STICK, 1, LOCKED, 1, Items.TURTLE_SCUTE, 40, Items.GHAST_TEAR, 1), "a chest with the stage");
        helper.succeed();
    }

    private static Map<Item, Integer> chest(GameTestHelper helper, ServerPlayer opener) {
        helper.setBlock(SPOT, Blocks.CHEST);
        //? if <26 {
        ChestBlockEntity chest = helper.getBlockEntity(SPOT);
        //?} else {
        /*ChestBlockEntity chest = helper.getBlockEntity(SPOT, ChestBlockEntity.class);
        *///?}
        chest.setLootTable(SWAPS, 1);
        chest.unpackLootTable(opener);
        List<ItemStack> found = new ArrayList<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            found.add(chest.getItem(slot));
        }
        Map<Item, Integer> amounts = amounts(found);
        chest.clearContent();
        helper.setBlock(SPOT, Blocks.AIR);
        return amounts;
    }

    private static Map<Item, Integer> amounts(List<ItemStack> stacks) {
        Map<Item, Integer> amounts = new HashMap<>();
        stacks.stream().filter(stack -> !stack.isEmpty()).forEach(stack -> amounts.merge(stack.getItem(), stack.getCount(), Integer::sum));
        return amounts;
    }
}
