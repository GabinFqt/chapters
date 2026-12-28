package com.gabinx.chapters.e2e.gametest;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/**
 * 26.1 registers tests as instances. The built-in function registry is frozen before mods load,
 * so each instance calls its test directly. Each reload test has its own environment so it runs alone.
 */
public final class E2eGameTests {
    private static final Identifier STRUCTURE = Identifier.fromNamespaceAndPath("chapters", "empty");

    private E2eGameTests() {
    }

    public static void registerInstances(RegisterGameTestsEvent event) {
        // The integrated server syncs this registry during login. These instances are not a real
        // codec type, so registering them on the client run hangs world join on "Loading terrain...".
        // The client perf run sets this flag too. Direct instances are not a synced codec, so only the
        // headless perf server registers the timing test.
        if (Boolean.getBoolean("chapters.e2e.perf") && !Boolean.getBoolean("chapters.e2e")) {
            Holder<TestEnvironmentDefinition<?>> perf = alone(event, "perf");
            instance(event, perf, "perf_measure", 6000, PerfGameTests::measure);
        }
        if (!Boolean.getBoolean("chapters.e2e.gametest")) {
            return;
        }
        Holder<TestEnvironmentDefinition<?>> normal = event.registerEnvironment(
                Identifier.fromNamespaceAndPath("chapters", "e2e"),
                new TestEnvironmentDefinition.AllOf(List.of()));
        Holder<TestEnvironmentDefinition<?>> reload = alone(event, "reload");
        Holder<TestEnvironmentDefinition<?>> indexOffer = alone(event, "index_offer");
        Holder<TestEnvironmentDefinition<?>> reloadSync = alone(event, "reload_sync");
        Holder<TestEnvironmentDefinition<?>> brokenFile = alone(event, "broken_file");
        Holder<TestEnvironmentDefinition<?>> brokenReport = alone(event, "broken_report");
        Holder<TestEnvironmentDefinition<?>> failedReload = alone(event, "failed_reload");
        Holder<TestEnvironmentDefinition<?>> eject = alone(event, "eject");
        Holder<TestEnvironmentDefinition<?>> teams = alone(event, "teams");
        Holder<TestEnvironmentDefinition<?>> command = alone(event, "command");
        Holder<TestEnvironmentDefinition<?>> kubejs = alone(event, "kubejs");
        instance(event, normal, "soft_amethyst_keeps", 120, ItemFlagGameTests::softAmethyst_keepsAndBlocksPickup);
        instance(event, normal, "soft_amethyst_craft", 40, ItemFlagGameTests::softAmethyst_craftOutput);
        instance(event, normal, "tease_quartz", 120, ItemFlagGameTests::teaseQuartz_dropsAndBlocksPickup);
        instance(event, normal, "full_prismarine", 120, ItemFlagGameTests::fullPrismarine_dropsAndBlocksPickup);
        instance(event, normal, "planks_oak", 40, ItemFlagGameTests::planks_oakOverride);
        instance(event, normal, "or_stages", 240, ItemFlagGameTests::orStages_oneUnlocksDiamond);
        instance(event, normal, "spyglass_recipe", 40, CraftAndFluidGameTests::spyglassRecipe_blockedUntilStage);
        instance(event, normal, "lava_transfer", 80, CraftAndFluidGameTests::lava_transferAllowedAndBucketDrops);
        instance(event, normal, "water_transfer", 80, CraftAndFluidGameTests::water_transferBlockedUntilStage);
        instance(event, normal, "newer_fluid_helper", 40, CraftAndFluidGameTests::newerFluidHelper_followsFluidLocks);
        instance(event, normal, "vanilla_water", 40, CraftAndFluidGameTests::vanillaWater_blockedUntilStage);
        instance(event, normal, "vanilla_lava", 40, CraftAndFluidGameTests::vanillaLava_placeAndPickupAllowed);
        instance(event, normal, "water_cauldron", 40, CraftAndFluidGameTests::waterCauldron_blockedUntilStage);
        instance(event, normal, "craft_pickup", 40, CraftGameTests::lockedResult_pickupClearsCursor);
        instance(event, normal, "craft_quick_move", 40, CraftGameTests::lockedResult_quickMoveDoesNotEnterInventory);
        instance(event, normal, "craft_stale_result", 40, CraftGameTests::staleResult_isRefusedAndCostsNothing);
        instance(event, normal, "craft_event_output", 40, CraftGameTests::craftedEvent_removesOnlyItsOutput);
        instance(event, normal, "craft_inventory_grid", 40, CraftGameTests::inventoryGrid_hidesLockedPlanks);
        instance(event, normal, "craft_alt_spyglass", 40, CraftGameTests::altSpyglass_craftsWhileVanillaRecipeLocked);
        instance(event, normal, "craft_planks_tag", 40, CraftGameTests::planksTag_blocksOakAndBirchOutputs);
        instance(event, normal, "use_refused", 40, ItemUseGameTests::lockedItem_isNotUsed);
        instance(event, normal, "use_hit_and_break", 40, ItemUseGameTests::lockedItem_doesNotHitOrBreak);
        instance(event, normal, "use_spear", 40, ItemUseGameTests::lockedSpear_doesNotStab);
        instance(event, normal, "use_worn", 40, ItemUseGameTests::lockedArmourAndOffhand_goBackToInventory);
        instance(event, normal, "use_exempt", 40, ItemUseGameTests::useLock_skipsCreativeAndFakePlayers);
        instance(event, normal, "fake_player_exempt", 40, ItemUseGameTests::fakePlayer_skipsFluidPickupAndCraftLocks);
        instance(event, normal, "refused_throw", 40, ItemUseGameTests::refusedThrow_doesNotDeleteTheStack);
        instance(event, normal, "click_that_throws", 40, ItemUseGameTests::clickThatThrows_releasesTheChemicalActor);
        instance(event, normal, "use_chest_cursor", 40, ItemUseGameTests::lockedStack_doesNotLeaveChestOnCursor);
        instance(event, normal, "use_no_pickup_loop", 40, ItemUseGameTests::droppedByLock_isNotPickedUpAgain);
        instance(event, normal, "dropped_waits_for_owner", 40, ItemUseGameTests::droppedByLock_waitsForItsOwner);
        instance(event, normal, "station_smithing", 40, StationGameTests::smithing_lockedRecipeHasNoResult);
        instance(event, normal, "station_stonecutter", 40, StationGameTests::stonecutter_locksOnlyTheListedRecipe);
        instance(event, normal, "station_furnace", 40, StationGameTests::furnace_followsTheStagesOfItsOwner);
        instance(event, normal, "station_furnace_offline", 40, StationGameTests::furnace_remembersItsOwnerWhoLeft);
        instance(event, normal, "station_crafter", 40, StationGameTests::crafter_followsTheStagesOfItsOwner);
        instance(event, normal, "hooks_in_place", 40, HookGameTests::everyHookFoundItsPlace);
        instance(event, normal, "hooks_shown_result", 40, HookGameTests::shownLockedResult_isStillRefused);
        instance(event, normal, "hooks_throwing_tank", 40, HookGameTests::throwingTank_leavesNoActorBehind);
        instance(event, normal, "hooks_ingredients_back", 40, HookGameTests::removedOutput_givesTheIngredientsBack);
        instance(event, normal, "bypass_recipe_book", 40, BypassCraftAndFluidGameTests::recipeBook_doesNotCraftLockedOutput);
        instance(event, normal, "bypass_recipe_ingredients", 40, BypassCraftAndFluidGameTests::recipeBook_doesNotTakeLockedIngredients);
        instance(event, normal, "bypass_jei_transfer", 40, BypassCraftAndFluidGameTests::jeiTransfer_doesNotTakeLockedIngredients);
        instance(event, normal, "bypass_stale_station_result", 40, BypassCraftAndFluidGameTests::staleStationResult_isRefusedAndCostsNothing);
        instance(event, normal, "bypass_furnace_of_player_without_stage", 40, BypassCraftAndFluidGameTests::furnaceOfPlayerWithoutStage_staysShutForAFriend);
        instance(event, normal, "bypass_waterlogged_block", 40, BypassCraftAndFluidGameTests::waterloggedBlock_doesNotGiveOrTakeLockedWater);
        instance(event, normal, "bypass_glass_bottle", 40, BypassCraftAndFluidGameTests::glassBottle_doesNotMoveLockedWater);
        instance(event, normal, "bypass_swap_keys", 40, BypassItemGameTests::swapKeys_doNotMoveLockedStacks);
        instance(event, normal, "bypass_offhand_key", 40, BypassItemGameTests::offhandKey_doesNotKeepLockedItemThere);
        instance(event, normal, "bypass_give_command", 40, BypassItemGameTests::giveCommand_doesNotLast);
        instance(event, normal, "bypass_room_made_later", 40, BypassItemGameTests::roomMadeLater_doesNotLetItIn);
        instance(event, normal, "bypass_dispenser", 40, BypassItemGameTests::dispenser_doesNotDressThePlayer);
        instance(event, normal, "bypass_trade", 40, BypassItemGameTests::trade_doesNotSellLockedItem);
        instance(event, normal, "bypass_trade_list", 40, BypassItemGameTests::tradeList_doesNotTakeLockedPayment);
        instance(event, normal, "bypass_bundle", 40, BypassItemGameTests::bundle_doesNotHandOutLockedStack);
        instance(event, normal, "bypass_armor_stand", 40, BypassItemGameTests::armorStand_itemDoesNotStayInHand);
        instance(event, normal, "bypass_frame_and_block_drops", 40, BypassItemGameTests::frameAndBlockDrops_stayOnTheGround);
        instance(event, normal, "bypass_stuck_arrow", 40, BypassItemGameTests::stuckArrow_isNotPickedUp);
        instance(event, normal, "bypass_death", 40, BypassItemGameTests::death_doesNotKeepLockedItem);
        instance(event, normal, "bypass_logout", 40, BypassItemGameTests::logout_doesNotKeepLockedItem);
        instance(event, normal, "bypass_closed_screen", 40, BypassItemGameTests::closedScreen_doesNotKeepCursorStack);
        instance(event, normal, "bypass_dispenser_bucket", 40, BypassItemGameTests::dispenserBucket_staysInTheDispenser);
        instance(event, normal, "bypass_travel_end_portal", 40, BypassTravelGameTests::endPortal_isShut);
        instance(event, normal, "bypass_travel_commands", 40, BypassTravelGameTests::commands_doNotEnter);
        instance(event, normal, "bypass_travel_vehicles", 40, BypassTravelGameTests::vehicles_doNotCarryThePlayerIn);
        instance(event, normal, "bypass_travel_ender_pearl", 40, BypassTravelGameTests::enderPearl_doesNotPullThePlayerIn);
        instance(event, normal, "bypass_travel_respawn_point", 40, BypassTravelGameTests::respawnPoint_doesNotKeepThePlayerInside);
        instance(event, normal, "commands_report", 40, StageLoadingGameTests::commands_reportWhatChanged);
        instance(event, indexOffer, "login_index_offer", 40, StageLoadingGameTests::login_sendsTheIndexOnlyWhenAsked);
        instance(event, reloadSync, "reload_unchanged", 400, StageLoadingGameTests::reload_sendsNoUnchangedIndex);
        instance(event, brokenFile, "broken_file", 1200, StageLoadingGameTests::brokenFile_keepsItsStageOnReload);
        instance(event, brokenReport, "broken_file_reported", 1200, StageLoadingGameTests::brokenFile_isReported);
        instance(event, failedReload, "failed_reload_reported", 1200, StageLoadingGameTests::failedReload_isReported);
        instance(event, normal, "end_travel", 40, TravelGameTests::endTravel_blockedUntilStage);
        instance(event, eject, "ejection_free_place", 40, TravelGameTests::ejection_findsAFreePlace);
        instance(event, normal, "respawn_stages", 40, TravelGameTests::respawn_keepsStagesAndSyncsThem);
        instance(event, normal, "respawn_index", 40, TravelGameTests::respawn_keepsTheLockIndexWithoutResendingIt);
        instance(event, normal, "player_file_stages", 40, TravelGameTests::savedPlayerFile_keepsAddedAndRemovedStages);
        instance(event, reload, "reload_stages", 400, TravelGameTests::reload_keepsStagesAndLocks);
        instance(event, teams, "party_share", 80, TeamGameTests::party_sharesUnlockAndAudit);
        instance(event, teams, "party_end", 80, TeamGameTests::party_ejectsBothFromEnd);
        instance(event, teams, "party_leave", 80, TeamGameTests::party_leaveKeepsCopyThenDiverges);
        instance(event, teams, "party_leave_own_stages", 80, TeamGameTests::party_leaveCanKeepOwnStagesOnly);
        instance(event, teams, "party_sync", 80, TeamGameTests::party_syncsFullPayloadNotDelta);
        instance(event, teams, "legacy_login_remove", 80, TeamGameTests::legacy_login_remove);
        instance(event, teams, "legacy_remove_team_only", 80, TeamGameTests::legacy_remove_reportsTeamOnly);
        instance(event, teams, "party_join_clears_file", 80, TeamGameTests::party_joinClearsPlayerFile);
        instance(event, teams, "party_furnace_offline", 80, TeamGameTests::furnace_followsThePartyOfAnOfflineOwner);
        instance(event, teams, "party_events", 80, TeamGameTests::party_eventsPerMember);
        instance(event, teams, "party_keeps_items", 80, TeamGameTests::party_joinAndLeaveKeepUnlockedItems);
        instance(event, teams, "stage_lost_offline", 80, TeamGameTests::stageLostWhileOffline_locksAtLogin);
        instance(event, teams, "team_stage_helper", 80, TeamGameTests::team_stageFromFtbHelper);
        instance(event, teams, "team_stage_by_id", 80, TeamGameTests::addTeamStage_byId);
        instance(event, teams, "party_dropped_item", 80, TeamGameTests::droppedByLock_isForTheWholeParty);
        instance(event, normal, "api_events", 80, ApiGameTests::events_followOneStage);
        instance(event, normal, "api_queries", 80, ApiGameTests::queries_nameTheUnlockingStages);
        instance(event, normal, "api_team_stage_no_teams", 80, ApiGameTests::addTeamStage_withoutTeams);
        instance(event, normal, "api_client", 80, ApiGameTests::clientApi_answersFromTheMirror);
        instance(event, command, "command_several_players", 80, ApiGameTests::command_acceptsSeveralPlayers);
        instance(event, kubejs, "kubejs_events_reload", 1200, ApiGameTests::kubejs_eventsQueriesAndReload);
        instance(event, normal, "message_refusal", 40, MessageGameTests::refusal_namesTheStageOnce);
        instance(event, normal, "message_login", 40, MessageGameTests::login_sendsStageNames);
        instance(event, normal, "message_why", 40, MessageGameTests::why_explainsTheLock);
        instance(event, alone(event, "whyoption"), "message_why_is_for_operators_unless_the_option_is_on", 40, MessageGameTests::why_isForOperatorsUnlessTheOptionIsOn);
        instance(event, alone(event, "unknowngrant"), "message_unknown_stage", 40, MessageGameTests::unknownStage_isAProblem);
        instance(event, normal, "message_list_and_info", 40, MessageGameTests::listAndInfo_describeTheStages);
        instance(event, normal, "recipe_hash_recipe_hash", 40, RecipeHashGameTests::recipeHash_followsTheContent);
        instance(event, teams, "team_team", 80, TeamGameTests::team_writeFollowsRequires);
        instance(event, normal, "rule_requires", 80, RuleGameTests::requires_refusesAnEarlyGrant);
        instance(event, normal, "rule_components", 80, RuleGameTests::components_lockSomeStacksOnly);
        instance(event, alone(event, "recipetype"), "rule_recipe_type", 1200, RuleGameTests::recipeType_followsAReload);
        instance(event, normal, "rule_another_mod_adds_a_kind_and_a_machine", 80, RuleGameTests::anotherModAddsAKindAndAMachine);
        instance(event, normal, "message_rules", 40, MessageGameTests::rules_areExplained);
    }

