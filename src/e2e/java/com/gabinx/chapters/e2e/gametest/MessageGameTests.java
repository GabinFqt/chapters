package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.compat.ftb.ChaptersStageProvider;
import com.gabinx.chapters.compat.kubejs.ChaptersKubeJSBridge;
import com.gabinx.chapters.compat.kubejs.bindings.ChaptersEventsBinding;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.logic.UnknownOwner;
import com.gabinx.chapters.loot.HasStageCondition;
import com.gabinx.chapters.message.ClientboundStageNamesPayload;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

//? if >=26 {
/*import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
*///?}

/** What players and operators read: refusals that name the stage, and the commands that explain a lock. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class MessageGameTests {
    /** {@code e2e_use} has a name and {@code e2e_arrows} is hidden. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void refusal_namesTheStageOnce(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        actionBar(joined);
        E2eSupport.offerPickup(helper, joined.player(), Items.SPONGE);
        E2eSupport.offerPickup(helper, joined.player(), Items.SPONGE);
        assertSaid(helper, List.of("You cannot pick this up yet: Sponge (needs Tool Age)"), actionBar(joined));

        E2ePlayers.Joined other = E2ePlayers.join(helper, false);
        actionBar(other);
        E2eSupport.offerPickup(helper, other.player(), Items.ARROW);
        assertSaid(helper, List.of("You cannot pick this up yet: Arrow"), actionBar(other));
        helper.succeed();
    }

    /** An arrow that does nothing needs a word, and the command knows the kind without any code of its own. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedEntity_isExplained(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        ServerPlayer player = joined.player();
        String name = player.getGameProfile().getName();
        actionBar(joined);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 3, 1, 3);
        cow.hurt(helper.getLevel().damageSources().arrow(new Arrow(helper.getLevel(), player, new ItemStack(Items.ARROW), null), player), 1);
        assertSaid(helper, List.of("You cannot harm this yet: Cow (needs Beast Age)"), actionBar(joined));

        Answer locked = asOperator(player, "chapters why entity minecraft:cow " + name);
        helper.assertTrue(locked.result == 1, "the cow is locked");
        assertSaid(helper, List.of(
                "The entity minecraft:cow is locked for " + name + ". Any one of these stages opens it:",
                "- Beast Age (chapters:e2e_beasts): missing",
                "While it is locked, these flags apply: preventAttack, preventInteract, preventSpawn"), locked.lines);
        helper.succeed();
    }

    /** The client gets the name of a stage, and only the fact for a hidden one. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void login_sendsStageNames(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        List<ClientboundStageNamesPayload> sent = E2ePlayers.join(helper).drainPayloads().stream()
                .filter(ClientboundStageNamesPayload.class::isInstance)
                .map(ClientboundStageNamesPayload.class::cast)
                .toList();
        helper.assertTrue(sent.size() == 1, "the login should send the names once, sent " + sent.size());
        var displays = sent.getFirst().displays();
        helper.assertTrue(displays.get(E2eStages.USE).name().getString().equals("Tool Age"), "found " + displays);
        helper.assertTrue(displays.get(E2eStages.ARROWS).hidden(), "found " + displays);
        helper.assertFalse(displays.containsKey(E2eStages.PLANKS), "a stage without a name needs nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void why_explainsTheLock(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        String name = player.getGameProfile().getName();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SPONGE));

        Answer locked = asOperator(player, "chapters why held " + name);
        helper.assertTrue(locked.result == 1, "a locked item should answer 1");
        assertSaid(helper, List.of(
                "The item Sponge is locked for " + name + ". Any one of these stages opens it:",
                "- Tool Age (chapters:e2e_use): missing",
                "While it is locked, these flags apply: preventPickup, preventCraft, preventUse, preventStationCraft, preventTrade"),
                locked.lines);
        E2eSupport.grant(player, E2eStages.USE);
        Answer open = asOperator(player, "chapters why item minecraft:sponge " + name);
        helper.assertTrue(open.result == 0, "an open item should answer 0");
        helper.assertTrue(open.lines.get(1).equals("- Tool Age (chapters:e2e_use): has it"), "said " + open.lines);

        // The bucket is in no stage: its fluid is what locks it.
        helper.assertTrue(asOperator(player, "chapters why item minecraft:lava_bucket " + name).result == 1, "the fluid counts");
        helper.assertTrue(asOperator(player, "chapters why fluid minecraft:flowing_lava " + name).result == 1, "flowing lava is lava");
        helper.assertTrue(asOperator(player, "chapters why dimension minecraft:the_end " + name).result == 1, "the End is locked");
        assertSaid(helper, List.of(
                "- Block Age (chapters:e2e_blocks): missing",
                "While it is locked, these flags apply: preventInteract, preventPlace"),
                asOperator(player, "chapters why block minecraft:dragon_egg " + name).lines.subList(1, 3));
        helper.assertTrue(asOperator(player, "chapters why screen minecraft:hopper " + name).result == 1, "the screen is locked");
        Answer torch = asOperator(player, "chapters why item minecraft:redstone_torch " + name);
        helper.assertTrue(torch.result == 0 && torch.lines.getFirst().startsWith("No stage locks")
                && torch.lines.contains("- Block Age (chapters:e2e_blocks): missing"),
                "a free item should also tell about its block, said " + torch.lines);
        assertSaid(helper, List.of("No stage locks minecraft:stick."), asOperator(player, "chapters why item minecraft:stick").lines);
        assertSaid(helper, List.of("No item has the id 'minecraft:stik'."), asOperator(player, "chapters why item minecraft:stik").lines);
        helper.succeed();
    }

    /** Stages that go together, a lock on some potions, and a stage given too early. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void rules_areExplained(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        ServerPlayer player = joined.player();
        String name = player.getGameProfile().getName();
        actionBar(joined);
        E2eSupport.offerPickup(helper, player, Items.HEART_OF_THE_SEA);
        assertSaid(helper, List.of("You cannot pick this up yet: Heart of the Sea (needs E2e Rules and E2e Rules First)"),
                actionBar(joined));
        List<String> heart = asOperator(player, "chapters why item minecraft:heart_of_the_sea " + name).lines;
        assertSaid(helper, List.of(
                "- E2e Rules (chapters:e2e_rules): missing",
                "   and E2e Rules First (chapters:e2e_rules_first): missing"), heart.subList(1, 3));

        player.setItemInHand(InteractionHand.MAIN_HAND, PotionContents.createItemStack(Items.POTION, Potions.STRENGTH));
        Answer strength = asOperator(player, "chapters why held " + name);
        helper.assertTrue(strength.result == 1, "the potion in the hand is locked");
        helper.assertTrue(strength.lines.stream().anyMatch(line -> line.contains("minecraft:potion_contents")),
                "the components should be shown, said " + strength.lines);
        assertSaid(helper, List.of(
                "No stage locks minecraft:potion.",
                "Some stacks of minecraft:potion have a lock of their own. Hold one and run /chapters why."),
                asOperator(player, "chapters why item minecraft:potion").lines);

        Answer early = asOperator(player, "chapters add " + name + " chapters:e2e_rules");
        helper.assertTrue(early.result == 0, "the stage should be refused");
        assertSaid(helper, List.of(name
                + " cannot have stage 'chapters:e2e_rules' yet. It requires: E2e Rules First (chapters:e2e_rules_first)"), early.lines);
        List<String> info = asOperator(player, "chapters info chapters:e2e_rules").lines;
        assertSaid(helper, List.of(
                "Given only to players who have: E2e Rules First (chapters:e2e_rules_first)"), info.subList(2, 3));
        helper.assertTrue(info.get(3).startsWith("Locks: items: 1, recipes: ")
                && info.get(3).endsWith("items by their components: 2"), "said " + info);
        helper.assertTrue(info.get(4).equals("Opens this many of them only together with other stages: 1"), "said " + info);
        helper.succeed();
    }

    /** Own batch: the option would open the command to the players of other tests. */
    @GameTest(template = "empty", batch = "chapterswhyoption", timeoutTicks = 40)
    public static void why_isForOperatorsUnlessTheOptionIsOn(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ARROW));
        helper.assertTrue(isRefused(player, "chapters why"), "a player should not have the command");
        ChaptersConfig.PLAYERS_CAN_ASK_WHY.set(true);
        try {
            assertSaid(helper, List.of(
                    "The item Arrow is locked for " + player.getGameProfile().getName() + ". Any one of these stages opens it:",
                    "- A secret stage: missing"), run(player, 0, "chapters why").lines);
            for (String command : List.of("why item minecraft:arrow", "list", "problems", "add @s chapters:e2e_arrows")) {
                helper.assertTrue(isRefused(player, "chapters " + command), "a player should not run /chapters " + command);
            }
        } finally {
            ChaptersConfig.PLAYERS_CAN_ASK_WHY.set(false);
        }
        helper.succeed();
    }

    /** The namespace that a quest author forgets. Own batch: the count of problems is that of the whole server. */
    @GameTest(template = "empty", batch = "chaptersunknowngrant", timeoutTicks = 40)
    public static void unknownStage_isAProblem(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        int before = asOperator(player, "chapters problems").result;
        new ChaptersStageProvider().add(player, "e2e_planks");
        Answer problems = asOperator(player, "chapters problems");
        helper.assertTrue(problems.result == before + 1, "one more problem, said " + problems.lines);
        helper.assertTrue(problems.lines.stream().anyMatch(line -> line.contains("'minecraft:e2e_planks'")
                && line.contains("FTB Quests") && line.contains("Did you mean 'chapters:e2e_planks'?")), "said " + problems.lines);
        helper.succeed();
    }

    /** Named once, with what closes it, and never counted. Own batch: it changes an option of the server. */
    @GameTest(template = "empty", batch = "chaptersopenchoices", timeoutTicks = 40)
    public static void problems_nameWhatTheOptionsLeaveOpen(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Answer open = asOperator(player, "chapters problems");
        helper.assertTrue(open.lines.stream().filter(line -> line.contains("machinesWithoutOwner")).count() == 1
                && open.lines.stream().filter(line -> line.contains("strictLoading = true")).count() == 1, "said " + open.lines);
        ChaptersConfig.MACHINES_WITHOUT_OWNER.set(UnknownOwner.NEAREST_PLAYER);
        try {
            Answer closed = asOperator(player, "chapters problems");
            helper.assertTrue(closed.lines.stream().noneMatch(line -> line.contains("machinesWithoutOwner")), "said " + closed.lines);
            helper.assertTrue(closed.result == open.result, "a choice is no problem");
        } finally {
            ChaptersConfig.MACHINES_WITHOUT_OWNER.set(UnknownOwner.ALLOW);
        }
        helper.succeed();
    }

    /** Own batch, for the same reason. */
    @GameTest(template = "empty", batch = "chaptersnamespace", timeoutTicks = 40)
    public static void stageWithoutANamespace_isAProblemWithItsRealId(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        int before = asOperator(player, "chapters problems").result;
        new ChaptersEventsBinding().defineStage("e2e_bare", List.of());
        helper.runAfterDelay(3, () -> {
            Answer problems;
            try {
                problems = asOperator(player, "chapters problems");
            } catch (CommandSyntaxException e) {
                throw new IllegalStateException(e);
            } finally {
                ChaptersKubeJSBridge.clearStage(ResourceLocation.parse("e2e_bare"));
            }
            helper.assertTrue(problems.result == before + 1 && problems.lines.stream().anyMatch(line ->
                    line.contains("really 'minecraft:e2e_bare'") && line.contains("'mypack:e2e_bare'")), "said " + problems.lines);
            helper.succeed();
        });
    }

    /** What the pack author reads about the flags of a lock. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void why_namesTheReplacementInLoot(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        List<String> lines = asOperator(player, "chapters why item minecraft:turtle_scute").lines;
        helper.assertTrue(lines.contains("Loot gives this in its place: minecraft:rabbit_hide")
                && lines.stream().anyMatch(line -> line.contains("preventLoot") && line.contains("preventTrade")), "said " + lines);
        lines = asOperator(player, "chapters why structure minecraft:pillager_outpost").lines;
        helper.assertTrue(lines.stream().anyMatch(line -> line.contains("preventEnter")), "said " + lines);
        helper.succeed();
    }

    /** A typo in a loot table locks a reward away without a word. Own batch, for the same reason. */
    @GameTest(template = "empty", batch = "chaptersunknownasked", timeoutTicks = 40)
    public static void unknownStageOfALootTable_isAProblem(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        int before = asOperator(player, "chapters problems").result;
        LootContext context = new LootContext.Builder(new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST)).create(Optional.empty());
        helper.assertFalse(new HasStageCondition(ResourceLocation.withDefaultNamespace("e2e_treasure")).test(context), "nobody has it");
        Answer problems = asOperator(player, "chapters problems");
        helper.assertTrue(problems.result == before + 1, "one more problem, said " + problems.lines);
        helper.assertTrue(problems.lines.stream().anyMatch(line -> line.contains("'minecraft:e2e_treasure'")
                && line.contains("loot table") && line.contains("Did you mean 'chapters:e2e_treasure'?")), "said " + problems.lines);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void listAndInfo_describeTheStages(GameTestHelper helper) throws CommandSyntaxException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(player, E2eStages.USE);
        helper.assertTrue(asOperator(player, "chapters list").lines.stream()
                .anyMatch(line -> line.startsWith("- Tool Age (chapters:e2e_use), online players who have it: ")), "the stage is listed");
        List<String> info = asOperator(player, "chapters info chapters:e2e_use").lines;
        //? if <26 {
        assertSaid(helper, List.of(
                "Tool Age (chapters:e2e_use)",
                "Defined in data/chapters/chapters/stages/e2e_use.json",
                "Locks: items: 5"), info.subList(0, 3));
        //?} else {
        /*assertSaid(helper, List.of(
                "Tool Age (chapters:e2e_use)",
                "Defined in data/chapters/chapters/stages/e2e_use.json",
                "Locks: items: 6"), info.subList(0, 3));
        *///?}
        helper.assertTrue(info.get(3).contains(player.getGameProfile().getName()), "said " + info);
        helper.succeed();
    }

    private record Answer(int result, List<String> lines) {
    }

    private static Answer asOperator(ServerPlayer player, String command) throws CommandSyntaxException {
        return run(player, 2, command);
    }

    private static Answer run(ServerPlayer player, int permission, String command) throws CommandSyntaxException {
        List<String> lines = new ArrayList<>();
        int result = player.level().getServer().getCommands().getDispatcher().execute(command, source(player, permission, lines));
        return new Answer(result, lines);
    }

    private static boolean isRefused(ServerPlayer player, String command) {
        try {
            run(player, 0, command);
            return false;
        } catch (CommandSyntaxException refused) {
            return true;
        }
    }

    private static CommandSourceStack source(ServerPlayer player, int permission, List<String> lines) {
        //? if <26 {
        return player.createCommandSourceStack().withPermission(permission).withSource(new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        });
        //?} else {
        /*return player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.forLevel(PermissionLevel.byId(permission))).withSource(new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        });
        *///?}
    }

    /** The messages above the hotbar since the last call. */
    private static List<String> actionBar(E2ePlayers.Joined joined) {
        joined.channel().runPendingTasks();
        List<String> lines = new ArrayList<>();
        Object message;
        while ((message = joined.channel().readOutbound()) != null) {
            if (message instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                lines.add(chat.content().getString());
            }
        }
        return lines;
    }

    private static void assertSaid(GameTestHelper helper, List<String> expected, List<String> said) {
        helper.assertTrue(said.equals(expected), "expected " + expected + ", said " + said);
    }
}
