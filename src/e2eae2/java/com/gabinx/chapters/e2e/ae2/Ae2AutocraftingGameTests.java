package com.gabinx.chapters.e2e.ae2;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.menu.MenuOpener;
import appeng.menu.SlotSemantics;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.items.PatternEncodingTermMenu;
import appeng.parts.encoding.PatternEncodingTerminalPart;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.concurrent.Future;

//? if >=26 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}

/** Crafts that no player makes: a network plans them, and a Molecular Assembler finds the recipe by its id. */
@GameTestHolder("chapters_ae2")
@PrefixGameTestTemplate(false)
public class Ae2AutocraftingGameTests {
    private static final BlockPos CABLE = new BlockPos(3, 2, 3);
    private static final BlockPos PROVIDER = CABLE.north();
    private static final BlockPos ASSEMBLER = PROVIDER.north();

    /** The network says that the spyglass is missing, and keeps the ingredients. The stage alone changes that. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void network_doesNotPlanALockedRecipe(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        Network network = new Network(helper, owner, owner);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(network.isReady(), "the network should start"))
                .thenExecuteAfter(5, () -> network.plan(owner))
                .thenWaitUntil(() -> helper.assertTrue(network.plan.isDone(), "the plan should end"))
                .thenExecute(() -> {
                    ICraftingPlan plan = network.plan.resultNow();
                    helper.assertTrue(plan.simulation() && plan.missingItems().get(AEItemKey.of(Items.SPYGLASS)) == 1,
                            "a locked spyglass should be missing");
                    helper.assertFalse(network.grid().getCraftingService().isCraftable(AEItemKey.of(Items.SPYGLASS)),
                            "the terminal should not offer it");
                    helper.assertTrue(network.stored(Items.COPPER_INGOT) == 64, "nothing should be used up");
                    E2eSupport.grant(owner, E2eStages.RECIPE_SPYGLASS);
                })
                .thenExecuteAfter(3, () -> network.plan(owner))
                .thenWaitUntil(() -> helper.assertTrue(network.plan.isDone(), "the second plan should end"))
                .thenExecute(() -> network.submit(helper, owner))
                .thenWaitUntil(() -> helper.assertTrue(network.stored(Items.SPYGLASS) == 1, "the stage should open the recipe"))
                .thenExecute(() -> E2eSupport.revoke(owner, E2eStages.RECIPE_SPYGLASS))
                .thenExecuteAfter(3, () -> helper.assertFalse(
                        network.grid().getCraftingService().isCraftable(AEItemKey.of(Items.SPYGLASS)),
                        "without the stage the network should not offer it any more"))
                .thenSucceed();
    }

    /** The pattern is from a player with the stage, and the machine that crafts is from another one. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void assembler_refusesWhatItsOwnerMayNotCraft(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer with = E2ePlayers.join(helper).player();
        ServerPlayer without = E2ePlayers.join(helper).player();
        E2eSupport.grant(with, E2eStages.RECIPE_SPYGLASS);
        Network network = new Network(helper, with, without);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(network.isReady(), "the network should start"))
                .thenExecuteAfter(5, () -> network.plan(with))
                .thenWaitUntil(() -> helper.assertTrue(network.plan.isDone(), "the plan should end"))
                .thenExecute(() -> network.submit(helper, with))
                .thenExecuteAfter(60, () -> {
                    helper.assertTrue(network.stored(Items.SPYGLASS) == 0, "the assembler should not craft it");
                    helper.assertTrue(network.assembler.getInternalInventory().isEmpty(), "nor take the ingredients");
                    E2eSupport.grant(without, E2eStages.RECIPE_SPYGLASS);
                })
                .thenWaitUntil(() -> helper.assertTrue(network.stored(Items.SPYGLASS) == 1, "the stage should let the job go on"))
                .thenSucceed();
    }

    /** A pattern in the assembler itself, and its ingredients from a hopper: no network plans anything. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void assembler_withItsOwnPattern_waitsForTheStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        MolecularAssemblerBlockEntity assembler = (MolecularAssemblerBlockEntity) helper.getLevel().getBlockEntity(
                E2eSupport.placeAs(helper, owner, AEBlocks.MOLECULAR_ASSEMBLER.asItem(), ASSEMBLER));
        helper.setBlock(ASSEMBLER.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        assembler.getInternalInventory().setItemDirect(10, spyglassPattern(helper));
        assembler.getInternalInventory().setItemDirect(1, new ItemStack(Items.AMETHYST_SHARD));
        assembler.getInternalInventory().setItemDirect(4, new ItemStack(Items.COPPER_INGOT));
        assembler.getInternalInventory().setItemDirect(7, new ItemStack(Items.COPPER_INGOT));
        helper.startSequence()
                .thenExecuteAfter(80, () -> {
                    helper.assertTrue(assembler.getInternalInventory().getStackInSlot(4).is(Items.COPPER_INGOT)
                            && assembler.getInternalInventory().getStackInSlot(9).isEmpty(), "the assembler should wait");
                    E2eSupport.grant(owner, E2eStages.RECIPE_SPYGLASS);
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        assembler.getInternalInventory().getStackInSlot(9).is(Items.SPYGLASS), "the stage should start it"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void encodingTerminal_writesNoLockedPattern(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        BlockPos cable = helper.absolutePos(CABLE);
        helper.setBlock(CABLE.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        PartHelper.setPart(helper.getLevel(), cable, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        PatternEncodingTerminalPart terminal =
                PartHelper.setPart(helper.getLevel(), cable, Direction.NORTH, player, AEParts.PATTERN_ENCODING_TERMINAL.get());
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(terminal.isActive(), "the network should start"))
                .thenExecute(() -> {
                    helper.assertTrue(MenuOpener.open(PatternEncodingTermMenu.TYPE, player, MenuLocators.forPart(terminal)),
                            "the menu should open");
                    PatternEncodingTermMenu menu = (PatternEncodingTermMenu) player.containerMenu;
                    terminal.getLogic().getBlankPatternInv().setItemDirect(0, AEItems.BLANK_PATTERN.stack(4));
                    ItemStack[] grid = spyglassGrid();
                    for (int slot = 0; slot < grid.length; slot++) {
                        terminal.getLogic().getEncodedInputInv().setStack(slot, GenericStack.fromItemStack(grid[slot]));
                    }
                    menu.encode();
                    helper.assertTrue(menu.getSlots(SlotSemantics.ENCODED_PATTERN).getFirst().getItem().isEmpty(),
                            "a locked recipe should give no pattern");
                    helper.assertTrue(terminal.getLogic().getBlankPatternInv().getStackInSlot(0).getCount() == 4,
                            "nor use up a blank one");
                    E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
                    menu.encode();
                    helper.assertTrue(PatternDetailsHelper.isEncodedPattern(
                            menu.getSlots(SlotSemantics.ENCODED_PATTERN).getFirst().getItem()), "the stage should open the recipe");
                })
                .thenSucceed();
    }

    private static ItemStack[] spyglassGrid() {
        ItemStack[] grid = new ItemStack[9];
        Arrays.fill(grid, ItemStack.EMPTY);
        grid[1] = new ItemStack(Items.AMETHYST_SHARD);
        grid[4] = new ItemStack(Items.COPPER_INGOT);
        grid[7] = new ItemStack(Items.COPPER_INGOT);
        return grid;
    }

    @SuppressWarnings("unchecked")
    private static ItemStack spyglassPattern(GameTestHelper helper) {
        //? if <26 {
        RecipeHolder<CraftingRecipe> recipe = (RecipeHolder<CraftingRecipe>) helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace("spyglass")).orElseThrow();
        //?} else {
        /*RecipeHolder<CraftingRecipe> recipe = (RecipeHolder<CraftingRecipe>) helper.getLevel().getRecipeManager()
                .byKey(ResourceKey.create(Registries.RECIPE, ResourceLocation.withDefaultNamespace("spyglass"))).orElseThrow();
        *///?}
        return PatternDetailsHelper.encodeCraftingPattern(recipe, spyglassGrid(), new ItemStack(Items.SPYGLASS), false, false);
    }

    /** A drive with the ingredients, a crafting processor, and a provider with one pattern next to an assembler. */
    private static final class Network {
        private final GameTestHelper helper;
        private final DriveBlockEntity drive;
        private final PatternProviderBlockEntity provider;
        private final MolecularAssemblerBlockEntity assembler;
        private Future<ICraftingPlan> plan;

        Network(GameTestHelper helper, ServerPlayer ofPattern, ServerPlayer ofAssembler) {
            this.helper = helper;
            BlockPos cable = helper.absolutePos(CABLE);
            helper.setBlock(CABLE.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
            helper.setBlock(CABLE.west(), AEBlocks.DRIVE.block());
            helper.setBlock(CABLE.south(), AEBlocks.CRAFTING_STORAGE_1K.block());
            drive = (DriveBlockEntity) helper.getLevel().getBlockEntity(cable.west());
            drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
            PartHelper.setPart(helper.getLevel(), cable, null, ofPattern, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
            provider = (PatternProviderBlockEntity) helper.getLevel().getBlockEntity(
                    E2eSupport.placeAs(helper, ofPattern, AEBlocks.PATTERN_PROVIDER.asItem(), PROVIDER));
            assembler = (MolecularAssemblerBlockEntity) helper.getLevel().getBlockEntity(
                    E2eSupport.placeAs(helper, ofAssembler, AEBlocks.MOLECULAR_ASSEMBLER.asItem(), ASSEMBLER));
        }

        /** Fills it at the first call that finds it running. */
        boolean isReady() {
            if (!drive.getMainNode().isActive() || !provider.getMainNode().isActive() || !assembler.getMainNode().isActive()
                    || grid().getCraftingService().getCpus().isEmpty() || grid() != provider.getMainNode().getGrid()) {
                return false;
            }
            insert(Items.COPPER_INGOT);
            insert(Items.AMETHYST_SHARD);
            provider.getLogic().getPatternInv().setItemDirect(0, spyglassPattern(helper));
            return true;
        }

        private void insert(Item item) {
            grid().getStorageService().getInventory().insert(
                    AEItemKey.of(item), 64, Actionable.MODULATE, IActionSource.ofMachine(drive));
        }

        IGrid grid() {
            return drive.getMainNode().getGrid();
        }

        void plan(ServerPlayer player) {
            plan = grid().getCraftingService().beginCraftingCalculation(helper.getLevel(),
                    () -> IActionSource.ofPlayer(player, drive), AEItemKey.of(Items.SPYGLASS), 1, CalculationStrategy.REPORT_MISSING_ITEMS);
        }

        void submit(GameTestHelper helper, ServerPlayer player) {
            var result = grid().getCraftingService().submitJob(
                    plan.resultNow(), null, null, false, IActionSource.ofPlayer(player, drive));
            helper.assertTrue(result.successful(), "the job should start: " + result.errorCode());
        }

        long stored(Item item) {
            return grid().getStorageService().getInventory().extract(
                    AEItemKey.of(item), 1000, Actionable.SIMULATE, IActionSource.ofMachine(drive));
        }
    }
}
