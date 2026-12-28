package com.gabinx.chapters.logic;

import com.gabinx.chapters.compat.mekanism.MekanismChemicalIndex;
import com.gabinx.chapters.stage.StageDefinition;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * Production catalog backed by {@link BuiltInRegistries}, the running server, and Mekanism when present.
 */
public final class RegistryContentCatalog implements ContentCatalog {
    public static final RegistryContentCatalog INSTANCE = new RegistryContentCatalog();

    /** Where the ids of one kind come from. */
    private interface Lookup {
        Set<ResourceLocation> inTag(ResourceLocation tagId);

        Set<ResourceLocation> inNamespace(String namespace);

        boolean exists(ResourceLocation id);
    }

    private static final Lookup ITEMS = new InRegistry<>(BuiltInRegistries.ITEM, BuiltInRegistries.ITEM::getKey);
    private static final Lookup FLUIDS = new InRegistry<>(BuiltInRegistries.FLUID,
            fluid -> fluid == Fluids.EMPTY ? null : StageDefinition.fluidKindRegistryKey(fluid));
    private static final Lookup CHEMICALS = new Chemicals();
    private static final Lookup RECIPES = new Recipes();
    private static final Lookup DIMENSIONS = new Dimensions();

    private RegistryContentCatalog() {
    }

    private static Lookup lookup(ContentKind kind) {
        return switch (kind) {
            case ITEM -> ITEMS;
            case FLUID -> FLUIDS;
            case CHEMICAL -> CHEMICALS;
            case RECIPE -> RECIPES;
            case DIMENSION -> DIMENSIONS;
        };
    }

    @Override
    public Set<ResourceLocation> inTag(ContentKind kind, ResourceLocation tagId) {
        return lookup(kind).inTag(tagId);
    }

    @Override
    public Set<ResourceLocation> inNamespace(ContentKind kind, String namespace) {
        return lookup(kind).inNamespace(namespace);
    }

    @Override
    public boolean exists(ContentKind kind, ResourceLocation id) {
        return lookup(kind).exists(id);
    }

    @Override
    public Set<ResourceLocation> bucketItemsForFluid(ResourceLocation fluidKindId) {
        Fluid fluid = BuiltInRegistries.FLUID.get(fluidKindId);
        if (fluid == null || fluid == Fluids.EMPTY) {
            return Set.of();
        }
        Item bucket = fluid.getBucket();
        if (bucket == null || new ItemStack(bucket).isEmpty()) {
            return Set.of();
        }
        ResourceLocation bucketId = BuiltInRegistries.ITEM.getKey(bucket);
        return bucketId == null ? Set.of() : Set.of(bucketId);
    }

    /** @param idOf the id that locks use for an entry, or {@code null} for an entry no lock can name */
    private record InRegistry<T>(Registry<T> registry, Function<T, ResourceLocation> idOf) implements Lookup {
        @Override
        public Set<ResourceLocation> inTag(ResourceLocation tagId) {
            Set<ResourceLocation> out = new LinkedHashSet<>();
            for (Holder<T> holder : registry.getTagOrEmpty(TagKey.create(registry.key(), tagId))) {
                ResourceLocation id = idOf.apply(holder.value());
                if (id != null) {
                    out.add(id);
                }
            }
            return out;
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            Set<ResourceLocation> out = new LinkedHashSet<>();
            for (T value : registry) {
                ResourceLocation id = idOf.apply(value);
                if (id != null && namespace.equals(id.getNamespace())) {
                    out.add(id);
                }
            }
            return out;
        }

        @Override
        public boolean exists(ResourceLocation id) {
            return registry.containsKey(id);
        }
    }

    /** Names {@link MekanismChemicalIndex} only behind the mod check, so its classes load only with Mekanism. */
    private static final class Chemicals implements Lookup {
        @Override
        public Set<ResourceLocation> inTag(ResourceLocation tagId) {
            return isLoaded() ? MekanismChemicalIndex.chemicalsInTag(tagId) : Set.of();
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            return isLoaded() ? MekanismChemicalIndex.chemicalsInNamespace(namespace) : Set.of();
        }

        /** Never asked: an entry of an optional mod is not a mistake when it matches nothing. */
        @Override
        public boolean exists(ResourceLocation id) {
            return true;
        }

        private static boolean isLoaded() {
            return ModList.get().isLoaded("mekanism");
        }
    }

    /** Recipe entries are plain ids. */
    private static final class Recipes implements Lookup {
        @Override
        public Set<ResourceLocation> inTag(ResourceLocation tagId) {
            return Set.of();
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            return Set.of();
        }

        @Override
        public boolean exists(ResourceLocation id) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server != null && server.getRecipeManager().byKey(id).isPresent();
        }
    }

    private static final class Dimensions implements Lookup {
        @Override
        public Set<ResourceLocation> inTag(ResourceLocation tagId) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return Set.of();
            }
            Set<ResourceLocation> out = new LinkedHashSet<>();
            TagKey<LevelStem> tag = TagKey.create(Registries.LEVEL_STEM, tagId);
            for (Holder<LevelStem> holder
                    : server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).getTagOrEmpty(tag)) {
                holder.unwrapKey().map(ResourceKey::location).ifPresent(out::add);
            }
            return out;
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return Set.of();
            }
            Set<ResourceLocation> out = new LinkedHashSet<>();
            for (ResourceKey<Level> key : server.levelKeys()) {
                if (namespace.equals(key.location().getNamespace())) {
                    out.add(key.location());
                }
            }
            return out;
        }

        @Override
        public boolean exists(ResourceLocation id) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server != null && server.getLevel(ResourceKey.create(Registries.DIMENSION, id)) != null;
        }
    }
}
