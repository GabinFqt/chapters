package com.gabinx.chapters.e2e.farmers;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.hook.HookCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity;

/**
 * The cooking pot of Farmer's Delight, which Chapters knows nothing about. It keeps a {@code CachedCheck}, like most
 * machines, and ticks by itself here: rice cooks in 100 ticks.
 */
@GameTestHolder("chapters_farmers")
@PrefixGameTestTemplate(false)
public class CookingPotGameTests {
    private static final ResourceLocation KITCHEN = ResourceLocation.fromNamespaceAndPath("chapters_farmers", "kitchen");
    private static final String COOKING = "farmersdelight:cooking";
    private static final BlockPos FIRST = new BlockPos(2, 2, 5);
    private static final BlockPos SECOND = new BlockPos(5, 2, 5);
    private static final int COOKED = 130;

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "farmers_locked", timeoutTicks = 400)
    public static void pot_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        // Open in a new world, held in one that a run before this one left: the world remembers it.
        helper.assertTrue(UnenforcedRecipes.found().containsKey(COOKING)
                != UnenforcedRecipes.heldByGenericGate().containsKey(COOKING), "the report should count the type once");
        ServerPlayer without = E2ePlayers.join(helper).player();
        ServerPlayer with = E2ePlayers.join(helper).player();
        E2eSupport.grant(with, KITCHEN);
        CookingPotBlockEntity locked = placePot(helper, without, FIRST);
        CookingPotBlockEntity open = placePot(helper, with, SECOND);
        helper.startSequence()
                .thenIdle(COOKED)
                .thenExecute(() -> {
                    helper.assertTrue(open.getMeal().is(item("cooked_rice")), "the pot of a player with the stage should cook");
                    helper.assertTrue(locked.getMeal().isEmpty(), "the other should not");
                    helper.assertTrue(locked.getInventory().getStackInSlot(0).getCount() == 1, "nor lose what is in it");
                    helper.assertFalse(UnenforcedRecipes.found().containsKey(COOKING), "the report should drop the type");
                    helper.assertTrue(UnenforcedRecipes.heldByGenericGate().containsKey(COOKING), "and call it covered");
                    E2eSupport.grant(without, KITCHEN);
                })
                .thenIdle(COOKED)
                .thenExecute(() -> helper.assertTrue(locked.getMeal().is(item("cooked_rice")), "the stage should open the recipe"))
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "farmers_option", timeoutTicks = 400)
    public static void pot_isFreeWithoutTheOption(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        CookingPotBlockEntity pot = placePot(helper, E2ePlayers.join(helper).player(), FIRST);
        ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(false);
        helper.runAfterDelay(COOKED, () -> {
            ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(true);
            helper.assertTrue(pot.getMeal().is(item("cooked_rice")), "lockMachinesOfOtherMods = false should let every pot cook");
            helper.succeed();
        });
    }

    private static CookingPotBlockEntity placePot(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        BlockPos pos = E2eSupport.placeAs(helper, player, item("cooking_pot"), at);
        helper.setBlock(at.below(), Blocks.MAGMA_BLOCK);
        CookingPotBlockEntity pot = (CookingPotBlockEntity) helper.getLevel().getBlockEntity(pos);
        pot.getInventory().setStackInSlot(0, new ItemStack(item("rice")));
        return pot;
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("farmersdelight", path));
    }
}
