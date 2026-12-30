# Troubleshooting

## Start here

Two commands, for operators, answer most questions without the log.

**`/chapters problems`** lists what is wrong with the stages of the server:

- stage files that are broken, with the reason
- server scripts of KubeJS that failed, and the stages that keep their last definition because of it
- wrong ids, empty tags, unknown keys and flags
- two stages that lock the same content with different flags
- locks that another mod keeps from working
- mods that Chapters could not connect to, and [recipe types that machines of other mods still craft](Limits#machines-that-still-craft), unless `lockMachinesByOwner` or `lockMachinesOfOtherMods` is off
- stages given to players that no file and no script defines

It ends with the [machines of other mods](Limits#machines-of-other-mods) that Chapters was seen to stop, by recipe type, and with what the options of the server [leave open](Limits#what-is-open-unless-you-close-it). These are no problems, and are not counted.

Click a line to copy it, or the title to copy the whole report. That is the best thing to paste in an issue. It checks the files as they are on disk, so a file you have just fixed is said to need a `/chapters reload`.

**`/chapters why`** explains one lock: every stage that lists the content, which of them the player has, on their own or through their party, and which flags apply.

| Command | Explains |
| --- | --- |
| `/chapters why` | The item in your main hand, with the locks on its components |
| `/chapters why held <player>` | The item in the hand of that player |
| `/chapters why item <id> [player]` | An item. For a bucket, its fluid too |
| `/chapters why fluid <id> [player]`, `chemical`, `recipe`, `dimension`, `entity`, `block`, `screen` | The same for the other kinds. `screen` completes the ids of every container screen of the game |

To let every player run the first form about themselves, set `playersCanAskWhy = true` under `[commands]` in `config/chapters-common.toml`. They read the names of the stages, without ids or flags, and "A secret stage" for a hidden one.

## Nothing is locked

- Run `/chapters problems`, or search `logs/latest.log` for `Stage definitions:` and `Skipped stage file`. A wrong id, an empty tag or a bad flag is listed there with its stage. See [[Stages-datapack]].
- The Chapters jar is in `mods` on the server and on every client. Its name ends with your Minecraft: `+mc1.21.1` or `+mc26.1.2`.
- KubeJS: the script is in `kubejs/server_scripts/`, and the log shows no script error. See [[KubeJS]].
- A `defineStage` inside `ServerEvents.loaded` only runs when the server starts. Restart, or take it out of the event and run `/reload`. Then `/chapters check <player> <stage>`.
- Datapack: the pack is enabled, `/reload` succeeded, and the file is `data/<namespace>/chapters/stages/<name>.json`. The stage id is `<namespace>:<name>`.
- The behaviour you expected is a flag you set to `false`. Defaults are all on. See [[Restriction-flags]].

## One kind of lock does nothing

Run `/chapters problems`, or search `logs/latest.log` for `Lock not enforced`. Another mod can change the same part of the game as Chapters. The game then starts without that lock, and the line says which one it is, such as `locked recipes in the smithing table`. Every other lock still works. Operators are told in chat at login too. Report it with the line and your mod list.

More lines can come up in chat. `Could not connect to` names a mod whose version Chapters does not know, or does not support: see [the versions that work](Limits#versions-of-other-mods). What the line says is off, and the rest of Chapters works.

`Mods that Chapters can only follow in a slower way` is not a failure either: the same content is hidden, and it takes longer. JEI has no official way to list the add-ons that contribute recipes, and EMI none to hide something while the game runs. When a new version of one of them has changed inside, Chapters does the same work with the official part only. Report it, with the version. `Machines of other mods may still make locked recipes` is not a failure: see [Machines that still craft](Limits#machines-that-still-craft).

## I want the server to refuse to start with a lock missing

By default a broken stage file, a script that fails or a lock that is not enforced does not stop the server, and the operators read it in chat at login. The stages of a broken file or script keep the last definition that worked in this world, and their locks are open only when there is none. Once the server runs, the log also sums it up in one warning that starts with `SOME LOCKS ARE OPEN`: read it on the first start, before players join. To stop the server instead, set this in `config/chapters-common.toml`:

```toml
[loading]
	strictLoading = true
```

The crash report names the files and the locks. In single player the world does not open and the game stops. This covers broken files and KubeJS server scripts that fail, also those with a definition to keep, stages that a script or a mod defines in a way Chapters cannot read, and mods that Chapters could not connect to. It does not cover wrong ids inside a good file.

## It worked, then an edit did nothing

KubeJS fires `ServerEvents.loaded` only when the server starts. No reload command runs it again.

Take `defineStage` out of that event and run `/reload`, or restart. `/reload` also picks up datapack JSON edits.

## They have a stage, and another item is still locked

Owning `mypack:tier_early` opens only what that stage lists. Emerald stays locked if it is listed on `mypack:tier_mid` only.

If the item is listed on **several** stages, **any one** of those stages unlocks it, unless an entry says `withStages`: `/chapters why` then puts the other stages under it, after `and`. `/chapters why item <id> <player>` lists them all and marks those the player has. `/chapters info <stage>` says what a stage locks.

If a quest or a script gave the stage, check its id. `iron_age` means `minecraft:iron_age`, not `mypack:iron_age`. The log says `Unknown stage:` with the id, and `/chapters problems` lists it.

A KubeJS `defineStage` with the same id as a datapack file **replaces** the JSON. The item may no longer be on the stage. The log and `/chapters problems` name such a stage when the two are not the same.

## The message or the tooltip should not name the stage

Write `"hidden": true` in the stage to keep that one secret, or turn the option off for all of them in `config/chapters-common.toml`:

```toml
[messages]
	showStageNames = false
	lockedTooltip = false
	lockedIcon = false
	recipeSlotsShowUnlocked = false
```

`showStageNames` is about names, in messages and tooltips. `lockedTooltip` removes the "Locked" line from tooltips, and from Jade. `lockedIcon` removes the padlock from the icon of a locked item. `recipeSlotsShowUnlocked` gives the recipe slots of JEI, EMI and REI back to the viewer: they turn through locked items too, and the tooltip no longer counts. A client reads its own file for the tooltip, the padlock and the recipe slots.

A resource pack can replace the padlock: `assets/chapters/textures/gui/sprites/padlock.png`, 8 x 9 pixels.

## JEI, EMI or REI and the game disagree

- `hideInViewers: false` leaves it visible. Pickup, crafting, or the inventory drop can still be on.
- Gaining a stage that lists the content shows it in JEI and opens the gameplay together.
- A sync was missed: reconnect, or `/chapters add` then `remove` once. See [[Limits]].

## A player cannot join: Chapters is missing or has another version

Chapters must be on the server and on every client, in the same version. NeoForge refuses the connection otherwise. This is also what a player sees who has Chapters and joins a server without it.

## A dropped item is gone

What a lock throws out of the inventory stays on the ground where the player stood, without despawning, until the player or a member of their FTB team can pick it up. What fell into the void comes back when the player may hold it. An item is gone if a machine that ignores the marks of the item collected it, or if a command or a mod cleared the items on the ground. Before you take a stage away from a player, or lock something new on a running server, tell players to put those items in a chest. See [[Limits]].

## `/give` keeps a locked item

`dropFromInventory: false` turns the inventory drop off. Pickup and crafting can still be blocked. Set it back to `true` (the default) if `/give` and loot should be removed.

## An item I let players hold cannot be used

`preventUse` is on by default. Add `preventUse: false` next to `dropFromInventory: false`. See [[Restriction-flags]].

## A lock does nothing for me

No lock applies to a player in creative or spectator. Test in survival.

## A locked fluid can still be placed

`preventTransfer: false` leaves buckets and tanks alone. The default is `true`.

A pipe can place or move it even when the flag is `true`. See [[Limits]].

## A locked dimension can still be entered

`preventTravel: false` on that dimension leaves travel open. The default is `true`.

If the player is already inside and also locked out of the Overworld, Chapters does not move them. See [[Limits]].

## Party stages look wrong

- `syncWithFtbTeams` in `config/chapters-common.toml` defaults to `true`.
- Joining a party **unions** stages onto the party. A player who leaves keeps only their own stages, unless `keepPartyStagesOnLeave = true`, and the party loses what only they had brought, unless `partyKeepsBroughtStages = true`. See [[FTB-integration]].
- `/chapters reload` does not wipe team stages.

## Mekanism chemicals do nothing

- Mekanism is not installed: the lines are kept, and nothing is indexed.
- On Minecraft 26 there is no lock on chemicals: see [[Minecraft-versions]].
- A tube can move a chemical that the player cannot, and a machine can use it. `preventTransfer: false` also turns the player gate off. [[Limits]] lists what is stopped and what is not.
- The entry is a tag that Mekanism does not have. Unknown chemicals and chemical tags are not listed in the log.

## JEI is stale

Reconnect. Keep the same Chapters version on client and server. Toggle `/chapters add` and `remove` once after a big edit. `hideInViewers: false` is a visibility choice, not a full unlock.

## The client crashes on Minecraft 26 with KubeJS

See [[Minecraft-versions]].
