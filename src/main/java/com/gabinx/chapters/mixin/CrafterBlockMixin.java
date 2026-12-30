package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.StationGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** Filters after {@code getPotentialResults}, whose cache is shared by every Crafter of the server. */
@Mixin(CrafterBlock.class)
public abstract class CrafterBlockMixin {
    @Guards("locked recipes in Crafters")
    //? if <26 {
    @ModifyExpressionValue(
            method = "dispenseFrom",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/CrafterBlock;getPotentialResults(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/crafting/CraftingInput;)Ljava/util/Optional;"
            )
    )
    private Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<CraftingRecipe>> found, BlockState state, ServerLevel level, BlockPos pos) {
    //?} else {
    /*@ModifyExpressionValue(
            method = "dispenseFrom",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/CrafterBlock;getPotentialResults(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/crafting/CraftingInput;)Ljava/util/Optional;"
            )
    )
    private Optional<RecipeHolder<CraftingRecipe>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<CraftingRecipe>> found, BlockState state, ServerLevel level, BlockPos pos) {
    *///?}
        return found.isPresent() && level.getBlockEntity(pos) instanceof CrafterBlockEntity crafter
                ? StationGate.filterCrafter(found, crafter, crafter.asCraftInput())
                : found;
    }
}
