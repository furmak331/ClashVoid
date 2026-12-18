# Milestone 1 study guide: the ClashVoid engine

Read this once with the code open beside it. Each section names the file it explains.

---

## 0. The 30-second version (say this in the interview)

> "The game engine is a plain Kotlin module with no Android dependency, so the build itself
> guarantees the separation. It runs a fixed 20 Hz simulation: on every 50 ms tick, each unit picks
> a target and an action from the same frozen state, then all damage lands at once. Everything is
> whole-number math with our own seeded random generator, so the same seed and the same inputs
> replay identically. I test that by fingerprinting the whole world on every tick. The signature
> mechanic, smoke, is an exact integer segment–circle intersection: ranged units and turrets can
> only target what they can see."

---

## 1. Code map

| File (under `engine/src/main/kotlin/com/clashvoid/engine/`) | What it does | Concepts to know |
|---|---|---|
| `Rules.kt` | Every timing rule: tick = 50 ms, match = 3,600 ticks, charge rates | `object`, `const val` |
| `math/Vec.kt` | Integer point, squared distance, `stepToward`, integer square root | `data class`, operator overloading, Newton's method |
| `math/Geometry.kt` | `segmentIntersectsCircle`: the smoke test | dot and cross products |
| `math/DeterministicRandom.kt` | SplitMix64 generator + Fisher–Yates shuffle | bit operations, unsigned literals |
| `content/CardDefinition.kt` | The data model: `CardId`, `Role`, `CombatStats`, `CardKind` | `value class`, `sealed interface`, `init`/`require` |
| `content/Roster.kt` | The 8 cards and the 2 core types (plain data) | `object`, named arguments |
| `sim/Team.kt`, `sim/Arena.kt` | Teams, arena size, river, deploy zones, bridge pathing | `enum class`, `when` |
| `sim/Entity.kt` | The mutable runtime bodies (+ `Smoke`, `PendingStrike`) | `internal` |
| `sim/Visibility.kt` | `canSee`, the single sight rule | |
| `sim/SpatialGrid.kt` | Uniform grid for "who's near me?" | broad phase / narrow phase |
| `sim/PlayerState.kt` | `CardCycle` (hand + queue) and charge | `ArrayDeque` |
| `sim/Commands.kt` | `Command`, `GameEvent`, `MatchResult` | sealed hierarchies |
| `sim/MatchConfig.kt`, `sim/WorldSnapshot.kt` | Inputs in, read-only views out | default arguments |
| `sim/StateHasher.kt` | 64-bit FNV-1a fingerprint of the world | |
| `sim/World.kt` | **The heart:** the `step()` pipeline | |
| `demo/DemoMatch.kt` | Scripted players for tests and the benchmark (not the real AI) | |

The app side (`app/src/main/java/com/clashvoid/app/`): `MainActivity` (host), `ui/theme/Theme.kt`
(color tokens), `lab/EngineLabScreen.kt` (Compose UI), `lab/CardText.kt` and
`lab/EngineBenchmark.kt` (plain Kotlin, unit-tested).

---

## 2. One tick, step by step (`World.step`)

1. **Timers count down.** That covers landing timers, weapon cooldowns, building lifetimes, smoke
   and strike fuses. This runs *before* commands, so something deployed on tick *t* gets its full
   timer: a troop dropped on tick *t* acts on tick *t* + 20, exactly 1 second later.
2. **Charge regenerates.** +1 progress per tick (+2 in the final minute); 56 progress = 1 charge.
3. **Commands apply.** Each one is checked (in hand? affordable? in bounds? legal side of the river?).
   If it passes, the player pays, the card cycles, and the effect appears. A rejected command
   produces a `CommandRejected` event and changes nothing.
4. **The grid is rebuilt** so proximity questions are fast. O(n).
5. **Decide.** Every living, landed, awake entity picks a target, then one action:
   *attack* (target in range, weapon ready), *hold* (in range, cooling down) or *move*
   (toward its target, or down its lane). Decisions read **only** start-of-tick state.
6. **Resolve.** Attacks, then landing strikes, then movement. Damage goes before movement so
   splash hits the same positions the decisions saw.
7. **Clean up.** Remove anything at 0 HP, award crowns, wake the Void Core if its side core fell,
   check for a knockout (both Void Cores on the same tick = draw).
8. **Advance the clock** and check for time up.

Why split *decide* and *resolve*? If units acted one by one, the unit that happened to come
first in the list could kill its rival before the rival swung back. With decide → resolve,
two units that kill each other on the same tick **both** die, whatever their order. A test checks this.

