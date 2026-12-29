package com.gabinx.chapters.e2e;

import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.api.LockCatalog;
import com.gabinx.chapters.api.LockFlag;
import com.gabinx.chapters.api.LockKind;
import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.api.extension.StageEffects;
import com.gabinx.chapters.api.extension.StageSource;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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

    /** Defined by {@link Stages} below. The second one is only there once a test asks for it. */
    public static final ResourceLocation MOD_STAGE = id("from_a_mod");
    public static final ResourceLocation LATER_STAGE = id("from_a_mod_later");

    /** One slot of another mod for each player. */
    private static final Map<UUID, ItemStackHandler> SLOTS = new ConcurrentHashMap<>();
    /** How often the locks of a player were applied again. */
    private static final Map<UUID, Integer> ENFORCED = new ConcurrentHashMap<>();
    private static final Stages STAGES = new Stages();

    private E2eExtension() {
    }

    private static final class Stages implements StageSource {
        private volatile boolean later;

        @Override
        public int revision() {
            return later ? 1 : 0;
        }

        @Override
        public Map<ResourceLocation, JsonObject> stages() {
            return later
                    ? Map.of(MOD_STAGE, locking("minecraft:music_disc_5"), LATER_STAGE, locking("minecraft:disc_fragment_5"))
                    : Map.of(MOD_STAGE, locking("minecraft:music_disc_5"));
        }

        private static JsonObject locking(String item) {
            return JsonParser.parseString("{\"items\": [\"" + item + "\"]}").getAsJsonObject();
        }
    }

    private static final class Effects implements StageEffects {
        @Override
        public void enforceLocks(ServerPlayer player) {
            ENFORCED.merge(player.getUUID(), 1, Integer::sum);
        }
    }

    public static ItemStackHandler slotOf(ServerPlayer player) {
        return SLOTS.computeIfAbsent(player.getUUID(), id -> new ItemStackHandler(1));
    }

    public static int timesEnforced(ServerPlayer player) {
        return ENFORCED.getOrDefault(player.getUUID(), 0);
    }

    public static void defineLaterStage(boolean defined) {
        STAGES.later = defined;
    }

    /** From the mod constructor. Loading this class registers the kind. */
    static void register() {
        MachineGate.trackOwners(block -> block instanceof BarrelBlockEntity);
        ChaptersExtensions.registerSlots(player -> List.of(slotOf(player)));
        ChaptersExtensions.registerStages(STAGES);
        ChaptersExtensions.registerEffects(new Effects());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ChaptersE2e.MOD_ID, path);
    }
}
