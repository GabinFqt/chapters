# Performance

What Chapters costs on a large pack, and how it is measured. Both lines run the same test: Chapters **1.x** on Minecraft 1.21 and **2.x** on Minecraft 26.

The test pack has 40 000 items. 20 000 of them are locked, with 2 000 fluids and 2 000 recipes, by 200 stages. The player owns half of the stages.

| What | When it runs | Minecraft 1.21 | Minecraft 26 | The build fails above |
| --- | --- | --- | --- | --- |
| One lock check | Each pickup, craft, click, or use | 0.00003 ms (30 ns) | 0.00002 ms (23 ns) | 0.001 ms |
| Memory taken by one lock check | Same | 36 bytes | 0 bytes | 100 bytes |
| Reading the stages of an FTB team that owns 10 000 | Before a check on content that some stage lists | 0.00003 ms (34 ns) | 0.00003 ms (29 ns) | 0.001 ms |
| One lit furnace, output in no stage | Every tick | 0.00006 ms (61 ns) | 0.00006 ms (56 ns) | 0.001 ms |
| One lit furnace, output locked by a stage its owner has | Every tick | 0.0001 ms (107 ns) | 0.0004 ms (391 ns) | 0.001 ms |
| Inventory check, all 42 slots | Once per second for each player | 0.0012 ms | 0.0012 ms | 0.1 ms |
| Rebuild of all the locks | Server start, `/reload`, new script stages | 11 ms | 11 ms | 250 ms |
| Preparing the lock list for clients | Once after each rebuild, on a server | 13 ms | 9 ms | 150 ms |
| Size of the lock list | See below | 317 KiB | 317 KiB | 320 KiB |
| Reading the lock list | On the client, when it arrives | 7 ms | 7 ms | 100 ms |
| Reading the client's own copy | On the client, at login | 7 ms | 8 ms | 100 ms |
| Finding what JEI and EMI must hide | On the client, at each stage change | 1.4 ms | 1.3 ms | 25 ms |

A server tick lasts 50 ms. A lock check, a team read and a furnace tick are a few lookups in tables, so they do not get slower with more locks or more stages.

On every tick, Chapters runs that check for each furnace, blast furnace and smoker that is **lit** and has a recipe, and nothing for the others. 1 000 lit furnaces take about 0.1 ms per tick on 1.21 and up to about 0.4 ms on 26, plus what reading the owner from the block costs. When no stage locks a craft, the furnace check stops at once. Apart from that, a tick only looks at two empty variables and, for one player tick in 20, does the inventory check.

The rebuild and the lines about the lock list grow with the number of locks. They run when the table says, never on a tick.

## What goes over the network

- **Login**: the player's stages, and 32 bytes that identify the lock list. A client that already has this list reads its own copy. Any other client asks for it and gets it once.
- **`/reload`**: nothing when the locks are the same as before. When they changed, the whole list to every player online.
- **A stage change**: the id of that stage only. With FTB Teams, all the stages of the team, to each member online.
- **Single player**: nothing is sent, and no copy is written.

The client keeps its last 8 lists in `chapters/lock-index-cache` in the game folder. You can delete this folder at any time. A copy that is damaged or out of date is not used, and the client asks the server again. The copy only serves what the client shows: the server checks every action with its own locks.

## How it is measured

`PerformanceTest` runs in every build, on every push. Each time is the median of 25 runs, after 25 runs to warm up. The numbers above come from an Apple M1 Max, on December 28, 2026: 1.21 with Java 21, measured on `main`, and 26 with Java 25, the median of seven builds while the machine did other work. Do not read a small difference between the two columns as one between the two versions.

The furnace line that differs most, 391 ns on 26, went from 200 to 423 ns from one build to the next. Java had not finished optimizing that code after so short a warm-up: with 200 times more ticks, the same test gives 44 ns.

The time limits are far above these numbers because the machines that build the mod are slower and busy. They catch a cost that explodes, not one that doubles. Size and memory do not depend on the machine, so their limits are close.

Run it yourself with `./gradlew test --tests '*PerformanceTest'`. The table is written to `build/perf/performance.md`.

## What is not measured here

- **JEI's and EMI's own time** (EMI on 1.21 only) to hide or show the ingredients and recipes they are given. On a large pack it is longer than everything Chapters does before it. The client tests time it on every push, for all vanilla items at once: open a run of the **Build** workflow on GitHub, download `client-e2e` (JEI) or `run-e2e-emi` (EMI), and read the `timing` rows of `e2e-report.md`. The same lines are in the log of the job. That machine has no graphics card and few mods, so compare runs with each other, not with your pack. JEI hides items at once and looks their recipes up in slices of 8 ms per client tick.
- **The first run after the game starts.** Java is slower until it has run the code a few times. In a larger test pack, the first search for what to hide took about 10 ms, and the next ones 3 to 5 ms.
- **What surrounds a check in the game**: finding the player's team in FTB Teams, reading the slots, finding the owner of a furnace, and the time that Minecraft and other mods take in the same action. The inventory check above is the decision alone.
- **The network itself.** The size is before Minecraft compresses it.
