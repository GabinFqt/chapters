package com.gabinx.chapters.e2e;

import com.gabinx.chapters.api.LockCatalog;
import com.gabinx.chapters.api.LockFlag;
import com.gabinx.chapters.api.LockKind;
import com.gabinx.chapters.api.MachineGate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;

import java.util.Set;
import java.util.stream.Collectors;

/** What another mod does to add content and machines to Chapters, with the public API alone. */
public final class E2eExtension {
    public static final ResourceLocation SPARK = id("spark");
    public static final ResourceLocation FROST = id("frost");
    private static final Set<ResourceLocation> SPELLS = Set.of(SPARK, FROST);

    public static final LockKind SPELL = LockKind.builder("e2e_spell", new LockCatalog() {
        @Override
        public boolean exists(ResourceLocation id) {
            return SPELLS.contains(id);
        }

        @Override
        public Set<ResourceLocation> inNamespace(String namespace) {
            return SPELLS.stream().filter(id -> id.getNamespace().equals(namespace)).collect(Collectors.toSet());
        }
    }).shownToClients(LockFlag.PREVENT_USE).register();

    private E2eExtension() {
    }

    /** From the mod constructor. Loading this class registers the kind. */
    static void register() {
        MachineGate.trackOwners(block -> block instanceof BarrelBlockEntity);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ChaptersE2e.MOD_ID, path);
    }
}
