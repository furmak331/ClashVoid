# ClashVoid roster (launch 8)

Design goals for the launch deck:

- **Every card answers one question** ("how do I break a core?", "how do I stop a swarm?").
- **Every card has at least two counters**, so no single card wins a match on its own.
- **One sight rule touches most of the deck.** Smoke blinds ranged units, turrets and cores,
  while melee fights point-blank inside it and Void Strike ignores it. That single rule creates
  most of the deck's counter-play.
- **Average cost 3.6**, the comfortable middle for a 10-charge economy.

Units: 1 tile = 1,000 milli-tiles. DPS = damage ÷ hit speed. Ranges are gaps (edge to edge).

## The cores

| Core | HP | Damage | Hit speed | Range | Notes |
|---|---|---|---|---|---|
| Side Core ×2 | 3,000 | 100 | 0.8 s (125 DPS) | 6.5 tiles | One per lane. Losing it gives the enemy a crown. |
| Void Core | 4,800 | 110 | 1.0 s (110 DPS) | 6.0 tiles | Sleeps until it's hit or a side core falls. Losing it is a 3-crown knockout. |

Cores outrange every troop (a test enforces this), so slow approaches get punished unless something
covers them, which is exactly the job smoke does.

## The cards

### Rampart · Breaker · 5
HP 3,400 · 210 dmg every 1.5 s (140 DPS) · range 1.2 · speed 0.7 tiles/s · **structures only**

- **Why it's here:** the win condition. Every lane battler needs a unit whose job is to reach a
  core and hit it, and this one soaks core fire while your damage dealers follow.
- **Smoke synergy:** Veil in front of a Side Core lets Rampart walk the last 6 tiles unseen.
- **Countered by:** Wasp Drones (high DPS), Kestrel, Spire (pulls it off course).
- **V2 kit:** *Siege Mode* ult, double damage to structures for 5 s.

### Kestrel · Striker · 3
HP 850 · 170 dmg every 1.1 s (155 DPS) · range 0.9 · speed 1.8 tiles/s (very fast)

- **Why it's here:** the fast punisher. It dives ranged units left unguarded and starts counter-pushes.
- **Smoke synergy:** melee isn't blinded point-blank, so Kestrel fights normally inside smoke.
- **Countered by:** Wasp Drones, Spire, Ember splash.
- **V2 kit:** *Dash*, a short burst through the front line that ignores collisions.

### Wasp Drones · Striker · 3
4 × (HP 190 · 55 dmg every 1.0 s) = 220 DPS spread · range 0.7 · speed 1.4 tiles/s

- **Why it's here:** the anti-tank answer, and it tests swarm spawning and splash in the engine.
- **Countered by:** Ember (splash), Void Strike, the cores themselves.
- **V2 kit:** drones that touch a smoked enemy reveal it briefly.

### Lark · Recon · 4
HP 620 · 175 dmg every 1.3 s (135 DPS) · range 5.5 · sight 6.0 · speed 1.0 tiles/s

- **Why it's here:** long-range pressure, and the card smoke was designed against.
- **Smoke interaction:** completely shut down beyond arm's reach. Smoke forces her to walk into close range.
- **Countered by:** Veil, Kestrel, Void Strike.
- **V2 kit:** *Recon Pulse*, which reveals units inside smoke for 3 s.

### Ember · Recon · 4
HP 700 · 120 dmg every 1.6 s, **splash 1.2 tiles** · range 4.5 · speed 1.0 tiles/s

- **Why it's here:** the answer to swarms, and the second ranged unit, so smoke has two targets.
- **Countered by:** Kestrel, Veil, Rampart (she can't kill it fast enough).
- **V2 kit:** *Flash*, which blinds enemies facing the burst for 1.5 s.

### Spire · Anchor · 4
Building · HP 1,100 · 95 dmg every 0.9 s (106 DPS) · range 5.5 · lasts 30 s · **troops only**

- **Why it's here:** the defensive anchor. Placed in the middle, it pulls Rampart away from your cores.
- **Smoke interaction:** a turret that's blind in smoke, the clearest demo of the mechanic.
- **Countered by:** Veil, Void Strike, Rampart (tanks it).
- **V2 kit:** *Tripwire*, a line that slows and reveals whoever crosses it.

### Veil · Control · 2
Smoke · radius 2.5 tiles · lasts 8 s · can be placed anywhere

- **Why it's here:** the signature mechanic. It's cheap because it deals no damage. Its value
  comes entirely from denying sight.
- **Countered by:** Void Strike (hits what's hidden), melee units, simply waiting 8 s.

### Void Strike · Control · 4
Strike · 420 dmg (30% = 126 to structures) · radius 2.5 tiles · lands 0.6 s after the call
· can be placed anywhere

- **Why it's here:** the counter to smoke and swarms. It needs no line of sight, and the 0.6 s
  warning circle gives the opponent a tiny window to react.
- **Countered by:** spreading units out, tanks that shrug it off.

## Counter web

| If they play… | Answer with… |
|---|---|
| Rampart | Wasp Drones, Kestrel, Spire |
| Kestrel | Wasp Drones, Spire |
| Wasp Drones | Ember, Void Strike |
| Lark | Veil, Kestrel |
| Ember | Kestrel, Veil |
| Spire | Veil, Void Strike, Rampart |
| Veil | Void Strike, melee |
| Void Strike | spread out; Rampart soaks it |

All numbers live in `engine/.../content/Roster.kt`. In Milestone 3 the `agents.json` balance feed
can override them without an app update.
