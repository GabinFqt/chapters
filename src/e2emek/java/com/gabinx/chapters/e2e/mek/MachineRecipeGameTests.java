package com.gabinx.chapters.e2e.mek;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.UnenforcedRecipes;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.content.evaporation.EvaporationMultiblockData;
import mekanism.common.inventory.slot.FormulaicCraftingSlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.tile.machine.TileEntityElectrolyticSeparator;
import mekanism.common.tile.machine.TileEntityFormulaicAssemblicator;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Locked recipes in the machines of Mekanism, for whoever placed the machine. */
@GameTestHolder("chapters_mek")
@PrefixGameTestTemplate(false)
public class MachineRecipeGameTests {
    private static final ResourceLocation RECIPES = MekFixtures.id("machine_recipes");
    private static final ResourceLocation BRINE = MekFixtures.id("brine");
    /** Players join at 2, 2, 2, and nobody can place a block on themselves. */
    private static final BlockPos LEFT = new BlockPos(2, 2, 5);
    private static final BlockPos RIGHT = new BlockPos(5, 2, 5);
    /** A machine without upgrades takes 200 ticks. */
    private static final int ONE_OPERATION = 230;

    @GameTest(template = "empty", timeoutTicks = 900)
    public static void crusher_followsTheStagesOfItsOwner(GameTestHelper helper) {
        ServerPlayer without = MekFixtures.join(helper);
        ServerPlayer with = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(with, RECIPES);
        TileEntityMekanism refused = placeFull(helper, without, MekanismBlocks.CRUSHER.asItem(), LEFT);
        TileEntityMekanism free = placeFull(helper, with, MekanismBlocks.CRUSHER.asItem(), RIGHT);
        HopperBlockEntity hopper = hopperOver(helper, LEFT, new ItemStack(Items.COBBLESTONE, 4));
        hopperOver(helper, RIGHT, new ItemStack(Items.COBBLESTONE, 4));
        long energy = energy(refused);
        helper.startSequence()
                .thenIdle(ONE_OPERATION)
                .thenExecute(() -> {
                    helper.assertTrue(count(free, Items.GRAVEL) > 0, "the owner with the stage should get gravel");
                    helper.assertValueEqual(count(refused, Items.GRAVEL), 0, "gravel without the stage");
                    helper.assertValueEqual(
                            count(refused, Items.COBBLESTONE) + hopper.getItem(0).getCount(), 4, "cobblestone left");
                    helper.assertValueEqual(energy(refused), energy, "energy left");
                    E2eSupport.grant(without, RECIPES);
                })
                .thenWaitUntil(() -> helper.assertTrue(count(refused, Items.GRAVEL) > 0, "the stage should start the machine"))
                .thenSucceed();
    }

    /** The rule for a player who has the stage while the owner has not, and the result slot for the reverse. */
    @GameTest(template = "empty", timeoutTicks = 900)
    public static void machine_worksForAUserAndKeepsWhatIsLockedForAnother(GameTestHelper helper) {
        ServerPlayer owner = MekFixtures.join(helper);
        ServerPlayer advanced = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(advanced, RECIPES);
        TileEntityMekanism crusher = placeFull(helper, owner, MekanismBlocks.CRUSHER.asItem(), LEFT);
        BlockPos at = helper.absolutePos(LEFT);
        advanced.gameMode.useItemOn(advanced, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
        hopperOver(helper, LEFT, new ItemStack(Items.COBBLESTONE, 4));

        IInventorySlot output = crusher.getInventorySlots(null).stream()
                .filter(OutputInventorySlot.class::isInstance).findFirst().orElseThrow();
        output.setStack(new ItemStack(Items.BLUE_DYE));
        MekFixtures.open(helper, owner, crusher);
        MekFixtures.clickWith(owner, output, ItemStack.EMPTY);
        helper.assertTrue(output.getStack().is(Items.BLUE_DYE), "a result that is locked for the player should stay");
        output.setStack(ItemStack.EMPTY);
        owner.closeContainer();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(count(crusher, Items.GRAVEL) > 0, "it should work for whoever used it"))
                .thenSucceed();
    }

