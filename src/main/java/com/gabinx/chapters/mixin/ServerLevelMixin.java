package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.EntityHandler;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.stream.Stream;

/**
 * The mobs of a new chunk come in here, once and on the server thread. The spawn events of a structure fire earlier, on
 * the threads that make the terrain, where nobody may look at players.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
    @ModifyVariable(method = "addWorldGenChunkEntities", at = @At("HEAD"), argsOnly = true)
    private Stream<Entity> chapters$leaveOutLockedMobs(Stream<Entity> entities) {
        return EntityHandler.withoutLockedMobs((ServerLevel) (Object) this, entities);
    }
}
