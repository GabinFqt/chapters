# For mod developers

Other mods can grant stages, react to stage changes, and ask what is locked.

Only `com.gabinx.chapters.api`, `api.event` and `api.extension` are stable. They keep their signatures until the next major version, on every Minecraft, with the names that Minecraft itself uses there: `Identifier` in 26 is `ResourceLocation` in 1.21. Everything else is internal and can change in any release.

The events, the lock queries, `addTeamStage`, and `ChaptersClientAPI` need version **1.8** or later. `getStage`, `LockKind`, `MachineGate`, `ChaptersExtensions` and the queries that take an `ItemStack` need **1.10**.

## Dependency

From Modrinth, without an account. This is the jar alone:

```kotlin
repositories {
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
}

dependencies {
    compileOnly("maven.modrinth:chapters:<version>")
}
```

From GitHub Packages, from version 1.10. This one also has the sources and the Javadoc, which your IDE then shows. GitHub asks for an account even for public packages, so give it a [personal access token](https://github.com/settings/tokens) (classic) with the scope `read:packages`:

```kotlin
repositories {
    maven("https://maven.pkg.github.com/GabinFqt/chapters") {
        credentials {
            username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
            password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
        }
        content { includeGroup("com.gabinx.chapters") }
    }
}

dependencies {
    compileOnly("com.gabinx.chapters:chapters:<version>")
}
```

Write `gpr.user` and `gpr.key` in the `gradle.properties` of your home folder (`~/.gradle/`), never in your repository.

Neither one brings other mods with it. To have Chapters in your dev runs too, add the same line with `runtimeOnly`.

Use a **1.x** version for Minecraft 1.21 and a **2.x** version for Minecraft 26. If Chapters is optional for your mod, only touch its classes after `ModList.get().isLoaded("chapters")`.

## Coming from 1.8

| Removed in 1.10 | Use this |
| --- | --- |
| `ChaptersAPI.getDefinition(id)` | `ChaptersAPI.getStage(id)` |
| `itemStagesIndexView().get(itemId)`, `fluidStagesIndexView()` and the other index views | In a mod, `ChaptersAPI.getStagesUnlockingItem(player, stack)` and its twins. In a script, `PlayerStages.of(player).unlockedBy(content)` |
| `syncAll`, `syncStages`, `syncStageIndicesToPlayer`, `broadcastStageIndices` | Nothing to call: every change syncs by itself |

The index views listed every stage of an item, for everybody. The calls that replace them answer for one player: the set is empty when nothing is locked for them, and a filled bucket is also locked by its fluid. A script that says why an item is refused:

```js
const stages = PlayerStages.of(event.player).unlockedBy(event.item.id)
if (!stages.isEmpty()) event.player.displayClientMessage(Text.red(`${event.item.hoverName.string} is locked: get ${stages.join(' or ')} first`), true)
```

## Stages

`ChaptersAPI`, on the server thread:

| Call | Use |
| --- | --- |
| `addStage(player, id)` | Grant. `false` when nothing was added |
| `removeStage(player, id)` | Revoke. `false` when nothing was removed |
| `hasStage(player, id)` | `true` / `false` |
| `getStages(player)` | A copy of the player's stages |
| `addTeamStage(server, teamId, id)` | Grant to an FTB team, even with nobody online |
| `addServerStage(server, id)`, `removeServerStage(server, id)`, `getServerStages()` | For a stage marked `global`, which every player has once the server has it. `addStage` with such a stage gives it to the server too. From 1.10 |
| `getMissingRequirements(player, id)` | The stages it `requires` and the player lacks. Until this is empty, a grant is refused |
| `getStageIds()`, `getStage(id)` | What the stage files and scripts define |

They sync the clients and check inventories and dimensions themselves. With FTB Teams, they read and write the team. See [[FTB-integration]].

`getStage` returns a `StageInfo`: its `id()`, what it `requires()`, and its `entries(LockKind.ITEM)`, with for each the text, the active `LockFlag`s, `withStages`, and the components. It is a read-only copy of what the pack wrote. Tags are not resolved in it: to know what is locked, use the queries below.

`addTeamStage` returns `ADDED`, `ALREADY_PRESENT`, or `UNAVAILABLE` when nothing could be stored, so you can try again later. That is also the answer when a listener refuses the stage, and while the team lacks a stage that this one `requires`: `getStage(id)` tells which ones it names, and the log says which one is missing. A player's personal team has the player's id, also while they are in a party: pass the party's id to reach the party. Without FTB Teams, or with `syncWithFtbTeams` off, pass the id of an online player.

## Events

Listen on `NeoForge.EVENT_BUS`, server side. The first four are nested in `StageEvent`, with `getEntity()`, `getStage()`, and `isFromTeam()`.

| Event | When |
| --- | --- |
| `StageEvent.Added` | The player has gained the stage |
| `StageEvent.Removed` | The player has lost the stage |
| `StageEvent.Adding` | Before a grant. Cancel to refuse it |
| `StageEvent.Removing` | Before a revoke. Cancel to refuse it |
| `OfflineStageAddingEvent` | Before a grant with no player online to ask for: a player who is away, a team with nobody online, the whole server. Cancel to refuse it. It has `getServer()`, `getStage()` and `getOwner()`, the id of the player or team, `null` for the server |

```java
NeoForge.EVENT_BUS.addListener((StageEvent.Added event) ->
        event.getEntity().sendSystemMessage(Component.literal("Unlocked " + event.getStage())));
```

`Added` and `Removed` fire whatever caused the change: `/chapters`, a script, an FTB Quests reward, a party join.

A party shares one set of stages:

- `Added` and `Removed` fire **once per online member** whose stages really changed. `isFromTeam()` is `true`.
- `Adding` and `Removing` fire **once**, for the player the request was made on. Cancelling refuses the change for the whole party.
- For a stage given to a team, by `addTeamStage`, by another mod that writes the team's stages, or by an FTB Quests Stage Reward set as a team reward, `Adding` fires for **each member online** until one is refused. When another mod wrote the stage, the team has it already while you are asked, and loses it when you cancel.
- `Adding` and `Removing` do not fire for a party join or leave. `Removing` does not fire either for a player who is away, for a stage taken from the whole server, or when another mod writes the team's stages.

To refuse a stage whatever gives it, listen to `Adding` and to `OfflineStageAddingEvent`. A command for a player who is away, without FTB Teams, waits for their login, and `Adding` fires then.

Nothing fires at login for stages the player already had. A member who was offline gets no event for what the party gained meanwhile. Read `getStages` at login if you need to catch up.

## Locks

| Call | Client too |
| --- | --- |
| `isItemLocked(player, item)` | yes |
| `isItemLocked(player, stack)` | yes |
| `isFluidLocked(player, fluid)` | yes |
| `isRecipeLocked(player, recipeId)` | yes |
| `isDimensionLocked(player, dimensionId)` | no |

Each one has a `getStagesUnlocking…` twin, such as `getStagesUnlockingItem(player, item)`. It returns the stages of which **any one** unlocks the content. The set is empty when the content is not locked for that player.

- Prefer the call with the stack when you have one: a pack can lock some stacks of an item by their components.
- For content that needs several stages together (`withStages`), the twin returns the stages the player still lacks.
- Locked means the player owns none of the stages that list the content. A restriction flag can still allow some uses. See [[Restriction-flags]].
- A filled bucket is also locked while its fluid is.
- A locked recipe does not lock its output item.
- On the client, the answer is for the local player. `ChaptersClientAPI` asks the same without a player: `isLocked(item)`, `getLockingStages(item)`, both also for a fluid, and `getStages()`.

Each call is a hash lookup, so it is safe in a tooltip or a tick.

## Lock your own content

A `LockKind` is a kind of content that stages can lock. Add one, and pack authors can write it in stage files and scripts:

```java
public static final LockKind SPELL = LockKind.builder("spell", LockCatalog.ofRegistry(MyMod.SPELLS))
        .shownToClients(LockFlag.PREVENT_USE)
        .register();
```

Call `register()` in the **constructor of your mod**, on both sides. Later it throws, because the list of kinds is closed before the first lock is read. It also throws when the prefix is taken.

The pack author then writes `"spells": ["mymod:fireball", "#mymod:fire", "@othermod", "!mymod:spark"]`, or `'spell:mymod:fireball'` in KubeJS. Flags, `withStages`, exclusions, the report of mistakes and `/reload` work without more code. An editor that uses the JSON schema of Chapters underlines the key all the same: the schema only knows the lists of Chapters itself.

| Part | What it does |
| --- | --- |
| `"spell"` | The prefix in a script. With an `s`, the list in a stage file. Change that with `listKey` |
| `LockCatalog` | Says what exists, for `@mod`, `#tag` and the report. `ofRegistry` covers a registry that is filled before any world. Write your own for anything else. It is asked while the locks are built, never by a check |
| `shownToClients(flags)` | Sends the locked ids to clients, with these flags. Without it, a client answers "not locked" |
| `needsServer()` | For a catalog that knows its groups only while a server runs |

Chapters does not know what a spell does: **your mod** refuses it. Ask where it is used:

```java
if (SPELL.isBlocked(player, spellId, LockFlag.PREVENT_USE)) {
    return;
}
```

It is one hash lookup, on both sides, and `false` for a player in creative or spectator. `getStagesUnlocking(player, id)` gives the stages for a message. The kinds of Chapters are there too: `LockKind.ITEM`, `FLUID`, `CHEMICAL`, `RECIPE`, `DIMENSION`, `ENTITY`, `BLOCK`, `SCREEN`, `STRUCTURE`, `ENCHANTMENT`. If your mod spawns mobs itself, ask `LockKind.ENTITY` with `LockFlag.PREVENT_SPAWN` for the player it spawns them for. If your machine opens its screen with `player.openMenu`, a pack can already lock it with `screen:`.

## Lock your machines

A machine runs without a player, so Chapters looks at who **placed** it.

**You may have nothing to do.** From 1.10, a block entity that calls `RecipeManager.getRecipeFor`, `getRecipesFor` or a `RecipeManager.createCheck` in its own server tick no longer gets a locked recipe. For that to be right, do not keep the answer in a cache that several machines share: it was made for one owner. `byKey`, `byType` and `getAllRecipesFor` are not filtered.

Ask Chapters yourself when your machine finds its recipes in another way, has several outputs, fluids or chemicals, or must stop a recipe that is already running. Tell it which blocks are yours, in the constructor of your mod:

```java
MachineGate.trackOwners(block -> block instanceof CrusherBlockEntity);
```

Then ask where the machine picks its recipe:

```java
if (!MachineGate.mayCraft(this, recipe.id(), result)) {
    return Optional.empty();
}
```

| Call | Use |
| --- | --- |
| `mayCraft(machine, recipeId, output)` | For the owner of a block. Either of the last two can be missing: `null`, or an empty stack |
| `mayCraft(server, ownerId, recipeId, output)` | For a machine that keeps its own owner |
| `mayCraft(player, recipeId, output)` | For a menu that knows its player |
| `mayProduce(machine, kind, id)` | For an output that is not an item, such as `LockKind.FLUID` |
| `mayProduce(server, ownerId, kind, id)` | Same, for a machine that keeps its own owner |
| `mayMake(machine, recipeId, items, fluids)` | From 3.0, for a recipe that gives several things. One locked output refuses it |
| `askingMachine(recipeType, level)` | From 3.0, for code that machines share, such as one list of recipes for all: the machine that ticks now, or `null` when nobody has to ask |
| `trackStructures(block -> machine)` | From 3.0, once, for machines of several blocks: from any block of one to the block that ticks |
| `coversRecipeTypes(ids...)` | Once: every machine that uses these recipe types asks |
| `getOwner(machine)`, `setOwner(machine, player)` | For a machine that is not placed like a block |

Do not ask `mayCraft` for each output of a recipe: the owner could be allowed the first and the last user the second, while neither may make both. `mayMake` asks for all of them at once.

With `askingMachine`, leave `trackOwners` out: Chapters already remembers who placed a block that uses recipes, and a tracked block is one that asks by itself. The bridge to Immersive Engineering in the source of Chapters shows the three together.

For a block, the last player who used it with a stage that the owner lacks counts too: see the [rule](Limits#whose-stages-count-for-a-machine). For that, the block must be tracked, and a right click must open its screen or put the item in hand into it. The answer is `true` when nobody knows the owner (unless the pack sets `machinesWithoutOwner`), when the owner has the stage, also offline, and when the pack sets `lockMachinesByOwner = false`. It follows `preventStationCraft`. Do not keep the answer for more than a second: the owner can gain the stage at any moment. A check is a few hash lookups, or nothing when no stage locks a craft.

Chapters only sees recipes, so it warns the pack author about locked ones in any recipe type that it does not know, `mymod:crushing` for instance. Once **all** your machines of that type ask, say so with `coversRecipeTypes`, and the warning goes away. It also goes away when a machine has asked the game for that type in its tick, and `/chapters problems` then names the machines that were seen. An id that no recipe type has is ignored.

### Example: a crusher

```java
@Mod("mymod")
public final class MyMod {
    public MyMod(IEventBus modBus) {
        if (ModList.get().isLoaded("chapters")) {
            ChaptersLocks.register();
        }
    }
}

/** Only loaded with Chapters. */
final class ChaptersLocks {
    static void register() {
        MachineGate.trackOwners(block -> block instanceof CrusherBlockEntity);
        MachineGate.coversRecipeTypes(ResourceLocation.fromNamespaceAndPath("mymod", "crushing"));
    }

    static boolean mayCrush(CrusherBlockEntity crusher, RecipeHolder<CrushingRecipe> recipe) {
        CrushingRecipe crushing = recipe.value();
        return MachineGate.mayMake(crusher, recipe.id(), List.of(crushing.result(), crushing.byproduct()), List.of());
    }
}
```

In the block entity, ask when a recipe is found and once a second while it runs, not on every tick:

```java
if (level.getGameTime() >= askAgainAt) {
    askAgainAt = level.getGameTime() + 20;
    refused = ModList.get().isLoaded("chapters") && !ChaptersLocks.mayCrush(this, recipe);
}
if (refused) {
    return; // keep the input and the energy, and go on once the owner has the stage
}
```

Do not take the input of a refused recipe. Do not store the answer in a cache that several machines share: it is only true for one owner.

## Plug in teams, slots or stages

`ChaptersExtensions` takes what your mod adds to the game. Call it in the **constructor of your mod**, on both sides: later it throws. The types are in `api.extension`.

| Call | Use |
| --- | --- |
| `registerSlots(player -> handlers)` | Slots your mod gives to players. Chapters throws a locked item out of them, at login and when stages or locks change |
| `registerStages(source)` | Stages from your mod, such as from its config. `stages()` gives the JSON of each, as in a stage file. Change `revision()` when they change: Chapters asks for that number once a tick |
| `registerEffects(effects)` | Something to do at once when a player's stages change, or when the locks change. `enforceLocks` is called after a loss, not after a gain. To only hear about stages, use the events |
| `registerOwnership(ownership)` | Whose stages count for a player, for a mod with its own teams. There can only be one: it throws when another mod, such as FTB Teams, already does it |

`reportNotEnforced("locked recipes in the ovens of My Machines")`, from 3.0, is for later: call it when your mod finds that a lock cannot work, such as after an update of a mod that you hook into. Operators read it at login and in `/chapters problems`, and with `strictLoading` the server does not start.

```java
ChaptersExtensions.registerSlots(player -> List.of(MyMod.beltOf(player)));
```

With `registerOwnership`, your mod stores the stages of its teams. After a change that you make yourself, such as a player who joins a team, call `publishChanges(players)`: clients, inventories and events follow. `view(player)` is read before every lock check, so it must not copy anything.
