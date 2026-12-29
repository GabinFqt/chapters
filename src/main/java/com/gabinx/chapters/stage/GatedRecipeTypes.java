package com.gabinx.chapters.stage;

import com.google.common.hash.Hashing;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.fml.loading.LoadingModList;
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
    private static final String FILE = "chapters_gated_recipe_types";
    private static final String MODS = "mods";
    private static final String MACHINES = "machines";
    private static final String RECIPES = "recipes";
    private static final String BLOCKS = "blocks";
    private static final Factory<GatedRecipeTypes> FACTORY = new Factory<>(
            () -> new GatedRecipeTypes(installedMods()), (tag, registries) -> load(tag, installedMods()));

    /** @param recipes the recipes of the type when the blocks were seen */
    private record Seen(long recipes, Set<ResourceLocation> blocks) {
    }

    private final String mods;
    private final Map<ResourceLocation, Seen> byType = new HashMap<>();
    /** The recipes of each type now, for the types that the report counts. Nothing is kept about the others. */
    private Map<ResourceLocation, Long> recipesNow = Map.of();

    GatedRecipeTypes(String mods) {
        this.mods = mods;
    }

    static GatedRecipeTypes get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    /** @param now for each recipe type a number that changes with the ids of its recipes */
    void recipesAre(Map<ResourceLocation, Long> now) {
        recipesNow = Map.copyOf(now);
        if (byType.entrySet().removeIf(seen -> {
            Long recipes = recipesNow.get(seen.getKey());
            return recipes != null && recipes != seen.getValue().recipes();
        })) {
            setDirty();
        }
    }

    /** @param type {@code null} for a type that its mod never registered */
    void add(@Nullable ResourceLocation type, ResourceLocation block) {
        Long recipes = type == null ? null : recipesNow.get(type);
        if (recipes != null && byType.computeIfAbsent(type, key -> new Seen(recipes, new HashSet<>())).blocks().add(block)) {
            setDirty();
        }
    }

    Set<ResourceLocation> blocksOf(ResourceLocation type) {
        Seen seen = byType.get(type);
        return seen == null ? Set.of() : Set.copyOf(seen.blocks());
    }

    private static String installedMods() {
        String mods = LoadingModList.get().getMods().stream()
                .map(mod -> mod.getModId() + " " + mod.getVersion())
                .sorted()
                .collect(Collectors.joining("\n"));
        return Hashing.sha256().hashString(mods, StandardCharsets.UTF_8).toString();
    }

    static GatedRecipeTypes load(CompoundTag tag, String mods) {
        GatedRecipeTypes loaded = new GatedRecipeTypes(mods);
        if (!tag.getString(MODS).equals(mods)) {
            return loaded;
        }
        CompoundTag machines = tag.getCompound(MACHINES);
        for (String key : machines.getAllKeys()) {
            ResourceLocation type = ResourceLocation.tryParse(key);
            Set<ResourceLocation> blocks = new HashSet<>();
            for (Tag block : machines.getCompound(key).getList(BLOCKS, Tag.TAG_STRING)) {
                ResourceLocation id = ResourceLocation.tryParse(block.getAsString());
                if (id != null) {
                    blocks.add(id);
                }
            }
            if (type != null && !blocks.isEmpty()) {
                loaded.byType.put(type, new Seen(machines.getCompound(key).getLong(RECIPES), blocks));
            }
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag machines = new CompoundTag();
        byType.forEach((type, seen) -> {
            ListTag blocks = new ListTag();
            seen.blocks().stream().sorted().forEach(block -> blocks.add(StringTag.valueOf(block.toString())));
            CompoundTag entry = new CompoundTag();
            entry.putLong(RECIPES, seen.recipes());
            entry.put(BLOCKS, blocks);
            machines.put(type.toString(), entry);
        });
        tag.putString(MODS, mods);
        tag.put(MACHINES, machines);
        return tag;
    }
}
