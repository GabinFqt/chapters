package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Locks on entity types: no damage from the player ({@code preventAttack}), no right click ({@code preventInteract}), no
 * spawn next to the player ({@code preventSpawn}), by the game, a spawner, a patrol or a raid. An entity in no stage costs
 * one hash lookup.
 */
public final class EntityHandler {
    private EntityHandler() {
    }

    /** High priority, so a locked entity is left alone before another mod's handler acts on it. */
    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, EntityHandler::onAttack);
        bus.addListener(EventPriority.HIGH, EntityHandler::onInteract);
        bus.addListener(EventPriority.HIGH, EntityHandler::onInteractAt);
        bus.addListener(EntityHandler::onDamage);
        // Last, because another mod can still allow a place that the game refuses.
        bus.addListener(EventPriority.LOWEST, EntityHandler::onSpawnPlace);
        bus.addListener(EntityHandler::onFinalizeSpawn);
    }

    /** Before the hit, so that it does not push the entity away or wear the weapon. */
    private static void onAttack(AttackEntityEvent event) {
        if (refuseIfLocked(event, event.getEntity(), event.getTarget(), Restriction.ATTACK)
                && event.getEntity().level().isClientSide()) {
            LockMessages.attack(event.getEntity(), event.getTarget());
        }
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        refuseInteract(event, event.getEntity(), event.getTarget());
    }

    /** The first half of a right click, which is the one that armor stands answer. */
    private static void onInteractAt(PlayerInteractEvent.EntityInteractSpecific event) {
        refuseInteract(event, event.getEntity(), event.getTarget());
    }

    private static void refuseInteract(ICancellableEvent event, Player player, Entity target) {
        // The client predicts the same refusal and tells the player itself.
        if (refuseIfLocked(event, player, target, Restriction.INTERACT) && player.level().isClientSide()) {
            LockMessages.interact(player, target);
        }
    }

    private static boolean refuseIfLocked(
            ICancellableEvent event, Player player, Entity target, Restriction restriction) {
        if (!LockResolver.isBlocked(player, ContentKind.ENTITY, EntityType.getKey(target.getType()), restriction)) {
            return false;
        }
        event.setCanceled(true);
        return true;
    }

    /**
     * Projectiles, explosions, pets, and the hits that mods deal without a click. Fires each time the game asks whether
     * something can be hurt, burning mobs included, so the checks that need no lookup come first.
     */
    private static void onDamage(EntityInvulnerabilityCheckEvent event) {
        Entity attacker = event.getSource().getEntity();
        Entity target = event.getEntity();
        if (attacker == null || attacker == target || event.isInvulnerable() || target.level().isClientSide()) {
            return;
        }
        // Only now, because finding the owner of a pet looks through the players of the level.
        if (!StageManager.get().book().isListed(ContentKind.ENTITY, EntityType.getKey(target.getType()))) {
            return;
        }
        ServerPlayer player = behind(attacker);
        if (player != null && isBlocked(player, target.getType(), Restriction.ATTACK)) {
            event.setInvulnerable(true);
            if (player == attacker) {
                LockMessages.attack(player, target);
            }
        }
    }

    @Nullable
    private static ServerPlayer behind(Entity attacker) {
        if (attacker instanceof ServerPlayer player) {
            return player;
        }
        return attacker instanceof OwnableEntity pet && pet.getOwner() instanceof ServerPlayer owner ? owner : null;
    }

    /**
     * @param nearest the player who is nearest to the place. Their stages decide alone, those of their team when stages are
     *                shared, so that nobody has to look for other players nearby
     */
    public static boolean refusesSpawn(@Nullable Player nearest, EntityType<?> type) {
        return nearest instanceof ServerPlayer player && isBlocked(player, type, Restriction.SPAWN);
    }

    /**
     * Natural spawns and trial spawners, before the mob is made. A trial spawner counts what it made, even when it is kept
     * out of the world later, and would hand out its reward for mobs that nobody fought. New terrain asks here too, on the
     * threads that make it, and is left alone like in {@link #onFinalizeSpawn}.
     */
    private static void onSpawnPlace(MobSpawnEvent.SpawnPlacementCheck event) {
        // Most places are refused by the game already.
        if ((event.getSpawnType() == MobSpawnType.NATURAL || event.getSpawnType() == MobSpawnType.TRIAL_SPAWNER)
                && event.getPlacementCheckResult()
                && event.getLevel() instanceof ServerLevel level
                && refusesSpawnAt(level, event.getPos().getX() + 0.5, event.getPos().getY(), event.getPos().getZ() + 0.5, event.getEntityType())) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.FAIL);
        }
    }

    /**
     * Spawners of the game and of mods that say so, and patrols, which ask about no place. The mob is made already and
     * stays out of the world, and the spawner waits for its next turn.
     */
    private static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        // Only what tries again later. New terrain and structures make their mobs once: one that is refused for whoever was
        // near would be gone for everybody. They fire this too, on the threads that make the terrain.
        if ((event.getSpawnType() == MobSpawnType.SPAWNER || event.getSpawnType() == MobSpawnType.PATROL)
                && refusesSpawnAt(event.getLevel().getLevel(), event.getX(), event.getY(), event.getZ(), event.getEntity().getType())) {
            event.setSpawnCancelled(true);
        }
    }

    /** Same rule as {@link #refusesSpawn}. Only a listed type makes it look for the player. */
    public static boolean refusesSpawnAt(ServerLevel level, double x, double y, double z, EntityType<?> type) {
        return StageManager.get().book().isListed(ContentKind.ENTITY, EntityType.getKey(type))
                && refusesSpawn(level.getNearestPlayer(x, y, z, -1, false), type);
    }

    private static boolean isBlocked(ServerPlayer player, EntityType<?> type, Restriction restriction) {
        return LockResolver.isBlocked(player, ContentKind.ENTITY, EntityType.getKey(type), restriction);
    }
}
