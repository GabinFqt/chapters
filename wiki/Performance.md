# Performance

What Chapters costs on a large pack, and how it is measured. These numbers are for Minecraft **1.21**.

The test pack has 40 000 items. 20 000 of them are locked, with 2 000 fluids and 2 000 recipes, by 200 stages. The player owns half of the stages.

| What | When it runs | Measured | The build fails above |
| --- | --- | --- | --- |
| One lock check | Each pickup, craft, click, or use | 0.00003 ms (30 ns) | 0.001 ms |
| The same for an item that needs five stages together (`withStages`) | Same | 0.0004 ms (360 ns) | 0.002 ms |
| The same for a potion with ten locks on its `components`, none of which matches | Same | 0.0003 ms (270 ns) | 0.005 ms |
| Memory taken by one lock check | Same | 0 bytes | 100 bytes |
| Reading the stages of an FTB team that owns 10 000 | Before a check on content that some stage lists | 0.00003 ms (34 ns) | 0.001 ms |
| One lit furnace, output in no stage | Every tick | 0.00006 ms (61 ns) | 0.001 ms |
| One lit furnace, output locked by a stage its owner has | Every tick | 0.00026 ms (260 ns) | 0.001 ms |
| Inventory check, all 42 slots | Once per second for each player | 0.0012 ms | 0.1 ms |
| Rebuild of all the locks | Server start, `/reload`, new script stages | 11 ms | 250 ms |
| Preparing the lock list for clients | Once after each rebuild, on a server | 13 ms | 150 ms |
| Size of the lock list | See below | 317 KiB | 320 KiB |
| Reading the lock list | On the client, when it arrives | 7 ms | 100 ms |
| Reading the client's own copy | On the client, at login | 7 ms | 100 ms |
| Finding what JEI and EMI must hide | On the client, at each stage change | 1.4 ms | 25 ms |

A server tick lasts 50 ms. A lock check, a team read and a furnace tick are a few lookups in tables, so they do not get slower with more locks or more stages.

On every tick, Chapters runs that check for each furnace, blast furnace and smoker that is **lit** and has a recipe, and nothing for the others. 1 000 lit furnaces take about 0.3 ms per tick, plus what reading the owner from the block costs. When no stage locks a craft, the furnace check stops at once. Apart from that, a tick only looks at two empty variables and, for one player tick in 20, does the inventory check.

What a pack can add in 1.10 costs this:

- `withStages`: the check of that item looks at the stages of the entry, one lookup each. Other items cost the same as before.
- `components` and `predicates`: the check of that item compares the stack with each such entry of the item, only while the player lacks the stage. Items without such an entry cost nothing more. The comparison is the game's own item predicate: about 25 ns for each entry on a potion. Other components can take more or less.
- `!`, `recipe:@mod` and `recipe_type:`: nothing in a check. They are resolved in the rebuild. `recipe:@mod` and `recipe_type:` read every recipe once for each mod or type named.
- `requires`: only read when a stage is given or when another mod changes an FTB team.
- A kind of content or a machine that another mod adds: the same lookup as an item or a furnace, each time that mod asks.

The rebuild and the lines about the lock list grow with the number of locks. They run when the table says, never on a tick.

## What goes over the network

- **Login**: the player's stages, and 32 bytes that identify the lock list. A client that already has this list reads its own copy. Any other client asks for it and gets it once.
- **`/reload`**: nothing when the locks are the same as before. When they changed, the whole list to every player online.
- **A stage change**: the id of that stage only. With FTB Teams, all the stages of the team, to each member online.
- **Single player**: nothing is sent, and no copy is written.

The client keeps its last 8 lists in `chapters/lock-index-cache` in the game folder. You can delete this folder at any time. A copy that is damaged or out of date is not used, and the client asks the server again. The copy only serves what the client shows: the server checks every action with its own locks.

## How it is measured

`PerformanceTest` runs in every build, on every push. Each time is the median of 25 runs, after 25 runs to warm up. The numbers above come from an Apple M1 Max with Java 21, on December 28, 2026. The time limits are far above them because the machines that build the mod are slower and busy. They catch a cost that explodes, not one that doubles. Size and memory do not depend on the machine, so their limits are close.

Run it yourself with `./gradlew test --tests '*PerformanceTest'`. The table is written to `build/perf/performance.md`.

## What is not measured here

- **JEI's and EMI's own time** to hide or show the ingredients and recipes they are given. On a large pack it is longer than everything Chapters does before it. The client tests time it on every push, for all vanilla items at once: open a run of the **Build** workflow on GitHub, download `client-e2e` (JEI) or `run-e2e-emi` (EMI), and read the `timing` rows of `e2e-report.md`. The same lines are in the log of the job. That machine has no graphics card and few mods, so compare runs with each other, not with your pack. JEI hides items at once and looks their recipes up in slices of 8 ms per client tick.
- **The first run after the game starts.** Java is slower until it has run the code a few times. In a larger test pack, the first search for what to hide took about 10 ms, and the next ones 3 to 5 ms.
- **What surrounds a check in the game**: finding the player's team in FTB Teams, reading the slots, finding the owner of a furnace, and the time that Minecraft and other mods take in the same action. The inventory check above is the decision alone.
- **The network itself.** The size is before Minecraft compresses it.
