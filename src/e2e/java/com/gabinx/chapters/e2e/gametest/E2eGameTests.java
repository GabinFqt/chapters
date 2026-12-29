package com.gabinx.chapters.e2e.gametest;

import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/**
 * 26.1 registers tests as instances. The built-in function registry is frozen before mods load,
 * so each instance calls its test directly. Each reload test has its own environment so it runs alone.
 */
public final class E2eGameTests {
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
            instance(event, alone(event, "perf_players"), "perf_players", 6000, ManyPlayersPerfGameTests::hundredPlayers);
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
        Holder<TestEnvironmentDefinition<?>> earn = alone(event, "earn");
        Holder<TestEnvironmentDefinition<?>> command = alone(event, "command");
        Holder<TestEnvironmentDefinition<?>> kubejs = alone(event, "kubejs");
        instance(event, normal, "soft_amethyst_keeps", 120, ItemFlagGameTests::softAmethyst_keepsAndBlocksPickup);
        instance(event, normal, "soft_amethyst_craft", 40, ItemFlagGameTests::softAmethyst_craftOutput);
        instance(event, normal, "tease_quartz", 120, ItemFlagGameTests::teaseQuartz_dropsAndBlocksPickup);
        instance(event, normal, "thrown_out_told", 40, ItemFlagGameTests::thrownOut_tellsThePlayerOnce);
        instance(event, normal, "locked_grid_told", 60, CraftGameTests::lockedGrid_tellsThePlayer);
        instance(event, normal, "locked_grid_quiet", 60, CraftGameTests::lockedGrid_isQuietWhenItChangesOrOpens);
        instance(event, normal, "locked_station_told", 60, StationGameTests::lockedStation_tellsThePlayer);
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
        instance(event, teams, "party_teams_that_cannot_be_read_cost_nobody_an_item", 80, TeamGameTests::teamsThatCannotBeRead_costNobodyAnItem);
        instance(event, teams, "party_end", 80, TeamGameTests::party_ejectsBothFromEnd);
        instance(event, teams, "party_leave", 80, TeamGameTests::party_leaveKeepsCopyThenDiverges);
        instance(event, teams, "party_leave_own_stages", 80, TeamGameTests::party_leaveKeepsOwnStagesOnly);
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
        instance(event, normal, "station_campfire", 40, StationGameTests::campfire_asksThePlayerWhoCooks);
        instance(event, normal, "station_brewing_stand", 40, StationGameTests::brewingStand_followsTheStagesOfItsOwner);
        instance(event, normal, "station_brewing_stand_follows_a_lock_on_one_potion", 40, StationGameTests::brewingStand_followsALockOnOnePotion);
        instance(event, eject, "travel_end_exit", 100, TravelGameTests::endExit_withALockedRespawnPointLeadsToTheOverworld);
        instance(event, normal, "carried_container_shulker_box", 40, CarriedContainerGameTests::shulkerBox_losesOnlyWhatIsLocked);
        instance(event, normal, "carried_container_bundle_in_a_box", 40, CarriedContainerGameTests::bundleInABox_isOpenedToo);
        instance(event, normal, "carried_container_lock_on_components", 40, CarriedContainerGameTests::lockOnComponents_isFollowedInsideAContainer);
        instance(event, alone(event, "containers"), "carried_container_option", 40, CarriedContainerGameTests::option_leavesCarriedContainersAlone);
        instance(event, normal, "hook_output_handed_over_after_the_event", 40, HookGameTests::outputHandedOverAfterTheEvent_isRefused);
        instance(event, normal, "creative_creative_player", 40, CreativeGameTests::creativePlayer_isFreeOfEveryLock);
        instance(event, normal, "thrown_item_hopper", 40, ThrownItemGameTests::hopper_leavesWhatALockThrewOut);
        instance(event, normal, "thrown_item_fallen_into_the_void", 40, ThrownItemGameTests::fallenIntoTheVoid_comesBackWithTheStage);
        instance(event, normal, "thrown_item_refused_pickup", 40, ThrownItemGameTests::refusedPickup_showsADelayToOtherMods);
        instance(event, normal, "block_lock_locked_block", 40, BlockLockGameTests::lockedBlock_isNotPlaced);
        instance(event, normal, "block_lock_locked_block_is_not_placed_in_other_ways", 40, BlockLockGameTests::lockedBlock_isNotPlacedInOtherWays);
        instance(event, normal, "block_lock_locked_block_is_not_broken", 40, BlockLockGameTests::lockedBlock_isNotBroken);
        instance(event, normal, "block_lock_locked_block_does_not_answer", 40, BlockLockGameTests::lockedBlock_doesNotAnswer);
        instance(event, normal, "block_lock_locked_block_is_free_for_machines_and_builders", 40, BlockLockGameTests::lockedBlock_isFreeForMachinesAndBuilders);
        instance(event, normal, "entity_locked_entity", 40, EntityGameTests::lockedEntity_isNotHurtByThePlayer);
        instance(event, normal, "entity_locked_entity_does_not_answer_a_right_click", 40, EntityGameTests::lockedEntity_doesNotAnswerARightClick);
        instance(event, normal, "entity_locked_entity_does_not_spawn_next_to_the_player", 40, EntityGameTests::lockedEntity_doesNotSpawnNextToThePlayer);
        instance(event, normal, "entity_spawn_lock", 40, EntityGameTests::spawnLock_followsTheNearestPlayer);
        instance(event, normal, "loot_chest", 40, LootGameTests::chest_followsWhoOpensIt);
        instance(event, normal, "loot_mob_drop", 40, LootGameTests::mobDrop_followsWhoKillsIt);
        instance(event, normal, "loot_fishing", 40, LootGameTests::fishing_followsTheOwnerOfTheHook);
        instance(event, normal, "loot_broken_block", 40, LootGameTests::brokenBlock_keepsItself);
        instance(event, normal, "loot_advancement", 40, LootGameTests::advancement_asksForAStage);
        instance(event, normal, "message_locked_entity", 40, MessageGameTests::lockedEntity_isExplained);
        instance(event, alone(event, "unknownasked"), "message_unknown_stage_of_a_loot_table", 40, MessageGameTests::unknownStageOfALootTable_isAProblem);
        instance(event, normal, "screen_lock_locked_screen", 40, ScreenLockGameTests::lockedScreen_isRefusedWhateverOpensIt);
        instance(event, normal, "screen_lock_refused_screen", 40, ScreenLockGameTests::refusedScreen_leavesNothingOpen);
        instance(event, normal, "screen_lock_open_screen", 40, ScreenLockGameTests::openScreen_isClosedWhenLocked);
        instance(event, alone(event, "extensions"), "api_extensions", 80, ApiGameTests::extensions_slotsStagesAndEffectsOfAnotherMod);
        instance(event, normal, "station_furnace_without_owner", 40, StationGameTests::furnaceWithoutOwner_goesToTheNearestPlayer);
        instance(event, teams, "team_party", 80, TeamGameTests::party_losesWhatAVisitorBrought);
        instance(event, teams, "team_party_requires_hold_for_a_visitor", 80, TeamGameTests::party_requiresHoldForAVisitor);
        instance(event, teams, "team_command", 80, TeamGameTests::command_reachesThePartyOfAPlayerWhoIsAway);
        instance(event, normal, "offline_player_changes_wait_for_the_next_login", 40, OfflinePlayerGameTests::changesWaitForTheNextLogin);
        instance(event, normal, "entity_locked_entity_does_not_come_from_spawners_but_comes_with_the_terrain", 40, EntityGameTests::lockedEntity_doesNotComeFromSpawnersButComesWithTheTerrain);
        instance(event, alone(event, "structures_1"), "structure_locked_structure", 60, StructureGameTests::lockedStructure_isLeftAsItIs);
        instance(event, alone(event, "structures_2"), "structure_lock_tags", 60, StructureGameTests::structureLock_takesTagsAndExclusions);
        instance(event, alone(event, "structures_3"), "structure_locked_structure_can_empty_its_chests", 60, StructureGameTests::lockedStructure_canEmptyItsChests);
        instance(event, normal, "machine_user_furnace", 40, MachineUserGameTests::furnace_worksForAPlayerWhoUsesIt);
        instance(event, normal, "machine_user_furnace_result", 40, MachineUserGameTests::furnaceResult_staysForAPlayerWithTheStage);
        instance(event, normal, "machine_user_machine_placed_by_a_machine", 40, MachineUserGameTests::machinePlacedByAMachine_getsItsOwner);
        instance(event, normal, "machine_user_fake_player", 40, MachineUserGameTests::fakePlayer_followsTheStagesOfItsOwner);
        instance(event, alone(event, "authoring"), "authoring_stage", 1200, AuthoringGameTests::stage_isBuiltWithCommandsAlone);
        instance(event, alone(event, "authoringfiles"), "authoring_stage_never_replaces_the_work_of_a_person", 1200, AuthoringGameTests::stage_neverReplacesTheWorkOfAPerson);
        instance(event, alone(event, "authoringcompletion"), "authoring_stage_commands", 1200, AuthoringGameTests::stageCommands_completeWhatIsTyped);
        instance(event, alone(event, "import"), "authoring_import", 1200, AuthoringGameTests::import_writesStagesThatLock);
        instance(event, alone(event, "replaced"), "scripted_stage_script_that_replaces_a_file", 100, ScriptedStageGameTests::scriptThatReplacesAFile_isAProblem);
        instance(event, normal, "thrown_item_waiting_stacks", 40, ThrownItemGameTests::waitingStacks_haveALimitForEachPlayer);
        instance(event, alone(event, "lostwaiting"), "thrown_item_waiting_stacks_that_are_lost_make_room_in_the_end", 40, ThrownItemGameTests::waitingStacksThatAreLost_makeRoomInTheEnd);
        instance(event, normal, "thrown_item_stack_that_fits_nowhere", 40, ThrownItemGameTests::stackThatFitsNowhere_isKeptForItsOwner);
        instance(event, normal, "thrown_item_throw_that_another_mod_takes_over", 40, ThrownItemGameTests::throwThatAnotherModTakesOver_isNotDoubled);
        instance(event, normal, "thrown_item_stack_that_may_not_enter_the_world", 40, ThrownItemGameTests::stackThatMayNotEnterTheWorld_isNotLost);
        instance(event, normal, "thrown_item_stack_given_back", 40, ThrownItemGameTests::stackGivenBack_isNotLostWhenTheTossIsRefused);
        instance(event, normal, "station_locked_first_recipe_leaves_the_next_one", 40, StationGameTests::lockedFirstRecipe_leavesTheNextOne);
        instance(event, teams, "team_party_syncs_one_stage_by_its_id", 80, TeamGameTests::party_syncsOneStageByItsId);
        instance(event, teams, "team_party_audits_who_loses_a_stage", 80, TeamGameTests::party_auditsWhoLosesAStage);
        instance(event, teams, "team_party_gain_brings_stacks_back", 80, TeamGameTests::party_gainBringsStacksBack);
        instance(event, teams, "team_party_several_stages_at_once_refresh_the_trades", 80, TeamGameTests::party_severalStagesAtOnce_refreshTheTrades);
        instance(event, teams, "team_quest_reward_gives_the_stage", 80, TeamGameTests::questReward_givesTheStage);
        instance(event, teams, "team_party_earns_together", 80, TeamGameTests::party_earnsTogether);
        instance(event, teams, "team_grant_can_be_refused", 80, TeamGameTests::team_grantCanBeRefused);
        instance(event, teams, "team_grant_without_a_player_can_be_refused", 80, TeamGameTests::grantWithoutAPlayer_canBeRefused);
        instance(event, teams, "team_write_follows_requires_while_everybody_is_away", 80, TeamGameTests::team_writeFollowsRequires_whileEverybodyIsAway);
        instance(event, normal, "offline_player_refused_at_login_is_kept_and_reported", 40, OfflinePlayerGameTests::refusedAtLogin_isKeptAndReported);
        instance(event, normal, "offline_player_refused_at_login_ends_with_the_next_change", 40, OfflinePlayerGameTests::refusedAtLogin_endsWithTheNextChange);
        instance(event, normal, "offline_player_change_that_throws_leaves_the_others", 40, OfflinePlayerGameTests::changeThatThrows_leavesTheOthers);
        instance(event, earn, "earn_granted_by_follows_the_game", 80, EarnGameTests::grantedBy_followsTheGame);
        instance(event, earn, "earn_granted_by_counts_an_item_once", 80, EarnGameTests::grantedBy_countsAnItemOnce);
        instance(event, earn, "earn_granted_by_waits_for_what_the_stage_requires", 80, EarnGameTests::grantedBy_waitsForWhatTheStageRequires);
        instance(event, earn, "earn_granted_by_counts_an_old_advancement_at_login", 80, EarnGameTests::grantedBy_countsAnOldAdvancementAtLogin);
        instance(event, alone(event, "serverstage"), "earn_global_stage_is_for_everybody", 80, EarnGameTests::globalStage_isForEverybody);
        instance(event, normal, "entity_locked_entity_does_not_come_with_a_patrol_or_a_raid", 40, EntityGameTests::lockedEntity_doesNotComeWithAPatrolOrARaid);
        instance(event, alone(event, "fullground"), "carried_container_full_ground_still_empties_the_box", 100, CarriedContainerGameTests::fullGround_stillEmptiesTheBox);
        instance(event, alone(event, "structures_4"), "structure_locked_structure_can_keep_players_out", 60, StructureGameTests::lockedStructure_canKeepPlayersOut);
        instance(event, alone(event, "namespace"), "message_stage_without_a_namespace_is_a_problem_with_its_real_id", 40, MessageGameTests::stageWithoutANamespace_isAProblemWithItsRealId);
        instance(event, normal, "message_why_names_the_replacement_in_loot", 40, MessageGameTests::why_namesTheReplacementInLoot);
        instance(event, normal, "trade_villager_hides_locked_trades_from_this_player_only", 40, TradeGameTests::villager_hidesLockedTradesFromThisPlayerOnly);
        instance(event, normal, "trade_wandering_trader_hides_locked_trades_from_this_player_only", 40, TradeGameTests::wanderingTrader_hidesLockedTradesFromThisPlayerOnly);
        instance(event, normal, "trade_piglin_gives_nothing_locked", 40, TradeGameTests::piglin_givesNothingLocked);
        instance(event, normal, "trade_chest_gives_the_replacement_of_a_locked_item", 40, TradeGameTests::chest_givesTheReplacementOfALockedItem);
        instance(event, alone(event, "indexchange"), "stage_loading_changed_locks_are_sent_without_the_others", 40, StageLoadingGameTests::changedLocks_areSentWithoutTheOthers);
        instance(event, alone(event, "knownstages"), "stage_loading_broken_file_keeps_its_stage_in_a_new_server", 1200, StageLoadingGameTests::brokenFile_keepsItsStageInANewServer);
        instance(event, normal, "hook_removed_output_gives_back_ingredients_that_leave_something", 40, HookGameTests::removedOutput_givesBackIngredientsThatLeaveSomething);
        instance(event, normal, "machine_user_click_that_does_not_use_the_machine_does_not_count", 40, MachineUserGameTests::clickThatDoesNotUseTheMachine_doesNotCount);
        instance(event, normal, "machine_user_item_put_in_by_hand_counts", 40, MachineUserGameTests::itemPutInByHand_counts);
        instance(event, normal, "enchantment_locked_enchantment_locks_what_carries_it", 40, EnchantmentGameTests::lockedEnchantment_locksWhatCarriesIt);
        instance(event, normal, "enchantment_anvil_does_not_add_a_locked_enchantment", 40, EnchantmentGameTests::anvil_doesNotAddALockedEnchantment);
        instance(event, normal, "enchantment_locked_anvil_tells_the_player", 60, EnchantmentGameTests::lockedAnvil_tellsThePlayer);
        instance(event, alone(event, "enchanting"), "enchantment_enchanting_table_draws_from_what_is_open", 80, EnchantmentGameTests::enchantingTable_drawsFromWhatIsOpen);
        instance(event, alone(event, "scriptrules"), "scripted_stage_scripted_stage_is_earned_by_everybody", 100, ScriptedStageGameTests::scriptedStage_isEarnedByEverybody);
        instance(event, alone(event, "brokenscript"), "scripted_stage_script_value_that_throws_leaves_the_last_good_stage", 100, ScriptedStageGameTests::scriptValueThatThrows_leavesTheLastGoodStage);
        instance(event, alone(event, "newrecipes"), "station_new_recipes", 40, StationGameTests::refusedFurnace_findsARecipeThatComesLater);
        instance(event, alone(event, "openchoices"), "problems_open_choices", 40, MessageGameTests::problems_nameWhatTheOptionsLeaveOpen);
        instance(event, alone(event, "openmachineson"), "open_machines_are_one_warning", 40, OpenMachinesGameTests::openRecipeTypes_areOneWarning);
        instance(event, alone(event, "openmachinesoff"), "open_machines_are_no_problem_without_machine_locks", 40, OpenMachinesGameTests::openRecipeTypes_areNoProblemWithoutMachineLocks);
        instance(event, alone(event, "openmachinesother"), "open_machines_are_no_problem_without_locks_on_other_mods", 40, OpenMachinesGameTests::openRecipeTypes_areNoProblemWithoutLocksOnOtherMods);
        instance(event, normal, "foreign_grid_shift_click_merged_before_the_event_is_undone", 40, ForeignGridGameTests::shiftClick_mergedBeforeTheEvent_isUndone);
        instance(event, normal, "foreign_grid_slot_of_the_game_is_refused_before_the_craft", 40, ForeignGridGameTests::slotOfTheGame_isRefusedBeforeTheCraft);
        instance(event, normal, "foreign_grid_shift_click_merged_after_the_event_gives_nothing", 40, ForeignGridGameTests::shiftClick_mergedAfterTheEvent_givesNothing);
        instance(event, normal, "foreign_grid_shift_click_of_a_copy_never_gives_both", 40, ForeignGridGameTests::shiftClick_ofACopy_neverGivesBoth);
        instance(event, normal, "foreign_grid_shift_click_with_room_for_a_part_is_undone", 40, ForeignGridGameTests::shiftClick_withRoomForAPart_isUndone);
        instance(event, normal, "foreign_grid_normal_click_is_undone", 40, ForeignGridGameTests::normalClick_isUndone);
        instance(event, normal, "foreign_grid_unlocked_crafts_all", 40, ForeignGridGameTests::unlocked_craftsAll);
    }

    /** A test that no other one may run next to. */
    private static Holder<TestEnvironmentDefinition<?>> alone(RegisterGameTestsEvent event, String name) {
        return event.registerEnvironment(
                Identifier.fromNamespaceAndPath("chapters", "e2e_" + name), new TestEnvironmentDefinition.AllOf(List.of()));
    }

    private static void instance(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> environment,
            String path,
            int ticks,
            DirectTest.Body body
    ) {
        DirectTest.register(event, environment, Identifier.fromNamespaceAndPath("chapters", path), ticks, body);
    }
}
