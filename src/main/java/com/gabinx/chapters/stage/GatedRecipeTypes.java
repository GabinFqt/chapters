package com.gabinx.chapters.stage;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Recipe types that {@link GenericGate} has seen a machine ask for. Kept with the world, so that the load report does not
 * call them open again after each restart, until a machine runs.
 */
final class GatedRecipeTypes extends SavedData {
    private static final String FILE = "chapters_gated_recipe_types";
    private static final String KEY = "types";
    private static final Factory<GatedRecipeTypes> FACTORY = new Factory<>(GatedRecipeTypes::new, GatedRecipeTypes::load);

    private final Set<ResourceLocation> types = new HashSet<>();

    static GatedRecipeTypes get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    /** @param type {@code null} for a type that its mod never registered */
    void add(@Nullable ResourceLocation type) {
        if (type != null && types.add(type)) {
            setDirty();
        }
    }

    boolean contains(ResourceLocation type) {
        return types.contains(type);
    }

    private static GatedRecipeTypes load(CompoundTag tag, HolderLookup.Provider registries) {
        GatedRecipeTypes loaded = new GatedRecipeTypes();
        for (Tag type : tag.getList(KEY, Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(type.getAsString());
            if (id != null) {
                loaded.types.add(id);
            }
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        types.stream().sorted().forEach(type -> list.add(StringTag.valueOf(type.toString())));
        tag.put(KEY, list);
        return tag;
    }
}
