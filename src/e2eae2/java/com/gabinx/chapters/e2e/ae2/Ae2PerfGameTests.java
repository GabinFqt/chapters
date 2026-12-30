package com.gabinx.chapters.e2e.ae2;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.core.definitions.AEBlocks;
import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.ae2.Ae2Crafts;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.stage.OwnerRevision;
import com.gabinx.chapters.stage.ServerState;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

//? if >=26 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}

/** What a login and a stage change cost on a server with many Pattern Providers. In its own batch: it measures time. */
@GameTestHolder("chapters_ae2")
@PrefixGameTestTemplate(false)
public class Ae2PerfGameTests {
    private static final int PROVIDERS = 200;
    private static final int PATTERNS = 9;
    private static final int ROUNDS = 101;

    @GameTest(template = "empty", batch = "chapters_ae2_perf", timeoutTicks = 600)
    public static void manyProviders_areCheapWhenStagesChange(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        List<PatternProviderBlockEntity> providers = new ArrayList<>();
        for (int i = 0; i < PROVIDERS; i++) {
            BlockPos pos = helper.absolutePos(new BlockPos(i % 5, 2 + i / 25, i / 5 % 5));
            helper.getLevel().setBlock(pos, AEBlocks.PATTERN_PROVIDER.block().defaultBlockState(), 3);
            PatternProviderBlockEntity provider = (PatternProviderBlockEntity) helper.getLevel().getBlockEntity(pos);
            provider.getMainNode().setOwningPlayer(owner);
            providers.add(provider);
        }
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        providers.stream().allMatch(provider -> provider.getMainNode().getNode() != null), "the network should start"))
                .thenExecute(() -> {
                    ItemStack pattern = spyglassPattern(helper);
                    for (PatternProviderBlockEntity provider : providers) {
                        for (int slot = 0; slot < PATTERNS; slot++) {
                            provider.getLogic().getPatternInv().setItemDirect(slot, pattern.copy());
                        }
                    }
                })
                .thenExecuteAfter(5, () -> {
                    //? if <26 {
                    helper.assertTrue(knownProviders() == PROVIDERS, "every provider should be known, found " + knownProviders());
                    //?} else {
                    /*long known = known(providers);
                    helper.assertTrue(known == PROVIDERS, "every provider should be known, found " + known);
                    *///?}
                    double idle = medianMicros(() -> { });
                    double login = medianMicros(OwnerRevision::next);
                    boolean[] has = new boolean[1];
                    double ownStage = medianMicros(() -> {
                        has[0] = !has[0];
                        if (has[0]) {
                            E2eSupport.grant(owner, E2eStages.RECIPE_SPYGLASS);
                        } else {
                            E2eSupport.revoke(owner, E2eStages.RECIPE_SPYGLASS);
                        }
                    });
                    Chapters.LOGGER.info("AE2 benchmark, {} providers with {} patterns: tick {} us, somebody else changes {} us,"
                            + " the owner gets or loses the stage {} us", PROVIDERS, PATTERNS, idle, login, ownStage);
                })
                .thenSucceed();
    }

    /** Only these: the tests run in any order, and others leave providers behind. */
    //? if <26 {
    private static int knownProviders() {
    //?} else {
    /*private static long known(List<PatternProviderBlockEntity> providers) {
    *///?}
        try {
            Field server = Ae2Crafts.class.getDeclaredField("OF_THE_SERVER");
            Field offers = Ae2Crafts.class.getDeclaredField("offers");
            server.setAccessible(true);
            offers.setAccessible(true);
            //? if <26 {
            return ((Map<?, ?>) offers.get(((ServerState.Part<?>) server.get(null)).get())).size();
            //?} else {
            /*Map<?, ?> known = (Map<?, ?>) offers.get(((ServerState.Part<?>) server.get(null)).get());
            return providers.stream().filter(provider -> known.containsKey(provider.getMainNode().getNode())).count();
            *///?}
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The time of the tick after each change, not of the change itself. */
    private static double medianMicros(Runnable change) {
        long[] nanos = new long[ROUNDS];
        try {
            Method tick = Ae2Crafts.class.getDeclaredMethod("onServerTick");
            tick.setAccessible(true);
            for (int round = 0; round < ROUNDS; round++) {
                change.run();
                long start = System.nanoTime();
                tick.invoke(null);
                nanos[round] = System.nanoTime() - start;
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        Arrays.sort(nanos);
        return nanos[ROUNDS / 2] / 1e3;
    }

    @SuppressWarnings("unchecked")
    private static ItemStack spyglassPattern(GameTestHelper helper) {
        ItemStack[] grid = new ItemStack[9];
        Arrays.fill(grid, ItemStack.EMPTY);
        grid[1] = new ItemStack(Items.AMETHYST_SHARD);
        grid[4] = new ItemStack(Items.COPPER_INGOT);
        grid[7] = new ItemStack(Items.COPPER_INGOT);
        //? if <26 {
        RecipeHolder<CraftingRecipe> recipe = (RecipeHolder<CraftingRecipe>) helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace("spyglass")).orElseThrow();
        //?} else {
        /*RecipeHolder<CraftingRecipe> recipe = (RecipeHolder<CraftingRecipe>) helper.getLevel().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, ResourceLocation.withDefaultNamespace("spyglass"))).orElseThrow();
        *///?}
        return PatternDetailsHelper.encodeCraftingPattern(recipe, grid, new ItemStack(Items.SPYGLASS), false, false);
    }
}
