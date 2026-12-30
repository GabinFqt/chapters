package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.MinecartHopper;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

//? if >=26 {
/*import net.minecraft.world.entity.ContainerUser;
*///?}

/** Screens of {@code e2e_screens}. No block or item is locked with them. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class ScreenLockGameTests {
    private static final BlockPos HOPPER = new BlockPos(4, 1, 4);

    /** Attempts: the block, with a friend who has it open, then the minecart with the same screen. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedScreen_isRefusedWhateverOpensIt(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        ServerPlayer player = joined.player();
        ServerPlayer friend = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(friend, E2eStages.SCREENS);
        helper.setBlock(HOPPER, Blocks.HOPPER);
        click(helper, friend);
        helper.assertTrue(friend.containerMenu instanceof HopperMenu, "a friend with the stage should open the hopper");

        sent(joined);
        click(helper, player);
        assertClosed(helper, player, "the hopper");
        Sent sent = sent(joined);
        helper.assertTrue(sent.opened == 0, "the client should not be told to open a screen");
        helper.assertTrue(sent.said.equals(List.of("You cannot open this screen yet: Item Hopper (needs Screen Age)")),
                "said " + sent.said);

        MinecartHopper minecart = helper.spawn(EntityType.HOPPER_MINECART, HOPPER.above());
        //? if <26 {
        minecart.interact(player, InteractionHand.MAIN_HAND);
        //?} else {
        /*minecart.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        *///?}
        assertClosed(helper, player, "the minecart");
        E2eSupport.grant(player, E2eStages.SCREENS);
        //? if <26 {
        minecart.interact(player, InteractionHand.MAIN_HAND);
        //?} else {
        /*minecart.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        *///?}
        helper.assertTrue(player.containerMenu instanceof HopperMenu, "the stage should open it");
        helper.succeed();
    }

    /** A refused menu lets go of its container, and the screen before it is closed on both sides. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void refusedScreen_leavesNothingOpen(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        ServerPlayer player = joined.player();
        AtomicInteger viewers = new AtomicInteger();
        SimpleContainer box = new SimpleContainer(27) {
            @Override
            //? if <26 {
            public void startOpen(Player viewer) {
            //?} else {
            /*public void startOpen(ContainerUser viewer) {
            *///?}
                viewers.incrementAndGet();
            }

            @Override
            //? if <26 {
            public void stopOpen(Player viewer) {
            //?} else {
            /*public void stopOpen(ContainerUser viewer) {
            *///?}
                viewers.decrementAndGet();
            }
        };
        for (boolean closesFirst : new boolean[] {true, false}) {
            player.openMenu(provider(closesFirst, (id, inventory) -> ChestMenu.threeRows(id, inventory)));
            helper.assertTrue(player.containerMenu instanceof ChestMenu, "a free screen should open");
            sent(joined);
            player.openMenu(provider(closesFirst, (id, inventory) -> new ShulkerBoxMenu(id, inventory, box)));
            assertClosed(helper, player, "a screen opened by an item");
            helper.assertTrue(viewers.get() == 0, "nobody should look into the box, found " + viewers.get());
            Sent sent = sent(joined);
            helper.assertTrue(sent.closed == 1 && sent.opened == 0,
                    "the client should close the old screen once, closed " + sent.closed + ", opened " + sent.opened);
        }
        helper.succeed();
    }

    /** Attempts: keep the screen open while the stage goes, and a mod that opens its menu in its own way. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void openScreen_isClosedWhenLocked(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.setBlock(HOPPER, Blocks.HOPPER);
        E2eSupport.grant(player, E2eStages.SCREENS);
        click(helper, player);
        helper.assertTrue(player.containerMenu instanceof HopperMenu, "the stage should open it");
        E2eSupport.revoke(player, E2eStages.SCREENS);
        assertClosed(helper, player, "the screen of a lost stage");

        player.containerMenu = new HopperMenu(7, player.getInventory());
        NeoForge.EVENT_BUS.post(new PlayerContainerEvent.Open(player, player.containerMenu));
        assertClosed(helper, player, "a menu set by a mod");
        helper.succeed();
    }

    @FunctionalInterface
    private interface MenuMaker {
        AbstractContainerMenu make(int id, Inventory inventory);
    }

    private static MenuProvider provider(boolean closesFirst, MenuMaker maker) {
        return new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("Box");
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
                return maker.make(id, inventory);
            }

            @Override
            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                return closesFirst;
            }
        };
    }

    private static void click(GameTestHelper helper, ServerPlayer player) {
        BlockPos pos = helper.absolutePos(HOPPER);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void assertClosed(GameTestHelper helper, ServerPlayer player, String what) {
        helper.assertTrue(player.containerMenu == player.inventoryMenu, what + " should not stay open");
    }

    private record Sent(int opened, int closed, List<String> said) {
    }

    /** What the player was sent since the last call. */
    private static Sent sent(E2ePlayers.Joined joined) {
        joined.channel().runPendingTasks();
        int opened = 0;
        int closed = 0;
        List<String> said = new ArrayList<>();
        Object message;
        while ((message = joined.channel().readOutbound()) != null) {
            if (message instanceof ClientboundOpenScreenPacket) {
                opened++;
            } else if (message instanceof ClientboundContainerClosePacket) {
                closed++;
            } else if (message instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                said.add(chat.content().getString());
            }
        }
        return new Sent(opened, closed, said);
    }
}
