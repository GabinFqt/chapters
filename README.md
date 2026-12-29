# Chapters (NeoForge 1.21.1)

<p align="center">
  <img src="src/main/resources/chapters_logo.png" alt="Chapters logo" width="384">
</p>

Chapters locks items, fluids, recipes, dimensions, entities, blocks, screens, and structures behind **stages** until you grant them.

A stage is an id you choose, like `mypack:iron_age`. The `/chapters` commands, KubeJS, and the FTB Quests Stage fields all use that same id.

The jar ships **no** stages. You write them.

**Guide, recipes, and troubleshooting: [GitHub Wiki](https://github.com/GabinFqt/chapters/wiki)**

This page is the **Minecraft 1.21** line (Chapters **1.x**, Java 21). Minecraft 26 uses Chapters **2.x**.

## What you can lock

- **Items.** Hidden in JEI, EMI and REI, no ground pickup, dropped from the inventory (about once a second), no use, no wearing, no crafting: on the vanilla grid and stations, in the terminals of Applied Energistics 2, or in the machines of Mekanism and Create.
- **Fluids.** The player cannot place them or move them with buckets and tanks. JEI, EMI and REI hide them.
- **One recipe.** That recipe id will not craft in any of these places, and JEI, EMI and REI hide it. `recipe:@create` and `recipe_type:` lock a whole mod or type. The output item stays free unless you also lock the item.
- **Dimensions.** Travel is cancelled (portals, `/tp`). Players already inside are sent back to the Overworld.
- **Entities.** The player cannot hurt them or right click them, and they do not spawn next to a player without the stage.
- **Blocks.** The player cannot place, break, or use them. Their items are a separate line.
- **Screens.** A container screen does not open, whatever opens it. This closes a machine of any mod.
- **Structures.** Nothing inside is broken, placed, or opened. Players can still walk in, unless `preventEnter` keeps them out.
- **Trades.** Villagers, wandering traders and piglins do not offer a locked item, or ask for one.
- **Machines.** A furnace, a machine of Mekanism or Create, and most machines of other mods refuse a locked recipe for the player who placed them.
- **Loot.** `preventLoot` takes a locked item out of chests, mob drops, and fishing, and `lootReplacement` gives something else. Off by default. Loot tables can also ask for a stage.
- **A whole mod.** `@create` locks that mod's items, fluids, and Mekanism chemicals. It does not lock dimensions, entities, blocks, screens, or structures. `mod:@create` locks everything the mod has.
- **Mekanism chemicals**, when Mekanism is installed. The player cannot move them by hand. JEI and EMI hide them. This exists on the 1.21 line only.

You can soften a lock (keep it visible in JEI, EMI and REI, or let the player hold the item). See [Restriction flags](https://github.com/GabinFqt/chapters/wiki/Restriction-flags). Most packs should leave the defaults: fully locked until the stage is granted.

The server and every client need the same version of Chapters, on NeoForge 21.1.166 or later.

Chapters runs on its own. KubeJS is how the example below is written. A [datapack](https://github.com/GabinFqt/chapters/wiki/Stages-datapack) works if you do not want scripts, and you can [build it with commands](https://github.com/GabinFqt/chapters/wiki/Stages-in-game) from the items in your hand. JEI, EMI, REI, FTB Quests, FTB Teams, Mekanism, Create, AE2, Curios, and Accessories are optional: see the [versions that work](https://github.com/GabinFqt/chapters/wiki/Limits#versions-of-other-mods).

## Example

Install KubeJS. Put this in `kubejs/server_scripts/stages.js`:

```js
ChaptersEvents.defineStage('mypack:iron_age', [
  'mod:@create',
  'dimension:minecraft:the_nether'
])
```

Run `/reload` (or `/chapters reload`, which is the same thing). It re-reads datapack JSON and runs the server scripts again. Do not wrap `defineStage` in `ServerEvents.loaded`: KubeJS fires that event only when the server starts, so an edit would wait for a restart.

```
/chapters check Steve mypack:iron_age
/chapters add Steve mypack:iron_age
```

Nothing from Create, and no Nether, until that stage is granted.

With **FTB Quests**, add a Stage Reward and type `mypack:iron_age`. No extra plugin. With **FTB Teams**, the whole party gets the stage. Details: [FTB](https://github.com/GabinFqt/chapters/wiki/FTB-integration).

Copy-paste recipes: [Examples](https://github.com/GabinFqt/chapters/wiki/Examples). Sample scripts in this repo: [`examples/kubejs`](examples/kubejs/).

## What stays possible

- The machines of Mekanism and Create refuse a locked recipe for whoever placed them. So do most machines of other mods. Some can still craft it: `/chapters problems` lists the recipe types concerned. Lock the item as well when those must stay closed.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.
- Mekanism chemicals need Mekanism, and they exist on this 1.21 line only. Chapters **2.x** (Minecraft 26) ignores them.

Full list: [Limits](https://github.com/GabinFqt/chapters/wiki/Limits).

## Commands

| Command | What it does |
| --- | --- |
| `/chapters add <players> <stage>` | Grants the stage. `@a` works, and so does the name or UUID of a player who is away: it is then added at their next login, or at once to their FTB team. Fails if every player already has it |
| `/chapters remove <players> <stage>` | Revokes it, for the same players. Fails if no player has it |
| `/chapters why` | Why the item in your hand is locked. Also `why item <id> [player]`, and `fluid`, `chemical`, `recipe`, `dimension`, `entity`, `block`, `screen` |
| `/chapters problems` | What is wrong with the stages: broken files, wrong ids, locks that do not work. Click to copy |
| `/chapters list` | Every stage, and how many online players have it |
| `/chapters list <player>` | Stages that player has |
| `/chapters info <stage>` | Where the stage comes from, what it requires, how much it locks, and who has it online |
| `/chapters check <player> <stage>` | `true` or `false` |
| `/chapters stage …` | Builds a stage in the game and writes its file. See [Build a stage in the game](https://github.com/GabinFqt/chapters/wiki/Stages-in-game) |
| `/chapters import <mod>` | Writes the stages of Stagelock, History Stages or ProgressiveStages as stage files. See [Coming from another stage mod](https://github.com/GabinFqt/chapters/wiki/Coming-from-other-stage-mods) |
| `/chapters reload` | Re-reads datapack JSON and server scripts (same as `/reload`), then reports broken files and problems |

## Wiki

| Page | Use it when |
| --- | --- |
| [Home](https://github.com/GabinFqt/chapters/wiki) | You are wiring Chapters into a pack |
| [Examples](https://github.com/GabinFqt/chapters/wiki/Examples) | You want a script for one case |
| [KubeJS](https://github.com/GabinFqt/chapters/wiki/KubeJS) | You need a prefix or a method |
| [Restriction flags](https://github.com/GabinFqt/chapters/wiki/Restriction-flags) | You want to soften a lock |
| [FTB](https://github.com/GabinFqt/chapters/wiki/FTB-integration) | You use Quests or Teams |
| [Limits](https://github.com/GabinFqt/chapters/wiki/Limits) | You need to know what is still unguarded |
| [Datapack](https://github.com/GabinFqt/chapters/wiki/Stages-datapack) | You do not want KubeJS |
| [Build a stage in the game](https://github.com/GabinFqt/chapters/wiki/Stages-in-game) | You want to build a stage from what you hold or look at |
| [Coming from another stage mod](https://github.com/GabinFqt/chapters/wiki/Coming-from-other-stage-mods) | Your pack used one |
| [Performance](https://github.com/GabinFqt/chapters/wiki/Performance) | You want to know what Chapters costs on a large pack |
| [Troubleshooting](https://github.com/GabinFqt/chapters/wiki/Troubleshooting) | A lock does not do what you expected |
| [For mod developers](https://github.com/GabinFqt/chapters/wiki/For-mod-developers) | Your mod grants stages, or reacts to them |
| [Minecraft 1.21 and 26](https://github.com/GabinFqt/chapters/wiki/Minecraft-versions) | You want to know what is different on Minecraft 26 |

## For mod developers

Depend on the jar from Modrinth Maven (`https://api.modrinth.com/maven`): `maven.modrinth:chapters:<version>`. From 1.10, GitHub Packages has it with its sources and Javadoc: `com.gabinx.chapters:chapters:<version>`.

`ChaptersAPI` grants stages and tells what is locked for a player. `StageEvent` on the NeoForge event bus tells when a player gains or loses a stage. Only the `com.gabinx.chapters.api` packages are stable. Details: [For mod developers](https://github.com/GabinFqt/chapters/wiki/For-mod-developers).

## For contributors

### Development

Requirements: Java 21. Gradle downloads NeoForge and the other mods, in the versions of [`gradle.properties`](gradle.properties).

```bash
./gradlew build
```

Wiki sources live in [`wiki/`](wiki/). Keep `wiki/` and [`DESCRIPTION.md`](DESCRIPTION.md) identical on `main` and `26`. Publish with `./scripts/publish-wiki.sh` (needs [`gh`](https://cli.github.com/) auth). Create the wiki's first page on GitHub if `*.wiki.git` is missing.

The same pages make a documentation site, with a search, the JSON schema and the Javadoc of the API: `./gradlew apiJavadoc && python3 docs-site/prepare.py && mkdocs serve` (`pip install -r docs-site/requirements.txt` first). The **Docs** workflow builds it when a push changes one of them, and keeps it as an artifact. A push that changes nothing else than pages runs only that. It is not published. A new page of `wiki/` goes in the `nav` of [`mkdocs.yml`](mkdocs.yml) too, or the build fails.

The rule for which package may use which is in [`stage/package-info.java`](src/main/java/com/gabinx/chapters/stage/package-info.java), and `PackageRulesTest` checks it: the core (`logic`, `stage`) never uses the packages above it.

A warning of the compiler stops the build of the mod (`-Xlint:all -Werror`). The tests and the harness may have some.

The lowest versions of NeoForge and of the other mods are in [`lowest-versions.properties`](lowest-versions.properties). `-Plowest` runs any task with them, and the jobs of the **Full** workflow whose name starts with `lowest-` do it. A mod that needs a newer NeoForge gets it with `-Pneo=<version>`. To raise or lower one, change that file and the range in `neoforge.mods.toml`: `OptionalModsTest` compares them, and whatever else names these mods.

No mixin may stop the game, or fail in silence. `MixinRulesTest` reads the sources and checks these rules:

- An injector is never required. `chapters.mixins.json` says it once (`defaultRequire: 0`), and no injector writes `require`. When another mod changes the same method, only that lock is lost.
- Every injector has `@Guards` with the lock it carries, which `HookCheck` reads from the class files. At startup, one that found no place is a warning in the log, a line for the operators and a line in `/chapters problems`.
- No `@Overwrite` and no `@Redirect`: two mods cannot share them.
- `@Local` finds a variable by its type, never by its position. When there is no such variable, or more than one, the injector finds no place, like above.
- A mixin for another mod sits in `mixin/compat/<mod id>`, and is applied only when that mod is installed in a version that Chapters supports.

### Releases

Tag this branch `v1.0`, `v1.1`, … matching `mod_version` in [`gradle.properties`](gradle.properties). Pushing a `v1.*` tag runs GitHub Actions. A tag that differs from `mod_version` stops there. Then comes the whole **Full** workflow, and, only if every job of it passes, the GitHub Release, Modrinth and CurseForge via `publishMods`. What it publishes is the jar that the `fast` group of that run built and tested (`-PtestedJars=<folder>`), so nothing is compiled a second time. Use `v2.*` only on branch `26`.

Publishing uses the [`mod-publish-plugin`](https://modmuss50.github.io/mod-publish-plugin/).

1. Create the projects on [Modrinth](https://modrinth.com/dashboard/projects) and [CurseForge](https://authors.curseforge.com). CurseForge requires manual approval before the first publish.
2. Fill `modrinth_project_id` and `curseforge_project_id` in [`gradle.properties`](gradle.properties).
3. Create tokens. Modrinth: [personal access tokens](https://modrinth.com/settings/pats), scope `Create versions`. CurseForge: [API tokens](https://legacy.curseforge.com/account/api-tokens).
4. Update [`CHANGELOG.md`](CHANGELOG.md). Its full content becomes the release notes. Paste [`DESCRIPTION.md`](DESCRIPTION.md) into the project pages when the storefront text changes.
5. Load tokens from a gitignored [`.env`](.env.example), bump `mod_version`, then publish:

```bash
set -a && source .env && set +a && ./gradlew publishMods
```

Platforms with an empty project id are skipped.

The release workflow then publishes the jar, its sources and the Javadoc of the API to GitHub Packages, with the token that GitHub gives to the run. Nothing publishes there from another machine.

### Testing

`./gradlew test` runs the unit tests. The other runs start the game, and [`scripts/test-runs.txt`](scripts/test-runs.txt) lists them all with the job that does each. To do what a job does, name its group: `python3 scripts/run-tests.py mods`. It builds the game once, starts each run even when one before it failed, checks the number of tests, and shows a table at the end. The logs are in `build/test-runs/`.

`./scripts/check-all.sh` does every group with the usual versions: the servers, then four clients at a time in their windows, then the benchmarks alone. Leave the machine alone during those. It does not replace **Full**, which runs on Linux without a graphics card.

On GitHub there are two tiers:

- **Build**, on every push: the groups `fast` (compilation, unit tests, the two main servers), `mods` and `client`. Three jobs.
- **Full**, before a branch goes into `main`: every group, the other recipe viewers, the benchmarks and the lowest versions included. Start it with `gh workflow run full.yml --ref <branch>`. Its last job, `all-green`, succeeds only when every other one did. It belongs to the commit, so a branch that goes into `main` with `git merge --ff-only` needs no other run. It also runs every night on `main`, and before a release.

`gh api repos/GabinFqt/chapters/commits/<commit>/check-runs --jq '.check_runs[] | select(.name == "all-green") | .conclusion'` says whether a commit has passed it.

One run alone, with Gradle:

```bash
./gradlew runGameTestServer
./gradlew runBareGameTestServer
./gradlew runMekanismGameTestServer
./gradlew runAe2GameTestServer
./gradlew runCuriosGameTestServer
./gradlew runAccessoriesGameTestServer
./gradlew runCreateGameTestServer
./gradlew runFarmersGameTestServer
./gradlew runEnergizedGameTestServer
./gradlew runClientE2e
./gradlew runClientE2eEmi
./gradlew runClientE2eEmiJei
./gradlew runClientE2eRei
./gradlew runClientE2eReiJei
./gradlew runClientE2eMek
./gradlew runClientE2eMekEmi
./gradlew runPerfGameTestServer
./gradlew runClientLarge
./gradlew runClientLargeEmi
./gradlew runClientLargeRei
./scripts/dedicated-e2e.sh
```

`runGameTestServer` is headless. It checks pickup, drops, crafting, fluids, the End, respawn, and `/reload`. Success is the log line `All N required tests passed`. CI also checks that N is the number in [`scripts/test-runs.txt`](scripts/test-runs.txt), so change it there whenever you add or remove a GameTest. That file has the number of each server below too.

`runBareGameTestServer` starts Chapters alone, without KubeJS, JEI or the FTB mods, on the stages and tests of `src/e2ebare`. It covers what those mods hide, such as the moment tags are bound.

`runMekanismGameTestServer` starts Chapters with Mekanism, on the stages and tests of `src/e2emek`. It moves chemicals the way a player does (machine slots, Gauge Dropper), runs its machines on locked recipes, and checks the lock index and what Chapters expects of Mekanism's JEI and EMI ingredients.

`runAe2GameTestServer` starts Chapters with Applied Energistics 2 (`src/e2eae2`) and crafts in a real terminal. `runCuriosGameTestServer` starts it with Curios and Sophisticated Backpacks (`src/e2ecurios`), and `runAccessoriesGameTestServer` with Accessories (`src/e2eaccessories`). `runCreateGameTestServer` starts it with Create (`src/e2ecreate`) and runs each of its machines on a locked recipe. `runFarmersGameTestServer` (`src/e2efarmers`) and `runEnergizedGameTestServer` (`src/e2eenergized`) start it with Farmer's Delight and Energized Power, two mods that Chapters has no code for, and run their machines on a locked recipe.

`runClientE2e` opens a flat creative world and checks JEI, the recipe-viewer log lines, respawn, and rejoin. It writes `run-e2e/e2e-report.md`, with the time JEI takes to hide and show every vanilla item (`timing` rows, never a failure). It needs a display. GitHub Actions runs it under `xvfb`.

`runClientE2eEmi` (EMI, no JEI) and `runClientE2eEmiJei` (both) do the same for EMI, with a shorter list of checks. Their reports are in `run-e2e-emi/` and `run-e2e-emi-jei/`.

`runClientE2eRei` (REI, no JEI) and `runClientE2eReiJei` (both) do it for REI. Their reports are in `run-e2e-rei/` and `run-e2e-rei-jei/`.

`runClientE2eMek` (JEI) and `runClientE2eMekEmi` (EMI) check that a locked Mekanism chemical and its recipes are hidden, and come back with the stage. Their reports are in `run-e2e-mek/` and `run-e2e-mek-emi/`.

`runPerfGameTestServer` times Chapters on a real server with 2 000 items and 60 stages, and fails when a size is above its limit in `PerfGameTests`. The numbers are in `run-perf/perf-server.tsv` and `run-perf/perf-players.tsv`. `python3 scripts/measures.py server run-perf/*.tsv` compares the times with theirs: one above twice its limit fails the job on GitHub, once a second run confirms it.

`runClientLarge` (JEI), `runClientLargeEmi` (EMI) and `runClientLargeRei` (REI) time the recipe viewer with 20 000 locked items and 20 000 recipes: two logins, one item, then everything unlocked and locked again. The limits of the `timing.large` rows are in `LargePackScript`, and the numbers in `perf-large.tsv` go to `scripts/measures.py` too. The reports are in `run-client-large/`, `run-client-large-emi/` and `run-client-large-rei/`. They need a display and 4 GB of memory.

`scripts/dedicated-e2e.sh` starts a dedicated server with the locks of `src/e2e/dedicated/first`, then a client that joins it over the network. The client checks the first login, a stage granted from the server console, a `/reload` that locks one more item and sends only that, a login that sends only the hash of the lock list, a stage given by name to a player who is away, a damaged copy of that list, a second server with other locks at the same address, and the refusal of another version of Chapters. The report is `run-e2e-dedicated/e2e-report.md`. It needs a display. With `--server-only` it opens no window and only checks that both servers start, load their locks and listen. Each run takes a free port, or the one in `CHAPTERS_E2E_PORT`.

LAN with a second player stays manual.

#### Pictures for the store pages

Run the **Gallery** workflow by hand (Actions tab, or `gh workflow run gallery.yml`) and download its `gallery-jei` and `gallery-emi` artifacts. It never runs on a push.

It starts `./gradlew runClientGallery` and `./gradlew runClientGalleryEmi` under `xvfb`. Each one opens a real 1920x1080 client, builds a small scene and writes PNG files to `run-gallery/screenshots/` or `run-gallery-emi/screenshots/`. The stage in the pictures is `mypack:iron_age`, in `src/e2egallery`. The script is `GalleryScript`. Look at every picture before you use it: the run only checks that the game was in the right state.

### License

MIT. See [LICENSE](LICENSE).

Issues and pull requests are welcome. Run `./gradlew build` before submitting.
