package com.gabinx.chapters.e2e.energized;

import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.stage.GenericGate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeCache;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;

/**
 * The crusher of Energized Power, which Chapters knows nothing about. It asks the recipe manager directly. The last test asks in the name of a machine, for the ways that few mods use.
 */
public class MachineGameTests {
    private static final Identifier MACHINES = Identifier.fromNamespaceAndPath("chapters_energized", "machines");
    private static final BlockPos FIRST = new BlockPos(2, 2, 5);
    private static final BlockPos SECOND = new BlockPos(5, 2, 5);
    private static final int CRUSHED = 200;

    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    /** One recipe is locked by its id, the other by what it makes. */
    public static void crusher_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        BlockPos byId = E2eSupport.placeAs(helper, owner, machine("crusher"), FIRST);
        BlockPos byOutput = E2eSupport.placeAs(helper, owner, machine("crusher"), SECOND);
        BlockPos free = E2eSupport.placeAs(helper, owner, machine("crusher"), SECOND.north(3));
        fill(helper, byId, Items.DEEPSLATE);
        fill(helper, byOutput, Items.COBBLESTONE);
        fill(helper, free, Items.STONE);
        helper.onEachTick(() -> List.of(byId, byOutput, free).forEach(pos -> charge(helper, pos)));
        helper.startSequence()
                .thenIdle(CRUSHED)
                .thenExecute(() -> {
                    helper.assertTrue(output(helper, free).is(Items.COBBLESTONE), "a free recipe should run");
                    helper.assertTrue(output(helper, byId).isEmpty(), "a locked recipe should not");
                    helper.assertTrue(output(helper, byOutput).isEmpty(), "nor one with a locked output");
                    E2eSupport.grant(owner, MACHINES);
                })
                .thenIdle(CRUSHED)
                .thenExecute(() -> {
                    helper.assertTrue(output(helper, byId).is(Items.COBBLED_DEEPSLATE), "the stage should open the recipe");
                    helper.assertTrue(output(helper, byOutput).is(Items.GRAVEL), "and the output");
                })
                .thenSucceed();
    }

    public static void answerForOneOwner_staysWithTheirMachine(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer without = E2ePlayers.join(helper).player();
        ServerPlayer with = E2ePlayers.join(helper).player();
        E2eSupport.grant(with, MACHINES);
        BlockEntity locked = level.getBlockEntity(E2eSupport.placeAs(helper, without, machine("crusher"), FIRST));
        BlockEntity open = level.getBlockEntity(E2eSupport.placeAs(helper, with, machine("crusher"), SECOND));
        BlockEntity unchecked = level.getBlockEntity(
                E2eSupport.placeAs(helper, without, machine("powered_furnace"), SECOND.north(3)));
        CraftingInput bone = CraftingInput.of(1, 1, List.of(new ItemStack(Items.BONE)));
        RecipeCache shared = new RecipeCache(10);
        GenericGate.refresh();
        try {
            GenericGate.beforeTick(locked);
            helper.assertTrue(shared.get(level, bone).isEmpty(), "the first machine is refused, and fills the cache");
            helper.assertTrue(level.recipeAccess().recipeMap().getRecipesFor(RecipeType.CRAFTING, bone, level).findAny().isEmpty(), "all matches");
            GenericGate.beforeTick(open);
            helper.assertTrue(shared.get(level, bone).isPresent(), "the second finds the recipe in the same cache");
            GenericGate.beforeTick(locked);
            helper.assertTrue(shared.get(level, bone).isEmpty(), "and the first is still refused");
            GenericGate.beforeTick(unchecked);
            helper.assertTrue(shared.get(level, bone).isPresent(), "a block of chapters:unchecked_machines is left alone");
        } finally {
            GenericGate.endOfTick();
        }
        helper.assertTrue(shared.get(level, bone).isPresent(), "a lookup outside a tick has no owner");
        helper.assertTrue(MachineGate.getOwner(unchecked) == null, "nobody needs the owner of a machine that is left alone");
        helper.succeed();
    }

    private static void charge(GameTestHelper helper, BlockPos pos) {
        EnergyHandler energy = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, pos, null);
        try (Transaction transaction = Transaction.openRoot()) {
            energy.insert(Integer.MAX_VALUE, transaction);
            transaction.commit();
        }
    }

    private static void fill(GameTestHelper helper, BlockPos pos, Item item) {
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertTrue(items(helper, pos).insert(0, ItemResource.of(item), 1, transaction) == 1, "the machine should take " + item);
            transaction.commit();
        }
    }

    private static ResourceHandler<ItemResource> items(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.Item.BLOCK, pos, null);
    }

    private static ItemStack output(GameTestHelper helper, BlockPos pos) {
        return items(helper, pos).getResource(1).toStack();
    }

    private static Item machine(String path) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("energizedpower", path));
    }
}
