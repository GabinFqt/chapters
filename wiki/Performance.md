# Performance

What Chapters costs on a large pack, and how it is measured. These numbers are for Minecraft **1.21**.

The test pack has 40 000 items. 20 000 of them are locked, with 2 000 fluids and 2 000 recipes, by 200 stages. The player owns half of the stages.

| What | When it runs | Measured | Limit* |
| --- | --- | --- | --- |
| One lock check | Each pickup, craft, click, or use | 0.00003 ms (30 ns) | 0.000075 ms (75 ns) |
| The same for an item that needs five stages together (`withStages`) | Same | 0.0002 to 0.0004 ms | 0.00095 ms |
| The same for a potion with ten locks on its `components`, none of which matches | Same | 0.0003 ms (270 ns) | 0.00075 ms |
| The same for a locked block | Each click or hit on a block, each block a player places or breaks | 0.00013 ms (130 ns) | 0.00023 ms |
| The same for a block in no stage | Same | 0.00004 ms (37 ns) | 0.00009 ms |
| Memory taken by one lock check | Same | 0 bytes | 100 bytes |
| One check of an entity, with 2 000 locked types | Each hit, right click, or place where a mob would spawn | 0.00003 ms (33 ns) | 0.000075 ms |
| One loot roll of 27 stacks, half of them removed by `preventLoot` | A chest is opened for the first time, a mob dies | 0.0025 ms | 0.005 ms |
| Reading the stages of an FTB team that owns 10 000 | Before a check on content that some stage lists | 0.00003 ms (34 ns) | 0.000085 ms |
| One lit furnace, output in no stage | Every tick | 0.00002 ms (20 ns) | 0.00016 ms |
| One lit furnace, output locked by a stage its owner has | Every tick | 0.00003 ms (33 ns) | 0.00016 ms |
| Inventory check, all 42 slots | Once per second for each player | 0.0012 ms | 0.0035 ms |
| Rebuild of all the locks | Server start, `/reload`, new script stages | 11 ms | 28 ms |
| Preparing the lock list for clients | Once after each rebuild, on a server | 13 ms | 33 ms |
| Size of the lock list | See below | 317 KiB | 320 KiB |
| Reading the lock list | On the client, when it arrives | 7 ms | 17 ms |
| Size of one changed lock | A `/reload` that locks one more item | 80 bytes | 100 bytes |
| Finding what changed | On the server, once after such a reload, outside of the tick | 3.3 ms | 8.5 ms |
| Making the new list from it | On the client, when it arrives, outside of the frames | 15 ms | 37 ms |
| Reading the client's own copy | On the client, at login | 7 ms | 18 ms |
| Finding what JEI, EMI and REI must hide | On the client, at each stage change | 1.4 ms | 3.7 ms |
| Chapters' part of hiding the recipes of 20 000 items in JEI | On the client, at login, spread over ticks | 12 to 24 ms | 60 ms |
| Chapters' part of showing them again | On the client, when all of them are unlocked, spread over ticks | 7 to 10 ms | 25 ms |
| Same, one item unlocked and locked again | On the client, at a stage change | 0.001 ms | 0.02 ms |

