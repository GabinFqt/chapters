# FTB Quests and FTB Teams

Chapters notices [FTB Library](https://www.curseforge.com/minecraft/mc-mods/ftb-library-forge), [FTB Teams](https://www.curseforge.com/minecraft/mc-mods/ftb-teams-forge), and [FTB Quests](https://www.curseforge.com/minecraft/mc-mods/ftb-quests-forge) when they are installed. Nothing to register. A missing mod just skips that part.

For Stage Reward, Stage Task, and Stage Required you need **FTB Library** and **FTB Quests**. **FTB Teams** is only for shared party unlocks.

---

## Quests

Define the stage first ([[KubeJS]] or [[Stages-datapack]]). The id you type in Quests is that same id, for example `mypack:iron_age`.

| In FTB Quests | What happens | What you type |
| --- | --- | --- |
| **Stage Reward** | Completing the quest grants the stage | The stage id |
| **Stage Task** | The task completes once the player has the stage | The stage id |
| **Stage Required** on a quest or a quest chapter | That quest or chapter stays closed until the player has the stage | The stage id |
| **Stage Barrier** (the block) | It lets a player through once they have the stage | The stage id |

"Quest chapter" here is FTB's folder of quests. It is not a Chapters stage. The value you type into Stage Required is still a stage id like `mypack:iron_age`.

---

## Party sharing

On by default when FTB Teams is installed.

A party shares stages. One member claims a Stage Reward, runs `/chapters add`, or calls `PlayerStages.of(player).add(...)`, and the other online members get it too. The recipe viewers and the inventory drop update for them as well.

A solo player keeps stages on their own personal team until they join a party.

| Moment | What Chapters does |
| --- | --- |
| Player **joins** a party | The party gains the union of its stages and the stages the player had. Everyone online in the party sees the combined set. A stage whose `requires` the party lacks is [held back](#stages-that-require-others) |
| Player **leaves** a party | They keep their own stages, not what the others earned: see [below](#what-a-leaving-player-keeps). The party loses [what only they brought](#what-the-party-keeps). Later grants on either side stay separate |
| First login after you **add** FTB Teams to an old world | Stages that player already had move onto their personal team. They are not dumped into a party |

`/chapters reload` re-reads datapack JSON and server scripts. It does not clear stages stored on teams. Use FTB Teams' own commands to wipe team stages.

A stage marked [`global`](Stages-datapack#a-stage-for-the-whole-server) belongs to no party: whoever gets it, also as a team reward, gives it to the whole server.

### What a leaving player keeps

A player who leaves, or is kicked, keeps:

- The stages they had when they joined
- The stages they were given themselves in the party: a Stage Reward they claimed, `/chapters add` on them, a script that adds to them. This counts even when the party already had the stage

Not kept: what the other members earned, a stage that the party has lost since, and a stage given to the whole team, such as an FTB Quests reward set as a **team reward**. FTB Quests does the same with quest progress, so the player can earn the rest again.

To let them leave with a copy of all the stages of the party, set this in `config/chapters-common.toml`. One visit to an advanced party then unlocks everything it has.

```toml
[ftb]
	keepPartyStagesOnLeave = true
```

This was the default in Chapters 1.9. A config file that already has the option keeps its value.

You can change the option at any time: it is read when a player leaves. Stages earned in a party before Chapters 1.9 (2.10 on Minecraft 26) were not recorded as anybody's own, so for those parties only the stages from before the party count.

### What the party keeps

From 1.10, a stage that a player had **before** they joined leaves the party with them. Otherwise one visit of an advanced player would open everything they have, for good. The party keeps:

- Every stage that it was given while they were there, whoever earned it. This counts even for a stage that the visitor had brought: once a member earns it too, it belongs to the party
- A stage that another member brought as well
- A stage that one of its other stages requires

The same goes for a player who is kicked, also while offline, and for the player who created the party. An item that is locked again then leaves the inventory of the members, as after any lost stage. A stage that the party had before 1.10 stays.

To let the party keep everything, as before 1.10:

```toml
[ftb]
	partyKeepsBroughtStages = true
```

It is read when a player leaves. An FTB Quests reward set as a **team reward** says nothing when the party already has the stage, so it does not make a brought stage the party's own.

### Stages that require others

A stage with `requires` ([[Stages-datapack]], from 1.10) is refused while the **team** lacks one of the stages it names. This holds for a Stage Reward, for a Stage Reward set as a team reward, for `addTeamStage` of the API, and for another mod that writes to the team. The log says `Stage ... was not given to ...: it requires ...`.

- A refused reward is spent. Make the quest depend on the quest that gives the first stage.
- A team that loses a required stage keeps the stages that came after it.
- A player who joins cannot bring a stage while the party lacks one that it requires. It is held back, and they have it again when they leave. Whoever creates a party brings all they have.
- One case is not covered: a mod that writes to a team while none of its members is online.

### Turn party sharing off

`config/chapters-common.toml`:

```toml
[ftb]
	syncWithFtbTeams = false
```

The default is `true`. Set `false` **before** a world matters to you. Turning it on later moves each player's stages onto their personal team at their next login. Turning it off later does not copy team stages back to the players: they only keep what is in their own store, which is usually nothing.

With `false`, or with FTB Teams absent, each player has their own stages. Stage Reward, Stage Task, and Stage Required still work.

Restriction flags do not change with this config. See [[Restriction-flags]].

---

## Custom Reward

Use this when a Stage Reward is not enough: grant only if another stage is already there, pick between two stages, send a message.

In the quest editor, add a **Custom** reward and copy its id. Put that id in the script.

```js
// kubejs/server_scripts/ftbquests_chapter_reward.js
const CUSTOM_REWARD_ID = '0000000000000000' // paste the copied reward id

if (typeof FTBQuestsEvents !== 'undefined') {
  FTBQuestsEvents.customReward(CUSTOM_REWARD_ID, event => {
    const stages = PlayerStages.of(event.player)

    if (!stages.has('mypack:tier_early')) {
      stages.add('mypack:tier_early')
      event.player.tell('Early game unlocked.')
      return
    }

    stages.add('mypack:tier_mid')
    event.player.tell('Mid game unlocked.')
  })
}
```

With party sharing on, the grant still reaches the whole party.

Sample in the repo (same shape, placeholder id):

- [on `main`](https://github.com/GabinFqt/chapters/blob/main/examples/kubejs/server_scripts/ftbquests_chapter_reward.js)
- [on `26`](https://github.com/GabinFqt/chapters/blob/26/examples/kubejs/server_scripts/ftbquests_chapter_reward.js)
