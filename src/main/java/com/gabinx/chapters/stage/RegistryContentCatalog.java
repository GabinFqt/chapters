package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ChemicalCatalog;
import com.gabinx.chapters.logic.ContentCatalog;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageDefinition;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Function;

/**
 * Production catalog backed by {@link BuiltInRegistries}, the running server, and {@link ChemicalCatalog} for chemicals.
 */
public final class RegistryContentCatalog implements ContentCatalog {
    public static final RegistryContentCatalog INSTANCE = new RegistryContentCatalog();

    /** Where the ids of one kind come from. */
    private interface Lookup {
        Set<Identifier> inTag(Identifier tagId);

        Set<Identifier> inNamespace(String namespace);

        boolean exists(Identifier id);
    }

    private static final Lookup ITEMS = new InRegistry<>(BuiltInRegistries.ITEM, BuiltInRegistries.ITEM::getKey);
    private static final Lookup FLUIDS = new InRegistry<>(BuiltInRegistries.FLUID,
            fluid -> fluid == Fluids.EMPTY ? null : StageDefinition.fluidKindRegistryKey(fluid));
    private static final Lookup RECIPES = new Recipes();
    private static final Lookup DIMENSIONS = new Dimensions();

    private Lookup chemicals = new Chemicals(ChemicalCatalog.NONE);

    private RegistryContentCatalog() {
    }

    /** Called once while the mod is constructed. */
    public void useChemicals(ChemicalCatalog next) {
        chemicals = new Chemicals(next);
    }

    private Lookup lookup(ContentKind kind) {
        return switch (kind) {
            case ITEM -> ITEMS;
            case FLUID -> FLUIDS;
            case CHEMICAL -> chemicals;
            case RECIPE -> RECIPES;
            case DIMENSION -> DIMENSIONS;
        };
    }

    @Override
    public Set<Identifier> inTag(ContentKind kind, Identifier tagId) {
        return lookup(kind).inTag(tagId);
    }

    @Override
    public Set<Identifier> inNamespace(ContentKind kind, String namespace) {
        return lookup(kind).inNamespace(namespace);
    }

    @Override
    public boolean exists(ContentKind kind, Identifier id) {
        return lookup(kind).exists(id);
    }

    @Override
    public Set<Identifier> bucketItemsForFluid(Identifier fluidKindId) {
        Fluid fluid = BuiltInRegistries.FLUID.getValue(fluidKindId);
        if (fluid == null || fluid == Fluids.EMPTY) {
            return Set.of();
        }
        Item bucket = fluid.getBucket();
        if (bucket == null || new ItemStack(bucket).isEmpty()) {
            return Set.of();
        }
        Identifier bucketId = BuiltInRegistries.ITEM.getKey(bucket);
        return bucketId == null ? Set.of() : Set.of(bucketId);
    }

    /** @param idOf the id that locks use for an entry, or {@code null} for an entry no lock can name */
    private record InRegistry<T>(Registry<T> registry, Function<T, Identifier> idOf) implements Lookup {
        @Override
        public Set<Identifier> inTag(Identifier tagId) {
            Set<Identifier> out = new LinkedHashSet<>();
            for (Holder<T> holder : registry.getTagOrEmpty(TagKey.create(registry.key(), tagId))) {
                Identifier id = idOf.apply(holder.value());
                if (id != null) {
                    out.add(id);
                }
            }
            return out;
        }

        @Override
        public Set<Identifier> inNamespace(String namespace) {
            Set<Identifier> out = new LinkedHashSet<>();
            for (T value : registry) {
                Identifier id = idOf.apply(value);
                if (id != null && namespace.equals(id.getNamespace())) {
                    out.add(id);
                }
            }
            return out;
        }

        @Override
        public boolean exists(Identifier id) {
            return registry.containsKey(id);
        }
    }

    private record Chemicals(ChemicalCatalog source) implements Lookup {
        @Override
        public Set<Identifier> inTag(Identifier tagId) {
            return source.inTag(tagId);
        }

        @Override
        public Set<Identifier> inNamespace(String namespace) {
            return source.inNamespace(namespace);
        }

        /** Never asked: an entry of an optional mod is not a mistake when it matches nothing. */
        @Override
        public boolean exists(Identifier id) {
            return true;
        }
    }

    /** Recipe entries are plain ids. */
    private static final class Recipes implements Lookup {
        @Override
        public Set<Identifier> inTag(Identifier tagId) {
            return Set.of();
        }

        @Override
        public Set<Identifier> inNamespace(String namespace) {
            return Set.of();
        }

        @Override
        public boolean exists(Identifier id) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server != null && server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent();
        }
    }

    private static final class Dimensions implements Lookup {
        @Override
        public Set<Identifier> inTag(Identifier tagId) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return Set.of();
            }
            Set<Identifier> out = new LinkedHashSet<>();
            TagKey<LevelStem> tag = TagKey.create(Registries.LEVEL_STEM, tagId);
            for (Holder<LevelStem> holder
                    : server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM).getTagOrEmpty(tag)) {
                holder.unwrapKey().map(ResourceKey::identifier).ifPresent(out::add);
            }
            return out;
        }

        @Override
        public Set<Identifier> inNamespace(String namespace) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return Set.of();
            }
            Set<Identifier> out = new LinkedHashSet<>();
            for (ResourceKey<Level> key : server.levelKeys()) {
                if (namespace.equals(key.identifier().getNamespace())) {
                    out.add(key.identifier());
                }
            }
            return out;
        }

        @Override
        public boolean exists(Identifier id) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server != null && server.getLevel(ResourceKey.create(Registries.DIMENSION, id)) != null;
        }
    }
}
