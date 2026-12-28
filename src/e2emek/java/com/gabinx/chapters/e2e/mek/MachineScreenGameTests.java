package com.gabinx.chapters.e2e.mek;

import com.gabinx.chapters.e2e.E2eSupport;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The example of the wiki: a machine of another mod is locked by its screen. */
@GameTestHolder("chapters_mek")
@PrefixGameTestTemplate(false)
public class MachineScreenGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void lockedMachineScreen_doesNotOpen(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        TileEntityMekanism machine = MekFixtures.place(helper, MekanismBlocks.ENRICHMENT_CHAMBER.value());
        click(helper, player, machine.getBlockPos());
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "a locked machine should not open");

        E2eSupport.grant(player, MekFixtures.id("machine_screen"));
        click(helper, player, machine.getBlockPos());
        helper.assertTrue(player.containerMenu != player.inventoryMenu, "the stage should open the machine");
        helper.succeed();
    }

    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }
}
