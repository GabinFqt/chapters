package com.gabinx.chapters.event;

import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Cauldrons fill and empty buckets and bottles without going through {@code FluidUtil}, {@code BucketItem#use} or
 * {@code BottleItem#use}. Gate both on {@code preventTransfer}, like the bucket and fluid-handler paths.
 */
public final class CauldronHandler {
    private CauldronHandler() {
    }

    public static void onUseOnBlock(PlayerInteractEvent.RightClickBlock event) {
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof AbstractCauldronBlock)) {
            return;
        }
        Fluid fluid = movedFluid(event.getItemStack(), state);
        if (fluid != null && LockResolver.isFluidLocked(event.getEntity(), fluid)) {
            LockMessages.fluid(event.getEntity(), fluid);
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** Fluid that using {@code held} on this cauldron would move into or out of a bucket or a bottle, else {@code null}. */
    @Nullable
    static Fluid movedFluid(ItemStack held, BlockState cauldron) {
        if (held.is(Items.BUCKET)) {
            if (cauldron.is(Blocks.WATER_CAULDRON)) {
                return Fluids.WATER;
            }
            if (cauldron.is(Blocks.LAVA_CAULDRON)) {
                return Fluids.LAVA;
            }
            return null;
        }
        if (held.is(Items.GLASS_BOTTLE)) {
            return cauldron.is(Blocks.WATER_CAULDRON) ? Fluids.WATER : null;
        }
        if (held.is(Items.POTION)) {
            boolean hasRoom = cauldron.is(Blocks.CAULDRON)
                    || cauldron.is(Blocks.WATER_CAULDRON) && cauldron.getValue(LayeredCauldronBlock.LEVEL) < 3;
            PotionContents potion = held.get(DataComponents.POTION_CONTENTS);
            return hasRoom && potion != null && potion.is(Potions.WATER) ? Fluids.WATER : null;
        }
        if (held.getItem() instanceof BucketItem bucket && bucket.content != Fluids.EMPTY) {
            return bucket.content;
        }
        return null;
    }
}
