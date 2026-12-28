# Chapters (NeoForge 26.1.2)

<p align="center">
  <img src="src/main/resources/chapters_logo.png" alt="Chapters logo" width="384">
</p>

Chapters locks items, fluids, recipes, and dimensions behind **stages** until you grant them.

A stage is an id you choose, like `mypack:iron_age`. The `/chapters` commands, KubeJS, and the FTB Quests Stage fields all use that same id.

The jar ships **no** stages. You write them.

**Guide, recipes, and troubleshooting: [GitHub Wiki](https://github.com/GabinFqt/chapters/wiki)**

This page is the **Minecraft 26** line (Chapters **2.x**, Java 25). Minecraft 1.21 uses Chapters **1.x**.

## What you can lock

- **Items.** Hidden in JEI, no ground pickup, dropped from the inventory (about once a second), no use, no wearing, no crafting on the vanilla grid, the smithing table, the stonecutter, furnaces, or the Crafter.
- **Fluids.** The player cannot place them or move them with buckets and tanks. JEI hides them.
- **One recipe.** That recipe id will not craft on the vanilla grid, the smithing table, the stonecutter, furnaces, or the Crafter, and JEI hides it. The output item stays free unless you also lock the item.
- **Dimensions.** Travel is cancelled (portals, `/tp`). Players already inside are sent back to the Overworld.
- **A whole mod.** `@create` locks that mod's items and fluids. It does not lock dimensions. Add a `dimension:` line for those.

You can soften a lock (keep it visible in JEI, or let the player hold the item). See [Restriction flags](https://github.com/GabinFqt/chapters/wiki/Restriction-flags). Most packs should leave the defaults: fully locked until the stage is granted.

The server and every client need the same version of Chapters, on NeoForge 26.1.2.94 or later.

Chapters runs on its own. KubeJS is how the example below is written. A [datapack](https://github.com/GabinFqt/chapters/wiki/Stages-datapack) works if you do not want scripts. JEI, FTB Quests, and FTB Teams are optional.

## Example

Install KubeJS. Put this in `kubejs/server_scripts/stages.js`:

```js
ChaptersEvents.defineStage('mypack:iron_age', [
  '@create',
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

- Campfires, mechanical crafters, and machines from other mods can still craft. Lock the item as well when those must stay closed.
- Pipes and other automation can still move locked fluids. A player clicking a tank is blocked.
- EMI is supported on the 1.21 line only for now: it has no build for Minecraft 26.1.
- Mekanism chemicals are not gated on this line. A `chemical:` entry is accepted and locks nothing. Chemical gating is in Chapters **1.x** (Minecraft 1.21), when Mekanism is installed.

Full list: [Limits](https://github.com/GabinFqt/chapters/wiki/Limits).

## Commands

| Command | What it does |
| --- | --- |
| `/chapters add <players> <stage>` | Grants the stage. `@a` works. Fails if every player already has it |
| `/chapters remove <players> <stage>` | Revokes it. `@a` works. Fails if no player has it |
| `/chapters list <player>` | Stages that player has |
| `/chapters check <player> <stage>` | `true` or `false` |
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
| [Performance](https://github.com/GabinFqt/chapters/wiki/Performance) | You want to know what Chapters costs on a large pack |
| [Troubleshooting](https://github.com/GabinFqt/chapters/wiki/Troubleshooting) | A lock does not do what you expected |
| [For mod developers](https://github.com/GabinFqt/chapters/wiki/For-mod-developers) | Your mod grants stages, or reacts to them |

## For mod developers

Depend on the jar from Modrinth Maven (`https://api.modrinth.com/maven`): `maven.modrinth:chapters:<version>`.

`ChaptersAPI` grants stages and tells what is locked for a player. `StageEvent` on the NeoForge event bus tells when a player gains or loses a stage. Only the `com.gabinx.chapters.api` packages are stable. Details: [For mod developers](https://github.com/GabinFqt/chapters/wiki/For-mod-developers).

## For contributors

### Development

Requirements: Java 25, NeoForge 26.1.2.94 or later.

```bash
./gradlew build
```

Wiki sources live in [`wiki/`](wiki/). Keep `wiki/` and [`DESCRIPTION.md`](DESCRIPTION.md) identical on `main` and `26`. Publish with `./scripts/publish-wiki.sh` (needs [`gh`](https://cli.github.com/) auth). Create the wiki's first page on GitHub if `*.wiki.git` is missing.

The rule for which package may use which is in [`stage/package-info.java`](src/main/java/com/gabinx/chapters/stage/package-info.java), and `PackageRulesTest` checks it: the core (`logic`, `stage`) never uses the packages above it.

No mixin may stop the game. An injector captures no local variable and is not required, so when another mod changes the same method only that lock is lost. `HookCheck` lists every injector with its lock and writes a warning at startup for each one that found no place. A new injector must be added to that list.

### Releases

Tag this branch `v2.0`, `v2.1`, … matching `mod_version` in [`gradle.properties`](gradle.properties). Pushing a `v2.*` tag runs GitHub Actions. A tag that differs from `mod_version` stops there. Then come every job of `build.yml` (unit tests, GameTests, client harness), and, only if they all pass, the GitHub Release, Modrinth and CurseForge via `publishMods`. Use `v1.*` only on `main`.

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

### Testing

`./gradlew test` runs the unit tests. The flags protocol has three more runs:

```bash
./gradlew runGameTestServer
./gradlew runBareGameTestServer
./gradlew runClientE2e
./scripts/dedicated-e2e.sh
```

`runGameTestServer` is headless. It checks pickup, drops, crafting, fluids, the End, respawn, and `/reload`. Success is the log line `All N required tests passed`. On this line the process can still exit 0 when tests fail, so read that line (CI does). CI also checks that N equals `EXPECTED_GAMETESTS` in `.github/workflows/build.yml`, so bump that value whenever you add or remove a GameTest.

`runBareGameTestServer` starts Chapters alone, without KubeJS, JEI or the FTB mods, on the stages and tests of `src/e2ebare`. It covers what those mods hide, such as the moment tags are bound. Its count is `EXPECTED_BARE_GAMETESTS`.

`runClientE2e` opens a flat creative world and checks JEI, the recipe-viewer log lines, respawn, and rejoin. It writes `run-e2e/e2e-report.md`, with the time JEI takes to hide and show every vanilla item (`timing` rows, never a failure). It needs a display. GitHub Actions runs it under `xvfb`.

`scripts/dedicated-e2e.sh` starts a dedicated server with the locks of `src/e2e/dedicated/first`, then a client that joins it over the network. The client checks the first login, a stage granted from the server console, a login that sends only the hash of the lock list, a damaged copy of that list, a second server with other locks at the same address, and the refusal of another version of Chapters. The report is `run-e2e-dedicated/e2e-report.md`. It needs a display. With `--server-only` it opens no window and only checks that both servers start, load their locks and listen.

LAN with a second player stays manual.

### License

MIT. See [LICENSE](LICENSE).

Issues and pull requests are welcome. Run `./gradlew build` before submitting.
