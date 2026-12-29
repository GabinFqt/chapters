/**
 * The core: who has which stage, and what is locked for them.
 * <p>
 * <b>Dependency rule.</b> {@code logic} uses only itself, and does not ask the running server.
 * {@code stage} uses {@code logic}, and the plain types of the public API ({@code api.event}, {@code api.extension} and
 * {@code api.TeamStageResult}). {@code api} uses both. {@code hook} uses nothing of the mod. {@code event}, {@code mixin}, {@code network}, {@code command} and {@code compat} sit above
 * and may use everything below. {@code Chapters} (for the log), {@code ChaptersConfig} and {@code ChaptersRegistries} are
 * open to {@code stage} and what is above it. {@code PackageRulesTest} checks this on the sources.
 * <p>
 * <b>When the core needs something from above</b>, it has an interface for it, and the mod constructor or the bootstrap
 * of a compat package registers the implementation, the way another mod does with
 * {@code api.ChaptersExtensions}. {@link com.gabinx.chapters.stage.Extensions} holds them:
 * <ul>
 *   <li>{@link com.gabinx.chapters.api.extension.StageOwnership}: whose stages count for a player (FTB Teams);</li>
 *   <li>{@link com.gabinx.chapters.api.extension.StageEffects}: client sync and lock checks after a change;</li>
 *   <li>{@link com.gabinx.chapters.api.extension.ExtraSlots}: slots of a player that other mods add (Curios);</li>
 *   <li>{@link com.gabinx.chapters.api.extension.StageSource}: stages from another mod, and
 *   {@link com.gabinx.chapters.stage.Extensions#addScripts} those of scripts (KubeJS);</li>
 *   <li>{@link com.gabinx.chapters.logic.ChemicalCatalog}: the chemicals that exist. Nothing plugs it in on
 *   Minecraft 26, which has no Mekanism yet;</li>
 *   <li>{@link com.gabinx.chapters.logic.KindLookup}: the content of any other kind that a mod adds;</li>
 *   <li>{@link com.gabinx.chapters.stage.MachineOwners#track}: the machines whose owner counts.</li>
 * </ul>
 * They are registered while the mods are constructed and stay for the whole run of the game.
 * <p>
 * <b>What belongs to one server</b> is held by {@link com.gabinx.chapters.stage.ServerState}, which
 * {@code event.ServerStopHandler} drops as a whole. A class above the core keeps its part there with
 * {@link com.gabinx.chapters.stage.ServerState#part}, never in a static field: {@code StaticStateTest} fails on one it
 * does not know. What the client knows about its server is held the same way by
 * {@link com.gabinx.chapters.stage.ClientState}. What belongs to one
 * player goes when they leave, in {@code event.PlayerJoinHandler}.
 */
package com.gabinx.chapters.stage;
