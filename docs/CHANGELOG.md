# Changelog — stillhere

## [1.1.0] - 2026-12-23
### Entity Skins Overhaul (Alpha / Beta 1.7.3 Style)
- Preserved `OUTLINE` completely unchanged (model, texture, translucency, animations).
- Rebuilt & repainted `BLANK_PLAYER`, `NULL_CHUNK`, `REMEMBER`, `old_friend`, and `THE_HOST` in Blockbench using crisp 64×32 flat pixel layouts with zero smooth gradients, minimal emissives, and verified `-Z` facing:
  - `BLANK_PLAYER`: Classic faded Steve skin with sunken hollow black eye sockets and chase/twitch-only glitch tear planes.
  - `NULL_CHUNK`: Pure matte full-black (`#000000`/`#050505`) rigid player/limb void silhouette with harsh 1px static specks.
  - `REMEMBER`: Dusty desaturated Beta Steve rig with hollow 2×2 pitch-black square eyes and zero modern overlay layers.
  - `old_friend`: Classic muted dark-red flannel Alpha/Beta player skin with dim quiet eyes and blocky poppy.
  - `THE_HOST`: Tall austere full-black (`#030303`) silhouette with crisp square white/sky cutouts on face and chest.

### Natural Worldgen Structures (17 Total)
- Registered all 9 existing liminal structures + **8 brand-new structures** in NeoForge 1.21.1 worldgen (`structure/*.nbt`, `worldgen/template_pool/`, `worldgen/structure/`, `worldgen/structure_set/`, and biome tags):
  - `old_cobble_tower`, `abandoned_minecart_line`, `empty_classroom`, `floating_dirt_hut`, `empty_sandstone_hall`, `one_street_town`, `overgrown_greenhouse`, `flooded_cellar_well`.
- Added active proximity & atmospheric hooks in `LiminalStructureManager` plus `/stillhere structure <name>` support for all 17.

### Full 20-Track Stereo Soundtrack & 25 Scary SFX
- Upgraded all 11 short v1.0.0 music tracks (formerly 20–28s) to full 104–146s stereo OGG tracks (preserving `tape_04_sunday.ogg` at 122s untouched).
- Added 8 original full-length stereo tracks: `porch_dog`, `under_the_floor`, `flat_sky`, `cobble_rain`, `someone_watched`, `empty_street`, `last_heart`, `did_you_mean_to`.
- Added 9 sharper horror SFX: `heavy_door_slam`, `neck_snap`, `dog_whimper`, `muffled_crying`, `sprint_steps`, `fuse_pop`, `sub_drop`, `hurt_echo`, `glass_shatter_scare`.

### 3 New Isolated Teleport Dimensions & Events #101–#118 (118 Total)
- **Event `#101` (`The Old House` — `stillhere:old_house`):** Nostalgic twilight island cabin with a classic sitting dog staring at the door; peaceful gift path vs. terrifying blackout provocation path.
- **Event `#102` (`Zero Light` — `stillhere:zero_light`):** Flooded pitch-black subterranean maze hunted by `NULL_CHUNK` as ceiling lamps pop out sequentially toward the glowing exit door.
- **Event `#103` (`Before It Loaded` — `stillhere:before_loaded`):** Floating `3×48` Alpha neon-grass path dissolving behind your heels past motionless Steve silhouettes toward a lone freestanding oak door.
- Added 15 new terrifying events (`#104`–`#118`) and tightened Phase 0–3 pacing in `EventDirector`.

### Conditional Lethality System ("Can Kill, Not Every Time")
- Added `LethalityEngine` with fair 15–30%+ conditional lethal rolls (scaling with `<40%` HP, provocation, ignored warnings, and entity attacks).
- Added 20-minute Post-Death Mercy cooldown after any mod-caused death (0% lethal chance while active).
- Added 7 custom `DamageType` definitions and unsettling death messages (`stayed_too_long`, `looked_straight`, `forgot_way_back`, `opened_the_door`, `left_in_dark`, `wore_face`, `broke_promise`).
- Added Archive Settings config toggles: `allowLethalEvents` (default `ON`) and `deathInventoryMode` (`KEEP_INVENTORY` default, `GRAVE_CHEST`, `VANILLA_DROP`).
- Extended `/stillhere` with `force`, `teleport`, `music`, `lethal <force|status|off|normal>`, and all 17 structures / 20 tracks / 118 events.

## [1.0.0] - 2026-12-22
- Initial release with Events `#1`–`#100`, 6 GeckoLib entities, 9 liminal structures, Event `#87` Whiteout dimension, 4-layer ARG puzzle, Tension Engine, Veil shaders, One-Trick Quit bypass, and sandboxed `stillhere_archive/`.
