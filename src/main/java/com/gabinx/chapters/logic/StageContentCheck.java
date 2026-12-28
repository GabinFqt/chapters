package com.gabinx.chapters.logic;

import com.gabinx.chapters.stage.StageDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Finds stage entries that lock nothing because the game has no such content. Chemicals are left out: they are
 * documented as accepted without Mekanism.
 */
public final class StageContentCheck {
    /** Which plain ids exist. Tags and namespaces go through {@link ContentCatalog}. */
    public record KnownIds(
            Predicate<ResourceLocation> items,
            Predicate<ResourceLocation> fluids,
            Predicate<ResourceLocation> recipes,
            Predicate<ResourceLocation> dimensions) {
    }

    private StageContentCheck() {
    }

    public static void check(
            Collection<StageDefinition> definitions, ContentCatalog source, KnownIds known, StageProblems problems) {
        ContentCatalog catalog = new MemoizedCatalog(source);
        for (StageDefinition def : definitions) {
            Consumer<String> out = problems.forStage(def.id());
            ids("item", def.items().keySet(), known.items(), out);
            ids("fluid", def.fluids().keySet(), known.fluids(), out);
            ids("recipe", def.recipes().keySet(), known.recipes(), out);
            ids("dimension", def.dimensions().keySet(), known.dimensions(), out);
            def.tags().keySet().forEach(tag -> tag("item", tag.location(), catalog::itemsInTag, out));
            def.fluidTags().keySet().forEach(tag -> tag("fluid", tag.location(), catalog::fluidsInTag, out));
            def.dimensionTags().keySet().forEach(tag -> tag("dimension", tag, catalog::dimensionsInTag, out));
            namespaces(def, catalog, out);
        }
    }

    private static void ids(
            String kind, Set<ResourceLocation> ids, Predicate<ResourceLocation> known, Consumer<String> out) {
        for (ResourceLocation id : ids) {
            if (!known.test(id)) {
                out.accept("unknown " + kind + " '" + id + "'");
            }
        }
    }

    private static void tag(
            String kind,
            ResourceLocation tagId,
            Function<ResourceLocation, Set<ResourceLocation>> lookup,
            Consumer<String> out) {
        if (lookup.apply(tagId).isEmpty()) {
            out.accept(kind + " tag '#" + tagId + "' is empty or unknown");
        }
    }

    /** One {@code @mod} line fills the item, fluid and chemical lists, so it is wrong only when all of them are empty. */
    private static void namespaces(StageDefinition def, ContentCatalog catalog, Consumer<String> out) {
        Set<String> content = new LinkedHashSet<>(def.namespaces().keySet());
        content.addAll(def.fluidNamespaces().keySet());
        for (String namespace : content) {
            boolean found = def.namespaces().containsKey(namespace) && !catalog.itemsInNamespace(namespace).isEmpty()
                    || def.fluidNamespaces().containsKey(namespace) && !catalog.fluidsInNamespace(namespace).isEmpty()
                    || def.chemicalNamespaces().containsKey(namespace)
                            && !catalog.chemicalsInNamespace(namespace).isEmpty();
            if (!found) {
                out.accept("'@" + namespace + "' matches no item or fluid");
            }
        }
        for (String namespace : def.dimensionNamespaces().keySet()) {
            if (catalog.dimensionsInNamespace(namespace).isEmpty()) {
                out.accept("'@" + namespace + "' matches no dimension");
            }
        }
    }
}
