# Chapters 2.10

Client and server need this same version: the lock list is sent in a new way. There is no 2.9: this version has all that 1.9 and 1.10 brought to Minecraft 1.21, except what needs a mod that has no build for Minecraft 26.1.2: Mekanism, Create, EMI and Accessories.

## Stages
- **Stages in order**: `requires` on a stage refuses it until the player or their FTB team has the stages you name. `/chapters add` says which ones are missing. This holds for every way to give a stage: a command, a quest, a script or another mod, to a player, a team or the server.
- **Several stages together**: `withStages` on an entry unlocks it only when the player has all of them, not any one.
- **One potion, one enchanted book**: an entry with `components` or `predicates` locks only the stacks that match.
- **Leave something out**: `!othermod:wrench` next to `@othermod` or a `#tag` keeps that item free.
- **Blocks**: `block:minecraft:anvil`, or `blocks` in a stage file. A player cannot place, break or click a locked block. Flags choose which: `preventPlace`, `preventBreak`, `preventInteract`. The item stays free unless you lock it too.
- **Screens**: `screen:minecraft:anvil`, or `screens` in a stage file. The container screen does not open, whatever opens it. This locks a machine of any mod, for the player. New flag `preventOpen`. `/chapters why screen` completes the ids.
- **Structures**: `structure:minecraft:desert_pyramid`, or `structures` in a stage file, with `#tags`, `@mod` and `!`. Nothing inside is broken, placed, clicked or opened, and with `preventLoot` its chests give nothing. Players can still walk in, unless you set `preventEnter: true`: who does is put back to where they last stood outside, within a second.
- **Stages that the game gives**: `grantedBy` on a stage names advancements, `kills`, `dimensions` or `items`, and any one of them gives it, without a quest mod or a script. With FTB Teams the party gets it. When the stage `requires` another one, it waits for that one and is not lost.
- **Stages for the whole server**: `global: true`. Once somebody gets the stage, every player and team has it, those who join later too. `/chapters add @server <stage>`, `remove @server` and `list @server`.
- **Enchantments**: `enchantment:minecraft:mending`, or `enchantments` in a stage file, with `#tags`, `@mod` and `!`. The enchanting table does not offer it, the anvil does not add it, and a book or an item that carries it is a locked item. JEI and REI hide the books.
- **Everything of a mod**: `mod:@othermod`, or `"mods": ["othermod"]` in a stage file, locks its items, fluids, recipes, blocks, entities, screens, enchantments and the rest in one line. `@othermod` still means its items and fluids.
- **Recipes by mod or type**: `recipe:@othermod` and `recipe_type:minecraft:smelting`, or `recipe_types` in a stage file.
- All of this works in stage files and in KubeJS. The log names the mistakes, and messages, tooltips, `/chapters why` and `/chapters info` explain the result.

## Mobs and loot
- **Entities**: `entity:minecraft:villager` in a script, or `entities` in a stage file, with `#tags`, `@mod` and `!`. Until the stage is there, the player cannot hurt the mob (`preventAttack`, projectiles and pets included) or right click it (`preventInteract`), and it does not spawn while the nearest player lacks the stage (`preventSpawn`): naturally, from a spawner or a trial spawner, or with a patrol or a raid. Mobs that come with new terrain or a structure are free. An item `@mod` line does not cover the mobs of the mod.
- **Loot**: `preventLoot: true` on a stage or an entry takes a locked item out of chests, mob drops, fishing and ores. It is off by default, because the item is lost: packs that do not write it keep the loot they had.
- **Something else instead**: `lootReplacement: "minecraft:coal"` on an entry or a stage gives that item in place of the locked one, in chests, mob drops, fishing, ores and piglin barter.
- **Trades**: villagers and wandering traders no longer offer a player what sells or costs a locked item, and piglins do not give it to them. Everybody else still sees these trades, and so does the player once the stage has come. Flag `preventTrade`, on by default.
- **Loot tables and advancements** can ask for a stage: `{"condition": "chapters:has_stage", "stage": "mypack:iron_age"}`.

