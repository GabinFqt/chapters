/**
 * The core: who has which stage, and what is locked for them.
 * <p>
 * <b>Dependency rule.</b> {@code logic} uses only itself, and does not ask the running server.
 * {@code stage} uses {@code logic}, and the plain types of the public API that it answers with ({@code api.event} and
 * {@code api.TeamStageResult}). {@code api} uses both, and {@code network} for its deprecated sync methods. {@code hook}
 * uses nothing of the mod. {@code event}, {@code mixin}, {@code network}, {@code command} and {@code compat} sit above
 * and may use everything below. {@code Chapters} (for the log), {@code ChaptersConfig} and {@code ChaptersRegistries} are
 * open to {@code stage} and what is above it. {@code PackageRulesTest} checks this on the sources.
 * <p>
 * <b>When the core needs something from above</b>, it has an interface for it, and the mod constructor or the bootstrap
 * of a compat package puts the implementation in place:
 * <ul>
 *   <li>{@link com.gabinx.chapters.stage.StageOwnership}: whose stages count for a player (FTB Teams);</li>
 *   <li>{@link com.gabinx.chapters.stage.StageEffects}: client sync and lock checks after a change;</li>
 *   <li>{@link com.gabinx.chapters.stage.StageManager#useScriptedStages}: stages that scripts define (KubeJS);</li>
 *   <li>{@link com.gabinx.chapters.logic.ChemicalCatalog}: the chemicals that exist. Nothing plugs it in on
 *   Minecraft 26, which has no Mekanism yet.</li>
 * </ul>
 * These are set once and stay for the whole run of the game.
 * <p>
 * <b>What belongs to one server</b> is emptied when it stops, by {@code event.ServerStopHandler}, and what belongs to one
 * player when they leave, by {@code event.PlayerJoinHandler}. A new static field that holds either goes there too.
 */
package com.gabinx.chapters.stage;
