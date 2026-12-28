package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateMachines;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.fan.AirCurrent;
import com.simibubi.create.content.kinetics.fan.IAirCurrentSource;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Tells the washing, haunting, smoking and blasting of an Encased Fan which fan it is for. */
@Mixin(value = AirCurrent.class, remap = false)
public abstract class AirCurrentMixin {
    @Shadow
    @Final
    public IAirCurrentSource source;

    @WrapOperation(
            method = "tickAffectedEntities",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessing;applyProcessing(Lnet/minecraft/world/entity/item/ItemEntity;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Z"),
            require = 0
    )
    private boolean chapters$holdFanForEntity(ItemEntity item, FanProcessingType type, Operation<Boolean> original) {
        return source instanceof BlockEntity fan
                ? CreateMachines.workingFor(fan, () -> original.call(item, type))
                : original.call(item, type);
    }

    /** In the lambda that looks at each item of a belt or a depot. */
    @WrapOperation(
            method = "lambda$tickAffectedHandlers$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessing;applyProcessing(Lcom/simibubi/create/content/kinetics/belt/transport/TransportedItemStack;Lnet/minecraft/world/level/Level;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Lcom/simibubi/create/content/kinetics/belt/behaviour/TransportedItemStackHandlerBehaviour$TransportedResult;"),
            require = 0
    )
    private TransportedResult chapters$holdFanForBelt(
            TransportedItemStack item, Level level, FanProcessingType type, Operation<TransportedResult> original) {
        return source instanceof BlockEntity fan
                ? CreateMachines.workingFor(fan, () -> original.call(item, level, type))
                : original.call(item, level, type);
    }
}