## Easier to understand
- **Players read which stage they need**: a refusal says `(needs Iron Age)`, and so do the tooltip of a locked item and Jade. New refusal messages for pickup and fluids.
- **A padlock on locked items**: in slots, the hotbar and recipe viewers that still show them. Option `lockedIcon` turns it off, and a resource pack can replace `assets/chapters/textures/gui/sprites/padlock.png`.
- **Recipe slots show what the player can use**: in JEI and REI, a slot that accepts several items shows the one the player carries, or else turns through the unlocked ones only. Its tooltip counts them (`5 of 12 unlocked`) and lists the locked ones last. Option `recipeSlotsShowUnlocked` turns it off.
- **A locked craft says so**: the result of a crafting grid, a smithing table, a stonecutter or an anvil was empty without a word. The refusal now shows above the hotbar once the grid has rested for half a second.
- **An item thrown out of the inventory says why**, above the hotbar too.
- **`name` and `hidden`** in a stage file or a script set that name, or keep the stage secret. Options `showStageNames` and `lockedTooltip` turn it off.
- **`/chapters why`** explains a lock: its stages, which of them the player has, alone or through the party, and the flags that apply. For the item in the hand, or any item, fluid, recipe, dimension, entity, block or screen. `playersCanAskWhy` opens the first form to players.
- **`/chapters problems`** shows in chat what is wrong with the stages: broken files, wrong ids, locks that another mod breaks. Click to copy.
- **What is open**: `/chapters problems` ends with what the options of the server leave open. See [Limits](https://github.com/GabinFqt/chapters/wiki/Limits#what-is-open-unless-you-close-it).
- **Open machines are a choice, not a problem**: with `lockMachinesByOwner` or `lockMachinesOfOtherMods` off, recipe types that machines may craft are no longer counted as problems or told at login. One line names the option. With both on, the log has one warning for all these types.
- **`/chapters list`** and **`/chapters info <stage>`** show every stage, what it locks and who has it.

## Easier to write
- **Unknown stage**: a quest reward, a script, a command or another mod that gives a stage nobody defined is now reported in the log, once, with the id you probably meant.
- **Stage id without a namespace**: `iron_age` is really `minecraft:iron_age`. The log and `/chapters problems` now say so.
- **JSON schema** for stage files: completion and checks in your editor. See [Stages-datapack](https://github.com/GabinFqt/chapters/wiki/Stages-datapack).
- **`hideInViewers`** is the new name of `hideInJei`, since it covers REI too. The old name still works.
- **`/chapters stage`** builds a stage in the game: `create`, then `add hand`, `add block looking-at`, `add entity looking-at`, `add screen open`, `add dimension here`, or any id, tag or mod. `flag`, `requires`, `granted-by`, `global`, `name`, `show` and `save`. It writes a stage file in a datapack of the world, locks at once without a `/reload`, and never replaces a file you made or edited unless you say `force`. See [Build a stage in the game](https://github.com/GabinFqt/chapters/wiki/Stages-in-game).
- **`/chapters import`** writes the stages of Stagelock, History Stages or ProgressiveStages as stage files, with what gives them and those of the whole server, and a report of what was not translated.
- New wiki page for packs that [come from another stage mod](https://github.com/GabinFqt/chapters/wiki/Coming-from-other-stage-mods), and [one table](https://github.com/GabinFqt/chapters/wiki/Minecraft-versions) of what is different on Minecraft 1.21.

## Roughly Enough Items
- **REI is the second recipe viewer**, next to JEI: locked items, fluids and recipes are hidden, and come back with the stage, without a REI reload. A lock on one potion or one enchanted book hides that stack only. It needs REI 26.1.818 or later. What can still show is in [Limits](https://github.com/GabinFqt/chapters/wiki/Limits).

## Just Enough Items
- **No more freeze at login**: on a pack with 20 000 locked items, they leave JEI over several frames. Before, one frame took 0.2 to 0.5 s.
- **One potion, one enchanted book**: a lock on some stacks of an item now hides these stacks and their recipes in JEI too, like in REI.
- When a new version of JEI changes inside, Chapters hides the same content in a slower way, and says so in chat and in `/chapters problems`.

## Closed ways around a lock
- **Bottles**: glass bottles and water bottles now follow a fluid lock, on sources and cauldrons. If you lock water, players can no longer fill bottles.
- **Arrows**: `preventPickup` now covers arrows and tridents stuck in the ground.
- **Stations**: a smithing table or stonecutter result can no longer be taken after the stage is lost.
- **Campfire and brewing stand**: craft locks now cover them. A campfire follows the player who cooks, a brewing stand the player who placed it. Brewing stands placed before this version are not locked. To keep the old behaviour for an entry, set `preventStationCraft: false` on it.
- **Menus**: a locked item just received can no longer be spent through the recipe book or a villager's trade list, and a locked stack no longer leaves a bundle by right click.
- **Machines of other mods**: most of them now refuse a locked recipe too, for the player who placed them, without an integration for each mod. Tried with Energized Power. Option `lockMachinesOfOtherMods`, on by default, and block tag `chapters:unchecked_machines` for machines to leave alone. Machines placed before this version are not locked. Which ones still craft is in [Limits](https://github.com/GabinFqt/chapters/wiki/Limits).
- **Machines that nobody placed by hand**: with `machinesWithoutOwner = "NEAREST_PLAYER"`, the nearest player becomes their owner. By default they still craft everything.
- **Whose stages count for a machine**: one rule for furnaces, the Crafter, the brewing stand and the machines of other mods. A machine works for whoever placed it, and for the last player who really used it (opened its screen or put something in) with a stage that it lacked. Option `machinesWorkForLastUser`, on by default, turns that second part off. Nobody takes a result out of a furnace that is locked for them. See [Limits](https://github.com/GabinFqt/chapters/wiki/Limits#whose-stages-count-for-a-machine).
- **Machines that act as a player** follow the locks of their owner when the owner is known, and what they place belongs to that owner. New option `fakePlayersFollowOwner`, on by default.
- **Containers**: a locked item inside a shulker box, a bundle or a backpack that a player carries is thrown out too. New option `checkCarriedContainers`, on by default, and item tag `chapters:unchecked_containers` for containers to leave alone.
- **AE2**: the crafting terminals no longer craft a locked item or recipe, and a refused craft costs nothing. The Inscriber refuses a locked recipe for the player who placed it. Inscribers placed before this version are not locked. The autocrafting follows too: no pattern is written for a locked recipe, a network does not plan with one, and a Molecular Assembler waits for the stage.
- **Curios**: a locked item no longer goes into a Curios slot, and one that is there is taken off.
- **Sophisticated Backpacks**: the pickup upgrade leaves a locked item on the ground.
- **Tanks of other mods**: a tank that uses NeoForge's newer fluid helper now follows fluid locks, like the ones that use the older helper.
- **JEI and REI**: the "+" button that fills a crafting grid can no longer spend a locked item just received.

## Changed
- **NeoForge 26.1.2.84** or later is enough. Chapters asked for 26.1.2.94 before.
- **Versions of other mods**: the game now warns at startup when JEI, REI, Jade, KubeJS, an FTB mod, AE2 or Curios has a version that Chapters does not support. It starts all the same, and Chapters leaves that mod alone. The versions are in [Minecraft 1.21 and 26](https://github.com/GabinFqt/chapters/wiki/Minecraft-versions#versions-of-other-mods).
- **Creative**: no lock applies to a player in creative or spectator any more. Before, only the use, wearing and menu locks were off.
- **Leaving a party**: a player who leaves an FTB party keeps their own stages, not a copy of what the others earned. Set the new option `keepPartyStagesOnLeave` to `true` for the old behaviour. Stages earned in a party before this version were not recorded as anybody's own: for those parties, only the stages from before the party count.
- **A visitor in a party**: a stage that a player had before they joined leaves the party with them, unless the party earned it too, another member brought it, or one of its stages requires it. New option `partyKeepsBroughtStages`, off by default. Stages that a party already has stay.
- **Joining a party**: a stage whose `requires` the party lacks is held back until the player leaves.

## Safer
- **Thrown items**: an item that a lock throws out no longer despawns or burns, and only its owner or a member of their FTB team can pick it up. Hoppers and most item magnets leave it. What falls into the void is kept, and returned when the player may hold it.
- **A limit for thrown items**: 128 stacks at most wait on the ground for each player, and 128 more are kept with the world. What another mod refuses to let out is kept too, and no longer lost. A stack that nobody has seen for a day of server time, because its chunk was deleted for one, makes room for another.
- **Open locks at the start**: once the server runs, one warning in the log names the broken stage files and the locks that are off, before anybody joins.
- **Same stage in a file and a script**: only the script counts, and the log and `/chapters problems` now say so.
- **Crafting grids of other mods**: a locked result is refused before the craft when Chapters can read the grid. Otherwise it takes the output back, and the ingredients return to the grid only when all of that output was found.
- **Machines that still craft**: the log, the operators at login and `/chapters problems` tell which recipe types may still make locked recipes. Once a machine that Chapters can stop has asked for a type, the report names that machine instead: another one of the same type can still be open.
- **Damaged save**: when the world cannot read the stages it keeps for the owner of a machine, it gets them again at the next login of that player, also after a restart. Until then their machines are not locked.
- **Players who are away**: when another mod fails on one change at their login, the other changes that wait are still made at the next one.
- **Thrown items and other mods**: when another mod cancels the toss or keeps the item out of the world, a stack that a lock threw out is no longer doubled or lost. What cannot reach the ground is kept for its owner.
- **FTB Teams in a version that Chapters does not support**: the stages of a team stay on it, but nobody can read them. Until it is back in a supported version, locked items stay with the players instead of being thrown out, and the log and `/chapters problems` say so.
- **Broken files**: operators are told in chat at login when a stage file is broken, a lock is not enforced, or Chapters could not connect to FTB Quests, FTB Teams or Curios. New option `strictLoading`, off by default, refuses to start the server instead of loading without a broken file.
- **`/chapters reload`** reports what really happened: a failed reload, each broken file, the number of stages and problems.

## Fixes
- **FTB Quests**: a Stage Barrier stayed closed for a player who had the stage when `syncWithFtbTeams` was off.
- **End portal**: a player whose respawn point is in a locked dimension is no longer stuck in the End.
- **Stations with Lithium**: a furnace or a brewing stand that was refused now starts by itself with the stage of its owner. Lithium had stopped its ticks, and it waited until something in it changed.
- **Locked dimension**: a player sent back to the Overworld spawn no longer lands inside a block.
- **Changing worlds and servers**: nothing of a world or a server, such as its stages and locks, stays in memory for the next one.
- **Other mods**: another mod that changes the same game code no longer crashes the game because of Chapters. Only that lock is lost, and the log names it (`Lock not enforced`).
- **Tanks**: a tank that fails in the middle of a transfer no longer leaves pipes judged against the player who used it.

## Commands
- `/chapters add` and `remove` take the name or the UUID of a player who is away. The change waits for their next login. With FTB Teams it reaches their team at once.

## Performance
- **Login**: a player who comes back no longer downloads the whole lock list. The client keeps a copy, and the server sends it again only when the locks have changed. The same after a `/reload`.
- **JEI on large packs**: when many items are locked, their recipes are found in one pass over all recipes instead of one search per item. The few recipes that a mod keeps out of its JEI category are searched afterwards, in the background.
- **Second login**: JEI starts again at each login, but Chapters now remembers what each recipe makes until you close the game. A recipe that a `/reload` or another server changed is read again.
- **Big unlocks**: items and recipes that come back are spread over client ticks, like hiding. Before, a stage with thousands of items was shown in one frame.
- **FTB Teams**: reading the stages of a team takes the same time whatever their number.
- **Many players**: the server prepares the lock list once after a reload, instead of once for each player.
- **Refused machines**: a machine that asks for a locked recipe on every tick no longer searches all recipes again after a login, a new stage or a few seconds, only when its items or the recipes change.
- **Measured before each merge**: the build, a real server, and JEI and REI with 20 000 locked items are timed, and fail when a time is above twice its limit. Every push times the lock checks alone. The numbers are on the wiki page [Performance](https://github.com/GabinFqt/chapters/wiki/Performance).

## For translators
- New key `chapters.refused.interact_block` for blocks. `chapters.refused.interact` is for entities.
- Messages to players moved to `chapters.refused.*`: `chapters.item.locked` is now `chapters.refused.use`, `commands.chapters.craft.*` are `chapters.refused.craft` and `chapters.refused.recipe`, and `commands.chapters.dimension.*` are `chapters.refused.travel` and `chapters.refused.ejected`.

## For mods
- `LockKind.ENTITY`, `BLOCK`, `SCREEN`, `STRUCTURE` and `ENCHANTMENT`, and new `LockFlag`s: `PREVENT_ATTACK`, `PREVENT_INTERACT`, `PREVENT_SPAWN`, `PREVENT_LOOT`, `PREVENT_PLACE`, `PREVENT_BREAK`, `PREVENT_OPEN`, `PREVENT_TRADE`, `PREVENT_ENTER`.
- **New kinds of content**: a mod can add its own with `LockKind`, and packs lock it like items.
- **Machines**: `MachineGate` tells a mod whether the player who placed a machine may craft a recipe or an output. `coversRecipeTypes` takes its recipe types out of the report of open recipes.
- **Extensions**: with `ChaptersExtensions`, a mod adds player slots, stages, its own teams, or something to do after a change.
- `StageEvent.Adding` is also asked for a stage given to a team, once for each member online, and the new `OfflineStageAddingEvent` for a grant without a player online. Cancel both to refuse a stage whatever gives it.
- `ChaptersAPI.getStage` describes a stage with a type of the API.
- **GitHub Packages** has the jar with its sources and Javadoc: `com.gabinx.chapters:chapters:2.10`. Modrinth Maven stays.
- Lock queries take an `ItemStack`, and see locks on components.
- Some calls are gone. A mod or script that uses them has to change:

| Removed in 2.10 | Use this |
| --- | --- |
| `ChaptersAPI.getDefinition(id)` | `ChaptersAPI.getStage(id)` |
| `itemStagesIndexView().get(itemId)`, `fluidStagesIndexView()` and the other index views | In a mod, `ChaptersAPI.getStagesUnlockingItem(player, stack)` and its twins. In a script, `PlayerStages.of(player).unlockedBy(content)` |
| `syncAll`, `syncStages`, `syncStageIndicesToPlayer`, `broadcastStageIndices` | Nothing to call: every change syncs by itself |

In a script, a message that says why an item is refused is now:

```js
const stages = PlayerStages.of(event.player).unlockedBy(event.item.id)
if (!stages.isEmpty()) event.player.sendOverlayMessage(Text.red(`${event.item.hoverName.string} is locked: get ${stages.join(' or ')} first`))
```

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
