package com.gabinx.chapters.command;

import com.gabinx.chapters.authoring.StageDrafts;
import com.gabinx.chapters.logic.ContentEntry;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.EntryOptions;
import com.gabinx.chapters.logic.StackEnchantments;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

//? if <26 {
import net.neoforged.neoforge.fluids.FluidUtil;
//?} else {
/*import net.neoforged.neoforge.transfer.fluid.FluidUtil;
*///?}

/** {@code /chapters stage add}: what is in the hand, looked at or around the operator, or an id. */
final class StageAddCommand {
    /** How far a look goes, in blocks. */
    private static final double REACH = 20;

    private StageAddCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> add() {
        LiteralArgumentBuilder<CommandSourceStack> add = Commands.literal("add")
                .then(Commands.literal("hand")
                        .executes(ctx -> add(ctx, ContentKind.ITEM, idOf(held(ctx)), new JsonObject()))
                        // One potion, one enchanted book.
                        .then(Commands.literal("exact").executes(ctx -> add(
                                ctx, ContentKind.ITEM, idOf(held(ctx)), componentsOf(ctx, held(ctx))))))
                // An item, or any entry as a script writes it.
                .then(EntryArgument.of(ContentKind.ITEM).executes(ctx -> {
                    String entry = EntryArgument.get(ctx);
                    ContentKind kind = ContentKind.ofScriptEntry(entry);
                    return add(ctx, kind, kind.withoutPrefix(entry), new JsonObject());
                }));
        for (ContentKind kind : ContentKind.values()) {
            LiteralArgumentBuilder<CommandSourceStack> ofKind = Commands.literal(kind.noun())
                    .then(EntryArgument.of(kind).executes(ctx -> add(ctx, kind, EntryArgument.get(ctx), new JsonObject())));
            addShortcuts(kind, ofKind);
            add.then(ofKind);
        }
        return add;
    }

    private interface Found {
        ResourceLocation find(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException;
    }

    private static void addShortcuts(ContentKind kind, LiteralArgumentBuilder<CommandSourceStack> to) {
        if (kind == ContentKind.BLOCK) {
            shortcut(kind, to, "looking-at", StageAddCommand::blockLookedAt);
        } else if (kind == ContentKind.ENTITY) {
            shortcut(kind, to, "looking-at", StageAddCommand::entityLookedAt);
        } else if (kind == ContentKind.FLUID) {
            shortcut(kind, to, "looking-at", StageAddCommand::fluidLookedAt);
            shortcut(kind, to, "hand", StageAddCommand::fluidInHand);
        } else if (kind == ContentKind.ENCHANTMENT) {
            shortcut(kind, to, "hand", StageAddCommand::enchantmentInHand);
        } else if (kind == ContentKind.DIMENSION) {
            shortcut(kind, to, "here", ctx -> ctx.getSource().getLevel().dimension().location());
        } else if (kind == ContentKind.STRUCTURE) {
            shortcut(kind, to, "here", ctx -> structureAt(ctx, BlockPos.containing(ctx.getSource().getPosition())));
            shortcut(kind, to, "looking-at", ctx -> structureAt(ctx, posLookedAt(ctx, kind)));
        } else if (kind == ContentKind.SCREEN) {
            shortcut(kind, to, "open", StageAddCommand::lastScreen);
        }
    }

    private static void shortcut(
            ContentKind kind, LiteralArgumentBuilder<CommandSourceStack> to, String name, Found found) {
        to.then(Commands.literal(name).executes(ctx -> add(ctx, kind, found.find(ctx).toString(), new JsonObject())));
    }

    private static int add(CommandContext<CommandSourceStack> ctx, ContentKind kind, String text, JsonObject options)
            throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        StageFile file = StageEditCommand.openedBy(source);
        List<String> problems = new ArrayList<>();
        StageJsonCheck.checkEntry(kind.noun(), text, kind, problems::add);
        if (!problems.isEmpty()) {
            throw StageEditCommand.error("commands.chapters.edit.bad_entry", text, kind.noun());
        }
        String script = new StageFile.Entry(kind, text, options).script();
        if (!file.add(kind, text, options)) {
            throw StageEditCommand.error("commands.chapters.edit.already", script);
        }
        source.sendSuccess(() -> Component.translatable("commands.chapters.edit.added", script), false);
        ResourceLocation id = text.matches("[!#@].*") || kind == ContentKind.ITEM && ContentEntry.wholeMod(text) != null ? null : ResourceLocation.tryParse(text);
        if (id != null && !StageManager.get().book().catalog().exists(kind, id)) {
            // Kept: the mod that has it may be missing on this server only.
            source.sendSuccess(
                    () -> Component.translatable("commands.chapters.edit.not_in_game", kind.noun(), id.toString()), false);
        }
        return 1;
    }

