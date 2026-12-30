package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.StationGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** The preview shows what the block will do for its owner, whoever is looking. */
@Mixin(CrafterMenu.class)
public abstract class CrafterMenuMixin {
    @Shadow
    @Final
    private CraftingContainer container;

    @Guards("hiding a locked result in the Crafter screen (the block itself has its own check)")
    //? if <26 {
    @ModifyExpressionValue(
            method = "refreshRecipeResult",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/CrafterBlock;getPotentialResults(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/CraftingInput;)Ljava/util/Optional;"
            )
    )
    private Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedPreview(Optional<RecipeHolder<CraftingRecipe>> found) {
    //?} else {
    /*@ModifyExpressionValue(
            method = "refreshRecipeResult",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/CrafterBlock;getPotentialResults(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/crafting/CraftingInput;)Ljava/util/Optional;"
            )
    )
    private Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedPreview(Optional<RecipeHolder<CraftingRecipe>> found) {
    *///?}
        return this.container instanceof CrafterBlockEntity crafter
                ? StationGate.filterCrafter(found, crafter, crafter.asCraftInput())
                : found;
    }
}
