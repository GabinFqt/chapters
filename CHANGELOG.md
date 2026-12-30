# Chapters 3.0

**One version number for every Minecraft.** Chapters 3.0 is for Minecraft 1.21.1 and for Minecraft 26.1.2, with one file for each: `chapters-3.0+mc1.21.1.jar` and `chapters-3.0+mc26.1.2.jar`. Before it, Chapters was 1.x on Minecraft 1.21 and 2.x on Minecraft 26.

- 3.0 does what 1.10 did on Minecraft 1.21.1, and what 2.10 did on Minecraft 26.1.2, except for what follows. Stages, options and worlds stay as they are.
- **Locked items leave at once**: one that comes from `/give`, a quest or another mod is thrown out in the same tick, and no longer within a second. This also covers the "+" button of every recipe viewer, and no longer of JEI, EMI and REI alone.
- **Machines made faster**: a machine of another mod no longer makes a locked recipe while an item such as the Watch of Flowing Time of ProjectE gives it more ticks.
- **Immersive Engineering**: its large machines, ovens and cloche refuse a locked recipe for the player who formed them with the hammer. The recipe waits, and goes on with the stage. Minecraft 1.21.1 only, with Immersive Engineering 12.4.0 or later.
- **Fewer hooks**: seven places where Chapters changed the code of the game, JEI, EMI or REI are gone. Natural spawns, patrols and trial spawners go through the events of NeoForge.
- Client and server need this same version.
- **For mod developers**: the version of the dependency now names the Minecraft, such as `3.0+mc1.21.1`. In `neoforge.mods.toml` it is `3.0` for both. The API of 1.10 and 2.10 still works, with four new calls for machines: `MachineGate.mayMake`, `askingMachine` and `trackStructures`, and `ChaptersExtensions.reportNotEnforced`.

---

# Chapters 1.10

Client and server need this same version: the lock list is sent in a new way.

