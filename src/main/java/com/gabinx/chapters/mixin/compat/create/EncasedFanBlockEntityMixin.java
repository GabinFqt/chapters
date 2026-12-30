package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateMachines;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Tells the washing, haunting, smoking and blasting of an Encased Fan which fan it is for. All of it happens in the tick of
 * the fan: on items that lie in the world, on belts and in depots. On its own tick and not through {@code GenericGate},
 * which does not see the ticks that an item such as the Watch of Flowing Time of ProjectE adds.
 */
@Mixin(value = EncasedFanBlockEntity.class, remap = false)
public abstract class EncasedFanBlockEntityMixin {
    @Guards("locked recipes before an Encased Fan")
    @WrapMethod(method = "tick")
    private void chapters$holdFan(Operation<Void> original) {
        CreateMachines.workingFor((BlockEntity) (Object) this, original::call);
    }
}
