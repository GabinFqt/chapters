package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Recipe types that {@link GenericGate} has seen a machine ask for. Kept with the world, so that the load report does not
 * call them open again after each restart, until a machine runs.
 */
final class GatedRecipeTypes extends SavedData {
    private static final Codec<GatedRecipeTypes> CODEC = Identifier.CODEC.listOf().fieldOf("types").codec()
            .xmap(GatedRecipeTypes::new, saved -> saved.types.stream().sorted().toList());
    private static final SavedDataType<GatedRecipeTypes> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "gated_recipe_types"), GatedRecipeTypes::new, CODEC);

    private final Set<Identifier> types;

    private GatedRecipeTypes() {
        this(List.of());
    }

    private GatedRecipeTypes(List<Identifier> saved) {
        types = new HashSet<>(saved);
    }

    static GatedRecipeTypes get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** @param type {@code null} for a type that its mod never registered */
    void add(@Nullable Identifier type) {
        if (type != null && types.add(type)) {
            setDirty();
        }
    }

    boolean contains(Identifier type) {
        return types.contains(type);
    }
}