    /**
     * Several recipes at once, on the copies that Mekanism makes of the furnace recipes. Only Mekanism knows the owner, as
     * for a machine that stood there before Chapters looked at it, and the owner leaves while the factory holds the recipe.
     */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void smeltingFactory_followsTheOwnerThatMekanismKnows(GameTestHelper helper) {
        ServerPlayer without = MekFixtures.join(helper);
        ServerPlayer with = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(with, RECIPES);
        TileEntityFactory<?> refused = upgradedSmelter(helper, without, LEFT);
        TileEntityFactory<?> free = upgradedSmelter(helper, with, RIGHT);
        helper.startSequence()
                .thenIdle(30)
                .thenExecute(() -> E2eSupport.logOut(without))
                .thenIdle(ONE_OPERATION)
                .thenExecute(() -> {
                    helper.assertTrue(count(free, Items.LIME_DYE) > 0, "the owner with the stage should get lime dye");
                    helper.assertValueEqual(count(refused, Items.LIME_DYE), 0, "lime dye without the stage");
                    helper.assertValueEqual(count(refused, Items.SEA_PICKLE), 4, "sea pickles left");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void separator_doesNotMakeALockedChemical(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityElectrolyticSeparator separator =
                (TileEntityElectrolyticSeparator) placeFull(helper, player, MekanismBlocks.ELECTROLYTIC_SEPARATOR.asItem(), LEFT);
        separator.fluidTank.setStack(new FluidStack(Fluids.WATER, 1000));
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    helper.assertTrue(separator.leftTank.isEmpty() && separator.rightTank.isEmpty(), "no gas without the stage");
                    helper.assertValueEqual(separator.fluidTank.getFluidAmount(), 1000, "water left");
                    E2eSupport.grant(player, MekFixtures.HYDROGEN_STAGE);
                })
                .thenWaitUntil(() -> helper.assertFalse(separator.leftTank.isEmpty(), "the stage should start the machine"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void assemblicator_refusesALockedCraftingRecipe(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityFormulaicAssemblicator machine =
                (TileEntityFormulaicAssemblicator) placeFull(helper, player, MekanismBlocks.FORMULAIC_ASSEMBLICATOR.asItem(), LEFT);
        List<IInventorySlot> grid = machine.getInventorySlots(null).stream().filter(FormulaicCraftingSlot.class::isInstance).toList();
        grid.get(1).setStack(new ItemStack(Items.AMETHYST_SHARD));
        grid.get(4).setStack(new ItemStack(Items.COPPER_INGOT));
        grid.get(7).setStack(new ItemStack(Items.COPPER_INGOT));
        helper.assertFalse(machine.craftSingle(), "a locked recipe should not be crafted");
        helper.assertValueEqual(count(machine, Items.COPPER_INGOT), 2, "copper left");
        E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
        helper.assertTrue(machine.craftSingle(), "the stage should open the recipe");
        helper.assertValueEqual(count(machine, Items.SPYGLASS), 1, "spyglasses");
        helper.succeed();
    }

    /** By itself it tries a finished craft on every tick. The refusal it remembers must not outlive the stage. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void assemblicator_craftsByItselfOnceTheStageIsThere(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityFormulaicAssemblicator machine =
                (TileEntityFormulaicAssemblicator) placeFull(helper, player, MekanismBlocks.FORMULAIC_ASSEMBLICATOR.asItem(), LEFT);
        List<IInventorySlot> grid = machine.getInventorySlots(null).stream().filter(FormulaicCraftingSlot.class::isInstance).toList();
        grid.get(1).setStack(new ItemStack(Items.AMETHYST_SHARD));
        grid.get(4).setStack(new ItemStack(Items.COPPER_INGOT));
        grid.get(7).setStack(new ItemStack(Items.COPPER_INGOT));
        ItemStack formula = MekanismItems.CRAFTING_FORMULA.asStack();
        machine.getInventorySlots(null).stream().filter(slot -> slot.isItemValid(formula) && slot.getLimit(formula) == 1)
                .findFirst().orElseThrow().setStack(formula);
        machine.encodeFormula();
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(machine::nextMode)
                .thenIdle(80)
                .thenExecute(() -> {
                    helper.assertTrue(machine.getOperatingTicks() >= machine.getTicksRequired(), "the craft should be ready");
                    helper.assertValueEqual(count(machine, Items.SPYGLASS), 0, "spyglasses without the stage");
                    E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertValueEqual(count(machine, Items.SPYGLASS), 1, "spyglasses with the stage"))
                .thenSucceed();
    }

    /** A multiblock has no block of its own to ask: whoever placed the controller counts. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void evaporationTower_belongsToWhoPlacedTheController(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        BlockPos corner = new BlockPos(2, 1, 2);
        BlockPos controllerPos = corner.offset(1, 1, 0);
        TileEntityThermalEvaporationController controller = (TileEntityThermalEvaporationController) placeMachine(
                helper, player, MekanismBlocks.THERMAL_EVAPORATION_CONTROLLER.asItem(), controllerPos);
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(3, 2, 3))) {
            BlockPos at = pos.subtract(corner);
            boolean inside = at.getX() % 3 != 0 && at.getZ() % 3 != 0 && at.getY() > 0;
            helper.setBlock(pos, inside ? Blocks.AIR
                    : pos.equals(controllerPos) ? helper.getBlockState(pos).getBlock()
                    : MekanismBlocks.THERMAL_EVAPORATION_BLOCK.value());
        }
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(controller.getMultiblock().isFormed(), "the tower should form"))
                .thenExecute(() -> fillAndHeat(controller.getMultiblock()))
                .thenIdle(60)
                .thenExecute(() -> {
                    helper.assertTrue(controller.getMultiblock().outputTank.isEmpty(), "no brine without the stage");
                    helper.assertValueEqual(controller.getMultiblock().inputTank.getFluidAmount(), 1000, "water left");
                    E2eSupport.grant(player, BRINE);
                    fillAndHeat(controller.getMultiblock());
                })
                .thenWaitUntil(() -> helper.assertFalse(
                        controller.getMultiblock().outputTank.isEmpty(), "the stage should start the tower"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gatedRecipeTypes_areNotReportedAsOpen(GameTestHelper helper) {
        helper.assertTrue(UnenforcedRecipes.found().keySet().stream().noneMatch(type -> type.startsWith("mekanism:")),
                "machines that ask are not open, found " + UnenforcedRecipes.found());
        helper.succeed();
    }

    private static void fillAndHeat(EvaporationMultiblockData tower) {
        tower.inputTank.setStack(new FluidStack(Fluids.WATER, 1000));
        tower.heatCapacitor.handleHeat(tower.heatCapacitor.getHeatCapacity() * 2000);
    }

    private static TileEntityMekanism placeMachine(GameTestHelper helper, ServerPlayer player, Item block, BlockPos pos) {
        BlockPos at = E2eSupport.placeAs(helper, player, block, pos);
        return (TileEntityMekanism) helper.getLevel().getBlockEntity(at);
    }

    private static TileEntityMekanism placeFull(GameTestHelper helper, ServerPlayer player, Item block, BlockPos pos) {
        TileEntityMekanism machine = placeMachine(helper, player, block, pos);
        charge(machine);
        return machine;
    }

    private static TileEntityFactory<?> upgradedSmelter(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        placeMachine(helper, player, MekanismBlocks.ENERGIZED_SMELTER.asItem(), pos);
        BlockPos at = helper.absolutePos(pos);
        ItemStack installer = MekanismItems.BASIC_TIER_INSTALLER.asStack();
        installer.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, installer,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
        TileEntityFactory<?> factory = (TileEntityFactory<?>) helper.getLevel().getBlockEntity(at);
        helper.assertTrue(player.getUUID().equals(MachineGate.getOwner(factory)), "whoever uses the installer places the factory");
        factory.removeData(ChaptersRegistries.MACHINE_OWNER);
        charge(factory);
        factory.getInventorySlots(Direction.UP).getFirst().setStack(new ItemStack(Items.SEA_PICKLE, 4));
        helper.assertValueEqual(count(factory, Items.SEA_PICKLE), 4, "sea pickles in the factory");
        return factory;
    }

    private static HopperBlockEntity hopperOver(GameTestHelper helper, BlockPos machine, ItemStack stack) {
        helper.setBlock(machine.above(), Blocks.HOPPER);
        HopperBlockEntity hopper = helper.getBlockEntity(machine.above());
        hopper.setItem(0, stack);
        return hopper;
    }

    private static void charge(TileEntityMekanism machine) {
        machine.getEnergyContainers(null).forEach(container -> container.setEnergy(container.getMaxEnergy()));
    }

    private static long energy(TileEntityMekanism machine) {
        return machine.getEnergyContainers(null).getFirst().getEnergy();
    }

    private static int count(TileEntityMekanism machine, Item item) {
        return machine.getInventorySlots(null).stream()
                .map(IInventorySlot::getStack)
                .filter(stack -> stack.is(item))
                .mapToInt(ItemStack::getCount)
                .sum();
    }
}
