package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.MerchantTrades;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.message.LockLine;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

//? if <26 {
import net.minecraft.world.item.EnchantedBookItem;
//?} else {
/*import net.minecraft.world.item.enchantment.EnchantmentHelper;
*///?}

/** Locks on enchantments: on what carries one, on the anvil and in the enchanting table. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class EnchantmentGameTests {
    private static final BlockPos TABLE = new BlockPos(3, 2, 3);
    private static final ResourceLocation ALL_BUT_ONE = ResourceLocation.fromNamespaceAndPath("chapters", "e2e_enchanting");

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedEnchantment_locksWhatCarriesIt(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack boots = boots(helper, Enchantments.FROST_WALKER);
        ItemStack book = book(helper, Enchantments.FROST_WALKER);
        ItemStack other = boots(helper, Enchantments.UNBREAKING);
        helper.assertTrue(ChaptersAPI.isItemLocked(player, boots) && ChaptersAPI.isItemLocked(player, book),
                "boots and a book with the enchantment should be locked");
        helper.assertFalse(ChaptersAPI.isItemLocked(player, other), "another enchantment should be free");
        helper.assertTrue(LockResolver.isUseLocked(player, boots), "the boots should not work");

        ItemEntity onGround = new ItemEntity(helper.getLevel(), player.getX(), player.getY(), player.getZ(), boots.copy());
        onGround.playerTouch(player);
        helper.assertFalse(onGround.isRemoved(), "the boots should stay on the ground");
        player.getInventory().setItem(3, book.copy());
        player.getInventory().setItem(4, other.copy());
        player.setItemSlot(EquipmentSlot.FEET, boots.copy());
        E2eSupport.settle(player);
        helper.assertTrue(player.getInventory().getItem(3).isEmpty(), "the book should leave the inventory");
        helper.assertFalse(player.getInventory().getItem(4).isEmpty(), "the other boots should stay");
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.FEET).isEmpty(), "the boots should come off");

        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), book, 9, 1, 0));
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), other, 9, 1, 0));
        helper.assertTrue(MerchantTrades.offeredTo(player, offers).size() == 1, "a librarian should not sell the book");

        try {
            LockIndex sent = EncodedLockIndex.decode(EncodedLockIndex.of(StageManager.get().book().index()).bytes()).index();
            ClientStageIndices.replace(sent, helper.getLevel().registryAccess());
            helper.assertTrue(LockLine.of(boots) != null && LockLine.of(other) == null, "the tooltip should follow the enchantment");
            var hidden = ClientStageIndices.hidden(RegistryContentCatalog.INSTANCE);
            helper.assertTrue(hidden.hides(book) && !hidden.hides(book(helper, Enchantments.UNBREAKING)),
                    "a recipe viewer should hide this book alone");
        } finally {
            ClientStageIndices.replace(LockIndex.EMPTY);
        }

        E2eSupport.grant(player, E2eStages.ENCHANT);
        helper.assertFalse(ChaptersAPI.isItemLocked(player, boots), "the stage should open the boots");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void anvil_doesNotAddALockedEnchantment(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack plain = new ItemStack(Items.IRON_BOOTS);
        ItemStack locked = book(helper, Enchantments.FROST_WALKER);
        helper.assertTrue(anvil(player, plain, locked, null).isEmpty(), "the anvil should refuse the locked enchantment");
        helper.assertFalse(anvil(player, plain, book(helper, Enchantments.UNBREAKING), null).isEmpty(), "and do any other");
        helper.assertFalse(anvil(player, boots(helper, Enchantments.FROST_WALKER), ItemStack.EMPTY, "Old").isEmpty(),
                "boots that have it already should still take a name");
        E2eSupport.grant(player, E2eStages.ENCHANT);
        helper.assertFalse(anvil(player, plain, locked, null).isEmpty(), "the stage should open the anvil");
        helper.succeed();
    }

    /** An empty result looks like a wrong pair. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 60)
    public static void lockedAnvil_tellsThePlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined smith = E2ePlayers.join(helper, false);
        // The game closes the menu of a block that is not there on the next tick, and an anvil falls.
        helper.getLevel().setBlockAndUpdate(smith.player().blockPosition().below(), Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(smith.player().blockPosition(), Blocks.ANVIL.defaultBlockState());
        AnvilMenu menu = new AnvilMenu(1, smith.player().getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), smith.player().blockPosition()));
        smith.player().containerMenu = menu;
        smith.drainActionBar();
        menu.getSlot(0).set(new ItemStack(Items.IRON_BOOTS));
        menu.getSlot(1).set(book(helper, Enchantments.FROST_WALKER));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(smith.drainActionBar().equals(List.of("chapters.refused.craft")), "the anvil should say it once");
            helper.succeed();
        });
    }

    private static ItemStack anvil(ServerPlayer player, ItemStack left, ItemStack right, String name) {
        AnvilMenu menu = new AnvilMenu(1, player.getInventory());
        menu.getSlot(0).set(left.copy());
        menu.getSlot(1).set(right.copy());
        if (name != null) {
            menu.setItemName(name);
        }
        return menu.getSlot(2).getItem();
    }

    /** Own batch: nearly every enchantment is locked meanwhile. */
    @GameTest(template = "empty", batch = "chaptersenchanting", timeoutTicks = 80)
    public static void enchantingTable_drawsFromWhatIsOpen(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        player.giveExperienceLevels(1000);
        try {
            define("{\"enchantments\": [\"#minecraft:in_enchanting_table\", \"!minecraft:unbreaking\"]}");
            //? if <26 {
            helper.assertValueEqual(enchantOften(helper, player), Set.of(Enchantments.UNBREAKING.location()),
                    "clues and enchantments without the stage");
            //?} else {
            /*helper.assertValueEqual(enchantOften(helper, player), Set.of(Enchantments.UNBREAKING.identifier()),
                    "clues and enchantments without the stage");
            *///?}
            E2eSupport.grant(player, ALL_BUT_ONE);
            //? if <26 {
            helper.assertTrue(enchantOften(helper, player).contains(Enchantments.EFFICIENCY.location()),
                    "the stage should bring the others back");
            //?} else {
            /*helper.assertTrue(enchantOften(helper, player).contains(Enchantments.EFFICIENCY.identifier()),
                    "the stage should bring the others back");
            *///?}
        } finally {
            E2eSupport.revoke(player, ALL_BUT_ONE);
            define("{}");
        }
        helper.succeed();
    }

    /** What forty new draws show and give. */
    private static Set<ResourceLocation> enchantOften(GameTestHelper helper, ServerPlayer player) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Set<ResourceLocation> seen = new HashSet<>();
        for (int i = 0; i < 40; i++) {
            player.onEnchantmentPerformed(ItemStack.EMPTY, 0);
            EnchantmentMenu menu = new EnchantmentMenu(
                    1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(TABLE)));
            menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 64));
            menu.getSlot(0).set(new ItemStack(Items.IRON_PICKAXE));
            for (int clue : menu.enchantClue) {
                if (clue >= 0) {
                    //? if <26 {
                    seen.add(registry.getHolder(clue).orElseThrow().key().location());
                    //?} else {
                    /*seen.add(registry.asHolderIdMap().byIdOrThrow(clue).getKey().identifier());
                    *///?}
                }
            }
            menu.clickMenuButton(player, 2);
            //? if <26 {
            menu.getSlot(0).getItem().getTagEnchantments().keySet().forEach(got -> seen.add(got.getKey().location()));
            //?} else {
            /*menu.getSlot(0).getItem().getTagEnchantments().keySet().forEach(got -> seen.add(got.getKey().identifier()));
            *///?}
        }
        return seen;
    }

    private static void define(String json) {
        StageManager.get().updateFiles(Map.of(ALL_BUT_ONE, JsonParser.parseString(json).getAsJsonObject()));
    }

    private static ItemStack boots(GameTestHelper helper, ResourceKey<Enchantment> enchantment) {
        ItemStack boots = new ItemStack(Items.IRON_BOOTS);
        boots.enchant(holder(helper, enchantment), 1);
        return boots;
    }

    private static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> enchantment) {
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder(helper, enchantment), 1));
    }

    private static Holder<Enchantment> holder(GameTestHelper helper, ResourceKey<Enchantment> enchantment) {
        //? if <26 {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment);
        //?} else {
        /*return helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment);
        *///?}
    }
}
