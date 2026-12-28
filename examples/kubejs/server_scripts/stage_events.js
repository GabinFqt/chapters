// Chapters sample: react when a player gains or loses a stage, and ask what is locked.
//
// These events fire whatever caused the change: /chapters, a script, an FTB Quests reward, a party join.
// With FTB Teams, every online member of the party gets one event. Nothing fires at login.

console.info('[chapters] stage_events.js loaded')

// Outside any event, so an edit applies on /reload.
ChaptersEvents.defineStage('mypack:iron_age', ['minecraft:iron_ingot'])
ChaptersEvents.defineStage('mypack:diamond_age', ['minecraft:diamond'])

// One stage: put its id first.
ChaptersEvents.stageAdded('mypack:iron_age', (event) => {
  event.player.tell('The iron age begins.')

  const stages = PlayerStages.of(event.player)
  if (stages.isLocked('minecraft:diamond')) {
    event.player.tell(`Diamonds need: ${stages.unlockedBy('minecraft:diamond').join(' or ')}`)
  }
})

// Every stage.
ChaptersEvents.stageRemoved((event) => {
  console.info(`${event.player.name.string} lost ${event.stage}${event.fromTeam ? ' with the party' : ''}`)
})
