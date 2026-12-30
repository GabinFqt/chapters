package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

//? if <26 {
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.jetbrains.annotations.Nullable;
import java.util.Collection;
//?} else {
/*import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import java.util.List;
*///?}

/**
 * Which stages of a party are only there because somebody had them before they joined. A stage that no member brought,
 * or that the party has earned since, is not listed: it belongs to the party for good. So is everything a party had
 * before Chapters wrote this down.
 */
public final class BroughtStages {
    /** One damaged entry costs that stage or that member alone: the game logs the error and keeps the others. */
    //? if <26 {
    private static final String BROUGHT = "brought";
    private static final String HELD_BACK = "held_back";
    //?} else {
    /*public static final Codec<BroughtStages> CODEC = RecordCodecBuilder.create(brought -> brought.group(
            Codec.unboundedMap(ResourceLocation.CODEC, UUIDUtil.STRING_CODEC.listOf())
                    .optionalFieldOf("brought", Map.of()).forGetter(stages -> lists(stages.broughtBy)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, ResourceLocation.CODEC.listOf())
                    .optionalFieldOf("held_back", Map.of()).forGetter(stages -> lists(stages.heldBack))
    ).apply(brought, BroughtStages::new));
    *///?}

    /** Stage → the members who brought it. */
    private final Map<ResourceLocation, Set<UUID>> broughtBy = new HashMap<>();
    /** Member → what they had and could not bring, because the party lacks a stage that it requires. */
    private final Map<UUID, Set<ResourceLocation>> heldBack = new HashMap<>();

    //? if >=26 {
    /*public BroughtStages() {
    }

    private BroughtStages(Map<ResourceLocation, List<UUID>> broughtBy, Map<UUID, List<ResourceLocation>> heldBack) {
        broughtBy.forEach((stage, players) -> this.broughtBy.put(stage, new HashSet<>(players)));
        heldBack.forEach((player, stages) -> this.heldBack.put(player, new HashSet<>(stages)));
    }
    *///?}

    /**
     * @param before  stages of the party before the player joined
     * @param own     stages the player had
     * @param refused those of them that the party did not get
     */
    public void join(UUID player, Set<ResourceLocation> before, Set<ResourceLocation> own, Set<ResourceLocation> refused) {
        for (ResourceLocation stage : own) {
            if (!refused.contains(stage) && (!before.contains(stage) || broughtBy.containsKey(stage))) {
                broughtBy.computeIfAbsent(stage, id -> new HashSet<>()).add(player);
            }
        }
        if (!refused.isEmpty()) {
            heldBack.put(player, new HashSet<>(refused));
        }
    }

    /** The party has been given this stage, so it no longer depends on whoever brought it. */
    public boolean earn(ResourceLocation stage) {
        return broughtBy.remove(stage) != null;
    }

    /** Forgets stages that the party has lost: one of them that comes back is a new one. */
    public boolean keepOnly(Set<ResourceLocation> stages) {
        return broughtBy.keySet().retainAll(stages);
    }

    /** What the player could not bring, and takes along again. */
    public Set<ResourceLocation> takeHeldBack(UUID player) {
        Set<ResourceLocation> held = heldBack.remove(player);
        return held == null ? Set.of() : held;
    }

    /**
     * The player leaves. What nobody else brought leaves with them, except a stage that one that stays requires.
     *
     * @param stages   stages of the party
     * @param keepAll  whether the party keeps all of them
     * @param requires the stages that a stage requires
     * @return the stages that the party loses
     */
    public Set<ResourceLocation> leave(
            UUID player,
            Set<ResourceLocation> stages,
            boolean keepAll,
            Function<ResourceLocation, Set<ResourceLocation>> requires) {
        Set<ResourceLocation> lost = new LinkedHashSet<>();
        broughtBy.entrySet().removeIf(entry -> {
            boolean wasLast = entry.getValue().remove(player) && entry.getValue().isEmpty();
            if (wasLast && !keepAll && stages.contains(entry.getKey())) {
                lost.add(entry.getKey());
            }
            return entry.getValue().isEmpty();
        });
        boolean changed = !lost.isEmpty();
        // Again after each one that is kept: it may require another one.
        while (changed) {
            changed = false;
            for (ResourceLocation stage : stages) {
                changed |= !lost.contains(stage) && lost.removeAll(requires.apply(stage));
            }
        }
        return lost;
    }

    public boolean isEmpty() {
        return broughtBy.isEmpty() && heldBack.isEmpty();
    }

    //? if <26 {
    public static BroughtStages load(CompoundTag tag) {
        BroughtStages loaded = new BroughtStages();
        CompoundTag brought = tag.getCompound(BROUGHT);
        for (String key : brought.getAllKeys()) {
            ResourceLocation stage = ResourceLocation.tryParse(key);
            Set<UUID> players = new HashSet<>();
            for (Tag player : brought.getList(key, Tag.TAG_STRING)) {
                UUID id = playerId(player.getAsString());
                if (id != null) {
                    players.add(id);
                }
            }
            if (stage != null && !players.isEmpty()) {
                loaded.broughtBy.put(stage, players);
            }
        }
        CompoundTag held = tag.getCompound(HELD_BACK);
        for (String key : held.getAllKeys()) {
            UUID player = playerId(key);
            Set<ResourceLocation> stages = new HashSet<>();
            for (Tag stage : held.getList(key, Tag.TAG_STRING)) {
                ResourceLocation id = ResourceLocation.tryParse(stage.getAsString());
                if (id != null) {
                    stages.add(id);
                }
            }
            if (player != null && !stages.isEmpty()) {
                loaded.heldBack.put(player, stages);
            }
        }
        return loaded;
    }

    @Nullable
    private static UUID playerId(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public CompoundTag save() {
        CompoundTag brought = new CompoundTag();
        broughtBy.forEach((stage, players) -> brought.put(stage.toString(), list(players)));
        CompoundTag held = new CompoundTag();
        heldBack.forEach((player, stages) -> held.put(player.toString(), list(stages)));
        CompoundTag tag = new CompoundTag();
        tag.put(BROUGHT, brought);
        tag.put(HELD_BACK, held);
        return tag;
    }

    private static ListTag list(Collection<?> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(StringTag.valueOf(id.toString())));
        return list;
    //?} else {
    /*private static <K, V> Map<K, List<V>> lists(Map<K, Set<V>> sets) {
        Map<K, List<V>> lists = new HashMap<>();
        sets.forEach((key, values) -> lists.put(key, List.copyOf(values)));
        return lists;
    *///?}
    }
}
