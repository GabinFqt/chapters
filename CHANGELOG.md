# Chapters 1.8

Client and server need this same version: the lock list sent to the client has a new part.

## New locks
- **Use and wearing**: a locked item can no longer be used, placed, worn, kept in the offhand, or used to hit or break. Before, it only fell out of the inventory up to a second later. New flag `preventUse`, on by default. If a stage lets players hold an item (`dropFromInventory: false`) and they should also use it, add `preventUse: false`.
- **Menus**: a locked stack can no longer be taken out of a chest or a machine, and the stack on the cursor is checked like the inventory.
- **Smithing table, stonecutter, furnaces, Crafter**: craft locks now cover them. A furnace or a Crafter follows the stages of the player who placed it, or of that player's FTB team, also while they are offline. Blocks placed before this version are not locked. New flag `preventStationCraft`, new option `lockMachinesByOwner`, both on by default.
- Creative players, spectators, and machines that act as a player skip the use, wearing, and menu locks.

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
- **Bad stage files**: one wrongly shaped file no longer fails the whole reload. It is skipped, and the log names the file and the key.
- **Mistakes are reported**: the log lists ids that do not parse or match nothing, empty tags, and flags of the wrong type, grouped by stage.
- **FTB Teams**: joining or leaving a party no longer drops items the player had unlocked, and Stage Rewards set as team rewards now work.
- Items with `preventPickup: false` no longer drop and come back forever.
- The lock list is no longer sent again at each respawn.
- The jar is lighter: the logo inside it went from 252 KB to 64 KB.

---

