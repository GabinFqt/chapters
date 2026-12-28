# Chapters 2.9

Client and server need this same version: the lock list is sent in a new way.

## Closed ways around a lock
- **Bottles**: glass bottles and water bottles now follow a fluid lock, on sources and cauldrons. If you lock water, players can no longer fill bottles.
- **Arrows**: `preventPickup` now covers arrows and tridents stuck in the ground.
- **Stations**: a smithing table or stonecutter result can no longer be taken after the stage is lost.
- **Menus**: a locked item just received can no longer be spent through the recipe book or a villager's trade list, and a locked stack no longer leaves a bundle by right click.
- **Tanks of other mods**: a tank that uses NeoForge's newer fluid helper now follows fluid locks, like the ones that use the older helper.
- **JEI**: the "+" button that fills a crafting grid can no longer spend a locked item just received.

## Performance
- **Login**: a player who comes back no longer downloads the whole lock list. The client keeps a copy, and the server sends it again only when the locks have changed.
- **`/reload`**: the lock list is sent only when a lock has changed.
- **FTB Teams**: reading the stages of a team takes the same time whatever their number.
- **Many players**: the server prepares the lock list once after a reload, instead of once for each player.
- **Measured at every build**: the wiki has a new page, [Performance](https://github.com/GabinFqt/chapters/wiki/Performance), with the numbers for 20 000 locked items. The build fails when one of them gets out of hand.

## Safer
- **Thrown items**: an item that a lock throws out no longer despawns or burns, and only its owner or a member of their FTB team can pick it up.
- **Crafting grids of other mods**: when Chapters takes a locked output back, the ingredients return to the grid.
- **Broken files**: operators are told in chat at login when a stage file is broken or a lock is not enforced. New option `strictLoading`, off by default, refuses to start the server instead.
- **`/chapters reload`** reports what really happened: a failed reload, each broken file, the number of stages and problems.
- **Leaving a party**: new option `keepPartyStagesOnLeave`, on by default. When off, a player who leaves an FTB party keeps only their own stages.

## Fixes
- **Locked dimension**: a player sent back to the Overworld spawn no longer lands inside a block.
- **Changing worlds**: nothing of a single-player world, such as its stages, stays in memory for the next one.
- **Other mods**: another mod that changes the same game code no longer crashes the game because of Chapters. Only that lock is lost, and the log names it (`Lock not enforced`).
- **Tanks**: a tank that fails in the middle of a transfer no longer leaves pipes judged against the player who used it.
- **For mods**: `StageDefinition`, the internal type that `ChaptersAPI.getDefinition` returns, is in another package. A mod that calls this method must be compiled again.
- **Lock list copy**: a client whose game folder is on a read-only disk uses its copy of the lock list instead of downloading it at every login, and a failed save no longer leaves a file behind.
- **Changing servers**: the client forgets stages and locks when it leaves a server.

---

# Chapters 2.8

Client and server need this same version: the lock list sent to the client has a new part.

## New locks
- **Use and wearing**: a locked item can no longer be used, placed, worn, kept in the offhand, or used to hit or break. Before, it only fell out of the inventory up to a second later. New flag `preventUse`, on by default. If a stage lets players hold an item (`dropFromInventory: false`) and they should also use it, add `preventUse: false`.
- **Spears**: stabbing with a locked spear is refused too.
- **Menus**: a locked stack can no longer be taken out of a chest or a machine, and the stack on the cursor is checked like the inventory.
- **Smithing table, stonecutter, furnaces, Crafter**: craft locks now cover them. A furnace or a Crafter follows the stages of the player who placed it, or of that player's FTB team, also while they are offline. Blocks placed before this version are not locked. New flag `preventStationCraft`, new option `lockMachinesByOwner`, both on by default.
- Creative players and spectators skip the use, wearing, and menu locks. Machines that act as a player skip every lock.

## JEI
- Every recipe that outputs locked content is hidden, machine recipes and by-products included. Before, machine recipes that are not ordinary Minecraft recipes stayed visible.
- Unlocking no longer reveals recipes that KubeJS or another mod had hidden.
- Recipe hiding is spread over several ticks instead of one freeze on large packs.

## For scripts and mods
- **Events**: KubeJS scripts (`ChaptersEvents.stageAdded`, `stageRemoved`) and mods (`StageEvent`) can react when a player gains or loses a stage, and mods can refuse a change.
- **Lock queries**: ask whether an item, fluid, recipe, or dimension is locked for a player, and which stages unlock it.
- **Team grants**: `ChaptersAPI.addTeamStage` gives a stage to an FTB team, even with nobody online.
- **Client API**: `ChaptersClientAPI` answers what the local player has and what is locked, for mods that draw on the client.
- `/chapters add` and `remove` accept several players, such as `@a`, and fail when nothing changed.
- Stages defined at the top of a server script follow `/reload`, deletions included. Do not wrap `defineStage` in `ServerEvents.loaded`: KubeJS runs it only when the server starts.

## Fixes
- **Tags without KubeJS**: item and fluid `#tags` in datapack stages now lock from the first server start. Before, they locked nothing until the first `/reload` when KubeJS was absent.
- **Bad stage files**: one wrongly shaped file no longer fails the whole reload. It is skipped, and the log names the file and the key. On `/reload`, its stage keeps the previous definition, so a typo on a live server no longer opens the locks.
- **Mistakes are reported**: the log lists ids that do not parse or match nothing, empty tags, flags of the wrong type, and unknown keys such as `hideInJEI`, grouped by stage.
- **Machines that act as a player** (fake players) can move locked fluids, and pick up and craft locked items. Before, they stayed blocked even after everybody had the stage.
- **Lost items**: a locked stack is no longer deleted when another mod forbids throwing items. It lands on the ground, or stays in its slot.
- **Crafting**: a result that became locked while the grid was open can no longer be taken, and its ingredients stay. An equal item the player already owned is no longer removed.
- **FTB Teams**: joining or leaving a party no longer drops items the player had unlocked, and Stage Rewards set as team rewards now work.
- Items with `preventPickup: false` no longer drop and come back forever.
- The lock list is no longer sent again at each respawn, and a `/reload` with script stages sends it once instead of twice.
- The jar is lighter: the logo inside it went from 252 KB to 64 KB.

## Known limit
- **Dimension tags** still lock nothing until the first `/reload` on Minecraft 26. The log now says so at the first start. Use dimension ids instead.

---

# Chapters 2.7

## Changes
- **Dimension namespaces**: a stage that locks a whole namespace of dimensions now applies from the first server start. Before, it only applied after the first `/reload`.
- **FTB Teams traffic**: a team stage change, a party join or leave, and the FTB login send only the stage set, not the whole index. The migration of old player files writes the team once.
- **Large packs**: lock checks read a snapshot of the index, rebuilds remember tag and namespace lookups, and the inventory audit checks each item once.
- **`/chapters remove`**: accepts a stage the player kept after it left the datapack.

---

# Chapters 2.6

## Changes
- **FTB Teams, removed stages**: a stage removed with `/chapters remove`, FTB Quests, or KubeJS no longer comes back after leaving and rejoining the world. Stages left in the player file from before team sync handled them were copied back onto the team at every login. That copy is now cleared once it is on the team (at login or on party join), and a remove also drops it. In a world that already hit this, the old stages come back one last time on the first login with this version: remove them once more and they stay gone.
- **KubeJS `stages.remove`**: with team sync on, it returns `true` only when the team actually had the stage.

---

# Chapters 2.5

## Changes
- **Large packs**: lock checks, JEI hides and reveals, crafting, and stage sync are faster. The stage index sent to the client is a smaller namespace-grouped payload, so the client and server need this same version.

---

# Chapters 2.3

## Changes
- **JEI after respawn**: unlocked items and recipes stay visible after death, including when leaving the End. Stage sync now runs once the new player exists, instead of racing the death copy and sending an empty stage set (which re-hid everything and stalled the client).
- **JEI runtime updates**: hides and reveals in the same tick are applied once. Each ingredient type is added or removed in a single JEI call, and unlocking a large stage reveals its recipes in one pass. `/reload` and rejoining log one line per type instead of one line per item.

---

# Chapters 2.2

## Changes
- **Restriction flags**: optional `restrictions` object and per-entry overrides (`hideInJei`, `preventPickup`, `dropFromInventory`, `preventCraft`, `preventTransfer`, `preventTravel`) on datapack / KubeJS stages. Defaults stay fully enforced for legacy JSON.
- **FTB Teams config**: `config/chapters-common.toml` → `syncWithFtbTeams` (default `true`); set `false` for standalone per-player stages while FTB Teams is installed.

---

# Chapters 2.1

## Changes
- **Dimension locks**: datapack `dimensions` / KubeJS `dimension:…` gate travel into named dimensions; players already inside are returned to the Overworld when a stage is lost or definitions reload.

## Requirements
- Minecraft 26.1.2
- NeoForge 26.1.x
- Java 25
- JEI (optional, to hide locked recipes/items client-side)
- KubeJS (optional)
- FTB Library / FTB Teams / FTB Quests (all optional; auto-detected at runtime)
- Mekanism (optional; not available for 26.1 in this release)

---

# Chapters 2.0

Major port to **Minecraft / NeoForge 26.1.2** (Java **25**).

## Changes
- Full API port for NeoForge 26.1 (`Identifier`, networking, attachments, FTB/JEI/KubeJS adaptations).
- Vanilla bucket pickup/place and cauldron interactions are gated when fluids are locked (replaces the removed fill-bucket event path).
- Mekanism chemical compat is compiled out until a 26.1 Mekanism release exists (`enable_mekanism=false`).
- Works around KubeJS embedding a broken Better Advanced Tooltips build.8 by Jar-in-Jaring BAT **2601.1.0-build.9+** so NeoForge selects the fixed jar at runtime.
- Dev runs: Alice (`runClient`) and Bob (`runClientBob`) plus shared root `kubejs/` linking for dual-client testing.

## Requirements
- Minecraft 26.1.2
- NeoForge 26.1.x
- Java 25
- JEI (optional, to hide locked recipes/items client-side)
- KubeJS (optional)
- FTB Library / FTB Teams / FTB Quests (all optional; auto-detected at runtime)
- Mekanism (optional; not available for 26.1 in this release)

---

# Chapters 1.1

FTB Library / FTB Teams / FTB Quests integration.

## Changes
- Chapters now registers itself as FTB Library's active stage provider when `ftblibrary` is installed; FTB Quests' built-in **Stage Reward**, **Stage Task**, and "Stage Required" field all use chapter ids out of the box — no extra setup required.
- When `ftbteams` is also installed, chapter unlocks are **team-scoped** through FTB Teams' `TEAM_STAGES` property: every party member instantly shares unlocks, the inventory auditor and JEI hide/reveal run for all online members, and `/chapters add/remove`, KubeJS `PlayerStages.of(player)`, and FTB Quests Stage Reward all converge on the same team-wide store.
- One-time migration on first login: pre-existing per-player attachment unlocks on a player's personal team are copied into `TEAM_STAGES` (party teams are skipped to avoid leaking personal unlocks).
- New `examples/kubejs/server_scripts/ftbquests_chapter_reward.js` sample showing the FTB Quests **Custom Reward** path for conditional chapter grants.
- New optional dependencies declared in `neoforge.mods.toml` and advertised on Modrinth/CurseForge: `ftb-library`, `ftb-teams`, `ftb-quests`.
- Workaround for an upstream FTB Teams `TEAM_STAGES` aliasing bug: `TeamProperties.TEAM_STAGES` ships with a single shared `HashSet` as its default value, and `TeamStagesHelper.updateStages` mutates that instance in place — meaning a stage write on team A leaks into every other team's first read of the property. Chapters now bypasses `TeamStagesHelper`, copies the current value into a fresh `HashSet` before mutating, and treats the shared default as empty on read, so each FTB team keeps its own isolated stage set.

## Requirements
- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21
- Mekanism (optional, for chemical gating)
- JEI (optional, to hide locked recipes/items client-side)
- FTB Library / FTB Teams / FTB Quests (all optional; auto-detected at runtime)

---

# Chapters 1.0

First release under the new name **Chapters** (formerly Stagecraft).

## Changes
- Full mod rename: `stagecraft` → `chapters` (mod id, Java package, asset namespace, mixins, KubeJS bindings)
- Bumped `mod_version` to `1.0`
- KubeJS API: `ChaptersEvents` (formerly `StagecraftEvents`)
- New `chapters_logo.png`

## Requirements
- Minecraft 1.21.1
- NeoForge 21.1.x
- Java 21
- Mekanism (optional, for chemical gating)
- JEI (optional, to hide locked recipes/items client-side)
