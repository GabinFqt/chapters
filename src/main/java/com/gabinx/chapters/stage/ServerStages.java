package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.StageDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.LinkedHashSet;
import java.util.Set;

//? if <26 {
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
//?} else {
/*import com.gabinx.chapters.Chapters;
import com.mojang.serialization.Codec;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.List;
*///?}

/**
 * The stages that the server owns: those marked {@code global}, once somebody has got them. They are saved with the
 * world. {@link EffectiveStages} puts them next to the stages of each player, so nothing is written to anybody, and a
 * player or a team that comes later has them too. {@link StageChanges} is the one that changes them.
 */
public final class ServerStages extends SavedData {
    //? if <26 {
    private static final String FILE = "chapters_server_stages";
    private static final Factory<ServerStages> FACTORY = new Factory<>(ServerStages::new, ServerStages::load);
    private static final String STAGES = "stages";
    //?} else {
    /*static final Codec<ServerStages> CODEC = ResourceLocation.CODEC.listOf().fieldOf("stages").codec()
            .xmap(ServerStages::new, saved -> List.copyOf(saved.stages));
    private static final SavedDataType<ServerStages> TYPE = new SavedDataType<>(
            ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "server_stages"), ServerStages::new, CODEC);
    *///?}

    private final Set<ResourceLocation> stages = new LinkedHashSet<>();

    //? if <26 {
    private static ServerStages get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    //?} else {
    /*ServerStages() {
    }

    private ServerStages(List<ResourceLocation> saved) {
        stages.addAll(saved);
    }

    private static ServerStages get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    *///?}
    }

    /** Runs on each lock check: a field, and a set that never changes. */
    public static Set<ResourceLocation> view() {
        ServerState state = ServerState.currentOrNull();
        return state == null ? Set.of() : state.serverStages();
    }

    /** Whether the stage, once granted, goes to the server. One that no file or script defines never does. */
    public static boolean isGlobal(ResourceLocation stage) {
        return StageManager.get().get(stage).map(StageDefinition::global).orElse(false);
    }

    /** Before anybody can log in. */
    public static void onServerStarted(ServerStartedEvent event) {
        get(event.getServer()).show();
    }

    static boolean add(MinecraftServer server, ResourceLocation stage) {
        ServerStages owned = get(server);
        return owned.stages.add(stage) && owned.changed();
    }

    static boolean remove(MinecraftServer server, ResourceLocation stage) {
        ServerStages owned = get(server);
        return owned.stages.remove(stage) && owned.changed();
    }

    private boolean changed() {
        setDirty();
        show();
        return true;
    }

    private void show() {
        ServerState.current().setServerStages(Set.copyOf(stages));
    }

    //? if <26 {
    static ServerStages load(CompoundTag tag, HolderLookup.Provider registries) {
        ServerStages loaded = new ServerStages();
        for (Tag entry : tag.getList(STAGES, Tag.TAG_STRING)) {
            ResourceLocation stage = ResourceLocation.tryParse(entry.getAsString());
            if (stage != null) {
                loaded.stages.add(stage);
            }
        }
        return loaded;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        stages.forEach(stage -> list.add(StringTag.valueOf(stage.toString())));
        tag.put(STAGES, list);
        return tag;
    }
    //?}
}
