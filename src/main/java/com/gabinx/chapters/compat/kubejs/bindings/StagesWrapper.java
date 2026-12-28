package com.gabinx.chapters.compat.kubejs.bindings;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.message.UnknownGrants;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public final class StagesWrapper {
    private final ServerPlayer player;

    public StagesWrapper(ServerPlayer player) {
        this.player = player;
    }

    public boolean add(String stage) {
        Identifier id = Identifier.tryParse(stage);
        if (id == null) {
            return false;
        }
        if (!ChaptersKubeJSBridge.defines(id)) {
            UnknownGrants.check("A KubeJS script (PlayerStages.of(" + player.getGameProfile().name() + ").add)", id);
        }
        return ChaptersAPI.addStage(player, id);
    }

    public boolean remove(String stage) {
        Identifier id = Identifier.tryParse(stage);
        return id != null && ChaptersAPI.removeStage(player, id);
    }

    public boolean has(String stage) {
        Identifier id = Identifier.tryParse(stage);
        return id != null && ChaptersAPI.hasStage(player, id);
    }

    public Set<String> get() {
        return ChaptersAPI.getStages(player).stream()
                .map(Identifier::toString)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    /**
     * Whether something is locked for the player. {@code content} is written as in {@code defineStage}, for one id at a
     * time: {@code 'minecraft:diamond'}, {@code 'fluid:minecraft:lava'}, {@code 'recipe:...'}, {@code 'dimension:...'}.
     */
    public boolean isLocked(String content) {
        return !stagesUnlocking(content).isEmpty();
    }

    /** Stage ids of which any one unlocks {@code content}, or an empty list when it is not locked for the player. */
    public List<String> unlockedBy(String content) {
        return stagesUnlocking(content).stream().map(Identifier::toString).sorted().toList();
    }

    private Set<Identifier> stagesUnlocking(String content) {
        String[] parts = content.trim().split(":", 2);
        String rest = parts.length < 2 ? "" : parts[1].trim();
        return switch (parts[0].toLowerCase(Locale.ROOT)) {
            case "fluid" -> ChaptersAPI.getStagesUnlockingFluid(player, known(BuiltInRegistries.FLUID, rest));
            case "recipe" -> ChaptersAPI.getStagesUnlockingRecipe(player, idOf(rest));
            case "dimension" -> ChaptersAPI.getStagesUnlockingDimension(player, idOf(rest));
            default -> ChaptersAPI.getStagesUnlockingItem(player, known(BuiltInRegistries.ITEM, content.trim()));
        };
    }

    /** A wrong id throws, so the script error shows it instead of "not locked". */
    private static <T> T known(Registry<T> registry, String raw) {
        Identifier id = idOf(raw);
        return registry.getOptional(id).orElseThrow(() -> new IllegalArgumentException(
                "Chapters: no " + registry.key().identifier().getPath() + " has the id '" + id + "'"));
    }

    private static Identifier idOf(String raw) {
        Identifier id = Identifier.tryParse(raw);
        if (id == null) {
            throw new IllegalArgumentException("Chapters: '" + raw + "' is not a single id");
        }
        return id;
    }
}