    /** A test that no other one may run next to. */
    private static Holder<TestEnvironmentDefinition<?>> alone(RegisterGameTestsEvent event, String name) {
        return event.registerEnvironment(
                Identifier.fromNamespaceAndPath("chapters", "e2e_" + name), new TestEnvironmentDefinition.AllOf(List.of()));
    }

    @FunctionalInterface
    private interface Test {
        void run(GameTestHelper helper) throws Exception;
    }

    private static void instance(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> environment,
            String path,
            int ticks,
            Test function
    ) {
        event.registerTest(
                Identifier.fromNamespaceAndPath("chapters", path),
                new DirectTest(path, function, new TestData<>(environment, STRUCTURE, ticks, 0, true, Rotation.NONE)));
    }

    /** In-memory test. Nothing encodes it, so the codec is only here to satisfy the type. */
    private static final class DirectTest extends GameTestInstance {
        private final String name;
        private final Test function;

        private DirectTest(String name, Test function, TestData<Holder<TestEnvironmentDefinition<?>>> info) {
            super(info);
            this.name = name;
            this.function = function;
        }

        @Override
        public void run(GameTestHelper helper) {
            try {
                function.run(helper);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(name, e);
            }
        }

        @Override
        public MapCodec<? extends GameTestInstance> codec() {
            throw new UnsupportedOperationException(name + " is not synced to clients");
        }

        @Override
        protected MutableComponent typeDescription() {
            return Component.literal(name);
        }
    }
}
