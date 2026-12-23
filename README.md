# stillhere (v1.1.0)

A Minecraft **1.21.1 NeoForge** psychological horror & ARG mod with an inverted emotional arc — beginning in oppressive, terrifying hostility before slowly collapsing into overwhelming guilt, nostalgia, and existential loneliness.

> *"When you stop watching, I am just math in the dark."*

---

## What's New in v1.1.0
- **Old-Minecraft Entity Skins Overhaul:** Redesigned `BLANK_PLAYER`, `NULL_CHUNK`, `REMEMBER`, `old_friend`, and `THE_HOST` in crisp Alpha/Beta 1.7.3 64×32 pixel layouts (minimal emissives; `OUTLINE` preserved untouched).
- **17 Naturally Spawning Worldgen Structures:** All 9 original liminal structures + **8 brand-new structures** (`old_cobble_tower`, `abandoned_minecart_line`, `empty_classroom`, `floating_dirt_hut`, `empty_sandstone_hall`, `one_street_town`, `overgrown_greenhouse`, `flooded_cellar_well`) registered with real `.nbt` templates, `template_pool`, `structure`, `structure_set`, and biome tags.
- **Full 20-Track Stereo Soundtrack + 25 Scary SFX:** Upgraded all 11 short v1.0.0 tracks to full 1.5–2.5+ minute stereo OGGs (preserving `tape_04_sunday.ogg`'s real reversed whisper & spectrogram untouched) + **8 brand-new original tracks** (`porch_dog`, `under_the_floor`, `flat_sky`, `cobble_rain`, `someone_watched`, `empty_street`, `last_heart`, `did_you_mean_to`) + **9 sharper horror SFX**.
- **3 New Isolated Teleport Dimensions (Setpieces #2–#4):**
  - **Event `#101` — `The Old House` (`stillhere:old_house`):** Twilight island cabin with a classic tamed dog sitting silently at the door (`HE NEVER MOVED.`). Peaceful vs. heartbreaking provocation paths.
  - **Event `#102` — `Zero Light` (`stillhere:zero_light`):** Flooded pitch-black subterranean corridor hunted by `NULL_CHUNK` as ceiling lamps pop out one by one.
  - **Event `#103` — `Before It Loaded` (`stillhere:before_loaded`):** Lonely `3×48` Alpha grass bridge floating over milky-blue void, vanishing block-by-block behind your heels toward a lone freestanding oak door.
- **118 Total Horror Events (`#1`–`#118`):** Added **15 new terrifying events (`#104`–`#118`)** and tightened Phase 0–3 horror pacing.
- **Conditional Lethality System ("Can Kill, Not Every Time"):** Eligible catches roll a fair 15–30%+ lethal chance (scaling with `<40%` HP, provocation, or ignored warnings), backed by **7 custom unsettling death messages**, a **20-minute Post-Death Mercy cooldown**, and **Keep Inventory / Grave Chest / Vanilla Drop** protection.

---

## Core Design
- **Inverted Emotional Arc:**
  - **Days 1–3 (Phases 0–1):** Aggressive, terrifying early escalation — Snaps, Broken-Script reality tears, ceiling ambushes, door slams, peripheral stalking, Event `#87` (`Whiteout`), `#101` (`The Old House`), and `#102` (`Zero Light`).
  - **Mid-Game (Phase 2):** The mask cracks into clinging, memory replays, dynamic Pause/Quit button pleas, `#103` (`Before It Loaded`), and accelerating World Corruption.
  - **Late-Game (Phases 3–4):** Jumpscares taper into devastating quiet, existential dread, and overwhelming guilt (`#95`–`#100`, `#118`, culminating in `#100 The Last Witness`).
  - **Ending (Phase 5 — Closure):** Un-corrupted golden morning with a choice between **Leave the Lights On** (calm haunted survival) or **Archive & Stop** (peaceful meadow ending).
- **6 Custom GeckoLib 4.8.4 Entities:** `OUTLINE`, `BLANK_PLAYER`, `REMEMBER`, `NULL_CHUNK`, `old_friend`, and `THE_HOST` (non-killable with swords).
- **Veil 1.2.1 Post-Processing Shaders:** Scanline screen tearing, RGB chromatic split, strobe/monochrome flash, milky Beta whiteout fog, progressive Stage 0–4 desaturation & vignette.
- **4-Layer ARG Puzzle:** Acrostic signs (`NO ONE IS COMING BACK`), 5-bit missing-torch binary coordinates, `tape_04_sunday` audio/spectrogram cipher, sandboxed `stillhere_archive/` notes, and Book & Quill closure to `the_host`.

---

## Safety & Accessibility Guardrails (Non-Negotiable)
- **Strict Filesystem Sandbox:** Optional ARG file drops are strictly confined to `<game_dir>/stillhere_archive/`. Nothing outside the game directory is ever touched.
- **One-Trick Quit Bypass:** Theatrical "don't leave" / Fake Quit screens only intercept the **first** Quit attempt per trigger. Clicking Quit a second time, pressing `Alt+F4`, or closing the window **always** saves and exits cleanly.
- **Archive Settings (In-Game Config):**
  - **Pace Preset:** `Standard Fast Burn` (~2.5–3.5 hrs, default), `90-Minute Rush`, `Slow Burn` (~12 hrs), `Museum/Peaceful` (disables acute Snaps & lethality).
  - **Allow Lethal Events:** Default `ON` (toggle `OFF` to cap all damage strictly non-lethal at half a heart).
  - **Keep Inventory on Mod Death:** `KEEP_INVENTORY` (default), `GRAVE_CHEST` (safe chest at spawn/bed), or `VANILLA_DROP`.
  - **Streamer / Privacy Mode**, **Photosensitivity / Flash Guard**, and **Archive File Output**.

---

## Requirements & Installation
- **Minecraft:** `1.21.1`
- **Mod Loader:** NeoForge `21.1.268` (or any `21.1.x`)
- **Required Dependencies:**
  - [GeckoLib 4.8.4](https://modrinth.com/mod/geckolib) (NeoForge 1.21.1)
  - [Veil 1.2.1](https://modrinth.com/mod/veil) (NeoForge 1.21.1)
- **Recommended Companion Pack (for authentic nostalgia atmosphere):**
  - [Nostalgic Tweaks](https://modrinth.com/mod/nostalgic-tweaks), [Polytone](https://modrinth.com/mod/polytone), [EMF](https://modrinth.com/mod/entity-model-features) & [ETF](https://modrinth.com/mod/entitytexturefeatures)
  - Resource Packs: [Golden Days Base](https://modrinth.com/resourcepack/golden-days) + [Golden Days Alpha](https://modrinth.com/resourcepack/golden-days-alpha) + Vanilla Programmer Art

---

## Developer & Testing Commands
Requires operator permission level 2:
- `/stillhere status` — Print all 5 meters, phase, corruption stage, lethality state, and Post-Death Mercy timer.
- `/stillhere meter <terror|ache|guilt|cling|corruption> <0-100>` — Set any meter.
- `/stillhere stage <0-4>` / `/stillhere phase <0-5>` — Jump directly to any corruption stage or story phase.
- `/stillhere event <1-118>` or `/stillhere force <1-118>` — Trigger any of the 118 events immediately.
- `/stillhere teleport <whiteout|old_house|zero_light|before_loaded|exit>` — Enter or exit any teleport setpiece dimension.
- `/stillhere spawn <outline|blank_player|remember|null_chunk|old_friend|the_host>` — Spawn any entity.
- `/stillhere structure <name>` — Build any of the 17 liminal/worldgen structures.
- `/stillhere music <track>` — Play any of the 20 soundtrack tracks.
- `/stillhere lethal <force|status|off|normal>` — Inspect Post-Death Mercy timer or override lethal rolls for testing.
- `/stillhere archive [drop|clear]` / `/stillhere closure [open|lights_on|archive_stop]` / `/stillhere reset`.

---

## Building from Source
Requires **Java 21** (pinned automatically via `gradle.properties` / toolchain):
```bash
./gradlew build
```
Output JAR: `build/libs/stillhere-1.1.0.jar`

## License
All Rights Reserved.
