# For mod developers

Other mods can grant stages, react to stage changes, and ask what is locked.

Only `com.gabinx.chapters.api` and `com.gabinx.chapters.api.event` are stable. They keep their signatures for a whole line (**1.x**, **2.x**). Everything else is internal and can change in any release. Methods marked `@Deprecated` still work, but you do not need them.

The events, the lock queries, `addTeamStage`, and `ChaptersClientAPI` need Chapters **1.8** or later on Minecraft 1.21, and **2.8** or later on Minecraft 26. Both lines have the same calls. Ids are `ResourceLocation` on 1.21 and `Identifier` on 26, as in Minecraft itself.

## Dependency

Chapters has no Maven of its own. Use the jar from Modrinth:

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

Use a **1.x** version for Minecraft 1.21 and a **2.x** version for Minecraft 26. If Chapters is optional for your mod, only touch its classes after `ModList.get().isLoaded("chapters")`.

## Stages

`ChaptersAPI`, on the server thread:

| Call | Use |
| --- | --- |
| `addStage(player, id)` | Grant. `false` when nothing was added |
| `removeStage(player, id)` | Revoke. `false` when nothing was removed |
| `hasStage(player, id)` | `true` / `false` |
| `getStages(player)` | A copy of the player's stages |
| `addTeamStage(server, teamId, id)` | Grant to an FTB team, even with nobody online |

They sync the clients and check inventories and dimensions themselves. With FTB Teams, they read and write the team. See [[FTB-integration]].

`addTeamStage` returns `ADDED`, `ALREADY_PRESENT`, or `UNAVAILABLE` when nothing could be stored, so you can try again later. A player's personal team has the player's id, also while they are in a party: pass the party's id to reach the party. Without FTB Teams, or with `syncWithFtbTeams` off, pass the id of an online player.

## Events

Listen on `NeoForge.EVENT_BUS`, server side. All four are nested in `StageEvent`, with `getEntity()`, `getStage()`, and `isFromTeam()`.

| Event | When |
| --- | --- |
| `StageEvent.Added` | The player has gained the stage |
| `StageEvent.Removed` | The player has lost the stage |
| `StageEvent.Adding` | Before a grant. Cancel to refuse it |
| `StageEvent.Removing` | Before a revoke. Cancel to refuse it |

```java
NeoForge.EVENT_BUS.addListener((StageEvent.Added event) ->
        event.getEntity().sendSystemMessage(Component.literal("Unlocked " + event.getStage())));
```

`Added` and `Removed` fire whatever caused the change: `/chapters`, a script, an FTB Quests reward, a party join.

A party shares one set of stages:

- `Added` and `Removed` fire **once per online member** whose stages really changed. `isFromTeam()` is `true`.
- `Adding` and `Removing` fire **once**, for the player the request was made on. Cancelling refuses the change for the whole party.
- `Adding` and `Removing` do not fire for a party join or leave, for `addTeamStage` on a team, or when another mod (or an FTB Quests Stage Reward set as a team reward) writes the team's stages itself.

Nothing fires at login for stages the player already had. A member who was offline gets no event for what the party gained meanwhile. Read `getStages` at login if you need to catch up.

## Locks

| Call | Client too |
| --- | --- |
| `isItemLocked(player, item)` | yes |
| `isFluidLocked(player, fluid)` | yes |
| `isRecipeLocked(player, recipeId)` | yes |
| `isDimensionLocked(player, dimensionId)` | no |

Each one has a `getStagesUnlocking…` twin, such as `getStagesUnlockingItem(player, item)`. It returns the stages of which **any one** unlocks the content. The set is empty when the content is not locked for that player.

- Locked means the player owns none of the stages that list the content. A restriction flag can still allow some uses. See [[Restriction-flags]].
- A filled bucket is also locked while its fluid is.
- A locked recipe does not lock its output item.
- On the client, the answer is for the local player. `ChaptersClientAPI` asks the same without a player: `isLocked(item)`, `getLockingStages(item)`, both also for a fluid, and `getStages()`.

Each call is a hash lookup, so it is safe in a tooltip or a tick.
