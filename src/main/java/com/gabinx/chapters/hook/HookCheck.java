package com.gabinx.chapters.hook;

import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Tells at startup which locks have no hook in the game. Every injector of the mod is optional, so another mod that
 * rewrites the same method costs one lock instead of the whole game; without this, nobody would know which.
 * <p>
 * The mixin plugin hands over each class it has changed, and {@link #reportMissing} looks for the calls to our
 * handlers in them once mod loading has gone far enough. Nothing runs after that.
 * <p>
 * Not in the mixin package, whose classes the game may not load, and free of any game class.
 */
public final class HookCheck {
    private static final Logger LOGGER = LoggerFactory.getLogger("chapters");

    /** One injector: the method of the mixin, and the lock that does not work without it. */
    public record Hook(String handler, String lock) {
    }

    /** One mixin, the class it changes, and the mod that class comes from ({@code null} when it is always there). */
    public record HookedClass(String mixin, String target, String mod, List<Hook> hooks) {
    }

    private static final String GENERIC_GATE = "locked recipes in machines of mods that Chapters does not know";

    public static final List<HookedClass> ALL = List.of(
            new HookedClass("AbstractArrowMixin", "net.minecraft.world.entity.projectile.AbstractArrow", null, List.of(
                    new Hook("chapters$blockPickup", "picking up a locked arrow or trident stuck in the ground"))),
            new HookedClass("AbstractContainerMenuMixin", "net.minecraft.world.inventory.AbstractContainerMenu", null, List.of(
                    new Hook("chapters$refuseLockedClick",
                            "moving a locked item in a menu, or taking a locked result that still shows (the inventory check still runs every second)"),
                    new Hook("chapters$holdChemicalActor", "moving a locked Mekanism chemical through a menu"))),
            new HookedClass("AbstractFurnaceBlockEntityMixin", "net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity", null, List.of(
                    new Hook("chapters$hideLockedRecipe", "locked recipes in furnaces, blast furnaces and smokers"))),
            new HookedClass("BlockItemMixin", "net.minecraft.world.item.BlockItem", null, List.of(
                    new Hook("chapters$refuseLockedBlock",
                            "placing a locked block that is not put on another one, such as a lily pad (the others flash on screen and go away)"))),
            new HookedClass("BottleItemMixin", "net.minecraft.world.item.BottleItem", null, List.of(
                    new Hook("chapters$blockFill", "filling a glass bottle from locked water"))),
            new HookedClass("BoundTickingBlockEntityMixin", "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity", null, List.of(
                    new Hook("chapters$rememberMachine", GENERIC_GATE))),
            new HookedClass("BrewingStandBlockEntityMixin", "net.minecraft.world.level.block.entity.BrewingStandBlockEntity", null, List.of(
                    new Hook("chapters$refuseLockedBrew", "brewing a locked item"))),
            new HookedClass("BucketItemMixin", "net.minecraft.world.item.BucketItem", null, List.of(
                    new Hook("chapters$blockFill", "filling a bucket with a locked fluid, or in a locked structure"),
                    new Hook("chapters$blockEmpty", "emptying a bucket of a locked fluid, or in a locked structure"))),
            new HookedClass("CachedCheckMixin", "net.minecraft.world.item.crafting.RecipeManager$1", null, List.of(
                    new Hook("chapters$askForEverybody", "keeping machines of other mods fast while their recipe is locked"),
                    new Hook("chapters$hideLockedRecipe", GENERIC_GATE))),
            new HookedClass("CampfireBlockEntityMixin", "net.minecraft.world.level.block.entity.CampfireBlockEntity", null, List.of(
                    new Hook("chapters$refuseLockedFood", "locked recipes on campfires"))),
            new HookedClass("CrafterBlockMixin", "net.minecraft.world.level.block.CrafterBlock", null, List.of(
                    new Hook("chapters$hideLockedRecipe", "locked recipes in Crafters"))),
            new HookedClass("CrafterMenuMixin", "net.minecraft.world.inventory.CrafterMenu", null, List.of(
                    new Hook("chapters$hideLockedPreview", "hiding a locked result in the Crafter screen (the block itself has its own check)"))),
            new HookedClass("CraftingMenuMixin", "net.minecraft.world.inventory.CraftingMenu", null, List.of(
                    new Hook("chapters$hideLockedResult", "hiding a locked result in the crafting grids (taking it has its own check)"))),
            new HookedClass("FlintAndSteelItemMixin", "net.minecraft.world.item.FlintAndSteelItem", null, List.of(
                    new Hook("chapters$refuseLockedFire",
                            "refusing a locked fire before it burns (it still goes out at once, and the lighter is worn)"))),
            new HookedClass("FluidUtilMixin", "net.neoforged.neoforge.fluids.FluidUtil", null, List.of(
                    new Hook("chapters$holdFillActor", "filling a container with a locked fluid from a tank"),
                    new Hook("chapters$holdEmptyActor", "emptying a container of a locked fluid into a tank"),
                    new Hook("chapters$gatePlaceFluid", "placing a locked fluid from a container of another mod"),
                    new Hook("chapters$blockTransferByAmount", "moving a locked fluid between a container and a tank"),
                    new Hook("chapters$blockTransferByStack", "moving an exact amount of a locked fluid between a container and a tank"))),
            new HookedClass("HopperBlockEntityMixin", "net.minecraft.world.level.block.entity.HopperBlockEntity", null, List.of(
                    new Hook("chapters$leaveKeptStack", "keeping hoppers away from what a lock threw out of an inventory"))),
            new HookedClass("MerchantContainerMixin", "net.minecraft.world.inventory.MerchantContainer", null, List.of(
                    new Hook("chapters$refuseLockedTrade", "refusing a trade for or with a locked item"))),
            new HookedClass("MerchantMenuMixin", "net.minecraft.world.inventory.MerchantMenu", null, List.of(
                    new Hook("chapters$hideLockedTrades", "choosing the right trade from a list without the locked ones"))),
            new HookedClass("NaturalSpawnerMixin", "net.minecraft.world.level.NaturalSpawner", null, List.of(
                    new Hook("chapters$refuseLockedSpawn", "natural spawns of a locked entity"))),
            new HookedClass("RecipeCacheMixin", "net.minecraft.world.item.crafting.RecipeCache", null, List.of(
                    new Hook("chapters$askForEverybody", "keeping a refused craft of one machine out of the cache that all share"),
                    new Hook("chapters$askForMachineAgain", GENERIC_GATE),
                    new Hook("chapters$hideLockedRecipe", GENERIC_GATE))),
            new HookedClass("RecipeManagerMixin", "net.minecraft.world.item.crafting.RecipeManager", null, List.of(
                    new Hook("chapters$hideLockedRecipe", GENERIC_GATE),
                    new Hook("chapters$hideLockedRecipes", GENERIC_GATE))),
            new HookedClass("ServerGamePacketListenerImplMixin", "net.minecraft.server.network.ServerGamePacketListenerImpl", null, List.of(
                    new Hook("chapters$dropLockedBeforeRecipe",
                            "filling a crafting grid from the recipe book with a locked item (the inventory check still runs every second)"),
                    new Hook("chapters$dropLockedBeforeTrade",
                            "paying a villager with a locked item from the trade list (the inventory check still runs every second)"))),
            new HookedClass("ServerPlayerMixin", "net.minecraft.server.level.ServerPlayer", null, List.of(
                    new Hook("chapters$refuseLockedScreen",
                            "refusing a locked screen before it opens (it still closes at once)"),
                    new Hook("chapters$hideLockedTrades", "hiding the trades of a villager for or with a locked item"))),
            new HookedClass("SmithingMenuMixin", "net.minecraft.world.inventory.SmithingMenu", null, List.of(
                    new Hook("chapters$hideLockedResult", "locked recipes in the smithing table"))),
            new HookedClass("StonecutterMenuMixin", "net.minecraft.world.inventory.StonecutterMenu", null, List.of(
                    new Hook("chapters$rememberPlayer", "locked recipes in the stonecutter"),
                    new Hook("chapters$hideLockedResult", "locked recipes in the stonecutter"))),
            new HookedClass("TrialSpawnerMixin", "net.minecraft.world.level.block.entity.trialspawner.TrialSpawner", null, List.of(
                    new Hook("chapters$refuseLockedSpawn", "keeping locked entities out of trial spawners"))),
            new HookedClass("CraftingTermSlotMixin", "appeng.menu.slot.CraftingTermSlot", "ae2", List.of(
                    new Hook("chapters$refuseLockedCraft",
                            "refusing a locked craft in an AE2 terminal before it takes the ingredients (its output is still taken away)"))),
            new HookedClass("InscriberBlockEntityMixin", "appeng.blockentity.misc.InscriberBlockEntity", "ae2", List.of(
                    new Hook("chapters$hideLockedRecipe", "locked recipes in the AE2 Inscriber"))),
            new HookedClass("BasicRecipeTransferHandlerServerMixin", "mezz.jei.common.transfer.BasicRecipeTransferHandlerServer", "jei", List.of(
                    new Hook("chapters$dropLockedBeforeTransfer",
                            "filling a grid from JEI with a locked item (the inventory check still runs every second)"))),
            new HookedClass("FillRecipeC2SPacketMixin", "dev.emi.emi.network.FillRecipeC2SPacket", "emi", List.of(
                    new Hook("chapters$dropLockedBeforeFill",
                            "filling a grid from EMI with a locked item (the inventory check still runs every second)"))),
            new HookedClass("InputSlotCrafterMixin", "me.shedaniel.rei.impl.common.transfer.InputSlotCrafter", "roughlyenoughitems", List.of(
                    new Hook("chapters$dropLockedBeforeReiFill",
                            "filling a grid from REI with a locked item (the inventory check still runs every second)"))),
            new HookedClass("ChemicalUtilsMixin", "mekanism.api.chemical.ChemicalUtils", "mekanism", List.of(
                    new Hook("chapters$gateInsertHandler", "inserting a locked chemical"),
                    new Hook("chapters$gateInsertTanks", "inserting a locked chemical into a tank"),
                    new Hook("chapters$gateExtractLongHandler", "extracting an amount of a locked chemical"),
                    new Hook("chapters$gateExtractLongTanks", "extracting an amount of a locked chemical from a tank"),
                    new Hook("chapters$gateExtractStackHandler", "extracting a locked chemical"),
                    new Hook("chapters$gateExtractStackTanks", "extracting a locked chemical from a tank"))),
            new HookedClass("ChemicalInventorySlotMixin", "mekanism.common.inventory.slot.chemical.ChemicalInventorySlot", "mekanism", List.of(
                    new Hook("chapters$refuseHeldChemical", "putting an item that holds a locked chemical into a machine slot"),
                    new Hook("chapters$refuseConversion", "putting an item that turns into a locked chemical into a machine slot"))),
            new HookedClass("FluidUtilsMixin", "mekanism.common.util.FluidUtils", "mekanism", List.of(
                    new Hook("chapters$refuseLockedFluid", "using a bucket or another container with a locked fluid on a Mekanism tank"))),
            new HookedClass("PacketDropperUseMixin", "mekanism.common.network.to_server.PacketDropperUse", "mekanism", List.of(
                    new Hook("chapters$refuseChemical", "moving a locked chemical with the Gauge Dropper"),
                    new Hook("chapters$refuseFluid", "moving a locked fluid with the Gauge Dropper"))),
            new HookedClass("RecipeCacheLookupMonitorMixin", "mekanism.common.recipe.lookup.monitor.RecipeCacheLookupMonitor", "mekanism", List.of(
                    new Hook("chapters$attachPermit", "locked recipes in the machines of Mekanism"))),
            new HookedClass("CachedRecipeMixin", "mekanism.api.recipes.cache.CachedRecipe", "mekanism", List.of(
                    new Hook("chapters$waitForPermit", "stopping the machines of Mekanism on a locked recipe"))),
            new HookedClass("TileEntityFormulaicAssemblicatorMixin", "mekanism.common.tile.machine.TileEntityFormulaicAssemblicator", "mekanism", List.of(
                    new Hook("chapters$refuseLockedCraft", "locked recipes in the Formulaic Assemblicator"))),
            new HookedClass("BasinOperatingBlockEntityMixin", "com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity", "create", List.of(
                    new Hook("chapters$refuseLockedRecipe", "locked recipes in a basin (Create)"))),
            new HookedClass("MechanicalPressBlockEntityMixin", "com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity", "create", List.of(
                    new Hook("chapters$hideLockedRecipe", "locked recipes in the Mechanical Press"))),
            new HookedClass("DeployerBlockEntityMixin", "com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity", "create", List.of(
                    new Hook("chapters$hideLockedRecipe", "locked recipes in the Deployer"))),
            new HookedClass("MillstoneBlockEntityMixin", "com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity", "create", List.of(
                    new Hook("chapters$dropLastRecipe", "a locked recipe that the Millstone remembers"),
                    new Hook("chapters$hideLockedRecipe", "locked recipes in the Millstone"))),
            new HookedClass("CrushingWheelControllerBlockEntityMixin", "com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity", "create", List.of(
                    new Hook("chapters$letLockedPass", "locked recipes in the Crushing Wheels"))),
            new HookedClass("MechanicalCrafterBlockEntityMixin", "com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity", "create", List.of(
                    new Hook("chapters$holdCrafter", "locked recipes in the Mechanical Crafters"))),
            new HookedClass("RecipeGridHandlerMixin", "com.simibubi.create.content.kinetics.crafter.RecipeGridHandler", "create", List.of(
                    new Hook("chapters$hideLockedCrafting", "locked crafting recipes in the Mechanical Crafters"),
                    new Hook("chapters$hideLockedMechanical", "locked mechanical crafting recipes"))),
            new HookedClass("SawBlockEntityMixin", "com.simibubi.create.content.kinetics.saw.SawBlockEntity", "create", List.of(
                    new Hook("chapters$hideLockedRecipes", "locked recipes in the Mechanical Saw"))),
            new HookedClass("AirCurrentMixin", "com.simibubi.create.content.kinetics.fan.AirCurrent", "create", List.of(
                    new Hook("chapters$holdFanForEntity", "locked recipes on items that lie before an Encased Fan"),
                    new Hook("chapters$holdFanForBelt", "locked recipes on belts and depots before an Encased Fan"))),
            new HookedClass("RecipeApplierMixin", "com.simibubi.create.foundation.recipe.RecipeApplier", "create", List.of(
                    new Hook("chapters$refuseLockedRecipe", "locked recipes of the Encased Fan"))),
            new HookedClass("SpoutBlockEntityMixin", "com.simibubi.create.content.fluids.spout.SpoutBlockEntity", "create", List.of(
                    new Hook("chapters$refuseLockedFilling", "locked recipes in the Spout"))),
            new HookedClass("ItemDrainBlockEntityMixin", "com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity", "create", List.of(
                    new Hook("chapters$refuseLockedEmptying", "locked recipes in the Item Drain"))),
            new HookedClass("ManualApplicationRecipeMixin", "com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe", "create", List.of(
                    new Hook("chapters$hideLockedRecipe", "a locked item application on a block in the world (Create)"))),
            new HookedClass("SandPaperItemMixin", "com.simibubi.create.content.equipment.sandPaper.SandPaperItem", "create", List.of(
                    new Hook("chapters$refuseLockedPolishing", "polishing a locked item by hand with sandpaper"))));

    /** Changed classes by the simple name of the mixin. MixinExtras may still work on them after the plugin is told. */
    private static final Map<String, ClassNode> APPLIED = new ConcurrentHashMap<>();

    private static volatile List<Hook> missingAtStartup = List.of();

    private HookCheck() {
    }

    /** From the mixin plugin, each time a mixin of the mod has been applied. */
    public static void applied(String mixinClassName, ClassNode target) {
        APPLIED.put(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1), target);
    }

    /** Loads the hooked classes, which applies their mixins, then writes one warning for each hook that is missing. */
    public static void reportMissing(Predicate<String> isModLoaded) {
        List<Hook> found = new ArrayList<>();
        for (HookedClass hooked : ALL) {
            if (hooked.mod() != null && !isModLoaded.test(hooked.mod())) {
                continue;
            }
            load(hooked.target());
            for (Hook hook : missing(hooked, APPLIED.remove(hooked.mixin()))) {
                LOGGER.warn(
                        "Lock not enforced: {}. {}.{} found no place in {}, which another mod probably changes",
                        hook.lock(), hooked.mixin(), hook.handler(), hooked.target());
                found.add(hook);
            }
        }
        missingAtStartup = List.copyOf(found);
    }

    /** Whether every hook of these mixins has its place in the game, once {@link #reportMissing} has looked. */
    public static boolean areInPlace(String... mixins) {
        for (String mixin : mixins) {
            HookedClass hooked = ALL.stream().filter(known -> known.mixin().equals(mixin)).findFirst().orElseThrow();
            if (hooked.hooks().stream().anyMatch(missingAtStartup::contains)) {
                return false;
            }
        }
        return true;
    }

    /** What {@link #reportMissing} warned about. */
    public static List<Hook> missingAtStartup() {
        return missingAtStartup;
    }

    private static void load(String className) {
        try {
            Class.forName(className, false, HookCheck.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            LOGGER.debug("{} does not exist", className);
        }
    }

    /** @param target the class after its mixins, {@code null} when ours was not applied at all */
    public static List<Hook> missing(HookedClass hooked, ClassNode target) {
        List<Hook> missing = new ArrayList<>();
        for (Hook hook : hooked.hooks()) {
            if (target == null || !isCalled(target, hook.handler())) {
                missing.add(hook);
            }
        }
        return missing;
    }

    /** Mixin merges a handler into the class whether it found a place for it or not: only a call to it counts. */
    private static boolean isCalled(ClassNode target, String handler) {
        for (MethodNode method : target.methods) {
            // Mixin adds a prefix to the name, and MixinExtras bridges that carry it too.
            if (method.name.contains(handler)) {
                continue;
            }
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && call.name.contains(handler)) {
                    return true;
                }
            }
        }
        return false;
    }
}
