# Contributing

Issues and pull requests are welcome. Run `./gradlew spotlessApply build` before submitting, and the GameTests of what you changed.

## Development

Requirements: Java 21. Gradle downloads NeoForge and the other mods, in the versions of [`gradle.properties`](gradle.properties).

```bash
./gradlew build
```

The pages of the documentation live in [`wiki/`](wiki/). Keep `wiki/` and [`DESCRIPTION.md`](DESCRIPTION.md) identical on `main` and `26`. A push to `main` publishes them at https://gabinfqt.github.io/chapters/: there is nothing to run. The GitHub Wiki of the repository holds one page that sends readers there, and a link to an old wiki page lands on it.

The same pages make a documentation site, with a search, the JSON schema and the Javadoc of the API: `./gradlew apiJavadoc && python3 docs-site/prepare.py && mkdocs serve` (`pip install -r docs-site/requirements.txt` first). The **Docs** workflow builds it when a push changes one of them, and publishes it from `main`. A push that changes nothing else than pages runs only that. A new page of `wiki/` goes in the `nav` of [`mkdocs.yml`](mkdocs.yml) too, or the build fails.

The rule for which package may use which is in [`stage/package-info.java`](src/main/java/com/gabinx/chapters/stage/package-info.java), and `PackageRulesTest` checks it: the core (`logic`, `stage`) never uses the packages above it.

A warning of the compiler stops the build of the mod (`-Xlint:all -Werror`). The tests and the harness may have some.

The lowest versions of NeoForge and of the other mods are in [`lowest-versions.properties`](lowest-versions.properties). `-Plowest` runs any task with them, and the jobs of the **Full** workflow whose name starts with `lowest-` do it. A mod that needs a newer NeoForge gets it with `-Pneo=<version>`. To raise or lower one, change that file and the range in `neoforge.mods.toml`: `OptionalModsTest` compares them, and whatever else names these mods.

## Rules for mixins

No mixin may stop the game, or fail in silence. `MixinRulesTest` reads the sources and checks these rules:

- An injector is never required. `chapters.mixins.json` says it once (`defaultRequire: 0`), and no injector writes `require`. When another mod changes the same method, only that lock is lost.
- Every injector has `@Guards` with the lock it carries, which `HookCheck` reads from the class files. At startup, one that found no place is a warning in the log, a line for the operators and a line in `/chapters problems`. One that only draws something for the player says `display = true`.
- No `@Overwrite` and no `@Redirect`: two mods cannot share them.
- `@Local` finds a variable by its type, never by its position. When there is no such variable, or more than one, the injector finds no place, like above.
- A mixin for another mod sits in `mixin/compat/<mod id>`, and is applied only when that mod is installed in a version that Chapters supports.

Two more are for the reader to check:

- A hook on something that runs often returns at once when no stage locks that kind. A lock check is a hash lookup, and nothing on a tick may grow with the number of locks, players or registered items.
- Keep the logic out of the mixin: it calls one method of a class that a test can call too.

## Rules for tests

