package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ChemicalCatalog;
import com.gabinx.chapters.logic.ContentCatalog;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.KindLookup;
import com.gabinx.chapters.logic.StageDefinition;
import com.mojang.serialization.DataResult;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Production catalog backed by {@link BuiltInRegistries}, the running server, and {@link ChemicalCatalog} for chemicals.
 */
public final class RegistryContentCatalog implements ContentCatalog {
    public static final RegistryContentCatalog INSTANCE = new RegistryContentCatalog();

    private static final KindLookup NOTHING = new KindLookup() {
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
            return false;
        }
    };

    /** Filled while mods are constructed, and only read while an index is built. */
    private final Map<ContentKind, KindLookup> lookups = new ConcurrentHashMap<>();

    private RegistryContentCatalog() {
        use(ContentKind.ITEM, new InRegistry<>(BuiltInRegistries.ITEM, BuiltInRegistries.ITEM::getKey));
        use(ContentKind.FLUID, new InRegistry<>(BuiltInRegistries.FLUID,
                fluid -> fluid == Fluids.EMPTY ? null : StageDefinition.fluidKindRegistryKey(fluid)));
        use(ContentKind.RECIPE, new Recipes());
        use(ContentKind.DIMENSION, new Dimensions());
        use(ContentKind.ENTITY, ofRegistry(BuiltInRegistries.ENTITY_TYPE));
        use(ContentKind.BLOCK, ofRegistry(BuiltInRegistries.BLOCK));
        use(ContentKind.SCREEN, ofRegistry(BuiltInRegistries.MENU));
        use(ContentKind.STRUCTURE, new InDatapacks<>(Registries.STRUCTURE));
        use(ContentKind.ENCHANTMENT, new InDatapacks<>(Registries.ENCHANTMENT));
        useChemicals(ChemicalCatalog.NONE);
    }

    /** Called once for each kind, by whoever registers it. */
    public void use(ContentKind kind, KindLookup lookup) {
        lookups.put(kind, lookup);
    }

    /** Called once while the mod is constructed. */
    public void useChemicals(ChemicalCatalog next) {
        use(ContentKind.CHEMICAL, new Chemicals(next));
    }

    /** The content of a registry that the game fills before any world, with its tags. */
    public static <T> KindLookup ofRegistry(Registry<T> registry) {
        return new InRegistry<>(registry, registry::getKey);
    }

    private KindLookup lookup(ContentKind kind) {
        KindLookup lookup = lookups.get(kind);
        if (lookup == null) {
            throw new IllegalStateException("Nobody told where the content of the kind '" + kind + "' comes from");
        }
        return lookup;
    }

    @Override
    public boolean advancementExists(ResourceLocation id) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server != null && server.getAdvancements().get(id) != null;
    }

    @Override
    public DataResult<Predicate<ItemStack>> itemVariant(String components) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return server == null
                ? DataResult.error(() -> "no server runs yet")
                : ItemComponents.read(components, server.registryAccess());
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
    public Stream<ResourceLocation> ids(ContentKind kind) {
        return lookup(kind).ids();
    }

    @Override
    public Stream<ResourceLocation> tags(ContentKind kind) {
        return lookup(kind).tags();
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
    private record InRegistry<T>(Registry<T> registry, Function<T, ResourceLocation> idOf) implements KindLookup {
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

        @Override
        public Stream<ResourceLocation> ids() {
            return registry.stream().map(idOf).filter(Objects::nonNull).distinct();
        }

        @Override
        public Stream<ResourceLocation> tags() {
            //? if <26 {
            return registry.getTagNames().map(TagKey::location);
            //?} else {
            /*return registry.getTags().map(tag -> tag.key().location());
            *///?}
        }
    }

    private record Chemicals(ChemicalCatalog source) implements KindLookup {
        @Override
        public Set<ResourceLocation> inTag(ResourceLocation tagId) {
            return source.inTag(tagId);
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            return source.inNamespace(namespace);
        }

        /** Never asked: an entry of an optional mod is not a mistake when it matches nothing. */
        @Override
        public boolean exists(ResourceLocation id) {
            return true;
        }
    }

    /** The groups of recipes are their types, in place of tags. */
    private static final class Recipes implements KindLookup {
        @Override
        public Set<ResourceLocation> inTag(ResourceLocation typeId) {
            return matching(recipe -> typeId.equals(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType())));
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            return matching(recipe -> namespace.equals(recipe.id().getNamespace()));
        }

        /** One pass over all recipes, once per type or mod that some stage names. */
        private static Set<ResourceLocation> matching(Predicate<RecipeHolder<?>> wanted) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return Set.of();
            }
            Set<ResourceLocation> out = new LinkedHashSet<>();
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
                if (wanted.test(recipe)) {
                    out.add(recipe.id());
                }
            }
            return out;
        }

        @Override
        public boolean exists(ResourceLocation id) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            //? if <26 {
            return server != null && server.getRecipeManager().byKey(id).isPresent();
            //?} else {
            /*return server != null && server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent();
            *///?}
        }

        @Override
        public Stream<ResourceLocation> ids() {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            //? if <26 {
            return server == null ? Stream.empty() : server.getRecipeManager().getRecipeIds();
            //?} else {
            /*return server == null ? Stream.empty() : server.getRecipeManager().getRecipes().stream().map(recipe -> recipe.id());
            *///?}
        }

        @Override
        public Stream<ResourceLocation> tags() {
            return BuiltInRegistries.RECIPE_TYPE.keySet().stream();
        }
    }

    /** The content of a registry that datapacks fill, so there is none before a server runs. */
    private record InDatapacks<T>(ResourceKey<Registry<T>> registry) implements KindLookup {
        private KindLookup ofServer() {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server == null ? NOTHING : ofRegistry(server.registryAccess().registryOrThrow(registry));
        }

        @Override
        public Set<ResourceLocation> inTag(ResourceLocation tagId) {
            return ofServer().inTag(tagId);
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            return ofServer().inNamespace(namespace);
        }

        @Override
        public boolean exists(ResourceLocation id) {
            return ofServer().exists(id);
        }

        @Override
        public Stream<ResourceLocation> ids() {
            return ofServer().ids();
        }

        @Override
        public Stream<ResourceLocation> tags() {
            return ofServer().tags();
        }
    }

    private static final class Dimensions implements KindLookup {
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
                //? if <26 {
                if (namespace.equals(key.location().getNamespace())) {
                    out.add(key.location());
                //?} else {
                /*if (namespace.equals(key.identifier().getNamespace())) {
                    out.add(key.identifier());
                *///?}
                }
            }
            return out;
        }

        @Override
        public boolean exists(ResourceLocation id) {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server != null && server.getLevel(ResourceKey.create(Registries.DIMENSION, id)) != null;
        }

        @Override
        public Stream<ResourceLocation> ids() {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            return server == null ? Stream.empty() : server.levelKeys().stream().map(ResourceKey::location);
        }
    }
}