## Stages
- **Stages in order**: `requires` on a stage refuses it until the player or their FTB team has the stages you name. `/chapters add` says which ones are missing. This holds for every way to give a stage: a command, a quest, a script or another mod, to a player, a team or the server.
- **Several stages together**: `withStages` on an entry unlocks it only when the player has all of them, not any one.
- **One potion, one enchanted book**: an entry with `components` or `predicates` locks only the stacks that match.
- **Leave something out**: `!create:wrench` next to `@create` or a `#tag` keeps that item free.
- **Blocks**: `block:minecraft:anvil`, or `blocks` in a stage file. A player cannot place, break or click a locked block. Flags choose which: `preventPlace`, `preventBreak`, `preventInteract`. The item stays free unless you lock it too.
- **Screens**: `screen:mekanism:enrichment_chamber`, or `screens` in a stage file. The container screen does not open, whatever opens it. This locks a machine of any mod, for the player. New flag `preventOpen`. `/chapters why screen` completes the ids.
- **Structures**: `structure:minecraft:desert_pyramid`, or `structures` in a stage file, with `#tags`, `@mod` and `!`. Nothing inside is broken, placed, clicked or opened, and with `preventLoot` its chests give nothing. Players can still walk in, unless you set `preventEnter: true`: who does is put back to where they last stood outside, within a second.
- **Stages that the game gives**: `grantedBy` on a stage names advancements, `kills`, `dimensions` or `items`, and any one of them gives it, without a quest mod or a script. With FTB Teams the party gets it. When the stage `requires` another one, it waits for that one and is not lost.
- **Stages for the whole server**: `global: true`. Once somebody gets the stage, every player and team has it, those who join later too. `/chapters add @server <stage>`, `remove @server` and `list @server`.
- **Enchantments**: `enchantment:minecraft:mending`, or `enchantments` in a stage file, with `#tags`, `@mod` and `!`. The enchanting table does not offer it, the anvil does not add it, and a book or an item that carries it is a locked item. JEI, EMI and REI hide the books.
- **Everything of a mod**: `mod:@create`, or `"mods": ["create"]` in a stage file, locks its items, fluids, recipes, blocks, entities, screens, enchantments and the rest in one line. `@create` still means its items, fluids and chemicals.
- **Recipes by mod or type**: `recipe:@create` and `recipe_type:create:crushing`, or `recipe_types` in a stage file.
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
- **Recipe slots show what the player can use**: in JEI, EMI and REI, a slot that accepts several items shows the one the player carries, or else turns through the unlocked ones only. Its tooltip counts them (`5 of 12 unlocked`) and lists the locked ones last. Option `recipeSlotsShowUnlocked` turns it off. In JEI before 19.76, the locked ones have their padlock in the list but are not dark.
- **A locked craft says so**: the result of a crafting grid, a smithing table, a stonecutter or an anvil was empty without a word. The refusal now shows above the hotbar once the grid has rested for half a second.
- **An item thrown out of the inventory says why**, above the hotbar too.
- **`name` and `hidden`** in a stage file or a script set that name, or keep the stage secret. Options `showStageNames` and `lockedTooltip` turn it off.
- **`/chapters why`** explains a lock: its stages, which of them the player has, alone or through the party, and the flags that apply. For the item in the hand, or any item, fluid, chemical, recipe or dimension. `playersCanAskWhy` opens the first form to players.
- **`/chapters problems`** shows in chat what is wrong with the stages: broken files, wrong ids, locks that another mod breaks. Click to copy.
- **What is open**: `/chapters problems` ends with what the options of the server leave open. See [Limits](https://gabinfqt.github.io/chapters/Limits#what-is-open-unless-you-close-it).
- **Open machines are a choice, not a problem**: with `lockMachinesByOwner` or `lockMachinesOfOtherMods` off, recipe types that machines may craft are no longer counted as problems or told at login. One line names the option. With both on, the log has one warning for all these types.
- **`/chapters list`** and **`/chapters info <stage>`** show every stage, what it locks and who has it.

## Easier to write
- **Unknown stage**: a quest reward, a script, a command or another mod that gives a stage nobody defined is now reported in the log, once, with the id you probably meant.
- **Stage id without a namespace**: `iron_age` is really `minecraft:iron_age`. The log and `/chapters problems` now say so.
- **JSON schema** for stage files: completion and checks in your editor. See [Stages-datapack](https://gabinfqt.github.io/chapters/Stages-datapack).
- **`hideInViewers`** is the new name of `hideInJei`, since it covers EMI and REI too. The old name still works.
- **`/chapters stage`** builds a stage in the game: `create`, then `add hand`, `add block looking-at`, `add entity looking-at`, `add screen open`, `add dimension here`, or any id, tag or mod. `flag`, `requires`, `granted-by`, `global`, `name`, `show` and `save`. It writes a stage file in a datapack of the world, locks at once without a `/reload`, and never replaces a file you made or edited unless you say `force`. See [Build a stage in the game](https://gabinfqt.github.io/chapters/Stages-in-game).
- **`/chapters import`** writes the stages of Stagelock, History Stages or ProgressiveStages as stage files, with what gives them and those of the whole server, and a report of what was not translated.
- New wiki page for packs that [come from another stage mod](https://gabinfqt.github.io/chapters/Coming-from-other-stage-mods), and [one table](https://gabinfqt.github.io/chapters/Minecraft-versions) of what is different on Minecraft 26.

## Roughly Enough Items
- **REI is the third recipe viewer**, next to JEI and EMI: locked items, fluids and recipes are hidden, and come back with the stage, without a REI reload. A lock on one potion or one enchanted book hides that stack only. It needs REI 16.0.754 or later. What can still show is in [Limits](https://gabinfqt.github.io/chapters/Limits).

## Just Enough Items
- **No more freeze at login**: on a pack with 20 000 locked items, they leave JEI over several frames. Before, one frame took 0.2 to 0.5 s.
- **One potion, one enchanted book**: a lock on some stacks of an item now hides these stacks and their recipes in JEI too, like in REI.
- When a new version of JEI or EMI changes inside, Chapters hides the same content in a slower way, and says so in chat and in `/chapters problems`.

## Closed ways around a lock
- **Mekanism machines**: they refuse a locked recipe, or one that makes a locked item, fluid or chemical, for the player who placed them. Factories, the Thermal Evaporation Plant, the Robit and the Formulaic Assemblicator too. Machines from before this version follow their Mekanism owner, so they are locked as well.
- **Create machines**: the same for mixing, compacting, pressing, crushing, milling, cutting, deploying, filling, emptying, the fan, mechanical crafting and sequenced assembly, and for casings and sandpaper by hand. Create machines placed before this version are not locked. See [Limits](https://gabinfqt.github.io/chapters/Limits) for what stays open.
- **Machines of other mods**: most of them now refuse a locked recipe too, for the player who placed them, without an integration for each mod. Tried with Farmer's Delight and Energized Power. Option `lockMachinesOfOtherMods`, on by default, and block tag `chapters:unchecked_machines` for machines to leave alone. Machines placed before this version are not locked. Which ones still craft is in [Limits](https://gabinfqt.github.io/chapters/Limits).
- **Machines that nobody placed by hand**: with `machinesWithoutOwner = "NEAREST_PLAYER"`, the nearest player becomes their owner. By default they still craft everything.
- To keep the old behaviour for an entry, set `preventStationCraft: false` on it.
- **Whose stages count for a machine**: one rule for furnaces, the Crafter, the brewing stand, Mekanism, Create and the machines of other mods. A machine works for whoever placed it, and for the last player who really used it (opened its screen or put something in) with a stage that it lacked. Option `machinesWorkForLastUser`, on by default, turns that second part off. Nobody takes a result out of a furnace or a Mekanism machine that is locked for them. See [Limits](https://gabinfqt.github.io/chapters/Limits#whose-stages-count-for-a-machine).
- **Machines that act as a player**, such as a Deployer, follow the locks of their owner when the owner is known, and what they place belongs to that owner. New option `fakePlayersFollowOwner`, on by default.
- **AE2**: the crafting terminals no longer craft a locked item or recipe, and a refused craft costs nothing. The Inscriber refuses a locked recipe for the player who placed it. Inscribers placed before this version are not locked. The autocrafting follows too: no pattern is written for a locked recipe, a network does not plan with one, and a Molecular Assembler waits for the stage.
- **Containers**: a locked item inside a shulker box, a bundle or a backpack that a player carries is thrown out too. New option `checkCarriedContainers`, on by default, and item tag `chapters:unchecked_containers` for containers to leave alone.
- **Curios and Accessories**: a locked item no longer goes into one of their slots, and one that is there is taken off.
- **Sophisticated Backpacks**: the pickup upgrade leaves a locked item on the ground.
- **REI**: the "+" button cannot spend a locked item just received.
- **Campfire and brewing stand**: craft locks now cover them. A campfire follows the player who cooks, a brewing stand the player who placed it. Brewing stands placed before this version are not locked.

## Changed
- **NeoForge 21.1.166** or later is enough. Chapters asked for 21.1.264 before.
- **Versions of other mods**: the game now warns at startup when JEI, EMI, REI, Jade, KubeJS, an FTB mod, Mekanism, Create, AE2, Curios or Accessories has a version that Chapters does not support. It starts all the same, and Chapters leaves that mod alone. The versions are in [Limits](https://gabinfqt.github.io/chapters/Limits#versions-of-other-mods).
- **Creative**: no lock applies to a player in creative or spectator any more. Before, only the use, wearing and menu locks were off.
- **Leaving a party**: `keepPartyStagesOnLeave` is now off by default. A player who leaves an FTB party keeps their own stages, not a copy of what the others earned. A config file that already has the option keeps its value.

- **A visitor in a party**: a stage that a player had before they joined leaves the party with them, unless the party earned it too, another member brought it, or one of its stages requires it. New option `partyKeepsBroughtStages`, off by default. Stages that a party already has stay.
- **Joining a party**: a stage whose `requires` the party lacks is held back until the player leaves.

## Safer
- **Thrown items**: hoppers and most item magnets leave what a lock threw out. What falls into the void is kept, and returned when the player may hold it.
- **A limit for thrown items**: 128 stacks at most wait on the ground for each player, and 128 more are kept with the world. What another mod refuses to let out is kept too, and no longer lost. A stack that nobody has seen for a day of server time, because its chunk was deleted for one, makes room for another.
- **Crafting grids of other mods**: a locked result is refused before the craft when Chapters can read the grid. Otherwise it takes the output back, and the ingredients return to the grid only when all of that output was found.
- **Open locks at the start**: once the server runs, one warning in the log names the broken stage files and the locks that are off, before anybody joins.
- **Same stage in a file and a script**: only the script counts, and the log and `/chapters problems` now say so.
- **Machines that still craft**: the log, the operators at login and `/chapters problems` tell which recipe types may still make locked recipes. Once a machine that Chapters can stop has asked for a type, the report names that machine instead: another one of the same type can still be open.
- **Damaged save**: when the world cannot read the stages it keeps for the owner of a machine, it gets them again at the next login of that player, also after a restart. Until then their machines are not locked.
- **Players who are away**: when another mod fails on one change at their login, the other changes that wait are still made at the next one.
- **FTB mods and Curios**: operators are told in chat when Chapters could not connect to one of them.
- **Thrown items and other mods**: when another mod cancels the toss or keeps the item out of the world, a stack that a lock threw out is no longer doubled or lost. What cannot reach the ground is kept for its owner.
- **FTB Teams in a version that Chapters does not support**: the stages of a team stay on it, but nobody can read them. Until it is back in a supported version, locked items stay with the players instead of being thrown out, and the log and `/chapters problems` say so.

## Fixes
- **FTB Quests**: a Stage Barrier stayed closed for a player who had the stage when `syncWithFtbTeams` was off.
- **End portal**: a player whose respawn point is in a locked dimension is no longer stuck in the End.
- **Stations with Lithium**: a furnace or a brewing stand that was refused now starts by itself with the stage of its owner. Lithium had stopped its ticks, and it waited until something in it changed.

## Commands
- `/chapters add` and `remove` take the name or the UUID of a player who is away. The change waits for their next login. With FTB Teams it reaches their team at once.

## For translators
- New key `chapters.refused.interact_block` for blocks. `chapters.refused.interact` is for entities.
- Messages to players moved to `chapters.refused.*`: `chapters.item.locked` is now `chapters.refused.use`, `commands.chapters.craft.*` are `chapters.refused.craft` and `chapters.refused.recipe`, and `commands.chapters.dimension.*` are `chapters.refused.travel` and `chapters.refused.ejected`.

## Performance
- **JEI on large packs**: when many items are locked, their recipes are found in one pass over all recipes instead of one search per item. The few recipes that a mod keeps out of its JEI category are searched afterwards, in the background.
- **Second login**: JEI starts again at each login, but Chapters now remembers what each recipe makes until you close the game. A recipe that a `/reload` or another server changed is read again.
- **Big unlocks**: items and recipes that come back are spread over client ticks, like hiding. Before, a stage with thousands of items was shown in one frame.
- **Refused machines**: a machine that asks for a locked recipe on every tick no longer searches all recipes again after a login, a new stage or a few seconds, only when its items or the recipes change.
- **Measured before each release**: three new client runs time JEI, EMI and REI with 20 000 locked items, and a server benchmark times a real server. They also run every night and before each merge into `main`, and fail when a time is above twice its limit. Every push times the lock checks alone. The numbers are on the wiki page [Performance](https://gabinfqt.github.io/chapters/Performance).

## For mods
- `LockKind.ENTITY`, `BLOCK`, `SCREEN`, `STRUCTURE` and `ENCHANTMENT`, and new `LockFlag`s: `PREVENT_ATTACK`, `PREVENT_INTERACT`, `PREVENT_SPAWN`, `PREVENT_LOOT`, `PREVENT_PLACE`, `PREVENT_BREAK`, `PREVENT_OPEN`, `PREVENT_TRADE`, `PREVENT_ENTER`.
- **New kinds of content**: a mod can add its own with `LockKind`, and packs lock it like items.
- **Machines**: `MachineGate` tells a mod whether the player who placed a machine may craft a recipe or an output. `coversRecipeTypes` takes its recipe types out of the report of open recipes.
- **Extensions**: with `ChaptersExtensions`, a mod adds player slots, stages, its own teams, or something to do after a change.
- `ChaptersAPI.getStage` describes a stage with a type of the API.
- `StageEvent.Adding` is also asked for a stage given to a team, once for each member online, and the new `OfflineStageAddingEvent` for a grant without a player online. Cancel both to refuse a stage whatever gives it.
- **GitHub Packages** has the jar with its sources and Javadoc: `com.gabinx.chapters:chapters:1.10`. Modrinth Maven stays.
- Lock queries take an `ItemStack`, and see locks on components.
- Some calls are gone. A mod or script that uses them has to change:

| Removed in 1.10 | Use this |
| --- | --- |
| `ChaptersAPI.getDefinition(id)` | `ChaptersAPI.getStage(id)` |
| `itemStagesIndexView().get(itemId)`, `fluidStagesIndexView()` and the other index views | In a mod, `ChaptersAPI.getStagesUnlockingItem(player, stack)` and its twins. In a script, `PlayerStages.of(player).unlockedBy(content)` |
| `syncAll`, `syncStages`, `syncStageIndicesToPlayer`, `broadcastStageIndices` | Nothing to call: every change syncs by itself |

In a script, a message that says why an item is refused is now:

```js
const stages = PlayerStages.of(event.player).unlockedBy(event.item.id)
if (!stages.isEmpty()) event.player.displayClientMessage(Text.red(`${event.item.hoverName.string} is locked: get ${stages.join(' or ')} first`), true)
```

## Under the hood
- Everything the mod remembers about a server is in one object, dropped when the server stops. The client does the same for its connection.

---

# Chapters 1.9

Client and server need this same version: the lock list is sent in a new way.

## Mekanism
- Locked chemicals can no longer enter a machine from an item, convert in its slot, or move with the Gauge Dropper.
- Mekanism fluid tanks and the Gauge Dropper respect fluid locks.
- Fixed a chemical loss or double extraction with add-ons.

## Closed ways around a lock
- **Bottles**: glass bottles and water bottles now follow a fluid lock, on sources and cauldrons. If you lock water, players can no longer fill bottles.
- **Arrows**: `preventPickup` now covers arrows and tridents stuck in the ground.
- **Stations**: a smithing table or stonecutter result can no longer be taken after the stage is lost.
- **Menus**: a locked item just received can no longer be spent through the recipe book or a villager's trade list, and a locked stack no longer leaves a bundle by right click.
- **JEI and EMI**: the "+" button that fills a crafting grid can no longer spend a locked item just received.

## Performance
- **Login**: a player who comes back no longer downloads the whole lock list. The client keeps a copy, and the server sends it again only when the locks have changed.
- **`/reload`**: the lock list is sent only when a lock has changed.
- **FTB Teams**: reading the stages of a team takes the same time whatever their number.
- **Many players**: the server prepares the lock list once after a reload, instead of once for each player.
- **Measured at every build**: the wiki has a new page, [Performance](https://gabinfqt.github.io/chapters/Performance), with the numbers for 20 000 locked items. The build fails when one of them gets out of hand.

## Safer
- **Thrown items**: an item that a lock throws out no longer despawns or burns, and only its owner or a member of their FTB team can pick it up.
- **Crafting grids of other mods**: when Chapters takes a locked output back, the ingredients return to the grid.
- **Broken files**: operators are told in chat at login when a stage file is broken or a lock is not enforced. New option `strictLoading`, off by default, refuses to start the server instead.
- **`/chapters reload`** reports what really happened: a failed reload, each broken file, the number of stages and problems.
- **Leaving a party**: new option `keepPartyStagesOnLeave`, on by default. When off, a player who leaves an FTB party keeps only their own stages.

## Fixes
- **Locked dimension**: a player sent back to the Overworld spawn no longer lands inside a block.
- **EMI**: if a later EMI version drops something Chapters needs, Chapters now sees it when the game starts, says so once in the log, and reloads EMI at each stage change. Before, that way back failed too.
- **Changing worlds**: nothing of a single-player world, such as its stages, stays in memory for the next one.
- **Other mods**: another mod that changes the same game code no longer crashes the game because of Chapters. Only that lock is lost, and the log names it (`Lock not enforced`).
- **Tanks**: a tank that fails in the middle of a transfer no longer leaves pipes judged against the player who used it.
- **For mods**: `StageDefinition`, the internal type that `ChaptersAPI.getDefinition` returns, is in another package. A mod that calls this method must be compiled again.
- **Lock list copy**: a client whose game folder is on a read-only disk uses its copy of the lock list instead of downloading it at every login, and a failed save no longer leaves a file behind.
- **Changing servers**: the client forgets stages and locks when it leaves a server.

---

# Chapters 1.8

Client and server need this same version: the lock list sent to the client has a new part.

## New locks
- **Use and wearing**: a locked item can no longer be used, placed, worn, kept in the offhand, or used to hit or break. Before, it only fell out of the inventory up to a second later. New flag `preventUse`, on by default. If a stage lets players hold an item (`dropFromInventory: false`) and they should also use it, add `preventUse: false`.
- **Menus**: a locked stack can no longer be taken out of a chest or a machine, and the stack on the cursor is checked like the inventory.
- **Smithing table, stonecutter, furnaces, Crafter**: craft locks now cover them. A furnace or a Crafter follows the stages of the player who placed it, or of that player's FTB team, also while they are offline. Blocks placed before this version are not locked. New flag `preventStationCraft`, new option `lockMachinesByOwner`, both on by default.
- Creative players and spectators skip the use, wearing, and menu locks. Machines that act as a player skip every lock.

## Recipe viewers
- **EMI** (1.1.13 or later): locked items, fluids, buckets, chemicals, and recipes are hidden, following `hideInJei`. A stage change shows at once, without an EMI reload. JEI and EMI can be installed together.
- **JEI** hides every recipe that outputs locked content, machine recipes and by-products included. Before, only recipes with one fixed result were hidden.
- **JEI**: unlocking no longer reveals recipes that KubeJS or another mod had hidden.
- **JEI**: recipe hiding is spread over several ticks instead of one freeze on large packs.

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
- **Ghost bucket**: a refused bucket no longer looks filled or emptied on the client.
- **Lost items**: a locked stack is no longer deleted when another mod forbids throwing items. It lands on the ground, or stays in its slot.
- **Crafting**: a result that became locked while the grid was open can no longer be taken, and its ingredients stay. An equal item the player already owned is no longer removed.
- **FTB Teams**: joining or leaving a party no longer drops items the player had unlocked, and Stage Rewards set as team rewards now work.
- Items with `preventPickup: false` no longer drop and come back forever.
- The lock list is no longer sent again at each respawn, and a `/reload` with script stages sends it once instead of twice.
- The jar is lighter: the logo inside it went from 252 KB to 64 KB.

---

