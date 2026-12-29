package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateMachines;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The last crafter of a chain makes the craft, and the search for its recipe does not know which one that is. */
@Mixin(value = MechanicalCrafterBlockEntity.class, remap = false)
public abstract class MechanicalCrafterBlockEntityMixin {
    @Guards("locked recipes in the Mechanical Crafters")
    @WrapOperation(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/crafter/RecipeGridHandler;tryToApplyRecipe(Lnet/minecraft/world/level/Level;Lcom/simibubi/create/content/kinetics/crafter/RecipeGridHandler$GroupedItems;)Lnet/minecraft/world/item/ItemStack;")
    )
    private ItemStack chapters$holdCrafter(Level level, RecipeGridHandler.GroupedItems items, Operation<ItemStack> original) {
        return CreateMachines.workingFor((BlockEntity) (Object) this, () -> original.call(level, items));
    }
}
