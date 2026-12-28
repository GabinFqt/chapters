package com.gabinx.chapters.compat.kubejs.bindings;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.message.UnknownGrants;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class StagesWrapper {
    private final ServerPlayer player;

    public StagesWrapper(ServerPlayer player) {
        this.player = player;
    }

    public boolean add(String stage) {
        ResourceLocation id = ResourceLocation.tryParse(stage);
        if (id == null) {
            return false;
        }
        if (!ChaptersKubeJSBridge.defines(id)) {
            UnknownGrants.check("A KubeJS script (PlayerStages.of(" + player.getGameProfile().getName() + ").add)", id);
        }
        return ChaptersAPI.addStage(player, id);
    }

    public boolean remove(String stage) {
        ResourceLocation id = ResourceLocation.tryParse(stage);
        return id != null && ChaptersAPI.removeStage(player, id);
    }

    public boolean has(String stage) {
        ResourceLocation id = ResourceLocation.tryParse(stage);
        return id != null && ChaptersAPI.hasStage(player, id);
    }

    public Set<String> get() {
        return ChaptersAPI.getStages(player).stream()
                .map(ResourceLocation::toString)
                .collect(Collectors.toCollection(java.util.LinkedHashSet::new));
    }

    /**
     * Whether something is locked for the player. {@code content} is written as in {@code defineStage}, for one id at a
     * time: {@code 'minecraft:diamond'}, {@code 'fluid:minecraft:lava'}, {@code 'recipe:...'}, {@code 'dimension:...'}.
     */
    public boolean isLocked(String content) {
        return !stagesUnlocking(content).isEmpty();
    }

    /**
     * Stage ids of which any one unlocks {@code content}, or an empty list when it is not locked for the player. For
     * content that needs several stages together, those the player still lacks.
     */
    public List<String> unlockedBy(String content) {
        return stagesUnlocking(content).stream().map(ResourceLocation::toString).sorted().toList();
    }

    private Set<ResourceLocation> stagesUnlocking(String content) {
        String written = content.trim();
        ContentKind kind = ContentKind.ofScriptEntry(written);
        String raw = kind.withoutPrefix(written).trim();
        if (kind == ContentKind.ITEM) {
            return ChaptersAPI.getStagesUnlockingItem(player, known(BuiltInRegistries.ITEM, raw));
        }
        if (kind == ContentKind.FLUID) {
            return ChaptersAPI.getStagesUnlockingFluid(player, known(BuiltInRegistries.FLUID, raw));
        }
        if (kind == ContentKind.BLOCK) {
            return LockResolver.stagesUnlockingBlock(player, known(BuiltInRegistries.BLOCK, raw));
        }
        return LockResolver.stagesUnlocking(player, kind, idOf(raw));
    }

    /** What a stage still requires before the player can get it. */
    public List<String> missingFor(String stage) {
        return ChaptersAPI.getMissingRequirements(player, idOf(stage)).stream()
                .map(ResourceLocation::toString)
                .sorted()
                .toList();
    }

    /** A wrong id throws, so the script error shows it instead of "not locked". */
    private static <T> T known(Registry<T> registry, String raw) {
        ResourceLocation id = idOf(raw);
        return registry.getOptional(id).orElseThrow(() -> new IllegalArgumentException(
                "Chapters: no " + registry.key().location().getPath() + " has the id '" + id + "'"));
    }

    private static ResourceLocation idOf(String raw) {
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null) {
            throw new IllegalArgumentException("Chapters: '" + raw + "' is not a single id");
        }
        return id;
    }
}
