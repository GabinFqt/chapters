package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.EntityHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

//? if >=26 {
/*import net.minecraft.util.ProblemReporter;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.level.storage.TagValueInput;
*///?}

/** Locks on entity types. Stage {@code e2e_beasts} has cows, and leaves mooshrooms out of its tag. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class EntityGameTests {
    private static final BlockPos SPOT = new BlockPos(3, 1, 3);
    private static final BlockPos GRASS = new BlockPos(3, 2, 3);

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedEntity_isNotHurtByThePlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, SPOT);

        assertHurt(helper, cow, false, "a hit by hand", () -> player.attack(cow));
        assertHurt(helper, cow, false, "an arrow", () -> shoot(helper, player, cow));
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, SPOT);
        wolf.tame(player);
        //? if <26 {
        assertHurt(helper, cow, false, "a tamed wolf", () -> wolf.doHurtTarget(cow));
        //?} else {
        /*assertHurt(helper, cow, false, "a tamed wolf", () -> wolf.doHurtTarget(helper.getLevel(), cow));
        *///?}

        // Nobody else is stopped, and what the tag leaves out is free.
        assertHurt(helper, cow, true, "a fall", () -> cow.hurt(helper.getLevel().damageSources().fall(), 1));
        assertHurt(helper, cow, true, "a machine", () -> cow.hurt(
                helper.getLevel().damageSources().playerAttack(FakePlayerFactory.getMinecraft(helper.getLevel())), 1));
        ServerPlayer builder = E2ePlayers.join(helper, true).player();
        assertHurt(helper, cow, true, "a player in creative", () -> builder.attack(cow));
        MushroomCow mooshroom = helper.spawnWithNoFreeWill(EntityType.MOOSHROOM, SPOT);
        assertHurt(helper, mooshroom, true, "a hit on a mob that is left out", () -> player.attack(mooshroom));

        E2eSupport.grant(player, E2eStages.BEASTS);
        assertHurt(helper, cow, true, "a hit by hand with the stage", () -> player.attack(cow));
        assertHurt(helper, cow, true, "an arrow with the stage", () -> shoot(helper, player, cow));
        //? if <26 {
        assertHurt(helper, cow, true, "a wolf of a player with the stage", () -> wolf.doHurtTarget(cow));
        //?} else {
        /*assertHurt(helper, cow, true, "a wolf of a player with the stage", () -> wolf.doHurtTarget(helper.getLevel(), cow));
        *///?}
        helper.succeed();
    }

    /** A real arrow, moved by hand: the game finds the player through its owner. */
    private static void shoot(GameTestHelper helper, ServerPlayer player, LivingEntity target) {
        Arrow arrow = new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null);
        Vec3 middle = target.getBoundingBox().getCenter();
        arrow.setPos(middle.x, middle.y + 1.5, middle.z);
        arrow.shoot(0, -1, 0, 1.5F, 0);
        helper.getLevel().addFreshEntity(arrow);
        for (int tick = 0; tick < 5 && !arrow.isRemoved(); tick++) {
            arrow.tick();
        }
        arrow.discard();
    }

    private static void assertHurt(
            GameTestHelper helper, LivingEntity target, boolean expected, String what, Runnable attack) {
        target.setHealth(target.getMaxHealth());
        target.invulnerableTime = 0;
        attack.run();
        boolean hurt = target.getHealth() < target.getMaxHealth();
        helper.assertTrue(hurt == expected, what + (expected ? " should hurt" : " should do nothing"));
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedEntity_doesNotAnswerARightClick(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, SPOT);
        helper.assertFalse(milk(player, cow), "a locked cow should give no milk");
        helper.assertTrue(CommonHooks.onInteractEntityAt(player, cow, Vec3.ZERO, InteractionHand.MAIN_HAND) != null,
                "the half of the click that armor stands answer should be refused too");
        helper.assertTrue(milk(player, helper.spawnWithNoFreeWill(EntityType.MOOSHROOM, SPOT)), "a mooshroom is free");
        E2eSupport.grant(player, E2eStages.BEASTS);
        helper.assertTrue(milk(player, cow), "an unlocked cow should give milk");
        helper.succeed();
    }

    private static boolean milk(ServerPlayer player, Entity cow) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        //? if <26 {
        player.interactOn(cow, InteractionHand.MAIN_HAND);
        //?} else {
        /*player.interactOn(cow, InteractionHand.MAIN_HAND, Vec3.ZERO);
        *///?}
        return player.getMainHandItem().is(Items.MILK_BUCKET);
    }

    /**
     * The game's own spawner, in a place high above the other tests where the nearest player is the one of this test. The
     * two listeners make a cow the choice and the place good, so that only the lock can say no.
     */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedEntity_doesNotSpawnNextToThePlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        BlockPos corner = helper.absolutePos(BlockPos.ZERO);
        BlockPos middle = level.getChunkAt(corner).getPos().getMiddleBlockPosition(corner.getY() + 150);
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-7, -1, -7), middle.offset(7, -1, 7))) {
            level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
        }
        player.teleportTo(middle.getX() + 40, middle.getY(), middle.getZ());

        //? if <26 {
        MobSpawnSettings.SpawnerData cows = new MobSpawnSettings.SpawnerData(EntityType.COW, 1_000_000, 4, 4);
        Consumer<LevelEvent.PotentialSpawns> onlyCows = event -> event.addSpawnerData(cows);
        //?} else {
        /*MobSpawnSettings.SpawnerData cows = new MobSpawnSettings.SpawnerData(EntityType.COW, 4, 4);
        Consumer<LevelEvent.PotentialSpawns> onlyCows = event -> event.addSpawnerData(new Weighted<>(cows, 1_000_000));
        *///?}
        Consumer<MobSpawnEvent.SpawnPlacementCheck> anywhere =
                event -> event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.SUCCEED);
        NeoForge.EVENT_BUS.addListener(LevelEvent.PotentialSpawns.class, onlyCows);
        NeoForge.EVENT_BUS.addListener(MobSpawnEvent.SpawnPlacementCheck.class, anywhere);
        try {
            helper.assertTrue(cowsSpawned(level, middle) == 0, "a cow spawned next to a player without the stage");
            E2eSupport.grant(player, E2eStages.BEASTS);
            helper.assertTrue(cowsSpawned(level, middle) > 0, "no cow spawned next to a player with the stage");
        } finally {
            NeoForge.EVENT_BUS.unregister(onlyCows);
            NeoForge.EVENT_BUS.unregister(anywhere);
            for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-7, -1, -7), middle.offset(7, -1, 7))) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        helper.succeed();
    }

    private static int cowsSpawned(ServerLevel level, BlockPos where) {
        List<Entity> spawned = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            NaturalSpawner.spawnCategoryForPosition(MobCategory.CREATURE, level, level.getChunk(where), where,
                    (type, pos, chunk) -> true, (mob, chunk) -> spawned.add(mob));
        }
        int cows = (int) spawned.stream().filter(mob -> mob.getType() == EntityType.COW).count();
        spawned.forEach(Entity::discard);
        return cows;
    }

    /** Who counts as the nearest player. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void spawnLock_followsTheNearestPlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.assertTrue(EntityHandler.refusesSpawn(player, EntityType.COW), "a player without the stage");
        helper.assertFalse(EntityHandler.refusesSpawn(player, EntityType.MOOSHROOM), "a type that no stage lists");
        helper.assertFalse(EntityHandler.refusesSpawn(null, EntityType.COW), "no player at all");
        helper.assertFalse(EntityHandler.refusesSpawn(E2ePlayers.join(helper, true).player(), EntityType.COW), "a player in creative");
        E2eSupport.grant(player, E2eStages.BEASTS);
        helper.assertFalse(EntityHandler.refusesSpawn(player, EntityType.COW), "a player with the stage");
        helper.succeed();
    }

    /** A spawner and a trial spawner that make a cow on one block, and a cow that comes with a new chunk. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedEntity_doesNotComeFromSpawnersButComesWithTheTerrain(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.setBlock(GRASS.below(), Blocks.GRASS_BLOCK);

        helper.assertTrue(cowsFromSpawner(helper) == 0, "a spawner made a cow for a player without the stage");
        helper.assertTrue(cowsFromTrialSpawner(helper) == 0, "a trial spawner made a cow for a player without the stage");
        helper.assertTrue(cowsFromTerrain(helper, MobSpawnType.CHUNK_GENERATION) == 1, "new terrain lost its cow for good");
        helper.assertTrue(cowsFromTerrain(helper, MobSpawnType.STRUCTURE) == 1, "a structure lost its cow for good");
        E2eSupport.grant(player, E2eStages.BEASTS);
        helper.assertTrue(cowsFromSpawner(helper) > 0, "no cow from a spawner next to a player with the stage");
        helper.assertTrue(cowsFromTrialSpawner(helper) == 1, "no cow from a trial spawner next to a player with the stage");
        helper.succeed();
    }

    private static int cowsFromSpawner(GameTestHelper helper) {
        BlockPos at = GRASS.east(2);
        helper.setBlock(at, Blocks.SPAWNER);
        //? if <26 {
        SpawnerBlockEntity spawner = helper.getBlockEntity(at);
        //?} else {
        /*SpawnerBlockEntity spawner = helper.getBlockEntity(at, SpawnerBlockEntity.class);
        *///?}
        CompoundTag settings = new CompoundTag();
        settings.put("SpawnData", cowAt(helper));
        //? if <26 {
        spawner.getSpawner().load(helper.getLevel(), helper.absolutePos(at), settings);
        //?} else {
        /*settings.putShort("Delay", (short) 0);
        spawner.getSpawner().load(helper.getLevel(), helper.absolutePos(at),
                TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), settings));
        *///?}
        spawner.getSpawner().serverTick(helper.getLevel(), helper.absolutePos(at));
        return removeCows(helper, at);
    }

    /** It must say that it made nothing: what it counts leads to its reward. */
    private static int cowsFromTrialSpawner(GameTestHelper helper) {
        BlockPos at = GRASS.east(2);
        helper.setBlock(at, Blocks.TRIAL_SPAWNER);
        //? if <26 {
        TrialSpawnerBlockEntity spawner = helper.getBlockEntity(at);
        //?} else {
        /*TrialSpawnerBlockEntity spawner = helper.getBlockEntity(at, TrialSpawnerBlockEntity.class);
        *///?}
        CompoundTag settings = new CompoundTag();
        settings.put("spawn_data", cowAt(helper));
        //? if <26 {
        spawner.loadWithComponents(settings, helper.getLevel().registryAccess());
        //?} else {
        /*spawner.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), settings));
        *///?}
        boolean counted = spawner.getTrialSpawner().spawnMob(helper.getLevel(), helper.absolutePos(at)).isPresent();
        int cows = removeCows(helper, at);
        helper.assertTrue(counted == cows > 0, "the trial spawner counts " + counted + " for " + cows + " cows");
        return cows;
    }

    /** The two steps that the game takes: the event while the terrain is made, then the way into the world. */
    private static int cowsFromTerrain(GameTestHelper helper, MobSpawnType type) {
        //? if <26 {
        Cow cow = EntityType.COW.create(helper.getLevel());
        //?} else {
        /*Cow cow = EntityType.COW.create(helper.getLevel(), type);
        *///?}
        cow.setPos(helper.absoluteVec(Vec3.atBottomCenterOf(GRASS)));
        EventHooks.finalizeMobSpawn(
                cow, helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(cow.blockPosition()), type, null);
        helper.assertFalse(cow.isSpawnCancelled(), "a cow that comes by " + type + " should not be refused");
        helper.getLevel().addWorldGenChunkEntities(Stream.of(cow));
        return removeCows(helper, GRASS.east(2));
    }

    /** The two ways the game sends pillagers. A raid waits for the end of each raider it counted, so it must count none. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedEntity_doesNotComeWithAPatrolOrARaid(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.setBlock(GRASS.below(), Blocks.GRASS_BLOCK);

        helper.assertTrue(pillagersFromPatrol(helper) == 0, "a patrol came for a player without the stage");
        helper.assertTrue(pillagersFromRaid(helper) == 0, "a raid brought pillagers for a player without the stage");
        E2eSupport.grant(player, E2eStages.RAIDERS);
        helper.assertTrue(pillagersFromPatrol(helper) == 1, "no patrol for a player with the stage");
        helper.assertTrue(pillagersFromRaid(helper) > 0, "no pillagers in a raid for a player with the stage");
        helper.succeed();
    }

    private static int pillagersFromPatrol(GameTestHelper helper) {
        //? if <26 {
        callPrivate(PatrolSpawner.class, new PatrolSpawner(), "spawnPatrolMember",
                new Class<?>[] {ServerLevel.class, BlockPos.class, RandomSource.class, boolean.class},
                helper.getLevel(), helper.absolutePos(GRASS), helper.getLevel().random, true);
        //?} else {
        /*callPrivate(PatrolSpawner.class, new PatrolSpawner(), "spawnPatrolMember",
                new Class<?>[] {ServerLevel.class, BlockPos.class, RandomSource.class, boolean.class},
                helper.getLevel(), helper.absolutePos(GRASS), helper.getLevel().getRandom(), true);
        *///?}
        return removePillagers(helper);
    }

    /** One wave of a raid that the level does not know, so that nothing else happens to it. */
    private static int pillagersFromRaid(GameTestHelper helper) {
        //? if <26 {
        Raid raid = new Raid(1, helper.getLevel(), helper.absolutePos(GRASS));
        callPrivate(Raid.class, raid, "spawnGroup", new Class<?>[] {BlockPos.class}, helper.absolutePos(GRASS));
        //?} else {
        /*Raid raid = new Raid(helper.absolutePos(GRASS), helper.getLevel().getDifficulty());
        callPrivate(Raid.class, raid, "spawnGroup", new Class<?>[] {ServerLevel.class, BlockPos.class},
                helper.getLevel(), helper.absolutePos(GRASS));
        *///?}
        int counted = (int) raid.getAllRaiders().stream().filter(raider -> raider.getType() == EntityType.PILLAGER).count();
        raid.getAllRaiders().forEach(Entity::discard);
        int came = removePillagers(helper);
        helper.assertTrue(counted == came || came == 0, "the raid counts " + counted + " for " + came + " pillagers");
        return counted;
    }

    private static int removePillagers(GameTestHelper helper) {
        List<Pillager> pillagers = helper.getLevel().getEntitiesOfClass(Pillager.class, helper.getBounds());
        pillagers.forEach(Entity::discard);
        return pillagers.size();
    }

    private static void callPrivate(Class<?> type, Object target, String name, Class<?>[] parameters, Object... arguments) {
        try {
            Method method = type.getDeclaredMethod(name, parameters);
            method.setAccessible(true);
            method.invoke(target, arguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not call " + name, e);
        }
    }

    private static CompoundTag cowAt(GameTestHelper helper) {
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(GRASS));
        CompoundTag cow = new CompoundTag();
        cow.putString("id", "minecraft:cow");
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(spot.x));
        pos.add(DoubleTag.valueOf(spot.y));
        pos.add(DoubleTag.valueOf(spot.z));
        cow.put("Pos", pos);
        CompoundTag data = new CompoundTag();
        data.put("entity", cow);
        // Any light will do.
        data.put("custom_spawn_rules", new CompoundTag());
        return data;
    }

    private static int removeCows(GameTestHelper helper, BlockPos spawner) {
        List<Cow> cows = helper.getLevel().getEntitiesOfClass(Cow.class, helper.getBounds());
        cows.forEach(Entity::discard);
        helper.setBlock(spawner, Blocks.AIR);
        return cows.size();
    }
}
