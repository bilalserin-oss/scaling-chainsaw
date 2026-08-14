# Racing Demon

A fast, competitive patience race for Android — also known as Nertz or Pounce.
Everyone plays their own deck at the same time onto shared foundation piles in
the middle. First player to empty their demon pile stops the round.

**Phase 1 (this build):** a fully playable single-player round against a
timer-driven AI, on an architecture built for Phase 2's offline two-player mode
over Google Nearby Connections.

## Build

```bash
./gradlew :engine:test      # 57 engine tests
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
```

Requires a JDK 17+ and an Android SDK with platform 35 / build-tools 35 (point
`local.properties` at it with `sdk.dir=...`).

## Rules as implemented

Each player has their own 52-card deck:

- **Demon pile** — 13 cards, top one face up. Empty it to win the round.
- **Work row** — 4 piles, building **down** in **alternating colours**.
  Sequenced runs move between piles as a group. Any card may fill an empty slot,
  though tap-to-play offers the demon card first.
- **Stock** — the remaining 35 cards, turned over three at a time. All three are
  visible but **only the top one is playable**. When the stock runs out it is
  picked up and cycled again, never shuffled.
- **Foundations** — shared, in the middle. An ace starts a pile; it builds up by
  suit to the king. Foundation plays are permanent, and both players race for
  the same piles.

**Round end:** the instant any player empties their demon pile. (A wedged table
where nobody can move is also detected, and scored as it stands, rather than
soft-locking.)

**Scoring:** +1 per card played to a foundation, −2 per card left in the demon
pile. Totals carry across rounds as a match score.

## Architecture

```
:engine   pure Kotlin/JVM — no Android dependencies whatsoever
:app      Jetpack Compose + Material 3, MVVM
```

`:engine` is a plain `kotlin("jvm")` module, so an accidental Android import
won't compile. It holds all the rules and is directly unit-testable.

The core contract is a pure function:

```kotlin
GameEngine.applyMove(state: GameState, move: Move): MoveResult
// -> Applied(newState, events)  |  Rejected(reason, unchangedState)
```

Every player action is a serializable `Move` (`PlayToFoundation`, `MoveToWork`,
`MoveWorkStack`, `FlipStock`). The UI submits moves and never edits state
itself. `GameState`, `Move` and `GameEvent` all round-trip through Kotlinx
Serialization, and dealing is a pure function of a seed.

### Why it's shaped this way

Phase 2 makes one device the authoritative host. Because `applyMove` is pure and
order-dependent, the host can simply validate incoming moves in arrival order
and broadcast the resulting `GameEvent`s — no rules code changes.

Foundation races are already modelled: when two players go for the same
foundation, the loser gets `Rejected(FOUNDATION_OCCUPIED)`, which the engine
distinguishes from an ordinary illegal play. The UI already shakes and flashes
the source pile on rejection, so optimistic-play rollback has somewhere to land.

The AI is split the same way: `AiPlayer.chooseMove(state, playerId, random,
difficulty)` is pure and lives in `:engine`; only the timer lives in the
ViewModel. Difficulty is tick speed *plus* a mistake rate, so a slow opponent
plays worse rather than merely slower.

## Playing

- **Tap a card** to play it — it goes to a foundation if it can, otherwise to the
  best work pile. Tapping a work pile carries its whole sequenced run.
- **Drag** a card or run onto a specific pile when you want to place it yourself.
- **Tap the stock** to turn three.
- Successful plays pulse; refused ones shake and flash red with the reason.
- Slow / Medium / Fast switches opponent difficulty mid-round.

## Status

- Engine, rules, scoring, AI and tests: complete, 57 tests passing.
- APK builds and lints clean (remaining lint warnings are all "a newer version
  of this dependency exists" against deliberately pinned versions).
- Not yet exercised on a device or emulator — the build container has no KVM.
