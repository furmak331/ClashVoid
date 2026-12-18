# ClashVoid

A real-time lane battler for Android: drop agents into two lanes, manage your charge, break the
enemy's cores. The twist is tactical-shooter utility done for real: **smoke actually blocks line of
sight**, so a turret can't shoot what it can't see.

100% Kotlin · Jetpack Compose · a deterministic, Android-free game engine with 70+ unit tests.

> **Status: Milestone 1 of 3 (V1).** The battle engine is complete and tested. The app currently
> opens an *Engine Lab* screen that shows the roster and runs an on-device determinism benchmark.
> The playable arena arrives in Milestone 2.

---

## Architecture

```
screen refresh ─► withFrameNanos            (Milestone 2: the game screen's frame loop)
          │
          ▼
BattleViewModel.onFrame(t)                  (Milestone 2: fixed-step accumulator)
          │  while (bank ≥ 50 ms) world.step(commands)
          ▼
:engine  ── plain Kotlin/JVM, zero Android dependencies (enforced by the build) ──────────────
  World.step():  timers → charge → commands → grid → DECIDE (frozen state) → RESOLVE → cleanup
          │                                  │
          ▼                                  ▼
  WorldSnapshot (immutable)            GameEvent list (hits, crowns, …)
          │
          ▼
:app  ── Compose UI (Canvas arena + HUD in Milestone 2), Room/DataStore/sync in Milestone 3
```

| Module | What it is | Depends on |
|---|---|---|
| `:engine` | The whole game simulation: rules, roster, targeting, line of sight, scoring | Kotlin stdlib only |
| `:app` | Android app: Activity, Compose UI | `:engine`, AndroidX |

## Run it

1. Open the `ClashVoid` folder in a current Android Studio and let Gradle sync
   (first sync downloads Gradle 9.9.4, AGP 9.5.3 and Kotlin 2.4.21).
2. Pick the **app** run configuration and an emulator (API 26+), then press Run.
3. Tap **Run 2 matches · seed 42** to watch the engine simulate two full 3-minute matches on the device
   and confirm they end in the identical state.

Tests:

```bash
./gradlew :engine:test              # the engine suite (pure JVM, runs in about a second)
./gradlew :app:testDebugUnitTest    # the app's plain-Kotlin helpers
```

## Engine design in five rules

1. **Fixed tick.** The simulation advances in 50 ms steps (20 per second), independent of the frame rate.
2. **Deterministic.** Same seed + same commands = the same match, bit for bit: whole-number math,
   our own seeded RNG, stable iteration order, ties broken by id. Verified tick by tick in tests.
3. **Decide, then resolve.** Every unit decides from the same frozen state, then all damage lands at
   once, so trades never depend on list order.
4. **One sight rule.** You see a target if it's within arm's reach, or no smoke circle crosses the
   line between you (exact integer segment–circle test, no square roots).
5. **Read-only outside.** The engine's state is mutable inside the module and exposed only as
   immutable snapshots and events.

## Roster

| Card | Role | Cost | One line |
|---|---|---|---|
| Rampart | Breaker | 5 | Slow tank that only attacks structures |
| Kestrel | Striker | 3 | Very fast melee assassin |
| Wasp Drones | Striker | 3 | Four fast drones; shred tanks, melt to splash |
| Lark | Recon | 4 | Long-range marksman; blinded by smoke |
| Ember | Recon | 4 | Splash damage around her target |
| Spire | Anchor | 4 | Turret for 30 s; pulls breakers |
| Veil | Control | 2 | Smoke that blocks line of sight for 8 s |
| Void Strike | Control | 4 | Delayed area blast; hits what hides in smoke |

Details and counter-play: [`docs/ROSTER.md`](docs/ROSTER.md).
How the engine works, with complexity and interview Q&A: [`docs/M1-ENGINE-GUIDE.md`](docs/M1-ENGINE-GUIDE.md).

## Roadmap

- **Milestone 1 (done):** Gradle setup, deterministic 20 Hz engine, roster, line-of-sight smoke, engine tests.
- **Milestone 2:** Compose `Canvas` arena with interpolation, 4-card hand HUD, rule-based AI opponent.
- **Milestone 3:** Room + DataStore, offline-first `agents.json` balance sync, TalkBack actions, ViewModel and Compose UI tests.
- **V2 (`v2-showcase` branch):** flashes, dashes, tripwires, recon; ult economy; replay scrubber; look-ahead AI; shaders, haptics, benchmarks.

## Original IP

All characters, names, stats and art are original. ClashVoid is inspired by lane-battler card
games and tactical shooters, and is not affiliated with or endorsed by any game studio.
