package com.gabinx.chapters.e2e;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

//? if >=26 {
/*import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeMap;
import java.lang.reflect.Field;
*///?}

/** Shared setup and interactions for the flag GameTests. */
public final class E2eSupport {
    private E2eSupport() {
    }

    public static void prepare(GameTestHelper helper) {
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(false);
        helper.assertTrue(
                StageManager.get().get(E2eStages.SOFT_AMETHYST).isPresent(),
                "e2e stage datapack was not loaded (chapters:e2e_soft_amethyst)");
    //? if >=26 {
    /*}

    /^* Only a reload of the datapacks sets them. ^/
    public static void setRecipes(RecipeManager manager, RecipeMap recipes) {
        try {
            Field field = RecipeManager.class.getDeclaredField("recipes");
            field.setAccessible(true);
            field.set(manager, recipes);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not replace the recipes", e);
        }
    *///?}
    }

    public static void grant(ServerPlayer player, ResourceLocation stage) {
        ChaptersAPI.addStage(player, stage);
    }

    public static void revoke(ServerPlayer player, ResourceLocation stage) {
        ChaptersAPI.removeStage(player, stage);
    }

    public static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    public static void give(ServerPlayer player, Item item, int amount) {
        player.getInventory().add(new ItemStack(item, amount));
    }

    /**
     * Inventory audits run from {@code Player.tick}, which the server only reaches through the
     * connection. A mock connection is never ticked, and {@code tickCount} only advances in
     * {@code ServerLevel}, so drive one audit tick directly.
     */
    public static void settle(ServerPlayer player) {
        player.tickCount = 20;
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    /** Does this in the tick of a machine, as if its own code did. */
    public static void inTickOf(BlockEntity machine, Runnable work) {
        inTickOf(machine, machine.getType(), work);
    }

    private static <T extends BlockEntity> void inTickOf(BlockEntity machine, BlockEntityType<T> type, Runnable work) {
        BlockEntityTicker<T> ticker = GenericGate.watched((level, pos, state, ticking) -> work.run(), machine.getLevel(), type);
        @SuppressWarnings("unchecked")
        T itself = (T) machine;
        ticker.tick(machine.getLevel(), machine.getBlockPos(), machine.getBlockState(), itself);
    }

    /**
     * One tick between two checks of {@link #settle}: the game reads the slots of the open menu, then the tick of the
     * player ends.
     */
    public static void tick(ServerPlayer player) {
        player.tickCount = 1;
        player.containerMenu.broadcastChanges();
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
    }

    /** What a command or a quest does, up to the first moment when the client can answer. */
    public static void giveAndTick(ServerPlayer player, Item item, int amount) {
        settle(player);
        give(player, item, amount);
        tick(player);
    }

    /**
     * Spawns a stack at the player's feet and runs the pickup event. Pickup delay is cleared so an
     * allowed pickup is not rejected by the vanilla delay.
     */
    public static ItemEntity offerPickup(GameTestHelper helper, ServerPlayer player, Item item) {
        Vec3 feet = player.position();
        ItemEntity entity = new ItemEntity(helper.getLevel(), feet.x, feet.y, feet.z, new ItemStack(item));
        entity.setPickUpDelay(0);
        entity.setDeltaMovement(0, 0, 0);
        helper.getLevel().addFreshEntity(entity);
        entity.playerTouch(player);
        return entity;
    }

    /**
     * Fills a 3x3 crafting grid (index 0 is the top-left slot) and returns the result after
     * {@code CraftingMenu} runs its lock mixin.
     */
    public static ItemStack craft(ServerPlayer player, ItemStack[] grid) {
        CraftingMenu menu = openGrid(player, grid);
        return menu.getSlot(0).getItem().copy();
    }

    /** Fires the crafted event the way a result-slot take does, against the still-filled grid. */
    public static void fireCrafted(ServerPlayer player, ItemStack crafted, ItemStack[] grid) {
        CraftingMenu menu = openGrid(player, grid);
        Container matrix = menu.getSlot(1).container;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new PlayerEvent.ItemCraftedEvent(player, crafted, matrix));
    }

    private static CraftingMenu openGrid(ServerPlayer player, ItemStack[] grid) {
        CraftingMenu menu = new CraftingMenu(
                42,
                player.getInventory(),
                ContainerLevelAccess.create((ServerLevel) player.level(), BlockPos.containing(player.position())));
        for (int i = 0; i < 9; i++) {
            ItemStack stack = grid[i] == null ? ItemStack.EMPTY : grid[i];
            if (!stack.isEmpty()) {
                menu.getSlot(1 + i).set(stack.copy());
            }
        }
        return menu;
    }

    /** Opens the 3x3 table as the player's menu and fills it, which runs the lock mixin. */
    public static CraftingMenu openCraftingTable(ServerPlayer player, ItemStack[] grid) {
        CraftingMenu menu = openGrid(player, grid);
        player.containerMenu = menu;
        return menu;
    }

    /** Puts one item into the 2x2 inventory grid. Slot 1 is the first crafting slot. */
    public static InventoryMenu fillInventoryGrid(ServerPlayer player, ItemStack stack) {
        InventoryMenu menu = player.inventoryMenu;
        player.containerMenu = menu;
        menu.getSlot(1).set(stack.copy());
        return menu;
    }

    public static void takeResult(AbstractContainerMenu menu, ServerPlayer player, ClickType type) {
        menu.clicked(0, 0, type, player);
    }

    public static ItemStack[] grid(ItemStack... stacks) {
        ItemStack[] grid = new ItemStack[9];
        for (int i = 0; i < stacks.length && i < 9; i++) {
            grid[i] = stacks[i];
        }
        return grid;
    }

    /** Places a block the way a right click does, which is what records the owner of a machine. */
    public static BlockPos placeAs(GameTestHelper helper, ServerPlayer player, Item block, BlockPos relative) {
        BlockPos pos = helper.absolutePos(relative);
        helper.getLevel().setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 3);
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        ItemStack stack = new ItemStack(block);
        stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
        return pos;
    }

    /** Runs a furnace long enough for one cactus and returns its result slot. */
    public static ItemStack smeltCactus(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        if (!(level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace)) {
            throw new IllegalStateException("no furnace at " + pos);
        }
        furnace.setItem(2, ItemStack.EMPTY);
        furnace.setItem(1, new ItemStack(Items.COAL));
        furnace.setItem(0, new ItemStack(Items.CACTUS));
        for (int tick = 0; tick < 210; tick++) {
            AbstractFurnaceBlockEntity.serverTick(level, pos, level.getBlockState(pos), furnace);
        }
        return furnace.getItem(2);
    }

    /** Logs a player out, which saves them and leaves only what the server remembers. */
    public static void logOut(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }
}
