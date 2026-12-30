package com.gabinx.chapters.e2e.energized;

import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.stage.GenericGate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeCache;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Supplier;

//? if <26 {
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
//?} else {
/*import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
*///?}

/**
 * The crusher of Energized Power, which Chapters knows nothing about. It asks the recipe manager directly and keeps its
 * own last recipe. The last test asks in the name of a machine, for the ways that few mods use.
 */
@GameTestHolder("chapters_energized")
@PrefixGameTestTemplate(false)
public class MachineGameTests {
    private static final ResourceLocation MACHINES = ResourceLocation.fromNamespaceAndPath("chapters_energized", "machines");
    private static final BlockPos FIRST = new BlockPos(2, 2, 5);
    private static final BlockPos SECOND = new BlockPos(5, 2, 5);
    private static final int CRUSHED = 200;

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    /** One recipe is locked by its id, the other by what it makes. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void crusher_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        BlockPos byId = E2eSupport.placeAs(helper, owner, machine("crusher"), FIRST);
        BlockPos byOutput = E2eSupport.placeAs(helper, owner, machine("crusher"), SECOND);
        BlockPos free = E2eSupport.placeAs(helper, owner, machine("crusher"), SECOND.north(3));
        //? if <26 {
        items(helper, byId).setStackInSlot(0, new ItemStack(Items.DEEPSLATE));
        items(helper, byOutput).setStackInSlot(0, new ItemStack(Items.COBBLESTONE));
        items(helper, free).setStackInSlot(0, new ItemStack(Items.STONE));
        //?} else {
        /*fill(helper, byId, Items.DEEPSLATE);
        fill(helper, byOutput, Items.COBBLESTONE);
        fill(helper, free, Items.STONE);
        *///?}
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

