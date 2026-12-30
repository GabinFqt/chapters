package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.event.StageTriggers;
import com.gabinx.chapters.stage.EnchantmentGate;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** What {@code grantedBy}, a stage of the whole server and locked enchantments cost, after all the other measures. */
final class PerfNewStages {
    private static final ResourceLocation EARNED = id("e2e_perf_earned");
    private static final ResourceLocation GLOBAL = id("e2e_perf_global");
    private static final ResourceLocation ENCHANT = id("e2e_perf_enchant");
    private static final int TIMES = 50_000;
    private static volatile Object sink;

    private PerfNewStages() {
    }

    static void measure(GameTestHelper helper, ServerPlayer player, PerfRows report) {
        MinecraftServer server = player.level().getServer();
        try {
            StageManager.get().updateFiles(Map.of(
                    EARNED, json("{'grantedBy': {'items': ['#minecraft:planks', 'minecraft:stick']}}"),
                    GLOBAL, json("{'global': true, 'items': ['minecraft:nautilus_shell']}"),
                    ENCHANT, json("{'enchantments': ['@minecraft', '!minecraft:sharpness', '!minecraft:unbreaking', '!minecraft:looting']}")));
            ItemStack stone = new ItemStack(Items.STONE);
            ItemStack stick = new ItemStack(Items.STICK);
            StageTriggers.onItem(player, stick);
            helper.assertTrue(ChaptersAPI.hasStage(player, EARNED), "the stick should give the stage");
            report.add("earn_other_item_ns", each(() -> StageTriggers.onItem(player, stone)));
            report.add("earn_same_item_ns", each(() -> StageTriggers.onItem(player, stick)));

            double[] changes = new double[9];
            for (int i = 0; i < changes.length; i++) {
                long start = System.nanoTime();
                ChaptersAPI.addServerStage(server, GLOBAL);
                ChaptersAPI.removeServerStage(server, GLOBAL);
                changes[i] = (System.nanoTime() - start) / 2e6 / server.getPlayerCount();
            }
            Arrays.sort(changes);
            report.add("server_stage_per_player_ms", changes[changes.length / 2]);

            // The longest way: nothing on it is locked, and every enchantment is asked for.
            ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
            for (ResourceKey<Enchantment> key : List.of(Enchantments.SHARPNESS, Enchantments.UNBREAKING, Enchantments.LOOTING)) {
                //? if <26 {
                sword.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(key), 1);
                //?} else {
                /*sword.enchant(helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT).getOrThrow(key), 1);
                *///?}
            }
            helper.assertFalse(LockResolver.isUseLocked(player, sword), "the sword should be free");
            report.add("enchanted_item_check_ns", each(() -> sink = LockResolver.isUseLocked(player, sword)));
            report.add("plain_item_check_ns", each(() -> sink = LockResolver.isUseLocked(player, stone)));
            //? if <26 {
            List<Holder<Enchantment>> all = List.copyOf(helper.getLevel().registryAccess()
                    .registryOrThrow(Registries.ENCHANTMENT).holders().toList());
            //?} else {
            /*List<Holder<Enchantment>> all = List.copyOf(helper.getLevel().registryAccess()
                    .registryOrThrow(Registries.ENCHANTMENT).listElements().toList());
            *///?}
            report.add("enchanting_draw_us", each(() -> sink = EnchantmentGate.offered(player, all.stream()).count()) / 1_000);
        } finally {
            ChaptersAPI.removeStage(player, EARNED);
            StageManager.get().updateFiles(Map.of(EARNED, json("{}"), GLOBAL, json("{}"), ENCHANT, json("{}")));
        }
    }

    /** Nanoseconds for one, the median of five rounds. */
    private static double each(Runnable body) {
        double[] rounds = new double[5];
        for (int round = 0; round < rounds.length; round++) {
            long start = System.nanoTime();
            for (int i = 0; i < TIMES; i++) {
                body.run();
            }
            rounds[round] = (double) (System.nanoTime() - start) / TIMES;
        }
        Arrays.sort(rounds);
        return rounds[rounds.length / 2];
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters", path);
    }
}