    private static ItemStack held(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack stack = player.getMainHandItem();
        if (stack.isEmpty()) {
            throw StageEditCommand.error("commands.chapters.why.empty_hand", player.getGameProfile().getName());
        }
        return stack;
    }

    private static String idOf(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /** What makes this stack different from a new one, as the {@code components} of an item predicate. */
    private static JsonObject componentsOf(CommandContext<CommandSourceStack> ctx, ItemStack stack)
            throws CommandSyntaxException {
        JsonElement patch = DataComponentPatch.CODEC.encodeStart(
                ctx.getSource().registryAccess().createSerializationContext(JsonOps.INSTANCE),
                stack.getComponentsPatch()).result().orElse(null);
        JsonObject components = patch instanceof JsonObject json ? json : new JsonObject();
        // A default component that was taken off cannot be asked for, and wear is not what makes an item special.
        components.keySet().removeIf(key -> key.startsWith("!"));
        components.remove(BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(DataComponents.DAMAGE).toString());
        if (components.isEmpty()) {
            throw StageEditCommand.error("commands.chapters.edit.no_components", idOf(stack));
        }
        JsonObject options = new JsonObject();
        options.add(EntryOptions.COMPONENT_KEYS.getFirst(), components);
        return options;
    }

    private static ResourceLocation blockLookedAt(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        BlockState state = ctx.getSource().getLevel().getBlockState(posLookedAt(ctx, ContentKind.BLOCK));
        return BuiltInRegistries.BLOCK.getKey(state.getBlock());
    }

    private static BlockPos posLookedAt(CommandContext<CommandSourceStack> ctx, ContentKind kind) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (player.pick(REACH, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos();
        }
        throw nothing(kind);
    }

    /** Inside one of its pieces, as the lock counts it. */
    private static ResourceLocation structureAt(CommandContext<CommandSourceStack> ctx, BlockPos pos) throws CommandSyntaxException {
        ServerLevel level = ctx.getSource().getLevel();
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, any -> true);
        if (!start.isValid()) {
            throw nothing(ContentKind.STRUCTURE);
        }
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
    }

    private static ResourceLocation fluidLookedAt(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (player.pick(REACH, 1, true) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            Fluid fluid = player.level().getFluidState(hit.getBlockPos()).getType();
            if (fluid != Fluids.EMPTY) {
                return StageDefinition.fluidKindRegistryKey(fluid);
            }
        }
        throw nothing(ContentKind.FLUID);
    }

    private static ResourceLocation fluidInHand(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        //? if <26 {
        FluidStack fluid = FluidUtil.getFluidContained(held(ctx)).orElse(FluidStack.EMPTY);
        //?} else {
        /*FluidStack fluid = FluidUtil.getFirstStackContained(held(ctx));
        *///?}
        if (fluid.isEmpty()) {
            throw nothing(ContentKind.FLUID);
        }
        return StageDefinition.fluidKindRegistryKey(fluid.getFluid());
    }

    /** The first one of a book or a piece of gear. */
    private static ResourceLocation enchantmentInHand(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ResourceLocation enchantment = StackEnchantments.first(held(ctx), any -> true);
        if (enchantment == null) {
            throw nothing(ContentKind.ENCHANTMENT);
        }
        return enchantment;
    }

    private static ResourceLocation entityLookedAt(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1).scale(REACH);
        // Not through a wall.
        double reach = player.pick(REACH, 1, false).getLocation().distanceToSqr(eye);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(look),
                player.getBoundingBox().expandTowards(look).inflate(1), entity -> !entity.isSpectator() && entity.isPickable(), reach);
        if (hit == null) {
            throw nothing(ContentKind.ENTITY);
        }
        return BuiltInRegistries.ENTITY_TYPE.getKey(hit.getEntity().getType());
    }

    private static ResourceLocation lastScreen(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ResourceLocation screen = StageDrafts.get().lastScreen(ctx.getSource().getPlayerOrException());
        if (screen == null) {
            throw StageEditCommand.error("commands.chapters.edit.no_screen");
        }
        return screen;
    }

    private static CommandSyntaxException nothing(ContentKind kind) {
        return StageEditCommand.error("commands.chapters.edit.nothing", kind.noun());
    }
}
