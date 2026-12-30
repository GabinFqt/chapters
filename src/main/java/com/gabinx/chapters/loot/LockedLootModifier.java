package com.gabinx.chapters.loot;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StructureLocks;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.monster.piglin.Piglin;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Takes the items out of a loot roll that are locked with {@code preventLoot} for the player who caused it, or gives their
 * {@code lootReplacement}, and takes everything out of a chest in a structure that is locked that way. Loot that no
 * player caused stays whole, and so does what a machine gets when nobody knows whom it works for.
 * <p>
 * What a piglin gives for gold is such a roll too. It follows {@code preventTrade}, like the offers of a villager.
 */
public final class LockedLootModifier extends LootModifier {
    public static final MapCodec<LockedLootModifier> CODEC =
            RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, LockedLootModifier::new));

    /** A replacement can be locked itself, and then its own one counts. Two that name each other end here. */
    private static final int MAX_REPLACEMENTS = 8;

    //? if <26 {
    public LockedLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    //?} else {
    /*public LockedLootModifier(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    *///?}
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        StageBook book = StageManager.get().book();
        if (loot.isEmpty() || book.leavesLootAlone() && book.leavesTradesAlone() || EffectiveStages.areOutOfReach()) {
            return loot;
        }
        Piglin piglin = LootPlayer.barteringPiglin(context);
        if (piglin != null) {
            ServerPlayer customer = book.leavesTradesAlone() ? null : LootPlayer.customerOf(piglin);
            return customer == null || LockResolver.isFree(customer)
                    ? loot : withoutLocked(loot, customer, Restriction.TRADE, null);
        }
        if (book.leavesLootAlone()) {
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
        return withoutLocked(loot, player, Restriction.LOOT, context.getParamOrNull(LootContextParams.BLOCK_STATE));
    }

    private static ObjectArrayList<ItemStack> withoutLocked(
            ObjectArrayList<ItemStack> loot, ServerPlayer player, Restriction restriction, @Nullable BlockState broken) {
        List<ItemStack> instead = new ArrayList<>();
        loot.removeIf(stack -> {
            if (!LockResolver.isRestricted(player, stack, restriction) || isItself(broken, stack)) {
                return false;
            }
            ItemStack given = replacement(player, stack, restriction);
            while (!given.isEmpty()) {
                instead.add(given.split(given.getMaxStackSize()));
            }
            return true;
        });
        loot.addAll(instead);
        return loot;
    }

    /** As many of the item that the lock names, or nothing. */
    private static ItemStack replacement(ServerPlayer player, ItemStack locked, Restriction restriction) {
        ItemStack stack = locked;
        for (int i = 0; i < MAX_REPLACEMENTS; i++) {
            ResourceLocation id = LockResolver.lootReplacement(player, stack, restriction);
            if (id == null) {
                return ItemStack.EMPTY;
            }
            // An unknown id gives air, which is nothing too: StageContentCheck has told the pack author.
            stack = new ItemStack(BuiltInRegistries.ITEM.get(id), locked.getCount());
            if (!LockResolver.isRestricted(player, stack, restriction)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Only for what a chest, a pot or suspicious sand holds. A reward can be given to somebody who stands there. */
    private static boolean isInLockedStructure(ServerPlayer player, LootContext context) {
        Vec3 origin = context.getParamOrNull(LootContextParams.ORIGIN);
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
