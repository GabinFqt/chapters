package com.gabinx.chapters.loot;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StructureLocks;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.jetbrains.annotations.Nullable;

/**
 * Takes the items out of a loot roll that are locked with {@code preventLoot} for the player who caused it, and
 * everything out of a chest in a structure that is locked that way. Loot that no
 * player caused stays whole, and so does what a machine gets: automation is free everywhere in this mod.
 */
public final class LockedLootModifier extends LootModifier {
    public static final MapCodec<LockedLootModifier> CODEC =
            RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, LockedLootModifier::new));

    public LockedLootModifier(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (StageManager.get().book().leavesLootAlone() || loot.isEmpty()) {
            return loot;
        }
        ServerPlayer player = LootPlayer.of(context);
        if (player == null || LockResolver.isFree(player)) {
            return loot;
        }
        if (isInLockedStructure(player, context)) {
            loot.clear();
            return loot;
        }
        BlockState broken = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
        loot.removeIf(stack -> LockResolver.isRestricted(player, stack, Restriction.LOOT) && !isItself(broken, stack));
        return loot;
    }

    /** Only for what a chest, a pot or suspicious sand holds. A reward can be given to somebody who stands there. */
    private static boolean isInLockedStructure(ServerPlayer player, LootContext context) {
        Vec3 origin = context.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin == null || StageManager.get().book().hasNoLocks(ContentKind.STRUCTURE)) {
            return false;
        }
        BlockPos pos = BlockPos.containing(origin);
        BlockEntity holder = context.getLevel().getBlockEntity(pos);
        return (holder instanceof RandomizableContainer || holder instanceof BrushableBlockEntity)
                && StructureLocks.lockedAt(player, pos, Restriction.LOOT) != null;
    }

    /** A block that drops itself is no reward: somebody placed it, and it can hold the content of a shulker box. */
    private static boolean isItself(@Nullable BlockState broken, ItemStack stack) {
        return broken != null && stack.is(broken.getBlock().asItem());
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
