package com.gabinx.chapters.e2e.farmers;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.logic.UnknownOwner;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity;

import java.util.ArrayList;
import java.util.List;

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
                != UnenforcedRecipes.heldOnSomeMachines().containsKey(COOKING), "the report should count the type once");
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
                    helper.assertTrue(UnenforcedRecipes.heldOnSomeMachines().containsKey(COOKING), "and call it seen");
                    List<String> report = problems(helper);
                    helper.assertTrue(report.stream().anyMatch(line -> line.contains(COOKING) && line.contains("farmersdelight:cooking_pot")),
                            "another machine can still make them, so the report should name the one that was seen: " + report);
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

    /** The same rule as for a furnace: see {@code MachineUserGameTests}. */
    @GameTest(template = "empty", batch = "farmers_users", timeoutTicks = 400)
    public static void pot_worksForAPlayerWhoUsesIt(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer builder = E2ePlayers.join(helper).player();
        ServerPlayer advanced = E2ePlayers.join(helper).player();
        E2eSupport.grant(advanced, KITCHEN);
        CookingPotBlockEntity used = placePot(helper, builder, FIRST);
        CookingPotBlockEntity other = placePot(helper, builder, SECOND);
        use(helper, advanced, used);
        use(helper, builder, used);
        use(helper, builder, other);
        E2eSupport.logOut(advanced);
        helper.startSequence()
                .thenIdle(COOKED)
                .thenExecute(() -> {
                    helper.assertTrue(used.getMeal().is(item("cooked_rice")), "it should cook for a user who has the stage");
                    helper.assertTrue(other.getMeal().isEmpty(), "and the pot that only the builder used should not");
                })
                .thenSucceed();
    }

    /** A machine of any mod that acts as a nameless player: the block it stands in tells its owner. */
    @GameTest(template = "empty", batch = "farmers_users", timeoutTicks = 40)
    public static void machineThatActsAsAPlayer_followsTheOwnerOfItsBlock(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        CookingPotBlockEntity machine = placePot(helper, owner, FIRST);
        ServerPlayer fake = FakePlayerFactory.getMinecraft(helper.getLevel());
        fake.setPos(Vec3.atCenterOf(machine.getBlockPos()));
        helper.assertFalse(LockResolver.isFree(fake), "the locks of the owner should hold for it");
        helper.assertTrue(owner.getUUID().equals(MachineGate.getOwner(placePot(helper, fake, SECOND))),
                "and the owner should own the machine that it places");

        ChaptersConfig.FAKE_PLAYERS_FOLLOW_OWNER.set(false);
        try {
            helper.assertTrue(LockResolver.isFree(fake), "fakePlayersFollowOwner = false should free it");
        } finally {
            ChaptersConfig.FAKE_PLAYERS_FOLLOW_OWNER.set(true);
        }
        helper.succeed();
    }

    /** A machine that nobody placed, with {@code machinesWithoutOwner = NEAREST_PLAYER}: one owner for both rules. */
    @GameTest(template = "empty", batch = "farmers_nearest", timeoutTicks = 40)
    public static void machineWithoutOwner_actsForTheNearestPlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer near = E2ePlayers.join(helper).player();
        BlockPos pos = helper.absolutePos(FIRST);
        helper.getLevel().setBlock(pos, ((BlockItem) item("cooking_pot")).getBlock().defaultBlockState(), 3);
        BlockPos chest = helper.absolutePos(SECOND);
        helper.getLevel().setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        ServerPlayer fake = FakePlayerFactory.getMinecraft(helper.getLevel());
        fake.setPos(Vec3.atCenterOf(pos));
        helper.assertTrue(LockResolver.isFree(fake), "nobody is known behind it");
        ChaptersConfig.MACHINES_WITHOUT_OWNER.set(UnknownOwner.NEAREST_PLAYER);
        try {
            helper.assertFalse(LockResolver.isFree(fake), "the nearest player should be behind it");
            helper.assertTrue(near.getUUID().equals(MachineGate.getOwner(helper.getLevel().getBlockEntity(pos))),
                    "and own the machine");
            fake.setPos(Vec3.atCenterOf(chest));
            helper.assertTrue(LockResolver.isFree(fake), "a chest is no machine, and gets no owner");
        } finally {
            ChaptersConfig.MACHINES_WITHOUT_OWNER.set(UnknownOwner.ALLOW);
        }
        helper.succeed();
    }

    /** What {@code /chapters problems} says in chat. */
    private static List<String> problems(GameTestHelper helper) {
        List<String> lines = new ArrayList<>();
        MinecraftServer server = helper.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSource(new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        }), "chapters problems");
        return lines;
    }

    private static void use(GameTestHelper helper, ServerPlayer player, CookingPotBlockEntity pot) {
        BlockPos pos = pot.getBlockPos();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        player.closeContainer();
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
