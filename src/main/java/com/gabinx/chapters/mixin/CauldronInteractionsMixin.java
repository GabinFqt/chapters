/*!stonecutter-disabled
package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.cauldron.CauldronInteractions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/^*
 * Cauldrons fill and empty buckets and bottles without going through {@code FluidUtil}, {@code BucketItem#use} or
 * {@code BottleItem#use}. Gate both on {@code preventTransfer}, like the bucket and fluid-handler paths.
 ^/
@Mixin(CauldronInteractions.class)
public abstract class CauldronInteractionsMixin {
    @Guards("taking a locked fluid out of a cauldron with a bucket")
    @Inject(method = "fillBucket", at = @At("HEAD"), cancellable = true)
    private static void chapters$gateCauldronFill(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        ItemStack itemInHand,
        ItemStack newItem,
        Predicate<BlockState> canFill,
        SoundEvent soundEvent,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (!(newItem.getItem() instanceof BucketItem bucket)) {
            return;
        }
        Fluid fluid = bucket.content;
        if (fluid != null && fluid != Fluids.EMPTY && LockResolver.isFluidLocked(player, fluid)) {
            LockMessages.fluid(player, fluid);
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    @Guards("emptying a bucket of a locked fluid into a cauldron")
    @Inject(method = "emptyBucket", at = @At("HEAD"), cancellable = true)
    private static void chapters$gateCauldronEmpty(
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        ItemStack itemInHand,
        BlockState newState,
        SoundEvent soundEvent,
        CallbackInfoReturnable<InteractionResult> cir
    ) {
        if (!(itemInHand.getItem() instanceof BucketItem bucket)) {
            return;
        }
        Fluid fluid = bucket.content;
        if (fluid != null && fluid != Fluids.EMPTY && LockResolver.isFluidLocked(player, fluid)) {
            LockMessages.fluid(player, fluid);
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }

    /^*
     * Bottles have no method of their own: the game registers one lambda for each. Gate them as they are registered,
     * because the name of a lambda changes with any edit of the class.
     ^/
    @Guards("moving locked water between a bottle and a cauldron")
    @WrapOperation(
        method = "bootStrap",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/core/cauldron/CauldronInteraction$Dispatcher;put(Lnet/minecraft/world/item/Item;Lnet/minecraft/core/cauldron/CauldronInteraction;)V"
        )
    )
    private static void chapters$gateCauldronBottles(
        CauldronInteraction.Dispatcher dispatcher,
        Item item,
        CauldronInteraction interaction,
        Operation<Void> original
    ) {
        if (item != Items.GLASS_BOTTLE && item != Items.POTION) {
            original.call(dispatcher, item, interaction);
            return;
        }
        CauldronInteraction gated = (state, level, pos, player, hand, itemInHand) -> {
            if (chapters$movesWater(state, itemInHand) && LockResolver.isFluidLocked(player, Fluids.WATER)) {
                LockMessages.fluid(player, Fluids.WATER);
                return InteractionResult.FAIL;
            }
            return interaction.interact(state, level, pos, player, hand, itemInHand);
        };
        original.call(dispatcher, item, gated);
    }

    /^* False for a potion that is not water, and for water on a full cauldron: the player then drinks as usual. ^/
    @Unique
    private static boolean chapters$movesWater(BlockState state, ItemStack bottle) {
        if (bottle.is(Items.GLASS_BOTTLE)) {
            return true;
        }
        PotionContents potion = bottle.get(DataComponents.POTION_CONTENTS);
        return potion != null && potion.is(Potions.WATER)
                && !(state.hasProperty(LayeredCauldronBlock.LEVEL) && state.getValue(LayeredCauldronBlock.LEVEL) == 3);
    }
}

*/