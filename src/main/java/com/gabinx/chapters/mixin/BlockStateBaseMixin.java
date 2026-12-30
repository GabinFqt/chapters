package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tells {@link GenericGate} which block entity ticks. Where the ticker is handed out and not where the game calls it: items
 * that make machines faster, such as the Watch of Flowing Time of ProjectE, call it themselves. Asked once for a block
 * entity, when its chunk loads or its block changes.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {
    @Guards(Guards.OTHER_MACHINES)
    @ModifyReturnValue(method = "getTicker", at = @At("RETURN"))
    @Nullable
    private <T extends BlockEntity> BlockEntityTicker<T> chapters$rememberMachine(
            @Nullable BlockEntityTicker<T> ticker,
            @Local(argsOnly = true) Level level, @Local(argsOnly = true) BlockEntityType<T> type) {
        return ticker == null ? null : GenericGate.watched(ticker, level, type);
    }
}
