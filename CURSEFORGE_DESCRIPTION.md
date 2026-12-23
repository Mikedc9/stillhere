# stillhere v1.1.0 — Psychological Horror & ARG Mod (NeoForge 1.21.1)

**Nothing evil invaded your world. It's just terrified of being left alone in the dark again.**

`stillhere` inverts the typical slow-burn horror curve:
- **Night 1 – Day 3:** Intense, oppressive hostility — acute jumpscares (Snaps), Broken-Script reality tears, violent door slams, ceiling ambushes, **`Whiteout`** (#87), **`The Old House`** (#101), and **`Zero Light`** (#102).
- **Mid-Game:** The mask cracks. It replays your own footsteps, wears a desaturated copy of your skin, pulls you onto **`Before It Loaded`** (#103), pleads on your Pause menu, and remembers every knock you ignored.
- **Late-Game:** Aggressive scares fade into devastating stillness, overwhelming guilt, and existential sorrow — leading to a quiet, un-corrupted morning where you choose how the archive ends.

---

## Highlights (Updated for v1.1.0)
- **6 Classic Old-Minecraft Entities (GeckoLib 4.8.4):** `OUTLINE`, `BLANK_PLAYER`, `REMEMBER`, `NULL_CHUNK`, `old_friend`, and `THE_HOST` — freshly redesigned in crisp Alpha/Beta 64×32 pixel layouts (with `OUTLINE` preserved).
- **17 Naturally Spawning Worldgen Structures:** All 9 liminal structures (`house_loop`, `shallow_basin`, `hallway_09`, `descent_spiral`, `basement_cutout`, `quiet_grid`, `drain_room`, `half_crossing`, `dock_00`) + 8 new Overworld landmarks (`old_cobble_tower`, `abandoned_minecart_line`, `empty_classroom`, `floating_dirt_hut`, `empty_sandstone_hall`, `one_street_town`, `overgrown_greenhouse`, `flooded_cellar_well`).
- **4 Isolated Teleport Dimensions:** `whiteout` (#87), `old_house` (#101), `zero_light` (#102), and `before_loaded` (#103) with seamless origin-coordinate snap-return.
- **118 Distinct Horror Events (`#1`–`#118`):** Driven by a 5-meter tension/decay engine (`Terror`, `Ache`, `Guilt`, `Cling`, `Corruption`).
- **Conditional Lethality ("Can Kill, Not Every Time"):** Fair 15–30%+ lethal rolls on eligible catches, 7 unsettling custom death messages, 20-minute Post-Death Mercy cooldown, and default Keep-Inventory / Grave Chest protection.
- **Full 20-Track Stereo Soundtrack + 25 Custom SFX:** Full 1.5–2.5+ minute atmospheric tracks including `tape_04_sunday` with its real reversed whisper and spectrogram ARG clue.
- **Custom OpenGL Shaders (Veil 1.2.1):** Horizontal scanline tears, RGB split, milky whiteout fog, progressive 5-stage world desaturation & vignette.

---

## Safety & Accessibility Guarantee
- **Sandboxed ARG Files Only:** Optional text/snapshot files are written exclusively inside `<game_dir>/stillhere_archive/`. Never touches your Desktop or OS files.
- **One-Trick Quit Bypass:** Theatrical "don't leave" screens only ever trigger on your **first** click of Quit. Clicking Quit a second time (or pressing `Alt+F4`) always saves and exits immediately.
- **Archive Settings (In-Game Config):** **Pace Presets**, **Allow Lethal Events** (toggleable), **Keep Inventory on Mod Death** (`KEEP_INVENTORY`, `GRAVE_CHEST`, `VANILLA_DROP`), **Streamer / Privacy Mode**, **Photosensitivity / Flash Guard**, and **Archive File Output**.

---

## Required Dependencies
- **Minecraft 1.21.1** + **NeoForge 21.1.x**
- **GeckoLib 4.8.4**
- **Veil 1.2.1**
