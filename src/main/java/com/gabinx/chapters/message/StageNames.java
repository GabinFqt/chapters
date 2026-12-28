package com.gabinx.chapters.message;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.logic.LockRules;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDisplay;
import com.gabinx.chapters.stage.ClientState;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The name that players read for a stage: {@code name} of its file or script, else the translation
 * {@code chapters.stage.<namespace>.<path>}, else its id in plain words.
 * <p>
 * Clients know the ids of the stages from the lock list. This class sends them the rest, for the few stages that have a
 * name or are hidden: at login, and after a reload that changed it.
 */
public final class StageNames {
    /** A message has room for this many. The others are counted. */
    private static final int MAX_NAMED = 3;

    /** What every player on the server knows. */
    private static final ServerState.Part<Known> SENT = ServerState.part(Known::new);
    /** What this client was told by the server it is on. */
    private static final ServerState.Part<Known> RECEIVED = ClientState.part(Known::new);

    private static final class Known {
        volatile Map<ResourceLocation, StageDisplay> displays = Map.of();
    }

    private StageNames() {
    }

    static void registerPayload(RegisterPayloadHandlersEvent event) {
        // Optional: a client or a server without it still connects, and shows the ids in plain words.
        event.registrar("1").optional().playToClient(
                ClientboundStageNamesPayload.TYPE,
                ClientboundStageNamesPayload.STREAM_CODEC,
                ClientboundStageNamesPayload::handle);
    }

    /** Fires for one player at login, and for everybody at the end of a reload, when the stages are the new ones. */
    static void onDatapackSync(OnDatapackSyncEvent event) {
        sendChanges(event.getPlayerList().getServer());
        if (event.getPlayer() != null && !SENT.get().displays.isEmpty()) {
            send(event.getPlayer());
        }
    }

    /** To every player, when a name has changed since the last time. */
    public static void sendChanges(MinecraftServer server) {
        Map<ResourceLocation, StageDisplay> now = displays();
        Known sent = SENT.get();
        if (!now.equals(sent.displays)) {
            sent.displays = now;
            server.getPlayerList().getPlayers().forEach(StageNames::send);
        }
    }

    private static void send(ServerPlayer player) {
        if (player.connection.hasChannel(ClientboundStageNamesPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new ClientboundStageNamesPayload(SENT.get().displays));
        }
    }

    private static Map<ResourceLocation, StageDisplay> displays() {
        Map<ResourceLocation, StageDisplay> displays = new HashMap<>();
        for (StageDefinition stage : StageManager.get().allDefinitions().values()) {
            StageDisplay display = stage.display();
            if (display.hidden()) {
                // The name itself stays on the server.
                displays.put(stage.id(), new StageDisplay(null, true));
            } else if (display.name() != null) {
                displays.put(stage.id(), display);
            }
        }
        return Map.copyOf(displays);
    }

    static void receive(Map<ResourceLocation, StageDisplay> displays) {
        RECEIVED.get().displays = displays;
    }

    /** For operators, whatever the options and the stage say. */
    public static Component of(ResourceLocation stage) {
        return nameOf(stage, onServer(stage));
    }

    /**
     * What a player may read about the stages that open something, such as {@code Iron Age or Steel Age}, or
     * {@code Iron Age, or Nether and Ocean} when some only open it together.
     *
     * @param stages as the lock queries give them: {@link LockRules#waysToUnlock} knows which go together
     * @param client whether to ask what the server told this client, instead of the stages of the server itself
     * @return {@code null} when there is nothing to say: all of them are hidden, or the option is off
     */
    @Nullable
    public static Component anyOf(Set<ResourceLocation> stages, boolean client) {
        if (stages.isEmpty() || !ChaptersConfig.showStageNames()) {
            return null;
        }
        Map<ResourceLocation, StageDisplay> known = RECEIVED.get().displays;
        List<Set<ResourceLocation>> ways = LockRules.waysToUnlock(stages).stream()
                .sorted(Comparator.comparing(way -> way.iterator().next()))
                .toList();
        return ofWays(ways,
                stage -> client ? known.getOrDefault(stage, StageDisplay.DEFAULT) : onServer(stage));
    }

    @Nullable
    static Component ofWays(List<Set<ResourceLocation>> ways, Function<ResourceLocation, StageDisplay> displays) {
        boolean together = false;
        List<Component> names = new ArrayList<>();
        for (Set<ResourceLocation> way : ways) {
            Component name = allOf(way, displays);
            if (name != null) {
                names.add(name);
                together |= way.size() > 1;
            }
        }
        return join(names, together ? "or_together" : "or");
    }

    /** Says that a secret stage is needed too, or the player would think that the others are enough. */
    @Nullable
    private static Component allOf(Set<ResourceLocation> way, Function<ResourceLocation, StageDisplay> displays) {
        List<Component> names = way.stream()
                .map(stage -> forPlayers(stage, displays.apply(stage)))
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(ArrayList::new));
        if (!names.isEmpty() && names.size() < way.size()) {
            names.add(Math.min(names.size(), MAX_NAMED - 1), Component.translatable("chapters.stages.secret"));
        }
        return join(names, "and");
    }

    private static StageDisplay onServer(ResourceLocation stage) {
        return StageManager.get().get(stage).map(StageDefinition::display).orElse(StageDisplay.DEFAULT);
    }

    @Nullable
    static Component forPlayers(ResourceLocation stage, StageDisplay display) {
        return display.hidden() ? null : nameOf(stage, display);
    }

    private static Component nameOf(ResourceLocation stage, StageDisplay display) {
        return display.name() != null
                ? display.name()
                : Component.translatableWithFallback(Util.makeDescriptionId("chapters.stage", stage), inWords(stage));
    }

    /** {@code mypack:iron_age} is {@code Iron Age}. */
    static String inWords(ResourceLocation stage) {
        return Arrays.stream(stage.getPath().split("[/_.-]+"))
                .filter(word -> !word.isEmpty())
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
    }

    /** @param word the last part of the translation key that goes before the last name */
    @Nullable
    static Component join(List<Component> names, String word) {
        if (names.isEmpty()) {
            return null;
        }
        int named = Math.min(names.size(), MAX_NAMED);
        Component joined = names.getFirst();
        for (int i = 1; i < named; i++) {
            boolean last = i == names.size() - 1;
            joined = Component.translatable(last ? "chapters.stages." + word : "chapters.stages.and_next", joined, names.get(i));
        }
        int left = names.size() - named;
        return left == 0 ? joined : Component.translatable("chapters.stages." + word + "_others", joined, left);
    }
}