---

## 3. Data structures and their costs

| Structure | Where | Why this one | Cost |
|---|---|---|---|
| `LinkedHashMap<Int, Entity>` | `World.entities` | O(1) lookup by id **and** insertion-ordered iteration (= id order) | get / put / remove O(1) |
| Uniform grid: `Array<MutableList<Entity>>`, 6 × 11 cells of 3 × 3 tiles | `SpatialGrid` | Broad phase for targeting and splash | rebuild O(n); query O(c + k) |
| `ArrayDeque` + a 4-slot `MutableList` | `CardCycle` | Hand + queue; play = take from the front, add to the back | play O(1) |
| Immutable `data class`es (`Vec`, the views) | everywhere | Values that are safe to share between threads and layers | — |
| Sealed hierarchies (`CardKind`, `Command`, `GameEvent`, `Decision`) | content, sim | The compiler checks that every case is handled | — |
| Whole-number fixed-point math (`Int` positions, `Long` products) | `Vec`, `Geometry` | Exact and identical on every device | O(1) |

**Per tick:** O(n) to rebuild the grid, plus for each of n entities one grid query (c cells,
k candidates) and up to S smoke checks per candidate: O(n · (c + k·S)). With n ≈ 40 and S ≤ 3
that's tiny. **Measured:** about 3 µs per tick on a desktop-class JVM; a full 3-minute match
simulates in about 10 ms. The Engine Lab screen measures your phone.

**Worst case (say it before they ask):** if every unit crowds into one cell, the grid degrades to
O(n²) brute force. The fixes are smaller cells, a unit cap, or a quadtree for heavily clustered data.

**Why a grid and not a quadtree?** Units are similar sizes on a small, fixed arena and move every
tick. That's the textbook case for a flat grid: simpler, cache-friendly, and cheap to rebuild.
A quadtree wins when objects cluster unevenly across a large world.

---

## 4. Line of sight, derived (`Geometry.kt`)

```
            C (smoke center)
            |
            | h = perpendicular distance
            |
  A --------P------------------ B
 shooter                      target
```

1. `dot = AC · AB` tells us where P, the closest point on the line, falls.
   - `dot ≤ 0` → P is before A, so the closest point is **A**.
   - `dot ≥ |AB|²` → P is past B, so the closest point is **B**.
   - otherwise P lies between them.
2. Endpoint cases: compare `|AC|²` (or `|BC|²`) with `r²`.
3. Middle case: `cross = AB × AC` equals twice the triangle's area, and area = base × height / 2,
   so `h = |cross| / |AB|`. Instead of dividing, square both sides:
   **blocked if `cross² ≤ r² · |AB|²`**.

There's no square root and no float. Every term fits in a `Long`: the largest is about
(1.35 × 10⁹)² ≈ 1.8 × 10¹⁸, under the 9.2 × 10¹⁸ limit. A smoke that exactly touches the line
counts as blocking (`≤`). Cost: O(1) per smoke.

---

## 5. Determinism checklist

The rules:
1. Time only moves when `step()` is called. There's no clock inside the engine.
2. All randomness comes from one seeded `DeterministicRandom`.
3. All math uses whole numbers.
4. Iteration order is fixed (by id), and every tie is broken by id.

The traps those rules avoid:
- **Floats** can round differently across CPUs, JITs and compilers → `Int`/`Long` only.
- **`kotlin.random.Random(seed)`** only promises the same sequence within one Kotlin version →
  we own SplitMix64, and a test pins it to the published reference values.
- **`HashMap` order** isn't guaranteed → `LinkedHashMap`, plus explicit id tie-breaks.
- **Wall-clock time** inside the simulation → time *is* the tick counter.
- **Order-dependent combat** → the decide/resolve split.

How it's proven: `DeterminismTest` plays the same scripted match twice and compares the 64-bit
fingerprint after **every one of the 3,600 ticks**. The Engine Lab screen repeats the check on a
real phone.

---

## 6. Targeting and sight rules (`World.chooseTarget`, `Visibility.kt`)

- **Legal target:** alive, on the other team, and allowed by the attacker's `TargetFilter`
  (`ANY`, `TROOPS_ONLY` for cores and turrets, `STRUCTURES_ONLY` for Rampart).
