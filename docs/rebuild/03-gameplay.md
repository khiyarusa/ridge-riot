# 03 — Gameplay maximum

Keep the golden rule: NO air control. Skill = angle before the ramp.
Everything below is offline, earned with coins/gems, no paywall.

## Vehicles & garage
- 12 vehicles, distinct chassis silhouettes + physics (mass, wheelbase,
  center of mass, drivetrain FWD/RWD/AWD, tire type): hatch, pickup, jeep,
  buggy, monster truck, rally car, van, tractor, snowmobile-style, desert
  racer, vintage, moon buggy (low gravity event vehicle).
- Tuning per vehicle, 5 lines x 10 levels: engine, gearbox, tires,
  suspension, aero/weight. Visible effect on car art + measured stat bars.
- Paint shop: body/roof/accent colors, decals, wheel styles, roof cargo,
  driver helmet/outfit. Cosmetics coin sink, zero stat effect.
- Driver: name, rank ladder, avatar pieces, stats card, title badges.

## Terrain & stages
- 8 biomes: meadow, desert, snow, forest/mountain, canyon, coast/beach,
  volcano ash, night neon city outskirts. Each: palette, grip, weather,
  decorations, hazards, goal ladder.
- Terrain features: ramps, bridges, water crossings (drag/splash), ice
  sheets, mud pits, rock fields, destructible crates/barrels, moving
  platforms (late), wind zones, low-gravity zones (event).
- Weather + day/night: rain, snow, dust storm, fog, dawn/noon/dusk/night
  cycle per run seed; grip/visibility effects, all quality-scaled.
- Modes: endless (classic), stage ladder (graded tracks with stars),
  daily challenge (deterministic), weekly challenge, time trial vs ghost,
  coin rush, no-crash survival, hill-climb championship (multi-biome cup).
- Ghost/replay: record inputs+seed, replay best run ghost, share replay
  file offline (export/import), watch replay with camera controls.
- Track editor (late stage): place terrain points/ramps/coins, test drive,
  save/share track code. Bounded scope, same physics.

## Economy & progression
- Coins (run) + gems (achievements/daily/cup only, never purchasable).
- Sinks: vehicles, tuning, cosmetics, biome unlocks, editor packs.
- Fuel + nitro return (v11 parity) as optional mode toggle per stage:
  fuel cans on track, nitro pickup + tuned capacity; classic mode unchanged.
- Achievements 40+, run goals, biome goals, cup trophies, local leaderboard
  (best per biome/mode/vehicle + ghost), stats page with graphs.
- Anti-grind balance: first vehicle in <5 runs, tuning meaningful early,
  late game sinks without wall. Economy simulated in property tests.

## Per-vehicle matrix (stage 03 acceptance)
Each of 12 vehicles: unique silhouette, mass/wheelbase/CoM/drivetrain/tire,
top speed + climb + stability measured on standard test hill, price curve,
tuning effect measured before/after, art variants for paint/wheels/cargo.
No vehicle strictly dominates another at same total spend (simulated).

## Per-biome matrix (stage 04 acceptance)
Each of 8 biomes: palette (13-part), grip, weather set, decorations,
hazards, terrain feature mix, goal ladder (5 goals), ambient audio,
unlock condition, screenshot fa/en day+dusk. Slope/feature density bounds
property-tested so every generated track is traversable by base vehicle.