\* On the machine of the measures. The limits of the times grow on a slower one. A size above its limit fails the build, and a time above **twice** its limit: see [How it is measured](#how-it-is-measured).

A server tick lasts 50 ms. A lock check, a team read and a furnace tick are a few lookups in tables, so they do not get slower with more locks or more stages.

On every tick, Chapters runs that check for each furnace, blast furnace and smoker that looks up its recipe: the **lit** ones, and those that have fuel and an input but do not start, such as one that a lock refuses. It does nothing for the others. 1 000 lit furnaces take about 0.1 ms per tick, plus what reading the owner from the block costs. A brewing stand that has something to brew does the same check for its three bottles. When no stage locks a craft, both stop at once. Apart from that, a tick only looks at two empty variables and, for one player tick in 20, does the inventory check. That check also compares one reference for each shulker box or bundle in the inventory, and opens only one that has changed.

What a pack can add in 1.10 costs this:

- `withStages`: the check of that item looks at the stages of the entry, one lookup each. Other items cost the same as before.
- `components` and `predicates`: the check of that item compares the stack with each such entry of the item, only while the player lacks the stage. Items without such an entry cost nothing more. The comparison is the game's own item predicate: about 25 ns for each entry on a potion. Other components can take more or less.
- `!`, `recipe:@mod` and `recipe_type:`: nothing in a check. They are resolved in the rebuild. `recipe:@mod` and `recipe_type:` read every recipe once for each mod or type named.
- `requires`: only read when a stage is given or when another mod changes an FTB team.
- Entities: nothing on a tick. `preventSpawn` is one lookup when a mob would appear. It looks for the nearest player, once, and only for a type that a stage locks, in a place where the game would let it spawn. A mob of a natural spawn or a trial spawner is refused before it is made. `preventAttack` runs each time something is about to be hurt, and stops at once when no living thing caused it. The owner of a pet is only looked for when the target is locked.
- `preventLoot`: one lookup for each stack when loot is rolled. In a pack that never writes it, one variable is read. `lootReplacement` adds a new stack for each one taken out: a roll of four stacks with two replaced took 0.001 ms instead of 0.0003 ms.
- `preventTrade`: up to three lookups for each trade when a trading screen opens and when a payment in it changes, about 0.0001 ms for each trade. Piglins cost what `preventLoot` does, once for each barter.
- `mod:@create`: nothing in a check. The rebuild reads the list of each kind once more.
- `structure:`: nothing on a tick. When a player clicks, breaks or places a block, Chapters asks the game which structures are in that chunk, and keeps the answer for a second while the clicks stay in that chunk. When no stage locks a structure, it only looks at an empty table.
- `grantedBy`: nothing on a tick. The game says when an advancement is done, a mob dies, a dimension changes or a slot of the inventory changes, and one lookup answers whether a stage wants it: about 0.0001 ms. When no stage uses the list, an empty table is read. A login and a `/reload` look once at the advancements named, the dimension and the inventory.
- `global`: one more lookup in a check, only while the server has such a stage. Giving one costs 0.015 to 0.045 ms for each player online.
- The inventory check of one player also runs at the end of a tick in which a locked item came into a slot. For every other item that comes in, one lookup.
- `enchantment:`: an item without an enchantment costs nothing more. One with three enchantments took 0.00007 to 0.0002 ms for a check, against 0.00004 ms for a plain one. The inventory check, once a second, only reads the enchantments of stacks that somebody has changed: with a full inventory it takes 0.004 ms instead of 0.003 ms, once Java has optimized the code. The first checks after a start take about 0.025 ms either way. The enchanting table filters its list when it draws, 0.002 to 0.003 ms, and the anvil looks at its result when that changes. Nothing on a tick.
- `preventSpawn` for patrols and raids: the same lookup, for each mob about to join.
- `preventEnter`: once a second for each player, that same question for where they stand: 0.00003 to 0.0003 ms, with one piece to compare. The game keeps the structures around a loaded chunk in memory, and no block is read. When no stage uses the flag, one variable is read.
- A machine of **another mod**: two fields are written around each of its ticks, and only while something locks a craft. Otherwise one variable is read. The machines of the game, of Create and of Mekanism do not pay it. When a machine finds a recipe in its tick, that recipe gets the check of a furnace. A search that finds nothing costs nothing more, and neither do machines that ask for no recipe.
- A **refused machine** that asks for its recipe on every tick, such as a furnace or a machine of another mod: Chapters looks through the recipes of that type for another one that fits, and keeps the answer. It looks again only when the items in the machine change, or the recipes. Machines with the same items share the answer. A login, or a stage that somebody gets, makes no machine look again: only the locks are asked again, on each tick.
- **Waking a refused machine**: Lithium stops the ticks of a furnace that has nothing to do, so Chapters remembers which machines it refused, for each player, as long as they are loaded. Nothing on a tick for it. After a stage change it compares the stages of those players once, 0.002 ms for one player, and marks only the machines of whoever changed: 0.03 to 0.13 ms for 200 of them.
- `chapters:has_stage`: one lookup in the player's stages, when the loot table asks.
- A kind of content or a machine that another mod adds: the same lookup as an item or a furnace, each time that mod asks.
- `block:`: one or two checks when a player clicks, hits, places or breaks a block, on the server and on their client. Each is one table lookup, or two when the block shares the item of another one, such as a wall torch. Blocks that change without a player cost nothing.
- `screen:`: one check when a screen opens. Nothing while it is open. When no stage locks a screen, it only looks at an empty table.
- A machine of **Mekanism**: the check of a furnace for each output, when it takes up a recipe and once a second while it works on it. The ticks between compare one number. A machine without a recipe, or one that waits for energy or for room, checks nothing. A Formulaic Assemblicator checks at each craft. While a lock holds a finished one back it remembers the refusal, and checks again when its recipe, the locks or somebody's stages change.
- A machine of **Create**: the same check, each time it has found a recipe for an item or a basin. Spouts and Item Drains search a second time, because Create does not tell which recipe it found: twice for each filled item, once for each emptied one. A machine that has nothing to do checks nothing.
- The **Inscriber** of AE2: the same check, 0.0002 ms, when its content changes and it has found a recipe. Nothing on its ticks. One that was refused looks again when somebody's stages change.
- The **autocrafting** of AE2: the same check for each pattern of a provider when its network reads them, and for a Molecular Assembler when ingredients arrive. Nothing while it crafts. A tick compares two values. When somebody's stages have changed, only the providers with a locked recipe are asked again, and only those with another answer are read again by their network.
- Some of these machines only know the recipe and not its id. Chapters then reads all recipes once after each load, at the first question, to build a table.

The worst case of a refused machine is measured too: 200 of them with 20 different ingredients, on a type with 2 000 recipes. All of them ask in the same tick. Typical numbers of six runs, and of one before this was kept between the ticks, on an Apple M1 Max that was busy with other work:

| The tick | Before | Now |
| --- | --- | --- |
| The first one | 18.2 ms | 5.2 ms |
| After a login | 5.7 ms | 0.24 ms |
| Five seconds later, with nothing changed | 5.3 ms | 0.14 ms |
| After the owner gets and loses a stage | 4.1 ms | 0.28 ms |
| After a hopper brings one more item to each machine | 5.2 ms | 2.0 ms |
| Any other tick | 0.14 ms | 0.29 ms |

When no stage locks an item, a fluid, a recipe or a chemical, all of these stop after a few field reads.

The rebuild and the lines about the lock list grow with the number of locks. They run when the table says, never on a tick.

## What goes over the network

- **Login**: the player's stages, and 32 bytes that identify the lock list. A client that already has this list reads its own copy. Any other client asks for it and gets it once.
- **`/reload`**: nothing when the locks are the same as before. When they changed, only what is different: 80 bytes for one item more, where the whole list of the pack above is 317 KiB. 32 of them identify the new list: a client that does not get to the same list asks for all of it, once. When nearly everything changed, the whole list is smaller and goes instead.
- **A stage change**: the id of that stage only, with FTB Teams to each member online. When several stages change at once, as when a player joins a party, all the stages of that player.
- **Single player**: nothing is sent, and no copy is written.

The client keeps its last 8 lists in `chapters/lock-index-cache` in the game folder. You can delete this folder at any time. A copy that is damaged or out of date is not used, and the client asks the server again. The copy only serves what the client shows: the server checks every action with its own locks.

## Recipe viewers on a large pack

**Items and recipes** leave JEI and come back in slices of 8 ms per client tick, so the game does not freeze. A tick lasts 50 ms: 100 ms of work takes about 0.6 s to show. Items go first, 256 or more in one call: Chapters times each call and makes the next one as long as the time that is left.

**Recipes**: how they are found depends on how many locks changed:

- **A few**, as in a normal stage change: Chapters asks JEI for the recipes of each item.
- **Many**, as at login: Chapters reads the outputs of every recipe once. The time follows the number of recipes, not items × lookups. Crafting, smelting and stonecutting recipes tell their result at once. For any other recipe, JEI has to build its page, which is the slow part.

After such a login, Chapters looks for the recipes that a mod keeps out of the list of its category. Only a mod that adds a *recipe manager plugin* to JEI can do that, so Chapters asks those plugins about each locked item, and does nothing when there are none. Nobody waits for that: it takes 4 ms per tick, only when the rest is done. Chapters remembers the items for which they had nothing more to say, and skips them until the recipes of the server change or you close the game.

Only the difference is applied. A `/chapters` command or a script that changes ten locks costs ten lookups. `/reload` is different: JEI itself starts again and forgets what was hidden.

At the **next login**, JEI has forgotten everything too, so the recipes must be hidden again. Chapters remembers what each recipe makes until you close the game, and builds no page twice for a recipe that has not changed. It checks that by comparing what the server sends for the recipe: about 0.002 ms for each. Recipes without an id, such as brewing and anvil recipes, are read again. Nothing is written to disk, because a page also depends on the versions and options of your mods.

**EMI** needs no search: Chapters filters its lists when EMI reads them, with one table lookup per output.

**REI** asks Chapters about a recipe when the player opens a page: one table lookup per output, and nothing to do at a stage change. Locked items leave REI's list in one call, and unlocked ones come back in one call, with the visible items that belong after them, so that the order stays.

### Measured in the game

Three client runs do this every night and before each merge into `main`, one with each recipe viewer. Their pack locks every item and fluid of the game and of the mods in the run: 20 000 items of a test mod and all the vanilla ones. It has 20 000 recipes that make them, half crafting and half smithing, and 2 000 locked recipe ids. The run fails when a time is above twice its limit, and again in a second run.

Each cell has the slowest of three runs, then the limit. *Work* is the time taken from the render thread, *longest* is the most of it in one frame, *in all* is until everything shows.

| Row of the report | What happens | JEI, work | JEI, longest | JEI, in all |
| --- | --- | --- | --- | --- |
| `first-login` | A new world | 512 ms (1 300) | 43 ms (110) | 1.7 s (4.3) |
| `first-login-checks` | The recipes that are in no category, after `first-login` | 122 ms (300) | 18 ms (45) | 1.5 s (3.8) |
| `second-login` | The same world again | 206 ms (520) | 27 ms (67) | 0.5 s (1.2) |
| `second-login-checks` | The same after `second-login` | 32 ms (80) | 5 ms (45) | 0.35 s (0.88) |
| `one-unlock` | A stage with one item | 5 ms (20) | 5 ms (20) | 5 ms (20) |
| `one-relock` | The same stage taken back | 10 ms (62) | 10 ms (62) | 10 ms (62) |
| `all-unlock` | A stage with everything | 165 ms (410) | 16 ms (40) | 0.8 s (1.9) |
| `all-relock` | The same stage taken back | 179 ms (450) | 19 ms (48) | 0.8 s (2.0) |

EMI and REI do it all in one call, so they have one limit for every row: 40 ms for EMI, whose slowest row took 16 ms, and 120 ms for REI, whose slowest took 48 ms.

A frame is longer than 8 ms when JEI needs that long to answer one question, mostly at the first login, before Java has optimized the code. Before items left in slices, all of them went in one frame: 190 ms on this machine, 0.3 to 0.5 s on the machines of GitHub.

These are the times of an Apple M1 Max on December 28, 2026, with 21 347 locked items, 21 299 recipes and 2 001 locked recipe ids, while other builds ran on it.

To read the last times, open a run of the **Full** workflow on GitHub: they are on its page, under `perf`. The full names are `timing.large.jei.first-login`, `timing.large.emi.first-login`, `timing.large.rei.first-login` and so on.

Before Chapters 1.10, JEI was asked about each locked item. The same workflow then needed 2.2 s for 1 332 vanilla items, at every login.

## On a running server

`PerfGameTests` runs with them, on a real server with 2 000 items, 60 stages, 5 000 recipes and an FTB party. It covers what the table above leaves out: a whole login, a pickup, a hit, a chest, a stage change with what it sends, an inventory check with the slots read from the player. The slowest of three runs on an Apple M1 Max: 15 ms for a login, 0.0024 ms for a pickup, 0.02 ms for an inventory check, 0.03 ms for a stage change, 0.1 to 0.5 ms for one in a party of two. For the world: 0.0007 ms to ask whether a locked cow can be hurt by the player, of which half is the game itself, 0.0001 ms for a spawn attempt, and 0.01 ms to take 27 locked stacks out of a chest. For a machine of another mod: 0.7 ns more for each block entity tick while something locks a craft (2.7 ns for the call, 2.0 ns when nothing does), 48 ns for a recipe in no stage, and 264 ns for a locked one. 1 000 machines that search on every tick and find a locked recipe take 0.26 ms. For a click in a chunk with a locked structure: 87 ns.

For a machine that acts as a player, such as a Deployer: one action with five checks takes 0.0006 ms, against 0.0005 ms for a real player. The checks of one action look for the owner of the machine once. Before, each of them looked again, and the action took 0.0009 ms. 1 000 such machines that act on every tick take 0.6 ms.

`ManyPlayersPerfGameTests` puts **100 players** on that server, with full inventories of items that a stage locks and that they have unlocked. They are all in one FTB party, then in 25 parties of four, then each on their own:

| What | One party | 25 parties | Alone |
| --- | --- | --- | --- |
| Asking whether a player has a stage | 0.00013 ms (0.0005) | 0.00012 ms (0.0005) | 0.0001 ms (0.0005) |
| Everything Chapters does for the 100 players in the 20 ticks of a second, the inventory checks included | 1.3 ms (2.9) | 1.0 ms (2.9) | 1.1 ms (2.9) |
| Giving a stage to one party or player: saving it, telling every member | 0.45 ms (1.2) | 0.017 ms (0.045) | 0.008 ms (0.03) |
| Taking it back: the same, and checking the inventory of every member | 1.7 ms (4.3) | 0.055 ms (0.14) | 0.02 ms (0.06) |
| Messages sent for that | 100 (100) | 4 (4) | 1 (1) |

The limit is in brackets. So 100 players cost about 0.07 ms per tick, 0.1 % of a tick, whoever they play with. The players are simulated: nothing crosses a network, and they do not move.

A stage that is gained checks no inventory, because more stages never lock anything. Before, it checked that of every member, and giving a stage to the party of 100 took 1.6 ms. Whoever loses a stage is checked at once: when it is taken away, when they leave a party that earned it, and when they join a party that holds it back because of `requires`.

A change of one lock, as a `/reload` brings it, sends 9 KiB to the 100 players together. Before, it sent 11 364 KiB: the whole list of this pack to each of them. The server takes 12 to 23 ms for it (41), as before: nearly all of that is the rebuild of the locks.

After each load of the stages, once the server runs, Chapters also reads **every recipe** once, to tell the pack author which locked ones a machine of another mod may still make. Recipes of the game's own types, of Mekanism, Create and the Inscriber are skipped, and so is everything when nothing locks a craft. For each other recipe it asks for its result and does one lock check: 2.5 to 4.5 ms for 5 000 of them on the same machine (`recipe_walk_ms`). The server waits for it, once: at the start, and at the end of a `/reload` or another change of the stages. No other tick does it. It has no limit, because a mod decides what it costs to ask its recipes for their result.

Run both yourself with `./gradlew runPerfGameTestServer`. The numbers are written to `run-perf/perf-server.tsv` and `run-perf/perf-players.tsv`, and those of GitHub are on the page of a **Full** run, under `perf`.

## Compared with other stage mods

**No side-by-side run was made.** Nobody has started these mods with the same pack and measured them, so this page does not say how many times faster one is. The table compares how the work is done, read in the source code of one version of each mod. The only times are those of Chapters, from the tables above.

| Mod, version read | One item check | Work on a timer, for each player |
| --- | --- | --- |
| **Chapters** 1.10 | A hash lookup by item id: 30 ns with 20 000 locked items | The inventory, once a second: 0.0012 ms for 42 slots |
| Stagelock 0.1.4, commit `68de41b` | A hash lookup by item, then the rules without an item id. Block, fluid, entity and dimension checks first copy all the rules (`RestrictionManager.rules`) | The inventory, when it changed and every 20 ticks |
| History Stages 6.4.0, commit `e123e7b` | Hash lookups to find the stages, then a walk over the item entries of those stages (`ItemActionLocks.isBlockedBy`) | Zones on every tick, when the pack has some. No inventory scan |
| ProgressiveStages 3.1.0 | A walk over every entry of the kind (`LockRegistry`, `findStages`) | Every 10 ticks, all entity types for hidden mobs. The inventory scan is off by default |
| Decursio Stages 1.2.1 | A walk over the restriction files, with a hash lookup in each | On every tick, the active rules and a comparison of 36 slots with the last ones |
| Another Stages, commit `7f56fc2` | A walk over the item entries, compared as text (`StageIdMatchers`) | Every 30 ticks, 41 slots against the entries of the active rules |
| Game Stages Reborn 15.1.1, commit `2917df6` | None: it stores stages and locks nothing itself | Nothing |

What happens when a player gains a stage:

| Mod | Sent to the client | Recipe viewers |
| --- | --- | --- |
| **Chapters** | The id of that stage, also to each member of an FTB team | JEI, EMI and REI get what changed, without a reload |
| Stagelock | All the stages of the player | JEI gets the difference, EMI reloads |
| History Stages | All the unlocked stages. The client then draws all its chunks again | JEI gets the difference, EMI reloads when hiding is on |
| ProgressiveStages | The stages and all the locks again | JEI gets the difference, EMI reloads |
| Decursio Stages | All the stages, and the ids of all blocked recipes | JEI and REI get the difference, EMI reloads |
| Another Stages | The three sets of stages | JEI gets the difference, after a walk over all items and recipes |

How to read this:

- A walk over the entries gets longer with the pack, and a hash lookup does not. With a few dozen entries nobody notices either of them. It matters with thousands of ids listed one by one. A rule by mod or by tag is a single entry in all of these mods.
- Some of these mods do more: disguised ores, zones, conditions, triggers. Part of their work pays for that.
- A later version can be different. If you measure one of these on the same pack, open an issue with the numbers.

## How it is measured

`PerformanceTest` runs in every build, on every push. Each time is the median of 25 runs after a warm-up, and the best of three such medians. The numbers above come from an Apple M1 Max with Java 21, on December 28 and 29, 2026.

**How a limit is chosen**, for all the benchmarks of this page:

1. Run the benchmark three times on that machine, and take the slowest.
2. The limit is 2.5 times that. Size, memory and messages do not depend on the machine, so their limits are close to what was measured.
3. A slower machine gets a higher limit. `MachineSpeed` times a fixed piece of work that Chapters cannot slow down (a table of 20 000 ids, looked up and sorted) before the limits are checked. When that takes twice as long as on the machine of the measures, the limits of the times are twice as high. They are never lower.
4. When the machines of the workflow still need more than half of a limit, their run is the slowest one: divide its time by the factor of step 3, and take 2.5 times that.

**What happens above a limit**:

- A **size**, a number of messages or an amount of memory is the same on every machine. It fails the run at once.
- A **time** above its limit is reported on the page of the run, and nothing fails. The machines of GitHub are shared, and the same code took up to 1.8 times its limit there.
- A **time above twice its limit** is measured a second time in the same job. If it is above again, the run fails.

So a change that makes something a few times slower is stopped, and a smaller one shows in the reports. Each run keeps its numbers as JSON, in the artifacts named `measures-`. The run of every night adds them to one file, `performance-trend`, and shows which ones are above their usual value. To change a limit after a change that costs more on purpose, do these steps again.

Run it yourself with `./gradlew test --tests '*PerformanceTest'`. The numbers are written to `build/perf/perf-unit.tsv`, and `python3 scripts/measures.py unit build/perf/perf-unit.tsv` shows them with their limits.

## What is not measured here

- **JEI, EMI and REI in a real pack of 400 mods.** The large client runs have one test mod and simple recipes. The pages of some mods are slower to build.
- **Recipe pages while many recipes are hidden**: how fast JEI, EMI or REI opens them.
- **The first run after the game starts.** Java is slower until it has run the code a few times. In a larger test pack, the first search for what to hide took about 10 ms, and the next ones 3 to 5 ms.
- **What surrounds a check in the game**: finding the player's team in FTB Teams, reading the slots, finding the owner of a furnace, and the time that Minecraft and other mods take in the same action. The table at the top is about the decision alone. The server runs include part of this.
- **The network itself.** The size is before Minecraft compresses it.