    @GameTest(template = "empty", timeoutTicks = 40)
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
        E2eSupport.inTickOf(locked, () -> {
            helper.assertTrue(MachineGate.askingMachine(RecipeType.CRAFTING, level) == locked, "it has to ask");
            helper.assertTrue(shared.get(level, bone).isEmpty(), "the first machine is refused, and fills the cache");
            //? if <26 {
            helper.assertTrue(level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, bone, level).isEmpty(), "all matches");
            //?} else {
            /*helper.assertTrue(level.getRecipeManager().recipeMap().getRecipesFor(RecipeType.CRAFTING, bone, level).findAny().isEmpty(), "all matches");
            *///?}
        });
        E2eSupport.inTickOf(open, () ->
                helper.assertTrue(shared.get(level, bone).isPresent(), "the second finds the recipe in the same cache"));
        E2eSupport.inTickOf(locked, () ->
                helper.assertTrue(shared.get(level, bone).isEmpty(), "and the first is still refused"));
        E2eSupport.inTickOf(unchecked, () -> {
            helper.assertTrue(shared.get(level, bone).isPresent(), "a block of chapters:unchecked_machines is left alone");
            helper.assertTrue(MachineGate.askingMachine(RecipeType.CRAFTING, level) == null, "and does not have to ask");
        });
        helper.assertTrue(MachineGate.askingMachine(RecipeType.CRAFTING, level) == null, "nothing ticks here");
        helper.assertTrue(shared.get(level, bone).isPresent(), "a lookup outside a tick has no owner");
        helper.assertTrue(MachineGate.getOwner(unchecked) == null, "nobody needs the owner of a machine that is left alone");
        helper.succeed();
    }

    /** Attempt: more ticks from an item such as the Watch of Flowing Time of ProjectE, on two machines side by side. */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void ticksFromAnItem_followTheOwnerToo(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer with = E2ePlayers.join(helper).player();
        E2eSupport.grant(with, MACHINES);
        BlockPos locked = E2eSupport.placeAs(helper, E2ePlayers.join(helper).player(), machine("crusher"), FIRST);
        BlockPos open = E2eSupport.placeAs(helper, with, machine("crusher"), SECOND);
        for (BlockPos pos : List.of(locked, open)) {
            //? if <26 {
            items(helper, pos).setStackInSlot(0, new ItemStack(Items.DEEPSLATE));
            //?} else {
            /*fill(helper, pos, Items.DEEPSLATE);
            *///?}
        }
        helper.runAfterDelay(2, () -> {
            for (int tick = 0; tick < CRUSHED; tick++) {
                for (BlockPos pos : List.of(locked, open)) {
                    charge(helper, pos);
                    tickLikeAnItem(level, pos);
                    helper.assertFalse(isRefused(level), "a lookup after such a tick has no owner");
                }
            }
            helper.assertTrue(output(helper, open).is(Items.COBBLED_DEEPSLATE), "the ticks should be enough for the recipe");
            helper.assertTrue(output(helper, locked).isEmpty(), "a locked recipe should not run on these ticks either");
            helper.succeed();
        });
    }

    /** ProjectE takes the ticker of the block out of the chunk, and calls it itself. */
    @SuppressWarnings("unchecked")
    private static void tickLikeAnItem(ServerLevel level, BlockPos pos) {
        BlockEntity machine = level.getBlockEntity(pos);
        Object inChunk = ((Map<BlockPos, Object>) read(LevelChunk.class, level.getChunkAt(pos), "tickersInLevel")).get(pos);
        Object bound = read(inChunk.getClass(), inChunk, "ticker");
        ((BlockEntityTicker<BlockEntity>) read(bound.getClass(), bound, "ticker"))
                .tick(level, pos, machine.getBlockState(), machine);
    }

    private static Object read(Class<?> type, Object owner, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What another mod does at the end of the tick of a level is no lookup of the machine that ticked last. */
    @GameTest(template = "empty", batch = "energized_after", timeoutTicks = 60)
    public static void lookupAfterTheMachines_hasNoOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerLevel level = helper.getLevel();
        E2eSupport.placeAs(helper, E2ePlayers.join(helper).player(), machine("crusher"), FIRST);
        List<Boolean> refused = new ArrayList<>();
        Consumer<LevelTickEvent.Post> other = event -> {
            if (event.getLevel() == level) {
                refused.add(isRefused(level));
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LevelTickEvent.Post.class, other);
        helper.runAfterDelay(5, () -> {
            NeoForge.EVENT_BUS.unregister(other);
            helper.assertTrue(refused.size() >= 3 && !refused.contains(true), "the lookup should be free, refused: " + refused);
            helper.succeed();
        });
    }

    /** Two recipes take an echo shard. A machine that may not use the first one gets the second, however it asks. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void lockedFirstRecipe_leavesTheNextOne(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = E2ePlayers.join(helper).player();
        ServerPlayer another = E2ePlayers.join(helper).player();
        BlockEntity machine = level.getBlockEntity(E2eSupport.placeAs(helper, owner, machine("crusher"), FIRST));
        BlockEntity ofAnother = level.getBlockEntity(E2eSupport.placeAs(helper, another, machine("crusher"), SECOND));
        CraftingInput shard = CraftingInput.of(1, 1, List.of(new ItemStack(Items.ECHO_SHARD)));
        //? if <26 {
        ResourceLocation first = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, shard, level).orElseThrow().id();
        //?} else {
        /*ResourceLocation first = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, shard, level).orElseThrow().id().identifier();
        *///?}
        ResourceLocation a = ResourceLocation.fromNamespaceAndPath("chapters_energized", "twin_a");
        ResourceLocation b = ResourceLocation.fromNamespaceAndPath("chapters_energized", "twin_b");
        ResourceLocation next = first.equals(a) ? b : a;
        // The stages have the names of the recipes. One check and one cache for both machines, as some mods have.
        E2eSupport.grant(owner, next);
        var check = RecipeManager.createCheck(RecipeType.CRAFTING);
        RecipeCache cache = new RecipeCache(10);
        List<Supplier<Optional<RecipeHolder<CraftingRecipe>>>> ways = List.of(
                () -> level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, shard, level),
                () -> check.getRecipeFor(shard, level),
                () -> cache.get(level, shard));
        GenericGate.refresh();
        for (int way = 0; way < ways.size(); way++) {
            Supplier<Optional<RecipeHolder<CraftingRecipe>>> lookup = ways.get(way);
            String name = " way " + way;
            for (int again = 0; again < 2; again++) {
                E2eSupport.inTickOf(ofAnother, () ->
                        helper.assertTrue(lookup.get().isEmpty(), "both recipes are locked for the other machine," + name));
                E2eSupport.inTickOf(machine, () ->
                        //? if <26 {
                        helper.assertValueEqual(lookup.get().map(RecipeHolder::id), Optional.of(next), "the recipe," + name));
                        //?} else {
                        /*helper.assertValueEqual(lookup.get().map(recipe -> recipe.id()), Optional.of(next), "the recipe," + name));
                        *///?}
            }
        }
        helper.succeed();
    }

    /** The recipe of another mod can throw while a cache is being filled. The machine is still refused after that. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void lookupThatThrows_leavesTheGateClosed(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerLevel level = helper.getLevel();
        BlockEntity locked = level.getBlockEntity(
                E2eSupport.placeAs(helper, E2ePlayers.join(helper).player(), machine("crusher"), FIRST));
        AtomicReference<Runnable> onRead = new AtomicReference<>();
        CraftingInput broken = CraftingInput.of(1, 1, watched(onRead));
        onRead.set(() -> {
            throw new IllegalStateException("broken recipe");
        });
        var check = RecipeManager.createCheck(RecipeType.CRAFTING);
        GenericGate.refresh();
        E2eSupport.inTickOf(locked, () -> {
            for (Runnable lookup : List.<Runnable>of(
                    () -> new RecipeCache(10).get(level, broken), () -> check.getRecipeFor(broken, level))) {
                try {
                    lookup.run();
                    helper.fail("the broken recipe was not reached");
                } catch (IllegalStateException expected) {
                    helper.assertTrue(isRefused(level), "the machine should still be refused after a lookup that threw");
                }
            }
            helper.assertTrue(check.getRecipeFor(bone(), level).isEmpty(), "and by the lookup itself");
        });
        helper.assertFalse(isRefused(level), "after the tick, a lookup has no owner");
        helper.succeed();
    }

    /** In singleplayer the client looks recipes up while the server ticks, through the same classes. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void lookupOfAnotherThread_doesNotTouchTheTick(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer with = E2ePlayers.join(helper).player();
        E2eSupport.grant(with, MACHINES);
        BlockEntity locked = level.getBlockEntity(
                E2eSupport.placeAs(helper, E2ePlayers.join(helper).player(), machine("crusher"), FIRST));
        BlockEntity open = level.getBlockEntity(E2eSupport.placeAs(helper, with, machine("crusher"), SECOND));
        CountDownLatch inside = new CountDownLatch(1);
        CountDownLatch goOn = new CountDownLatch(1);
        AtomicReference<Runnable> onRead = new AtomicReference<>();
        CraftingInput slow = CraftingInput.of(1, 1, watched(onRead));
        onRead.set(() -> {
            inside.countDown();
            await(goOn);
        });
        Thread other = new Thread(() -> new RecipeCache(10).get(level, slow), "chapters-e2e-lookup");
        GenericGate.refresh();
        try {
            E2eSupport.inTickOf(locked, () -> {
                other.start();
                await(inside);
                helper.assertTrue(isRefused(level), "a lookup on another thread should not open the gate");
            });
            E2eSupport.inTickOf(open, () -> {
                goOn.countDown();
                join(other);
                helper.assertFalse(isRefused(level), "nor bring its machine back");
            });
        } finally {
            goOn.countDown();
        }
        helper.succeed();
    }

    /** One bone, which runs something whenever a recipe reads it. */
    private static List<ItemStack> watched(AtomicReference<Runnable> onRead) {
        ItemStack bone = new ItemStack(Items.BONE);
        return new AbstractList<>() {
            @Override
            public ItemStack get(int index) {
                Runnable action = onRead.get();
                if (action != null) {
                    action.run();
                }
                return bone;
            }

            @Override
            public int size() {
                return 1;
            }
        };
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the other thread is stuck");
            }
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void join(Thread thread) {
        try {
            thread.join(5_000);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static CraftingInput bone() {
        return CraftingInput.of(1, 1, List.of(new ItemStack(Items.BONE)));
    }

    /** Whether the machine that ticks now is refused the recipe for bone meal. */
    private static boolean isRefused(ServerLevel level) {
        //? if <26 {
        return level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, bone(), level).isEmpty();
        //?} else {
        /*return level.getRecipeManager().recipeMap().getRecipesFor(RecipeType.CRAFTING, bone(), level).findAny().isEmpty();
        *///?}
    }

    private static void charge(GameTestHelper helper, BlockPos pos) {
        //? if <26 {
        IEnergyStorage energy = helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        energy.receiveEnergy(Integer.MAX_VALUE, false);
        //?} else {
        /*EnergyHandler energy = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, pos, null);
        try (Transaction transaction = Transaction.openRoot()) {
            energy.insert(Integer.MAX_VALUE, transaction);
            transaction.commit();
        }
        *///?}
    }

    //? if <26 {
    private static IItemHandlerModifiable items(GameTestHelper helper, BlockPos pos) {
        return (IItemHandlerModifiable) helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    //?} else {
    /*private static void fill(GameTestHelper helper, BlockPos pos, Item item) {
        try (Transaction transaction = Transaction.openRoot()) {
            helper.assertTrue(items(helper, pos).insert(0, ItemResource.of(item), 1, transaction) == 1, "the machine should take " + item);
            transaction.commit();
        }
    }

    private static ResourceHandler<ItemResource> items(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getCapability(Capabilities.Item.BLOCK, pos, null);
    *///?}
    }

    private static ItemStack output(GameTestHelper helper, BlockPos pos) {
        //? if <26 {
        return items(helper, pos).getStackInSlot(1);
        //?} else {
        /*return items(helper, pos).getResource(1).toStack();
        *///?}
    }

    private static Item machine(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("energizedpower", path));
    }
}
