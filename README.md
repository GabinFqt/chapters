# Chapters (NeoForge 1.21.1)

<p align="center">
  <img src="src/main/resources/chapters_logo.png" alt="Chapters logo" width="384">
</p>

Chapters locks items, fluids, recipes, and dimensions behind **stages** until you grant them.

A stage is an id you choose, like `mypack:iron_age`. The `/chapters` commands, KubeJS, and the FTB Quests Stage fields all use that same id.

The jar ships **no** stages. You write them.

**Guide, recipes, and troubleshooting: [GitHub Wiki](https://github.com/GabinFqt/chapters/wiki)**

This page is the **Minecraft 1.21** line (Chapters **1.x**, Java 21). Minecraft 26 uses Chapters **2.x**.

## What you can lock

- **Items.** Hidden in JEI, no ground pickup, dropped from the inventory (about once a second), no crafting on the vanilla grid.
- **Fluids.** The player cannot place them or move them with buckets and tanks. JEI hides them.
- **One recipe.** That recipe id will not craft on the vanilla grid, and JEI hides it. The output item stays free unless you also lock the item.
- **Dimensions.** Travel is cancelled (portals, `/tp`). Players already inside are sent back to the Overworld.
- **A whole mod.** `@create` locks that mod's items, fluids, and Mekanism chemicals. It does not lock dimensions. Add a `dimension:` line for those.
- **Mekanism chemicals**, when Mekanism is installed. The player cannot move them by hand. JEI hides them. This exists on the 1.21 line only.

You can soften a lock (keep it visible in JEI, or let the player hold the item). See [Restriction flags](https://github.com/GabinFqt/chapters/wiki/Restriction-flags). Most packs should leave the defaults: fully locked until the stage is granted.

Chapters runs on its own. KubeJS is how the example below is written. A [datapack](https://github.com/GabinFqt/chapters/wiki/Stages-datapack) works if you do not want scripts. JEI, FTB Quests, FTB Teams, and Mekanism are optional.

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

- Smithing tables, mechanical crafters, and other machines can still craft. Lock the item as well when those must stay closed.
- Pipes and other automation can still move locked fluids and chemicals. A player clicking a tank is blocked.
- Mekanism chemicals need Mekanism, and they exist on this 1.21 line only. Chapters **2.x** (Minecraft 26) ignores them.

Full list: [Limits](https://github.com/GabinFqt/chapters/wiki/Limits).

## Commands

| Command | What it does |
| --- | --- |
| `/chapters add <players> <stage>` | Grants the stage. `@a` works |
| `/chapters remove <players> <stage>` | Revokes it. `@a` works |
| `/chapters list <player>` | Stages that player has |
| `/chapters check <player> <stage>` | `true` or `false` |
| `/chapters reload` | Re-reads datapack JSON and server scripts (same as `/reload`) |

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
| [Troubleshooting](https://github.com/GabinFqt/chapters/wiki/Troubleshooting) | A lock does not do what you expected |
| [For mod developers](https://github.com/GabinFqt/chapters/wiki/For-mod-developers) | Your mod grants stages, or reacts to them |

## For mod developers

Depend on the jar from Modrinth Maven (`https://api.modrinth.com/maven`): `maven.modrinth:chapters:<version>`.

`ChaptersAPI` grants stages and tells what is locked for a player. `StageEvent` on the NeoForge event bus tells when a player gains or loses a stage. Only the `com.gabinx.chapters.api` packages are stable. Details: [For mod developers](https://github.com/GabinFqt/chapters/wiki/For-mod-developers).

## For contributors

### Development

Requirements: Java 21, NeoForge 21.1.x.

```bash
./gradlew build
```

Wiki sources live in [`wiki/`](wiki/). Keep `wiki/` and [`DESCRIPTION.md`](DESCRIPTION.md) identical on `main` and `26`. Publish with `./scripts/publish-wiki.sh` (needs [`gh`](https://cli.github.com/) auth). Create the wiki's first page on GitHub if `*.wiki.git` is missing.

### Releases

Tag this branch `v1.0`, `v1.1`, … matching `mod_version` in [`gradle.properties`](gradle.properties). Pushing a `v1.*` tag runs GitHub Actions (build, GitHub Release, Modrinth and CurseForge via `publishMods`). Use `v2.*` only on branch `26`.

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

`./gradlew test` runs the unit tests. The flags protocol has two more runs:

```bash
./gradlew runGameTestServer
./gradlew runClientE2e
```

`runGameTestServer` is headless. It checks pickup, drops, crafting, fluids, the End, respawn, and `/reload`. Success is the log line `All N required tests passed`. CI also checks that N equals `EXPECTED_GAMETESTS` in `.github/workflows/build.yml`, so bump that value whenever you add or remove a GameTest.

`runClientE2e` opens a flat creative world and checks JEI, the recipe-viewer log lines, respawn, and rejoin. It writes `run-e2e/e2e-report.md`. It needs a display. GitHub Actions runs it under `xvfb`.

LAN with a second player and a dedicated server stay manual.

### License

MIT. See [LICENSE](LICENSE).

Issues and pull requests are welcome. Run `./gradlew build` before submitting.
