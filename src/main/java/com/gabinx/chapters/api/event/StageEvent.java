package com.gabinx.chapters.api.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Stage changes, posted on {@code NeoForge.EVENT_BUS} on the server thread. Listen to one of the nested classes.
 * <p>
 * {@link Added} and {@link Removed} tell what happened, whatever caused it: {@code /chapters}, the API, KubeJS, an FTB
 * Quests reward, a party join or leave. A party shares its stages, so one change there posts <b>one event per online
 * member</b> whose stages really changed. A stage of the whole server posts one for every online player. A member who is offline gets no event, then or at the next login: read
 * {@code ChaptersAPI.getStages} at login to catch up. Nothing is posted at login for stages the player already had.
 * <p>
 * {@link Adding} and {@link Removing} come before a change and can cancel it. They are posted <b>once per request</b>,
 * for the player it was made on, because a party has one shared set: cancelling keeps the stage as it was for everyone. A
 * stage given to a team by its id is asked for each member who is online.
 */
public abstract class StageEvent extends PlayerEvent {
    private final ServerPlayer player;
    private final ResourceLocation stage;
    private final boolean fromTeam;

    protected StageEvent(ServerPlayer player, ResourceLocation stage, boolean fromTeam) {
        super(player);
        this.player = player;
        this.stage = stage;
        this.fromTeam = fromTeam;
    }

    @Override
    public ServerPlayer getEntity() {
        return player;
    }

    public ResourceLocation getStage() {
        return stage;
    }

    /** Whether the stage belongs to an FTB Teams party of the player, so the other members share the change. */
    public boolean isFromTeam() {
        return fromTeam;
    }

    /** The player has gained the stage. The client is synced and {@code ChaptersAPI.hasStage} is already true. */
    public static final class Added extends StageEvent {
        public Added(ServerPlayer player, ResourceLocation stage, boolean fromTeam) {
            super(player, stage, fromTeam);
        }
    }

    /** The player has lost the stage. Items and dimensions that became locked have already been checked. */
    public static final class Removed extends StageEvent {
        public Removed(ServerPlayer player, ResourceLocation stage, boolean fromTeam) {
            super(player, stage, fromTeam);
        }
    }

    /**
     * A stage the player does not have is about to be added. Cancel to refuse it; the caller then sees that nothing
     * was added. For a team it is posted for each member who is online, until one is refused. When another mod has written
     * the stage into the team itself, it is there already, and goes again when you cancel.
     * <p>
     * With nobody online, {@link OfflineStageAddingEvent} is posted instead. Not posted for a party join or leave.
     */
    public static final class Adding extends StageEvent implements ICancellableEvent {
        public Adding(ServerPlayer player, ResourceLocation stage, boolean fromTeam) {
            super(player, stage, fromTeam);
        }
    }

    /**
     * A stage the player has is about to be removed. Cancel to keep it. Not posted for a party join or leave, for a player
     * who is away, for a stage taken from the whole server, nor when another mod writes the stages of a team itself.
     */
    public static final class Removing extends StageEvent implements ICancellableEvent {
        public Removing(ServerPlayer player, ResourceLocation stage, boolean fromTeam) {
            super(player, stage, fromTeam);
        }
    }
}
