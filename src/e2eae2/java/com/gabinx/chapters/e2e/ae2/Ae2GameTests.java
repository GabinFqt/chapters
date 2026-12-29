package com.gabinx.chapters.e2e.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.util.AEColor;
import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.core.definitions.AEParts;
import appeng.helpers.InventoryAction;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import appeng.menu.me.items.CraftingTermMenu;
import appeng.menu.slot.CraftingTermSlot;
import appeng.parts.reporting.CraftingTerminalPart;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.hook.HookCheck;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The crafting terminal of AE2, which crafts from a network and not through the slots of the game, and its Inscriber. */
@GameTestHolder("chapters_ae2")
@PrefixGameTestTemplate(false)
public class Ae2GameTests {
    private static final BlockPos CABLE = new BlockPos(3, 2, 3);
    private static final ResourceLocation PROCESSORS = ResourceLocation.fromNamespaceAndPath("chapters_ae2", "processors");

    /** No injector is required, so this is what tells that an AE2 update has moved the method we hook. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void terminal_refusesALockedRecipeAndKeepsTheIngredients(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        CraftingTerminalPart terminal = buildNetwork(helper, player);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(terminal.isActive(), "the network should start"))
                .thenExecute(() -> {
                    MEStorage storage = terminal.getInventory();
                    storage.insert(AEItemKey.of(Items.COPPER_INGOT), 64, Actionable.MODULATE, IActionSource.ofPlayer(player));
                    storage.insert(AEItemKey.of(Items.AMETHYST_SHARD), 32, Actionable.MODULATE, IActionSource.ofPlayer(player));
                    CraftingTermMenu menu = open(helper, player, terminal);
                    menu.getCraftingMatrix().setItemDirect(1, new ItemStack(Items.AMETHYST_SHARD));
                    menu.getCraftingMatrix().setItemDirect(4, new ItemStack(Items.COPPER_INGOT));
                    menu.getCraftingMatrix().setItemDirect(7, new ItemStack(Items.COPPER_INGOT));
                    menu.slotsChanged(menu.getCraftingMatrix().toContainer());
                    CraftingTermSlot result = resultSlot(menu);
                    helper.assertTrue(result.getItem().is(Items.SPYGLASS), "the terminal should show the spyglass");

                    for (InventoryAction click : new InventoryAction[] {
                            InventoryAction.CRAFT_ITEM, InventoryAction.CRAFT_STACK, InventoryAction.CRAFT_SHIFT}) {
                        result.doClick(click, player);
                        helper.assertTrue(menu.getCarried().isEmpty() && E2eSupport.count(player, Items.SPYGLASS) == 0,
                                click + " should give nothing");
                    }
                    helper.assertTrue(stored(storage, player, Items.COPPER_INGOT) == 64
                                    && stored(storage, player, Items.AMETHYST_SHARD) == 32
                                    && menu.getCraftingMatrix().getStackInSlot(4).is(Items.COPPER_INGOT),
                            "a refused craft should cost nothing");

                    E2eSupport.grant(player, E2eStages.RECIPE_SPYGLASS);
                    result.doClick(InventoryAction.CRAFT_ITEM, player);
                    helper.assertTrue(menu.getCarried().is(Items.SPYGLASS), "the stage should open the recipe");
                    helper.assertTrue(stored(storage, player, Items.COPPER_INGOT) == 62, "from the network");
                })
                .thenSucceed();
    }

    /** One machine for each owner. The refused one sleeps, so the stage alone has to wake it. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void inscriber_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer without = E2ePlayers.join(helper).player();
        ServerPlayer with = E2ePlayers.join(helper).player();
        E2eSupport.grant(with, PROCESSORS);
        InscriberBlockEntity refused = inscriber(helper, without, new BlockPos(2, 2, 4));
        InscriberBlockEntity free = inscriber(helper, with, new BlockPos(5, 2, 4));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(printed(free) == 1, "the owner with the stage should get a print"))
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(printed(refused) == 0 && refused.getProcessingTime() == 0, "the other one should not start");
                    helper.assertTrue(refused.getInternalInventory().getStackInSlot(2).is(AEItems.SILICON.asItem()), "nor lose its silicon");
                    E2eSupport.grant(without, PROCESSORS);
                })
                .thenWaitUntil(() -> helper.assertTrue(printed(refused) == 1, "the stage should start it"))
                .thenSucceed();
    }

    private static InscriberBlockEntity inscriber(GameTestHelper helper, ServerPlayer owner, BlockPos at) {
        BlockPos pos = E2eSupport.placeAs(helper, owner, AEBlocks.INSCRIBER.asItem(), at);
        helper.setBlock(at.below(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        InscriberBlockEntity inscriber = (InscriberBlockEntity) helper.getLevel().getBlockEntity(pos);
        inscriber.getInternalInventory().setItemDirect(0, AEItems.SILICON_PRESS.stack());
        inscriber.getInternalInventory().setItemDirect(2, AEItems.SILICON.stack());
        return inscriber;
    }

    private static int printed(InscriberBlockEntity inscriber) {
        ItemStack result = inscriber.getInternalInventory().getStackInSlot(3);
        return result.is(AEItems.SILICON_PRINT.asItem()) ? result.getCount() : 0;
    }

    /** What nothing in Chapters stops is at least told to the pack author. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void lockedTransformRecipes_areReported(GameTestHelper helper) throws CommandSyntaxException {
        helper.assertValueEqual(UnenforcedRecipes.found().get("ae2:transform"), new UnenforcedRecipes.Open(1, 1),
                "locked recipes in the water");
        helper.assertFalse(UnenforcedRecipes.found().containsKey("ae2:inscriber"), "the inscriber asks");
        helper.assertFalse(UnenforcedRecipes.found().containsKey("ae2:charger"),
                "an entry with preventStationCraft off is meant to be open");
        helper.assertTrue(UnenforcedRecipes.found().keySet().stream().noneMatch(type -> type.startsWith("minecraft:")),
                "the stations of the game have their own checks, found " + UnenforcedRecipes.found());
        MinecraftServer server = helper.getLevel().getServer();
        helper.assertTrue(server.getCommands().getDispatcher().execute("chapters problems",
                        server.createCommandSourceStack().withSuppressedOutput()) >= UnenforcedRecipes.lines().size(),
                "/chapters problems should count them");
        helper.succeed();
    }

    private static CraftingTerminalPart buildNetwork(GameTestHelper helper, ServerPlayer player) {
        BlockPos cable = helper.absolutePos(CABLE);
        helper.setBlock(CABLE.east(), AEBlocks.CREATIVE_ENERGY_CELL.block());
        helper.setBlock(CABLE.west(), AEBlocks.DRIVE.block());
        DriveBlockEntity drive = (DriveBlockEntity) helper.getLevel().getBlockEntity(cable.west());
        drive.getInternalInventory().setItemDirect(0, AEItems.ITEM_CELL_1K.stack());
        PartHelper.setPart(helper.getLevel(), cable, null, player, AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT));
        return PartHelper.setPart(helper.getLevel(), cable, Direction.NORTH, player, AEParts.CRAFTING_TERMINAL.get());
    }

    private static CraftingTermMenu open(GameTestHelper helper, ServerPlayer player, CraftingTerminalPart terminal) {
        helper.assertTrue(MenuOpener.open(CraftingTermMenu.TYPE, player, MenuLocators.forPart(terminal)), "the menu should open");
        return (CraftingTermMenu) player.containerMenu;
    }

    private static CraftingTermSlot resultSlot(CraftingTermMenu menu) {
        return menu.slots.stream()
                .filter(CraftingTermSlot.class::isInstance)
                .map(CraftingTermSlot.class::cast)
                .findFirst()
                .orElseThrow();
    }

    private static long stored(MEStorage storage, ServerPlayer player, Item item) {
        return storage.extract(AEItemKey.of(item), 1000, Actionable.SIMULATE, IActionSource.ofPlayer(player));
    }
}
