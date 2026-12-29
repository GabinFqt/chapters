package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.equipment.sandPaper.SandPaperItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sandpaper in the hand of a player. A locked item comes back as it was. */
@Mixin(value = SandPaperItem.class, remap = false)
public abstract class SandPaperItemMixin {
    @Guards("polishing a locked item by hand with sandpaper")
    @WrapOperation(
            method = "finishUsingItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/equipment/sandPaper/SandPaperPolishingRecipe;applyPolish(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;")
    )
    private ItemStack chapters$refuseLockedPolishing(
            Level level, Vec3 position, ItemStack stack, ItemStack sandPaper, Operation<ItemStack> original,
            @Local(argsOnly = true) LivingEntity user) {
        if (user instanceof Player player && !CreateGate.mayPolish(player, stack)) {
            return stack;
        }
        return original.call(level, position, stack, sandPaper);
    }
}