- **Lock-on:** keep hitting your current target while it's in range and visible.
- **Otherwise:** pick the nearest visible legal enemy within sight range; ties go to the lowest id.
- **Visible:** the gap is ≤ 1.5 tiles (arm's reach), *or* no smoke crosses the line between you.
- **Gap** = distance between centers minus both radii, so a big core and a small drone use the same rule.

The design result: smoke hides a push at range, but the fight at the core's base is point-blank
and visible. Smoke is strong without being a win button.

---

## 7. Movement: the bridge state machine (`Arena.nextWaypoint`)

1. Same side as the goal → walk straight at it.
2. On a bridge → keep going until you step off on the goal's side.
3. Lined up with a bridge → step onto it.
4. Otherwise → walk along your bank to the nearest bridge.

Bank waypoints sit **1 unit past** each bank, so reaching one always switches to the next rule
and no unit can stall on its own waypoint. `PathingTest` walks four trips and asserts that every
point inside the river lies on a bridge.

---

## 8. The charge economy (`PlayerState.regenerate`)

You start at 5, the maximum is 10, and +1 arrives every 56 ticks (2.8 s), twice as fast in the
final minute. Progress is a whole number of banked ticks, so there's no fractional charge. A full
bar banks nothing ("leaking"), which is the economy's built-in pressure to keep playing cards.

---

## 9. How the tests are organized (70 engine tests + 4 app tests)

| Test class | Covers |
|---|---|
| `IntegerSqrtTest`, `VecTest` | integer square root, stepping, overflow safety |
| `LineOfSightTest` | every geometric case of the smoke check |
| `DeterministicRandomTest` | reference values, repeatability, shuffle is a permutation |
| `RosterTest` | 8 unique cards, healthy average cost, every role present, cores outrange troops, bad data rejected |
| `ChargeTest`, `CardCycleTest`, `CommandValidationTest` | economy, hand cycling, every reason a command is rejected |
| `CombatTest` | targeting, landing delay, hit speed, **smoke blinds turrets**, point-blank sight, strikes, splash, lifetimes, simultaneous kills |
| `PathingTest`, `SpatialGridTest` | bridge-only crossing; grid matches brute force on 500 random queries |
| `WinConditionTest` | crowns, waking the Void Core, knockouts, double knockout = draw, time up |
| `DeterminismTest` | identical fingerprints on every tick; demo matches are real fights |

Techniques worth mentioning:
- **Sandbox matches** (`withCores = false`, unshuffled decks) isolate one rule per test.
- **`internal` test hooks** (`debugPlace`, `debugSetCharge`) are visible to tests in the same
  module and invisible to `:app`.
- **Tests read numbers from the roster**, so rebalancing a card doesn't break them.
- **Mutation check:** disabling the smoke rule makes exactly the two smoke tests fail, which proves
  the tests actually guard the mechanic.

---

## 10. Kotlin features used in Milestone 1

| Feature | What it means | Example in our code |
|---|---|---|
| `val` / `var` | read-only / reassignable | `val id`, `var hp` in `Entity` |
| `data class` | equals/hashCode/toString/copy generated for you | `Vec`, `CombatStats`, `EntityView` |
| `value class` | a zero-cost type-safe wrapper | `CardId(val value: String)` |
| `enum class` | a fixed set of values; can carry properties | `Role(val label)`, `Team.opponent` |
| `sealed interface` + `when` | closed set of types; `when` must cover them all | `CardKind`, `Command`, `GameEvent` |
| `object` | singleton | `Rules`, `Roster`, `Arena` |
| `companion object` | class-level members (like Java `static`) | constants in `DeterministicRandom` |
| `const val` | compile-time constant | `Rules.TICK_MILLIS` |
| `init { require(...) }` | validate data on construction | `CombatStats` rejects impossible stats |
| `T?`, `?.`, `?:`, `let` | nullable type, safe call, default-if-null, run-if-not-null | `target?.position ?: defaultGoal(entity)` |
| smart cast | after a null/type check, the compiler knows the type | `val lifetime = entity.lifetimeTicksLeft` |
| `private set` | public to read, private to write | `World.tick` |
| `internal` | visible only inside this Gradle module | `Entity`, `debugPlace` |
| extension function | add a function to a type from outside | `World.runTicks()` in tests |
| named / default arguments | `f(seed = 7, withCores = false)` | `MatchConfig` |
| lambdas, `it` | small inline functions; `it` = the single parameter | `cards.firstOrNull { it.id == id }` |
| collection operations | `map`, `filter`, `mapNotNull`, `minWithOrNull`, `associateBy`, `none`, `count` | targeting, snapshots |
| ranges | `0..WIDTH`, `lastIndex downTo 1`, `0 until 8` | bounds checks, shuffle |
| operator overloading | `a + b` on your own types | `Vec.plus` |
| unsigned literals, bit ops | `0x9E37…uL`, `xor`, `ushr` | SplitMix64, FNV-1a |
| destructuring | `val (value, time) = measureTimedValue { … }` | `EngineBenchmark` |
| `checkNotNull` | a readable alternative to `!!` | `DemoMatch` |

Nice detail you can mention: `CardCycle` uses Kotlin's own `ArrayDeque.removeFirst()`.
Calling `removeFirst()` on a plain `MutableList` can resolve to the Java 21 method instead, which
doesn't exist on older Android versions and crashes there.

---

## 11. Interview questions and answers

**Q1. Why is the engine a separate module instead of a package inside the app?**
So the boundary is enforced by the build, not by discipline. `:engine` can't import Android at all,
which keeps it fast to test on the JVM, reusable (a server or desktop could run the same code)
and easy to reason about. It's Clean Architecture's domain layer, made physical.

**Q2. The simulation runs at 20 Hz. How does the screen stay smooth at 60 or 120 Hz?**
Fixed timestep with interpolation (Milestone 2). The frame loop banks real time and steps the
engine in fixed 50 ms chunks, then draws positions blended between the previous and current
snapshot by the leftover fraction. The logic stays deterministic and the animation stays smooth.

**Q3. Walk me through the smoke check and its complexity.**
Section 4: dot product to find the closest point, endpoint cases, then `cross² ≤ r²·|AB|²` for the
middle case. O(1) per smoke, O(S) per sight check, all exact integer math with no overflow.

**Q4. What could break determinism, and how do you know it isn't broken?**
Floats, unseeded randomness, `HashMap` order, wall-clock time, order-dependent combat. Each one is
designed out (section 5), and a test compares 64-bit fingerprints on every tick of a full match.

**Q5. Why a uniform grid over a quadtree?**
Similar-sized units, a small fixed arena, everything moves every tick: a grid rebuilds in O(n) and
queries in O(cells + candidates). A quadtree helps when data clusters unevenly across a large space.
Worst case for the grid is everyone in one cell → O(n²); the fixes are smaller cells or a unit cap.

**Q6. Why do units decide first and resolve later?**
So outcomes don't depend on list order. Everyone reads the same frozen state; then all damage
applies at once. Two units that kill each other on the same tick both die.

**Q7. Why `LinkedHashMap`?**
O(1) lookup by id plus a guaranteed iteration order. Ids only increase, so insertion order is id
order, and every loop over entities is deterministic. A plain `HashMap` makes no ordering promise.

**Q8. Why `Long` for squared distances?**
The arena diagonal is about 36,700 milli-tiles, and 36,700² ≈ 1.35 × 10⁹, already over half of
Int's 2.1 × 10⁹ limit. The smoke check multiplies two such numbers (≈ 1.8 × 10¹⁸), which only a
Long holds. Overflow would be silent, so I proved the bound instead of hoping.

**Q9. How do you unit-test a real-time game?**
Make time an input. The engine only advances on `step()`, so a test drops units into a sandbox,
steps an exact number of ticks and asserts HP, targets or events. On top of that: fingerprint tests
for determinism, a brute-force oracle for the grid, and a mutation check for the smoke tests.

**Q10. Kotlin pushes immutability. Why is `Entity` mutable?**
Performance and clarity inside the hot loop: dozens of entities change position, HP and timers
20 times a second. The mutation is contained, though: `Entity` is `internal`, and everything
outside the engine only sees immutable snapshots. That's mutable inside the module, immutable at
its boundary.

**Q11. Why sealed interfaces for `CardKind`, `Command` and `GameEvent`?**
Exhaustive `when`. When V2 adds a new card kind or command, every `when` that doesn't handle it
fails to compile. The compiler finds the places that need updating.

---

## 12. Known limitations (mention them before they're asked)

- No unit collision yet, so units can overlap. Milestone 2 adds a separation pass once there's
  an arena to look at.
- Same-side movement is a straight line; there's no routing around buildings yet (V2 flow field).
- Equal crowns at time up is a draw; there's no overtime yet (V2).
- `DemoScript` is a scripted placeholder, not the AI (Milestone 2).
- Only the primary target of a splash attack produces a `Hit` event.
- The Engine Lab screen keeps its own state; Milestone 2 introduces the ViewModel + StateFlow pattern.
