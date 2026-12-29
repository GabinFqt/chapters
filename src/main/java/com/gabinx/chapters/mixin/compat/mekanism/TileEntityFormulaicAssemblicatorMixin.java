package com.gabinx.chapters.mixin.compat.mekanism;

import com.gabinx.chapters.compat.mekanism.MekanismOwners;
import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.HeldRefusal;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.stage.OwnerRevision;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StationGate;
import mekanism.common.content.assemblicator.RecipeFormula;
import mekanism.common.tile.machine.TileEntityFormulaicAssemblicator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The one machine of Mekanism that crafts the recipes of the crafting table, with a search of its own. */
@Mixin(value = TileEntityFormulaicAssemblicator.class, remap = false)
public abstract class TileEntityFormulaicAssemblicatorMixin {
    @Shadow
    public RecipeFormula formula;

    @Shadow
    private RecipeHolder<CraftingRecipe> cachedRecipe;

    @Shadow
    private ItemStack lastOutputStack;

    @Shadow
    public abstract boolean hasValidFormula();

    /** Mekanism tries a finished craft again on every tick until it goes through. */
    @Unique
    private final HeldRefusal chapters$refusal = new HeldRefusal();

    /** Each craft goes through here, by itself or from the buttons. */
    @Guards("locked recipes in the Formulaic Assemblicator")
    @Inject(method = "doSingleCraft", at = @At("HEAD"), cancellable = true)
    private void chapters$refuseLockedCraft(CallbackInfoReturnable<Boolean> cir) {
        TileEntityFormulaicAssemblicator machine = (TileEntityFormulaicAssemblicator) (Object) this;
        StageBook book = StageManager.get().book();
        if (book.hasNoCraftLocks()
                || lastOutputStack.isEmpty()
                || !(machine.getLevel() instanceof ServerLevel level)) {
            return;
        }
        RecipeHolder<CraftingRecipe> recipe = hasValidFormula() ? formula.recipe() : cachedRecipe;
        int revision = OwnerRevision.now();
        if (chapters$refusal.stands(recipe, lastOutputStack, book.index(), revision)) {
            cir.setReturnValue(false);
            return;
        }
        if (!StationGate.mayCraft(
                level.getServer(), machine, MekanismOwners.of(level, machine), recipe == null ? null : recipe.id(), lastOutputStack)) {
            chapters$refusal.hold(recipe, lastOutputStack, book.index(), revision);
            cir.setReturnValue(false);
        }
    }
}
