package com.gabinx.chapters.command;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StackEnchantments;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageGrants;
import com.gabinx.chapters.message.StageNames;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerStages;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@code /chapters why}: which stages lock something, which of them a player has, and what the lock stops. The answer is
 * 1 when it is locked, for {@code /execute if}. Players who may only ask about the item in their hand get no ids.
 */
final class WhyCommand {
    private WhyCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> why() {
        // Whoever passes the test of /chapters itself may run it without an argument.
        LiteralArgumentBuilder<CommandSourceStack> why = Commands.literal("why")
                .executes(ctx -> held(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("held").requires(ChaptersCommand.OPERATOR)
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> held(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))));
        for (ContentKind kind : ContentKind.values()) {
            why.then(Commands.literal(kind.noun()).requires(ChaptersCommand.OPERATOR)
                    .then(Commands.argument("id", ResourceLocationArgument.id())
                            .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(suggested(kind), builder))
                            .executes(ctx -> named(
                                    ctx.getSource(), ctx.getSource().getPlayer(), kind, ResourceLocationArgument.getId(ctx, "id")))
                            .then(Commands.argument("player", EntityArgument.player())
                                    .executes(ctx -> named(
                                            ctx.getSource(),
                                            EntityArgument.getPlayer(ctx, "player"),
                                            kind,
                                            ResourceLocationArgument.getId(ctx, "id"))))));
        }
        return why;
    }

    /** What some stage locks. All screens, because no other place in the game shows their ids. */
    private static Set<ResourceLocation> suggested(ContentKind kind) {
        return kind == ContentKind.SCREEN
                ? BuiltInRegistries.MENU.keySet()
                : StageManager.get().book().index().stages(kind).keySet();
    }

    private static int held(CommandSourceStack source, ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            source.sendFailure(Component.translatable("commands.chapters.why.empty_hand", player.getGameProfile().getName()));
            return 0;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        StageBook book = StageManager.get().book();
        List<LockExplanation> ofStack = new ArrayList<>();
        book.variants(id).stream()
                .filter(variant -> variant.matches().test(stack))
                .forEach(variant -> ofStack.add(LockExplanation.of(id, variant.lock(), EffectiveStages.view(player))));
        StackEnchantments.all(stack).forEach(enchantment -> ofStack.add(
                LockExplanation.of(book, ContentKind.ENCHANTMENT, enchantment, EffectiveStages.view(player))));
        int locked = explain(source, player, ContentKind.ITEM, id, stack.getHoverName(), ofStack);
        explainBlockOf(source, player, stack.getItem());
        return locked;
    }

    /** Told after the item and not counted: an item can be free while its block is locked. */
    private static void explainBlockOf(CommandSourceStack source, @Nullable ServerPlayer player, Item item) {
        if (item instanceof BlockItem blockItem) {
            ResourceLocation block = BuiltInRegistries.BLOCK.getKey(blockItem.getBlock());
            if (StageManager.get().book().isListed(ContentKind.BLOCK, block)) {
                explain(source, player, ContentKind.BLOCK, block, Component.literal(block.toString()), List.of());
            }
        }
    }

    private static int named(
            CommandSourceStack source, @Nullable ServerPlayer player, ContentKind kind, ResourceLocation id) {
        StageBook book = StageManager.get().book();
        if (!book.isListed(kind, id) && !book.catalog().exists(kind, id)) {
            source.sendFailure(Component.translatable("commands.chapters.why.unknown", kind.noun(), id.toString()));
            return 0;
        }
        // The flowing form follows the lock of the still one.
        ResourceLocation asked = kind == ContentKind.FLUID && BuiltInRegistries.FLUID.containsKey(id)
                ? StageDefinition.fluidKindRegistryKey(BuiltInRegistries.FLUID.get(id))
                : id;
        int locked = explain(source, player, kind, asked, Component.literal(asked.toString()), List.of());
        if (kind == ContentKind.ITEM && book.hasVariants(asked)) {
            source.sendSuccess(() -> Component.translatable("commands.chapters.why.some_stacks", asked.toString()), false);
        }
        if (kind == ContentKind.ITEM) {
            explainBlockOf(source, player, BuiltInRegistries.ITEM.get(asked));
        }
        return locked;
    }

    /** @param ofStack the locks on the components and the enchantments of the stack that is asked about */
    private static int explain(
            CommandSourceStack source,
            @Nullable ServerPlayer player,
            ContentKind kind,
            ResourceLocation id,
            Component name,
            List<LockExplanation> ofStack) {
        StageBook book = StageManager.get().book();
        Set<ResourceLocation> owned = player == null ? Set.of() : EffectiveStages.view(player);
        List<LockExplanation> locks = new ArrayList<>();
        locks.add(LockExplanation.of(book, kind, id, owned));
        ResourceLocation inBucket = kind == ContentKind.ITEM
                ? LockResolver.bucketFluidId(BuiltInRegistries.ITEM.get(id))
                : null;
        if (inBucket != null) {
            locks.add(LockExplanation.of(book, ContentKind.FLUID, inBucket, owned));
        }
        locks.addAll(ofStack);
        locks.removeIf(lock -> !lock.isListed());
        if (locks.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.chapters.why.free", name), false);
            return 0;
        }
        boolean operator = ChaptersCommand.OPERATOR.test(source);
        for (LockExplanation lock : locks) {
            tell(source, player, lock, lock.id().equals(id) ? name : Component.literal(lock.id().toString()), operator);
        }
        boolean locked = locks.stream().anyMatch(LockExplanation::isLocked);
        if (locked && player != null && LockResolver.isFree(player)) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.chapters.why.exempt", player.getGameProfile().getName()), false);
        }
        return locked ? 1 : 0;
    }

    private static void tell(
            CommandSourceStack source, @Nullable ServerPlayer player, LockExplanation lock, Component name, boolean operator) {
        String noun = lock.kind().noun();
        String rule = lock.with().isEmpty() ? "" : ".together";
        source.sendSuccess(() -> player == null
                ? Component.translatable("commands.chapters.why.lock" + rule, noun, name)
                : Component.translatable(
                        (lock.isLocked() ? "commands.chapters.why.locked" : "commands.chapters.why.open") + rule,
                        noun, name, player.getGameProfile().getName()), false);
        lock.stages().forEach((stage, has) -> {
            tellStage(source, player, "commands.chapters.why.stage", stage, has, operator);
            lock.with().getOrDefault(stage, Collections.emptySortedMap()).forEach((other, hasOther) ->
                    tellStage(source, player, "commands.chapters.why.with", other, hasOther, operator));
        });
        if (operator && lock.components() != null) {
            source.sendSuccess(() -> Component.translatable("commands.chapters.why.components", lock.components()), false);
        }
        if (operator) {
            String flags = lock.stops().stream().map(Restriction::key).collect(Collectors.joining(", "));
            source.sendSuccess(() -> flags.isEmpty()
                    ? Component.translatable("commands.chapters.why.no_flags")
                    : Component.translatable("commands.chapters.why.flags", flags), false);
        }
        if (operator && lock.lootReplacement() != null) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.chapters.why.replacement", lock.lootReplacement().toString()), false);
        }
    }

    private static void tellStage(
            CommandSourceStack source,
            @Nullable ServerPlayer player,
            String key,
            ResourceLocation stage,
            boolean has,
            boolean operator) {
        Component name = operator ? StageListCommand.named(stage) : forPlayer(stage);
        String state = player == null ? "" : !has ? ".missing"
                : ServerStages.view().contains(stage) ? ".server"
                : EffectiveStages.isSharedWithParty(player) ? ".party" : ".own";
        source.sendSuccess(() -> Component.translatable(key + state, name)
                .withStyle(has ? ChatFormatting.GREEN : ChatFormatting.GRAY), false);
        StageGrants grants = StageManager.get().get(stage).map(StageDefinition::grants).orElse(StageGrants.NONE);
        if (operator && !has && !grants.isEmpty()) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.chapters.why.granted_by", StageListCommand.ways(grants)).withStyle(ChatFormatting.GRAY), false);
        }
    }

    private static Component forPlayer(ResourceLocation stage) {
        Component name = StageNames.anyOf(Set.of(stage), false);
        return name == null ? Component.translatable("commands.chapters.why.hidden_stage") : name;
    }
}
