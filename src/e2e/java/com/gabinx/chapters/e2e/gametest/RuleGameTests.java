package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.api.ChaptersClientAPI;
import com.gabinx.chapters.api.LockFlag;
import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.api.StageInfo;
import com.gabinx.chapters.e2e.E2eExtension;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.message.LockLine;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.gabinx.chapters.stage.ClientStageIndices;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.apache.commons.io.FileUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

//? if <26 {
import net.minecraft.world.item.EnchantedBookItem;
//?} else {
/*import net.minecraft.world.item.enchantment.EnchantmentHelper;
*///?}

/** Stages that name other stages, locks on item components and recipe types, and what another mod can add. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class RuleGameTests {
    private static final BlockPos MACHINE_POS = new BlockPos(4, 2, 4);
    private static final ResourceLocation CAMPFIRE_BEEF =
            ResourceLocation.withDefaultNamespace("cooked_beef_from_campfire_cooking");

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void requires_refusesAnEarlyGrant(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        helper.assertFalse(ChaptersAPI.addStage(player, E2eStages.RULES), "a stage should wait for the one it requires");
        helper.assertTrue(
                ChaptersAPI.getMissingRequirements(player, E2eStages.RULES).equals(Set.of(E2eStages.RULES_FIRST)),
                "the missing stage should be named");

        E2eSupport.grant(player, E2eStages.RULES_FIRST);
        helper.assertTrue(
                ChaptersAPI.getStagesUnlockingItem(player, Items.HEART_OF_THE_SEA).equals(Set.of(E2eStages.RULES)),
                "one stage of the group should not unlock, and the other should be named");
        helper.assertTrue(ChaptersAPI.addStage(player, E2eStages.RULES), "the stage should now be granted");
        helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.HEART_OF_THE_SEA), "the whole group should unlock");

        E2eSupport.revoke(player, E2eStages.RULES_FIRST);
        helper.assertTrue(ChaptersAPI.hasStage(player, E2eStages.RULES), "the stages after a lost one should stay");
        helper.assertTrue(ChaptersAPI.isItemLocked(player, Items.HEART_OF_THE_SEA), "the group is no longer whole");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void components_lockSomeStacksOnly(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack strength = PotionContents.createItemStack(Items.POTION, Potions.STRENGTH);
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        ItemStack mending = book(helper, Enchantments.MENDING);
        ItemStack sharpness = book(helper, Enchantments.SHARPNESS);
        for (ItemStack locked : List.of(strength, mending)) {
            helper.assertTrue(ChaptersAPI.isItemLocked(player, locked), locked + " should be locked");
        }
        for (ItemStack free : List.of(water, sharpness)) {
            helper.assertFalse(ChaptersAPI.isItemLocked(player, free), free + " should be free");
        }
        helper.assertFalse(ChaptersAPI.isItemLocked(player, Items.POTION), "the item itself is in no stage");

        player.getInventory().setItem(3, strength.copy());
        player.getInventory().setItem(4, water.copy());
        E2eSupport.settle(player);
        helper.assertTrue(player.getInventory().getItem(3).isEmpty(), "the audit should drop the locked potion");
        helper.assertFalse(player.getInventory().getItem(4).isEmpty(), "the audit should keep the other potion");

        try {
            LockIndex sent = EncodedLockIndex.decode(EncodedLockIndex.of(StageManager.get().book().index()).bytes()).index();
            ClientStageIndices.replace(sent, helper.getLevel().registryAccess());
            helper.assertTrue(
                    ChaptersClientAPI.getLockingStages(strength).equals(Set.of(E2eStages.RULES)),
                    "a client should know the locked stacks");
            helper.assertFalse(ChaptersClientAPI.isLocked(water), "a client should know the free stacks");
            helper.assertTrue(LockLine.of(strength) != null && LockLine.of(water) == null, "the tooltip should follow the stack");
        } finally {
            ClientStageIndices.replace(LockIndex.EMPTY);
        }

        E2eSupport.grant(player, E2eStages.RULES_FIRST);
        E2eSupport.grant(player, E2eStages.RULES);
        helper.assertFalse(ChaptersAPI.isItemLocked(player, strength), "the stage should unlock the potion");
        helper.succeed();
    }

    private static ItemStack book(GameTestHelper helper, ResourceKey<Enchantment> key) {
        //? if <26 {
        Holder<Enchantment> enchantment =
                helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key);
        //?} else {
        /*Holder<Enchantment> enchantment =
                helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        *///?}
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, 1));
    }

    /** Own batch, for the reloads. The recipes of a type are looked up when the index is built, so a reload must do it again. */
    @GameTest(template = "empty", batch = "chaptersrecipetype", timeoutTicks = 1200)
    public static void recipeType_followsAReload(GameTestHelper helper) throws IOException {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper).player();
        MinecraftServer server = helper.getLevel().getServer();
        ResourceLocation added = ResourceLocation.fromNamespaceAndPath("chapters", "e2e_campfire_stick");
        helper.assertTrue(ChaptersAPI.isRecipeLocked(player, CAMPFIRE_BEEF), "every recipe of the type should be locked");
        helper.assertFalse(
                ChaptersAPI.isRecipeLocked(player, ResourceLocation.withDefaultNamespace("cooked_beef")),
                "the same output in another type should be free");
        Path pack = server.getWorldPath(LevelResource.DATAPACK_DIR).resolve("chapters_e2e_recipes");
        try {
            Path recipes = Files.createDirectories(pack.resolve("data/chapters/recipe"));
            //? if <26 {
            Files.writeString(pack.resolve("pack.mcmeta"),
                    "{\"pack\": {\"description\": \"Chapters e2e\", \"pack_format\": 48}}");
            Files.writeString(recipes.resolve("e2e_campfire_stick.json"), """
                    {"type": "minecraft:campfire_cooking", "ingredient": {"item": "minecraft:bamboo"},
                     "result": {"id": "minecraft:stick"}, "experience": 0.0, "cookingtime": 100}""");
            //?} else {
            /*Files.writeString(pack.resolve("pack.mcmeta"),
                    "{\"pack\": {\"description\": \"Chapters e2e\", \"min_format\": 101, \"max_format\": 101}}");
            Files.writeString(recipes.resolve("e2e_campfire_stick.json"), """
                    {"type": "minecraft:campfire_cooking", "ingredient": "minecraft:bamboo",
                     "result": {"id": "minecraft:stick"}, "experience": 0.0, "cookingtime": 100}""");
            *///?}
            reload(server, true);
            helper.assertTrue(ChaptersAPI.isRecipeLocked(player, added), "a new recipe of the type should be locked");
        } finally {
            FileUtils.deleteDirectory(pack.toFile());
            reload(server, false);
        }
        helper.succeed();
    }

    private static void reload(MinecraftServer server, boolean withPack) {
        server.getPackRepository().reload();
        Set<String> packs = new LinkedHashSet<>(server.getPackRepository().getSelectedIds());
        if (withPack) {
            packs.add("file/chapters_e2e_recipes");
        }
        server.reloadResources(packs).join();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void anotherModAddsAKindAndAMachine(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper);
        ServerPlayer player = joined.player();

        StageInfo stage = ChaptersAPI.getStage(E2eStages.RULES).orElseThrow();
        helper.assertTrue(
                stage.entries(E2eExtension.SPELL).stream().map(entry -> (entry.excluded() ? "!" : "") + entry.text()).toList()
                        .equals(List.of("@chapters_e2e", "!chapters_e2e:spark")),
                "the list of the kind should be read");
        helper.assertTrue(
                E2eExtension.SPELL.isBlocked(player, E2eExtension.FROST, LockFlag.PREVENT_USE), "the spell should be locked");
        helper.assertFalse(E2eExtension.SPELL.isLocked(player, E2eExtension.SPARK), "the excluded spell should be free");
        ClientboundStageIndicesPayload payload = joined.drainPayloads().stream()
                .filter(ClientboundStageIndicesPayload.class::isInstance)
                .map(ClientboundStageIndicesPayload.class::cast)
                .findFirst().orElseThrow();
        LockIndex client = EncodedLockIndex.decode(payload.encoded().bytes()).index();
        helper.assertTrue(
                client.stages(ContentKind.byNoun("e2e_spell")).keySet().equals(Set.of(E2eExtension.FROST)),
                "clients should get the kind");

        BlockPos pos = E2eSupport.placeAs(helper, player, Items.BARREL, MACHINE_POS);
        BlockEntity machine = helper.getLevel().getBlockEntity(pos);
        helper.assertTrue(player.getUUID().equals(MachineGate.getOwner(machine)), "the machine should know who placed it");
        ItemStack heart = new ItemStack(Items.HEART_OF_THE_SEA);
        helper.assertFalse(MachineGate.mayCraft(machine, CAMPFIRE_BEEF, ItemStack.EMPTY), "a locked recipe should be refused");
        helper.assertFalse(MachineGate.mayCraft(machine, null, heart), "a locked output should be refused");
        helper.assertFalse(
                MachineGate.mayProduce(machine, E2eExtension.SPELL, E2eExtension.FROST), "other locked content too");
        helper.assertTrue(MachineGate.mayCraft(machine, null, new ItemStack(Items.STICK)), "a free output should pass");

        E2eSupport.grant(player, E2eStages.RULES_FIRST);
        E2eSupport.grant(player, E2eStages.RULES);
        helper.assertTrue(
                MachineGate.mayCraft(machine, CAMPFIRE_BEEF, heart)
                        && MachineGate.mayProduce(machine, E2eExtension.SPELL, E2eExtension.FROST),
                "the owner's stages should open the machine");
        helper.succeed();
    }
}
