package com.gabinx.chapters.logic;

import com.gabinx.chapters.stage.StageDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Finds stage entries that lock nothing because the game has no such content. Kinds from an optional mod are left
 * out: they are documented as accepted without it.
 */
public final class StageContentCheck {
    /** The kinds that one {@code @mod} line in the item list fills. */
    private static final List<ContentKind> ITEM_FAMILY = Arrays.stream(ContentKind.values())
            .filter(kind -> kind == ContentKind.ITEM || kind.followsItemNamespaces())
            .toList();
    private static final List<ContentKind> CHECKED = Arrays.stream(ContentKind.values())
            .filter(kind -> !kind.isFromOptionalMod())
            .toList();

    private StageContentCheck() {
    }

    public static void check(Collection<StageDefinition> definitions, ContentCatalog source, StageProblems problems) {
        ContentCatalog catalog = new MemoizedCatalog(source);
        for (StageDefinition def : definitions) {
            Consumer<String> out = problems.forStage(def.id());
            for (ContentKind kind : CHECKED) {
                ids(def, kind, catalog, out);
            }
            for (ContentKind kind : CHECKED) {
                tags(def, kind, catalog, out);
            }
            namespaces(def, ITEM_FAMILY, catalog, out);
            for (ContentKind kind : CHECKED) {
                if (!ITEM_FAMILY.contains(kind)) {
                    namespaces(def, List.of(kind), catalog, out);
                }
            }
        }
    }

    private static void ids(StageDefinition def, ContentKind kind, ContentCatalog catalog, Consumer<String> out) {
        for (ResourceLocation id : def.entries(kind).ids().keySet()) {
            if (!catalog.exists(kind, id)) {
                out.accept("unknown " + kind.noun() + " '" + id + "'");
            }
        }
    }

    private static void tags(StageDefinition def, ContentKind kind, ContentCatalog catalog, Consumer<String> out) {
        for (ResourceLocation tagId : def.entries(kind).tags().keySet()) {
            if (catalog.inTag(kind, tagId).isEmpty()) {
                out.accept(kind.noun() + " tag '#" + tagId + "' is empty or unknown");
            }
        }
    }

    /** One line can fill the lists of a whole family, so it is wrong only when it matches nothing in any of them. */
    private static void namespaces(
            StageDefinition def, List<ContentKind> family, ContentCatalog catalog, Consumer<String> out) {
        List<ContentKind> checked = family.stream().filter(CHECKED::contains).toList();
        Set<String> written = new LinkedHashSet<>();
        for (ContentKind kind : checked) {
            written.addAll(def.entries(kind).namespaces().keySet());
        }
        for (String namespace : written) {
            boolean found = family.stream().anyMatch(kind -> def.entries(kind).namespaces().containsKey(namespace)
                    && !catalog.inNamespace(kind, namespace).isEmpty());
            if (!found) {
                out.accept("'@" + namespace + "' matches no "
                        + checked.stream().map(ContentKind::noun).collect(Collectors.joining(" or ")));
            }
        }
    }
}
