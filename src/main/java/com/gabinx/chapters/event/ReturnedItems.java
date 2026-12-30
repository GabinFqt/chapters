package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

//? if <26 {
import com.gabinx.chapters.stage.PlayerNames;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
//?} else {
/*import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedDataType;
*///?}

/**
 * Stacks that a lock threw out and that cannot wait on the ground: they fell into the void, too many lay there
 * already, or another mod let them go nowhere else. Kept with the world, and given back to their owner once they may
 * hold them: when their stages or the locks change, at login and after a respawn.
 */
public final class ReturnedItems extends SavedData {
    /** A damaged entry, or the item of a mod that is gone, costs that alone: the game logs it and keeps the others. */
    //? if <26 {
    private static final String FILE = "chapters_returned_items";
    private static final Factory<ReturnedItems> FACTORY = new Factory<>(ReturnedItems::new, ReturnedItems::load);
    //?} else {
    /*static final Codec<ReturnedItems> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.CODEC.listOf())
            .xmap(ReturnedItems::new, saved -> saved.byOwner);
    private static final SavedDataType<ReturnedItems> TYPE = new SavedDataType<>(
            ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "returned_items"), ReturnedItems::new, CODEC);
    *///?}
    /** For each player. It is there for whatever gives a locked item again and again. */
    static final int MAX_STACKS = 128;

    private final Map<UUID, List<ItemStack>> byOwner = new HashMap<>();

    //? if <26 {
    static ReturnedItems get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    //?} else {
    /*ReturnedItems() {
    }

    private ReturnedItems(Map<UUID, List<ItemStack>> saved) {
        saved.forEach((owner, stacks) -> byOwner.put(owner, new ArrayList<>(stacks)));
    }

    static ReturnedItems get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    *///?}
    }

    /** Fires for every entity that goes away, so the checks that tell most of them apart come first. */
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity entity
                && entity.getTarget() != null
                && entity.getRemovalReason() == Entity.RemovalReason.DISCARDED
                // The game's own limit. Higher up, something has taken the stack and would have it twice.
                && entity.getY() < event.getLevel().getMinBuildHeight() - 64
                && !entity.getItem().isEmpty()
                && event.getLevel().getServer() != null
                && LockedDrops.wasDroppedByLock(entity)) {
            get(event.getLevel().getServer()).hold(entity.getTarget(), entity.getItem().copy());
        }
    }

    boolean hasRoom(UUID owner, ItemStack stack) {
        List<ItemStack> held = byOwner.getOrDefault(owner, List.of());
        int room = (MAX_STACKS - held.size()) * stack.getMaxStackSize();
        for (ItemStack other : held) {
            room += ItemStack.isSameItemSameComponents(other, stack) ? other.getMaxStackSize() - other.getCount() : 0;
        }
        return room >= stack.getCount();
    }

    /** @return {@code false} when there is no room left for this player */
    boolean hold(UUID owner, ItemStack stack) {
        if (!hasRoom(owner, stack)) {
            return false;
        }
        keep(owner, stack);
        return true;
    }

    /** Without a limit, for a stack that would be lost otherwise. */
    void keep(UUID owner, ItemStack stack) {
        List<ItemStack> held = byOwner.computeIfAbsent(owner, id -> new ArrayList<>());
        ItemStack rest = stack.copy();
        for (ItemStack other : held) {
            if (ItemStack.isSameItemSameComponents(other, rest)) {
                int moved = Math.min(rest.getCount(), other.getMaxStackSize() - other.getCount());
                other.grow(moved);
                rest.shrink(moved);
            }
        }
        if (!rest.isEmpty()) {
            held.add(rest);
        }
        setDirty();
    }

    /** Hands over what the player may hold by now. Costs one lookup when nothing is held for them. */
    static void giveBack(ServerPlayer player) {
        ReturnedItems returned = get(player.level().getServer());
        List<ItemStack> held = returned.byOwner.get(player.getUUID());
        if (held == null || !player.isAlive()) {
            return;
        }
        List<ItemStack> due = new ArrayList<>();
        held.removeIf(stack -> !LockResolver.isRestricted(player, stack, Restriction.INVENTORY) && due.add(stack));
        if (held.isEmpty()) {
            returned.byOwner.remove(player.getUUID());
        }
        if (due.isEmpty()) {
            return;
        }
        returned.setDirty();
        player.sendSystemMessage(Component.translatable("chapters.item.returned",
                ComponentUtils.formatList(due.stream().map(ItemStack::getHoverName).distinct().toList(), Function.identity())));
        for (ItemStack stack : due) {
            // Takes what fits out of the stack. The rest lies at their feet, like any gift of the game.
            player.getInventory().add(stack);
            ItemStack left = stack.isEmpty() ? stack : LockedDrops.putOnGround(player, stack, entity -> { });
            if (!left.isEmpty()) {
                returned.keep(player.getUUID(), left);
            }
        }
    }

    //? if <26 {
    static ReturnedItems load(CompoundTag tag, HolderLookup.Provider registries) {
        ReturnedItems loaded = new ReturnedItems();
        for (String key : tag.getAllKeys()) {
            try {
                UUID owner = UUID.fromString(key);
                List<ItemStack> stacks = new ArrayList<>();
                for (Tag entry : tag.getList(key, Tag.TAG_COMPOUND)) {
                    ItemStack.parse(registries, entry).ifPresentOrElse(stacks::add, () -> Chapters.LOGGER.error(
                            "Lost a stack that waited for {}, because the game cannot read it. Its mod may be gone: {}",
                            PlayerNames.of(ServerLifecycleHooks.getCurrentServer(), owner), entry));
                }
                loaded.byOwner.put(owner, stacks);
            } catch (IllegalArgumentException e) {
                Chapters.LOGGER.warn("Ignored an entry of {} whose key is not a player id: {}", FILE, key);
            }
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        byOwner.forEach((owner, stacks) -> {
            ListTag list = new ListTag();
            stacks.forEach(stack -> list.add(stack.save(registries)));
            tag.put(owner.toString(), list);
        });
        return tag;
    }
    //?}
}
