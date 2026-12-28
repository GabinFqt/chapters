package com.gabinx.chapters.e2e.mek;

import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.stage.ChemicalInteractionActor;
import mekanism.api.Action;
import mekanism.api.chemical.ISidedChemicalHandler;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.network.to_server.PacketDropperUse.DropperAction;
import mekanism.common.network.to_server.PacketDropperUse.TankType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismChemicals;
import mekanism.common.tile.TileEntityChemicalTank;
import mekanism.common.tile.TileEntityFluidTank;
import mekanism.common.tile.machine.TileEntityMetallurgicInfuser;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.gabinx.chapters.e2e.mek.MekFixtures.HYDROGEN_STAGE;
import static com.gabinx.chapters.e2e.mek.MekFixtures.WHOLE_MOD_STAGE;

/**
 * Every way a player moves a chemical by hand, without the stage and then with it. {@code whole_mod} locks all
 * chemicals of Mekanism and {@code hydrogen} only that one; owning either unlocks hydrogen.
 */
@GameTestHolder("chapters_mek")
@PrefixGameTestTemplate(false)
public class ChemicalTransferGameTests {
    /** The machine empties the item on its next tick, so the lock has to refuse the item itself. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void fillSlot_refusesItemWithLockedChemical(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityChemicalTank tank = MekFixtures.placeTank(helper);
        IInventorySlot slot = tank.getInventorySlots(null).get(1);
        MekFixtures.open(helper, player, tank);
        MekFixtures.clickWith(player, slot, MekFixtures.fullTankItem(MekanismChemicals.HYDROGEN));
        helper.assertTrue(slot.isEmpty(), "a click should not insert an item that holds locked hydrogen");
        MekFixtures.shiftClick(player, MekFixtures.fullTankItem(MekanismChemicals.HYDROGEN));
        helper.assertTrue(slot.isEmpty(), "a shift click should not insert it either");
        E2eSupport.grant(player, HYDROGEN_STAGE);
        MekFixtures.clickWith(player, slot, MekFixtures.fullTankItem(MekanismChemicals.HYDROGEN));
        helper.assertFalse(slot.isEmpty(), "the stage should let the item in");
        helper.succeedWhen(() -> helper.assertTrue(
                tank.getChemicalTank().getStack().is(MekanismChemicals.HYDROGEN), "the machine should take the hydrogen"));
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void drainSlot_refusesItemWhileTankIsLocked(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityChemicalTank tank = MekFixtures.placeTank(helper);
        tank.getChemicalTank().setStack(MekFixtures.bucketOf(MekanismChemicals.HYDROGEN));
        IInventorySlot slot = tank.getInventorySlots(null).get(0);
        MekFixtures.open(helper, player, tank);
        MekFixtures.clickWith(player, slot, MekFixtures.emptyTankItem());
        helper.assertTrue(slot.isEmpty(), "a click should not insert a container for locked hydrogen");
        E2eSupport.grant(player, HYDROGEN_STAGE);
        MekFixtures.clickWith(player, slot, MekFixtures.emptyTankItem());
        helper.assertFalse(slot.isEmpty(), "the stage should let the container in");
        helper.succeedWhen(() -> helper.assertTrue(
                MekFixtures.stored(slot.getStack()) == 1000, "the machine should fill the container"));
    }

    /** Coal is no chemical, but this slot turns it into carbon for the tank behind it. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void conversionSlot_refusesItemThatBecomesLockedChemical(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityMetallurgicInfuser infuser = MekFixtures.place(helper, MekanismBlocks.METALLURGIC_INFUSER.value());
        MekFixtures.open(helper, player, infuser);
        ItemStack coal = new ItemStack(Items.COAL);
        MekFixtures.shiftClick(player, coal.copy());
        helper.assertTrue(infuser.getInventorySlots(null).stream().noneMatch(slot -> slot.getStack().is(Items.COAL)),
                "coal should be refused while carbon is locked");
        E2eSupport.grant(player, WHOLE_MOD_STAGE);
        MekFixtures.shiftClick(player, coal.copy());
        helper.succeedWhen(() -> helper.assertTrue(
                infuser.infusionTank.getStack().is(MekanismChemicals.CARBON), "the stage should let coal become carbon"));
    }

    /** The gauge dropper has its own packet: no container click is involved. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gaugeDropper_refusesLockedChemicalBothWays(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityChemicalTank tank = MekFixtures.placeTank(helper);
        tank.getChemicalTank().setStack(MekFixtures.bucketOf(MekanismChemicals.HYDROGEN));
        MekFixtures.open(helper, player, tank);
        ItemStack dropper = MekFixtures.dropper();
        player.containerMenu.setCarried(dropper);
        MekFixtures.useDropper(player, tank, DropperAction.FILL_DROPPER, TankType.CHEMICAL_TANK);
        helper.assertTrue(MekFixtures.stored(dropper) == 0 && tank.getChemicalTank().getStored() == 1000,
                "the dropper should not take locked hydrogen");
        E2eSupport.grant(player, HYDROGEN_STAGE);
        MekFixtures.useDropper(player, tank, DropperAction.FILL_DROPPER, TankType.CHEMICAL_TANK);
        helper.assertTrue(MekFixtures.stored(dropper) == 1000 && tank.getChemicalTank().isEmpty(),
                "the stage should let the dropper take the hydrogen");
        E2eSupport.revoke(player, HYDROGEN_STAGE);
        MekFixtures.useDropper(player, tank, DropperAction.DRAIN_DROPPER, TankType.CHEMICAL_TANK);
        helper.assertTrue(MekFixtures.stored(dropper) == 1000 && tank.getChemicalTank().isEmpty(),
                "the dropper should not pour locked hydrogen");
        E2eSupport.grant(player, HYDROGEN_STAGE);
        MekFixtures.useDropper(player, tank, DropperAction.DRAIN_DROPPER, TankType.CHEMICAL_TANK);
        helper.assertTrue(MekFixtures.stored(dropper) == 0 && tank.getChemicalTank().getStored() == 1000,
                "the stage should let the dropper pour the hydrogen");
        helper.succeed();
    }

    /** Same packet, fluid tanks. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gaugeDropper_refusesLockedFluid(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityFluidTank tank = MekFixtures.place(helper, MekanismBlocks.BASIC_FLUID_TANK.value());
        tank.fluidTank.setStack(new FluidStack(Fluids.WATER, 1000));
        MekFixtures.open(helper, player, tank);
        player.containerMenu.setCarried(MekFixtures.dropper());
        MekFixtures.useDropper(player, tank, DropperAction.FILL_DROPPER, TankType.FLUID_TANK);
        helper.assertTrue(tank.fluidTank.getFluidAmount() == 1000, "the dropper should not take locked water");
        E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
        MekFixtures.useDropper(player, tank, DropperAction.FILL_DROPPER, TankType.FLUID_TANK);
        helper.assertTrue(tank.fluidTank.isEmpty(), "the stage should let the dropper take the water");
        helper.succeed();
    }

    /** Mekanism fills and empties its own tank block without NeoForge's FluidUtil. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fluidTankBlock_refusesLockedFluidOnRightClick(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityFluidTank tank = MekFixtures.place(helper, MekanismBlocks.BASIC_FLUID_TANK.value());
        rightClick(helper, player, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(tank.fluidTank.isEmpty(), "a bucket of locked water should not empty into the tank");
        tank.fluidTank.setStack(new FluidStack(Fluids.WATER, 1000));
        rightClick(helper, player, new ItemStack(Items.BUCKET));
        helper.assertTrue(tank.fluidTank.getFluidAmount() == 1000, "a bucket should not take locked water out of the tank");
        E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
        rightClick(helper, player, new ItemStack(Items.BUCKET));
        helper.assertTrue(tank.fluidTank.isEmpty() && player.getMainHandItem().is(Items.WATER_BUCKET),
                "the stage should let the bucket take the water");
        helper.succeed();
    }

    /** Destroying a chemical is allowed, like throwing out a locked item. wiki/Limits.md says so. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gaugeDropper_mayDumpLockedChemical(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityChemicalTank tank = MekFixtures.placeTank(helper);
        tank.getChemicalTank().setStack(MekFixtures.bucketOf(MekanismChemicals.HYDROGEN));
        MekFixtures.open(helper, player, tank);
        player.containerMenu.setCarried(MekFixtures.dropper());
        MekFixtures.useDropper(player, tank, DropperAction.DUMP_TANK, TankType.CHEMICAL_TANK);
        helper.assertTrue(tank.getChemicalTank().isEmpty(), "a locked chemical should still be dumped");
        helper.succeed();
    }

    /** What is in a slot already belongs to the machine: no player is involved when it ticks. wiki/Limits.md says so. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void machine_stillMovesLockedChemical(GameTestHelper helper) {
        MekFixtures.join(helper);
        TileEntityChemicalTank tank = MekFixtures.placeTank(helper);
        tank.getInventorySlots(null).get(1).setStack(MekFixtures.fullTankItem(MekanismChemicals.HYDROGEN));
        helper.succeedWhen(() -> helper.assertFalse(tank.getChemicalTank().isEmpty(), "the machine should take the hydrogen"));
    }

    /**
     * An add-on may move a chemical for real while a click runs. The check has to look at what would come out without
     * taking it: one extraction must remove its amount once, and a refused one nothing.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void extractionDuringClick_countsOnce(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        ItemStack item = MekFixtures.fullTankItem(MekanismChemicals.HYDROGEN);
        long full = MekFixtures.stored(item);
        if (!(Capabilities.CHEMICAL.getCapability(item) instanceof ISidedChemicalHandler handler)) {
            throw new IllegalStateException("Mekanism's own items should have a sided handler");
        }
        ChemicalInteractionActor.set(player);
        try {
            helper.assertTrue(handler.extractChemical(100, null, Action.EXECUTE).isEmpty(), "locked hydrogen should not come out");
            helper.assertTrue(MekFixtures.stored(item) == full, "a refused extraction should take nothing");
            E2eSupport.grant(player, HYDROGEN_STAGE);
            helper.assertTrue(handler.extractChemical(100, null, Action.EXECUTE).getAmount() == 100, "unlocked hydrogen should come out");
            helper.assertTrue(MekFixtures.stored(item) == full - 100,
                    "100 should leave the item, not " + (full - MekFixtures.stored(item)));
        } finally {
            ChemicalInteractionActor.set(null);
        }
        helper.succeed();
    }

    private static void rightClick(GameTestHelper helper, ServerPlayer player, ItemStack held) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        var pos = helper.absolutePos(MekFixtures.MACHINE);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }
}
