package com.gabinx.chapters.loot;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.jetbrains.annotations.Nullable;

/**
 * Takes the items out of a loot roll that are locked with {@code preventLoot} for the player who caused it. Loot that no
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
        BlockState broken = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
        loot.removeIf(stack -> LockResolver.isRestricted(player, stack, Restriction.LOOT) && !isItself(broken, stack));
        return loot;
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
