package com.gabinx.chapters.logic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * Which stages of a party are only there because somebody had them before they joined. A stage that no member brought,
 * or that the party has earned since, is not listed: it belongs to the party for good. So is everything a party had
 * before Chapters wrote this down.
 */
public final class BroughtStages {
    /** One damaged entry costs that stage or that member alone: the game logs the error and keeps the others. */
    public static final Codec<BroughtStages> CODEC = RecordCodecBuilder.create(brought -> brought.group(
            Codec.unboundedMap(Identifier.CODEC, UUIDUtil.STRING_CODEC.listOf())
                    .optionalFieldOf("brought", Map.of()).forGetter(stages -> lists(stages.broughtBy)),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Identifier.CODEC.listOf())
                    .optionalFieldOf("held_back", Map.of()).forGetter(stages -> lists(stages.heldBack))
    ).apply(brought, BroughtStages::new));

    /** Stage → the members who brought it. */
    private final Map<Identifier, Set<UUID>> broughtBy = new HashMap<>();
    /** Member → what they had and could not bring, because the party lacks a stage that it requires. */
    private final Map<UUID, Set<Identifier>> heldBack = new HashMap<>();

    public BroughtStages() {
    }

    private BroughtStages(Map<Identifier, List<UUID>> broughtBy, Map<UUID, List<Identifier>> heldBack) {
        broughtBy.forEach((stage, players) -> this.broughtBy.put(stage, new HashSet<>(players)));
        heldBack.forEach((player, stages) -> this.heldBack.put(player, new HashSet<>(stages)));
    }

    /**
     * @param before  stages of the party before the player joined
     * @param own     stages the player had
     * @param refused those of them that the party did not get
     */
    public void join(UUID player, Set<Identifier> before, Set<Identifier> own, Set<Identifier> refused) {
        for (Identifier stage : own) {
            if (!refused.contains(stage) && (!before.contains(stage) || broughtBy.containsKey(stage))) {
                broughtBy.computeIfAbsent(stage, id -> new HashSet<>()).add(player);
            }
        }
        if (!refused.isEmpty()) {
            heldBack.put(player, new HashSet<>(refused));
        }
    }

    /** The party has been given this stage, so it no longer depends on whoever brought it. */
    public boolean earn(Identifier stage) {
        return broughtBy.remove(stage) != null;
    }

    /** Forgets stages that the party has lost: one of them that comes back is a new one. */
    public boolean keepOnly(Set<Identifier> stages) {
        return broughtBy.keySet().retainAll(stages);
    }

    /** What the player could not bring, and takes along again. */
    public Set<Identifier> takeHeldBack(UUID player) {
        Set<Identifier> held = heldBack.remove(player);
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
    public Set<Identifier> leave(
            UUID player,
            Set<Identifier> stages,
            boolean keepAll,
            Function<Identifier, Set<Identifier>> requires) {
        Set<Identifier> lost = new LinkedHashSet<>();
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
            for (Identifier stage : stages) {
                changed |= !lost.contains(stage) && lost.removeAll(requires.apply(stage));
            }
        }
        return lost;
    }

    public boolean isEmpty() {
        return broughtBy.isEmpty() && heldBack.isEmpty();
    }

    private static <K, V> Map<K, List<V>> lists(Map<K, Set<V>> sets) {
        Map<K, List<V>> lists = new HashMap<>();
        sets.forEach((key, values) -> lists.put(key, List.copyOf(values)));
        return lists;
    }
}