- For a bug, write the test first and see it fail without the fix.
- What needs no game goes in `logic` and gets a unit test. The rest is a GameTest, in the source set of the mod that it needs.
- After adding or removing a GameTest, change its count in [`scripts/test-runs.txt`](scripts/test-runs.txt). It is there once, for the usual versions and the lowest ones.
- A GameTest runs next to others in one world. Look only at your own players and blocks, and put an option back in a `finally`.
- A time limit is chosen as [the wiki says](https://gabinfqt.github.io/chapters/Performance#how-it-is-measured). A time above it is only reported, and one above twice that fails the run when a second measure confirms it. A run on a loaded machine proves nothing.

## Testing

`./gradlew test` runs the unit tests. The other runs start a game, and [`scripts/test-runs.txt`](scripts/test-runs.txt) lists them all with the job that does each. To do what a job does, name its group: `python3 scripts/run-tests.py mods`. It builds the game once, starts each run in an empty folder even when one before it failed, checks the number of tests, and shows a table at the end. The logs are in `build/test-runs/`.

`./scripts/check-all.sh` does every group with the usual versions: the servers, then four clients at a time in their windows, then the benchmarks alone. Leave the machine alone during those. It does not replace **Full**, which runs on Linux without a graphics card.

On GitHub there are two tiers:

- **Build**, on every push: the groups `fast` (compilation, unit tests, the two main servers), `mods` and `client`. Three jobs.
- **Full**, before a branch goes into `main`: every group, the other recipe viewers, the benchmarks and the lowest versions included. Pushing a branch as `ready/<name>` starts the run that counts for `main`: see below. Its last job, `all-green`, succeeds only when every other one did. It belongs to the commit, so a branch that goes into `main` with `git merge --ff-only` needs no other run. It also runs every night on `main`, and before a release.

`gh api repos/GabinFqt/chapters/commits/<commit>/check-runs --jq '.check_runs[] | select(.name == "all-green") | .conclusion'` says whether a commit has passed it.

GitHub refuses a push to `main` whose last commit has not passed `all-green` (ruleset "main needs all-green"). So: `git push origin <branch>:ready/<name>`, which starts Full, wait for `all-green`, then `git merge --ff-only` and push `main`, and delete `ready/<name>`. A Full run started by hand (`gh workflow run full.yml --ref <branch>`) tests the same things, but GitHub does not count its checks for `main`. A change to the pages alone needs it too.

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
./gradlew runLithiumGameTestServer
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

`runGameTestServer` is headless. It checks pickup, drops, crafting, fluids, the End, respawn, and `/reload`. Success is the log line `All N required tests passed`. The jobs also check that N is the number in `scripts/test-runs.txt`.

`runBareGameTestServer` starts Chapters alone, without KubeJS, JEI or the FTB mods, on the stages and tests of `src/e2ebare`. It covers what those mods hide, such as the moment tags are bound.

`runMekanismGameTestServer` starts Chapters with Mekanism, on the stages and tests of `src/e2emek`. It moves chemicals the way a player does (machine slots, Gauge Dropper), runs its machines on locked recipes, and checks the lock index and what Chapters expects of Mekanism's JEI and EMI ingredients.

`runAe2GameTestServer` starts Chapters with Applied Energistics 2 (`src/e2eae2`) and crafts in a real terminal. `runCuriosGameTestServer` starts it with Curios and Sophisticated Backpacks (`src/e2ecurios`), and `runAccessoriesGameTestServer` with Accessories (`src/e2eaccessories`). `runCreateGameTestServer` starts it with Create (`src/e2ecreate`) and runs each of its machines on a locked recipe. `runFarmersGameTestServer` (`src/e2efarmers`) and `runEnergizedGameTestServer` (`src/e2eenergized`) start it with Farmer's Delight and Energized Power, two mods that Chapters has no code for, and run their machines on a locked recipe. `runLithiumGameTestServer` (`src/e2elithium`) starts it with Lithium, which stops the ticks of stations that wait, and checks that a refused one starts with the stage.

`runClientE2e` opens a flat creative world and checks JEI, the recipe-viewer log lines, respawn, and rejoin. It writes `run-e2e/e2e-report.md`, with the time JEI takes to hide and show every vanilla item (`timing` rows, never a failure). It needs a display. GitHub Actions runs it under `xvfb`.

`runClientE2eEmi` (EMI, no JEI) and `runClientE2eEmiJei` (both) do the same for EMI, with a shorter list of checks. Their reports are in `run-e2e-emi/` and `run-e2e-emi-jei/`.

`runClientE2eRei` (REI, no JEI) and `runClientE2eReiJei` (both) do it for REI. Their reports are in `run-e2e-rei/` and `run-e2e-rei-jei/`.

`runClientE2eMek` (JEI) and `runClientE2eMekEmi` (EMI) check that a locked Mekanism chemical and its recipes are hidden, and come back with the stage. Their reports are in `run-e2e-mek/` and `run-e2e-mek-emi/`.

`runPerfGameTestServer` times Chapters on a real server with 2 000 items and 60 stages, and fails when a size is above its limit in `PerfGameTests`. The numbers are in `run-perf/perf-server.tsv` and `run-perf/perf-players.tsv`. `python3 scripts/run-tests.py perfGameTestServer` compares the times with their limits too.

`runClientLarge` (JEI), `runClientLargeEmi` (EMI) and `runClientLargeRei` (REI) time the recipe viewer with 20 000 locked items and 20 000 recipes: two logins, one item, then everything unlocked and locked again. The limits of the `timing.large` rows are in `LargePackScript`, and the numbers in `perf-large.tsv`. `scripts/run-tests.py` compares them. The reports are in `run-client-large/`, `run-client-large-emi/` and `run-client-large-rei/`. They need a display and 4 GB of memory.

`scripts/dedicated-e2e.sh` starts a dedicated server with the locks of `src/e2e/dedicated/first`, then a client that joins it over the network. The client checks the first login, a stage granted from the server console, a `/reload` that locks one more item and sends only that, a login that sends only the hash of the lock list, a stage given by name to a player who is away, a damaged copy of that list, a second server with other locks at the same address, and the refusal of another version of Chapters. In the end the world of the first server starts again with a broken stage file and with a broken script, which must keep their locks, and with `strictLoading`, which must stop it. The report is `run-e2e-dedicated/e2e-report.md`. It needs a display. With `--server-only` it opens no window and only checks that both servers start, load their locks and listen. Each run takes a free port, or the one in `CHAPTERS_E2E_PORT`.

LAN with a second player stays manual.

### Pictures for the store pages

Run the **Gallery** workflow by hand (Actions tab, or `gh workflow run gallery.yml`) and download its `gallery-jei` and `gallery-emi` artifacts. It never runs on a push.

It starts `./gradlew runClientGallery` and `./gradlew runClientGalleryEmi` under `xvfb`. Each one opens a real 1920x1080 client, builds a small scene and writes PNG files to `run-gallery/screenshots/` or `run-gallery-emi/screenshots/`. The stage in the pictures is `mypack:iron_age`, in `src/e2egallery`. The script is `GalleryScript`. Look at every picture before you use it: the run only checks that the game was in the right state.

## Releases

Tag this branch `v1.0`, `v1.1`, … matching `mod_version` in [`gradle.properties`](gradle.properties). Pushing a `v1.*` tag runs GitHub Actions. A tag that differs from `mod_version` stops there. Then comes the whole **Full** workflow, and, only if every job of it passes, the GitHub Release, Modrinth and CurseForge via `publishMods`. What it publishes is the jar that the `fast` group of that run built (`-PtestedJars=<folder>`), so nothing is compiled a second time. Use `v2.*` only on branch `26`.

Publishing uses the [`mod-publish-plugin`](https://modmuss50.github.io/mod-publish-plugin/).

1. Create the projects on [Modrinth](https://modrinth.com/dashboard/projects) and [CurseForge](https://authors.curseforge.com). CurseForge requires manual approval before the first publish.
2. Fill `modrinth_project_id` and `curseforge_project_id` in [`gradle.properties`](gradle.properties).
3. Create tokens. Modrinth: [personal access tokens](https://modrinth.com/settings/pats), scope `Create versions`. CurseForge: [API tokens](https://legacy.curseforge.com/account/api-tokens).
4. Update [`CHANGELOG.md`](CHANGELOG.md). Its full content becomes the release notes. When the storefront text changes, edit [`DESCRIPTION.md`](DESCRIPTION.md): the workflow **Store pages** (started by hand, from `main`) sends its summary and its Modrinth section to Modrinth, and its CurseForge section is pasted by hand into the CurseForge page.
5. Load tokens from a gitignored [`.env`](.env.example), bump `mod_version`, then publish:

```bash
set -a && source .env && set +a && ./gradlew publishMods
```

Platforms with an empty project id are skipped.

The release workflow then publishes the jar, its sources and the Javadoc of the API to GitHub Packages, with the token that GitHub gives to the run. Nothing publishes there from another machine.
