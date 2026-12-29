package com.gabinx.chapters.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A stage is about to be given, and there is no player online whom {@link StageEvent.Adding} could be about: a player who
 * is away, a team with nobody online, or the whole server. Cancel to refuse it. On the server's bus, server thread.
 * <p>
 * A mod that refuses a stage in {@link StageEvent.Adding} should listen here too, or the stage can come while the player
 * is away.
 */
public final class OfflineStageAddingEvent extends Event implements ICancellableEvent {
    private final MinecraftServer server;
    @Nullable
    private final UUID owner;
    private final ResourceLocation stage;

    public OfflineStageAddingEvent(MinecraftServer server, @Nullable UUID owner, ResourceLocation stage) {
        this.server = server;
        this.owner = owner;
        this.stage = stage;
    }

    public MinecraftServer getServer() {
        return server;
    }

    /** The id of the player or of the FTB team. {@code null} for a stage of the whole server. */
    @Nullable
    public UUID getOwner() {
        return owner;
    }

    public ResourceLocation getStage() {
        return stage;
    }
}
