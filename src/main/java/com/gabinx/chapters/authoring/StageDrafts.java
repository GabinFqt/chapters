package com.gabinx.chapters.authoring;

import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.stage.ServerState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

//? if >=26 {
/*import net.minecraft.server.permissions.Permissions;
*///?}

/** The stages that operators are writing with {@code /chapters stage}, until they save them. Server thread only. */
public final class StageDrafts {
    private static final ServerState.Part<StageDrafts> OF_SERVER = ServerState.part(StageDrafts::new);

    private final Map<ResourceLocation, StageFile> drafts = new HashMap<>();
    /** What the file of a stage was when it was opened or saved. */
    private final Map<ResourceLocation, String> saved = new HashMap<>();
    /** Operator → the stage that their commands change. Two of them can work on the same one. */
    private final Map<String, ResourceLocation> open = new HashMap<>();
    private final Map<UUID, ResourceLocation> lastScreens = new HashMap<>();

    private StageDrafts() {
    }

    public static StageDrafts get() {
        return OF_SERVER.get();
    }

    public Set<ResourceLocation> stages() {
        return drafts.keySet();
    }

    public Optional<StageFile> get(ResourceLocation stage) {
        return Optional.ofNullable(drafts.get(stage));
    }

    @Nullable
    public ResourceLocation openedBy(String operator) {
        ResourceLocation stage = open.get(operator);
        return drafts.containsKey(stage) ? stage : null;
    }

    public void open(String operator, ResourceLocation stage, StageFile file) {
        drafts.put(stage, file);
        open.put(operator, stage);
    }

    public void drop(ResourceLocation stage) {
        drafts.remove(stage);
        saved.remove(stage);
    }

    /** The draft and the file of the stage are now the same. */
    public void markSaved(ResourceLocation stage) {
        saved.put(stage, drafts.get(stage).text());
    }

    public boolean isUnsaved(ResourceLocation stage) {
        return drafts.containsKey(stage) && !drafts.get(stage).text().equals(saved.get(stage));
    }

    /** The type of the last menu this player opened: a command can only be typed once the menu is closed. */
    @Nullable
    public ResourceLocation lastScreen(ServerPlayer player) {
        return lastScreens.get(player.getUUID());
    }

    /** One entry per operator, and nothing for the others. */
    public static void onMenuOpened(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.hasPermissions(2)) {
            return;
        }
        ResourceLocation type;
        try {
            type = BuiltInRegistries.MENU.getKey(event.getContainer().getType());
        } catch (UnsupportedOperationException e) {
            // The game says so for a menu without a type, such as the inventory of a horse.
            type = null;
        }
        if (type == null) {
            get().lastScreens.remove(player.getUUID());
        } else {
            get().lastScreens.put(player.getUUID(), type);
        }
    }
}
