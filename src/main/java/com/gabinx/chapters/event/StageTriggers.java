package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.logic.GrantIndex;
import com.gabinx.chapters.logic.StageGrants.Trigger;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.PendingChanges;
import com.gabinx.chapters.stage.PlayerStages;
import com.gabinx.chapters.stage.StageChanges;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent.AdvancementProgressEvent.ProgressType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;

/**
 * Gives the stages whose {@code grantedBy} has happened. Nothing is looked for: the game tells about each of the four,
 * and one hash lookup answers whether a stage wants it.
 * <p>
 * What happens counts each time, so a stage that was taken away can be earned again. What is only <em>there</em> counts
 * once for each player and stage: an item that they hold, and at login an advancement that they had already. Otherwise a
 * stage that an operator took away would be back when the player opens a chest.
 */
public final class StageTriggers {
    private StageTriggers() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(StageTriggers::onAdvancement);
        // Last, because another mod can still save the victim.
        bus.addListener(EventPriority.LOWEST, StageTriggers::onDeath);
        bus.addListener(StageTriggers::onDimension);
        bus.addListener(StageTriggers::onReload);
    }

    /** Not the event for an earned one: it leaves out the advancements without a display, which packs write as helpers. */
    private static void onAdvancement(AdvancementEvent.AdvancementProgressEvent event) {
        if (event.getProgressType() == ProgressType.GRANT
                && event.getAdvancementProgress().isDone()
                && event.getEntity() instanceof ServerPlayer player) {
            fire(player, Trigger.ADVANCEMENTS, event.getAdvancement().id());
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        // Whom the game thanks for it, as in the death message: also for an arrow, a pet, or a push off a cliff.
        if (grants().uses(Trigger.KILLS) && event.getEntity().getKillCredit() instanceof ServerPlayer player) {
            fire(player, Trigger.KILLS, EntityType.getKey(event.getEntity().getType()));
        }
    }

    private static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            //? if <26 {
            fire(player, Trigger.DIMENSIONS, event.getTo().location());
            //?} else {
            /*fire(player, Trigger.DIMENSIONS, event.getTo().identifier());
            *///?}
        }
    }

    /** From the hook: a slot of the inventory holds this now. */
    public static void onItem(ServerPlayer player, ItemStack stack) {
        // The game fills the inventory of a player who logs in before anybody knows their stages. onLogin looks at it.
        if (grants().uses(Trigger.ITEMS) && !stack.isEmpty() && !player.isFakePlayer() && StageChanges.isKnown(player)) {
            holds(player, stack);
        }
    }

    private static void holds(ServerPlayer player, ItemStack stack) {
        giveOnce(player, grants().givenBy(Trigger.ITEMS, BuiltInRegistries.ITEM.getKey(stack.getItem())));
    }

    /** What is there already: the pack may have got the stage after the player got the advancement. */
    public static void onLogin(ServerPlayer player) {
        GrantIndex grants = grants();
        for (ResourceLocation id : grants.ids(Trigger.ADVANCEMENTS)) {
            AdvancementHolder advancement = player.level().getServer().getAdvancements().get(id);
            if (advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                giveOnce(player, grants.givenBy(Trigger.ADVANCEMENTS, id));
            }
        }
        giveOnce(player, grants.givenBy(Trigger.DIMENSIONS, player.level().dimension().location()));
        if (grants.uses(Trigger.ITEMS)) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                holds(player, player.getInventory().getItem(slot));
            }
        }
    }

    /** After a {@code /reload}, for those who are online. A login has its own call. */
    private static void onReload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            List.copyOf(event.getPlayerList().getPlayers()).forEach(StageTriggers::onLogin);
        }
    }

    private static void fire(ServerPlayer player, Trigger trigger, ResourceLocation id) {
        if (!player.isFakePlayer()) {
            for (ResourceLocation stage : grants().givenBy(trigger, id)) {
                give(player, stage);
            }
        }
    }

    private static void giveOnce(ServerPlayer player, List<ResourceLocation> stages) {
        for (ResourceLocation stage : stages) {
            if (!hasEarned(player, stage)) {
                give(player, stage);
            }
        }
    }

    /**
     * A stage that still requires another one is not lost: it waits, and the player gets it with the last of those that it
     * requires.
     */
    private static void give(ServerPlayer player, ResourceLocation stage) {
        boolean has = EffectiveStages.has(player, stage);
        if (has && hasEarned(player, stage)) {
            return;
        }
        if (!has && !StageChanges.missingRequirements(stage, EffectiveStages.view(player)).isEmpty()) {
            PendingChanges.keepEarned(player, stage);
        } else {
            // Also when a team mate brought it: the player has earned it too, and keeps it when they leave.
            StageChanges.add(player, stage);
            if (!EffectiveStages.has(player, stage)) {
                // Another mod refused it, and may not the next time.
                return;
            }
        }
        PlayerStages earned = player.getData(ChaptersRegistries.EARNED_STAGES);
        if (earned.add(stage)) {
            player.setData(ChaptersRegistries.EARNED_STAGES, earned);
        }
    }

    private static boolean hasEarned(ServerPlayer player, ResourceLocation stage) {
        PlayerStages earned = player.getExistingDataOrNull(ChaptersRegistries.EARNED_STAGES);
        return earned != null && earned.has(stage);
    }

    private static GrantIndex grants() {
        return StageManager.get().book().grants();
    }
}
