package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.google.common.hash.Hashing;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.fml.loading.FMLLoader;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Which blocks {@link GenericGate} has seen ask for which recipe type. The blocks and not only the type: another machine
 * can make the same recipes from a list of its own. Kept with the world, so that the load report does not call them open
 * again after each restart, until a machine runs.
 * <p>
 * What was seen says nothing about other mods or other recipes. With another list of mods all of it is forgotten, and with
 * other recipes in a type what was seen of that type.
 */
final class GatedRecipeTypes extends SavedData {
    /** @param recipes the recipes of the type when the blocks were seen */
    private record Seen(long recipes, Set<Identifier> blocks) {
        static final Codec<Seen> CODEC = RecordCodecBuilder.create(seen -> seen.group(
                Codec.LONG.fieldOf("recipes").forGetter(Seen::recipes),
                Identifier.CODEC.listOf().fieldOf("blocks").forGetter(saved -> saved.blocks.stream().sorted().toList()))
                .apply(seen, (recipes, blocks) -> new Seen(recipes, new HashSet<>(blocks))));
    }

    private static final SavedDataType<GatedRecipeTypes> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "gated_recipe_types"),
            () -> new GatedRecipeTypes(installedMods()),
            Codec.lazyInitialized(() -> codec(installedMods())));

    private final String mods;
    private final Map<Identifier, Seen> byType = new HashMap<>();
    /** The recipes of each type now, for the types that the report counts. Nothing is kept about the others. */
    private Map<Identifier, Long> recipesNow = Map.of();

    GatedRecipeTypes(String mods) {
        this.mods = mods;
    }

    /** @param mods the mods of now. What was saved with others is left out */
    static Codec<GatedRecipeTypes> codec(String mods) {
        return RecordCodecBuilder.create(file -> file.group(
                Codec.STRING.fieldOf("mods").forGetter(saved -> saved.mods),
                Codec.unboundedMap(Identifier.CODEC, Seen.CODEC).fieldOf("machines").forGetter(saved -> saved.byType))
                .apply(file, (savedMods, machines) -> {
                    GatedRecipeTypes loaded = new GatedRecipeTypes(mods);
                    if (savedMods.equals(mods)) {
                        loaded.byType.putAll(machines);
                    }
                    return loaded;
                }));
    }

    static GatedRecipeTypes get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** @param now for each recipe type a number that changes with the ids of its recipes */
    void recipesAre(Map<Identifier, Long> now) {
        recipesNow = Map.copyOf(now);
        if (byType.entrySet().removeIf(seen -> {
            Long recipes = recipesNow.get(seen.getKey());
            return recipes != null && recipes != seen.getValue().recipes();
        })) {
            setDirty();
        }
    }

    /** @param type {@code null} for a type that its mod never registered */
    void add(@Nullable Identifier type, Identifier block) {
        Long recipes = type == null ? null : recipesNow.get(type);
        if (recipes != null && byType.computeIfAbsent(type, key -> new Seen(recipes, new HashSet<>())).blocks().add(block)) {
            setDirty();
        }
    }

    Set<Identifier> blocksOf(Identifier type) {
        Seen seen = byType.get(type);
        return seen == null ? Set.of() : Set.copyOf(seen.blocks());
    }

    private static String installedMods() {
        String mods = FMLLoader.getCurrent().getLoadingModList().getMods().stream()
                .map(mod -> mod.getModId() + " " + mod.getVersion())
                .sorted()
                .collect(Collectors.joining("\n"));
        return Hashing.sha256().hashString(mods, StandardCharsets.UTF_8).toString();
    }
}
