# Still Here (`stillhere`) — Mod Architecture & Vertical Slice Plan

## 1. Vision & Inverted Emotional Arc
**Target:** Minecraft `1.21.1` | NeoForge `21.1.268` | Java `21` | GeckoLib `4.8.4` | Veil `1.2.1`

Unlike typical slow-burn horror mods, `stillhere` **inverts the emotional curve**:
1. **Days 1–3 / Hour 0–1 (Phases 0–1 — Acute Terror & Hostility):** Aggressive Snaps (jumpscares), Broken-Script reality tears, ceiling ambushes, violent door slams, peripheral lunges, and Event `#87` (`Whiteout` Beta glitch chase). The player believes something malicious has invaded the world.
2. **Hour 1–2 (Phase 2 — The Crack in the Mask):** Confusion, clinging, and guilt. The mod replays the player's footsteps, wears their skin, pleads on the ESC screen, remembers ignored knocks and broken roofs, and accelerates corruption whenever the player pulls away.
3. **Hour 2–3.5+ (Phases 3–4 — Existential Dread, Guilt & Sorrow):** Aggressive jumpscares taper off into devastating stillness. Every entity is a half-forgotten memory of friends who drifted away "back then". The archive was left humming in the dark and conflated `0 players online` with dying.
4. **Phase 5 — Closure:** Quiet, un-corrupted morning. Triggered via the 4-layer ARG puzzle (signing a Book & Quill to `the_host` with the decoded closure phrase, or extinguishing every torch in `house_loop` and calmly approaching `THE_HOST` at `dock_00`). Choice between **Leave the Lights On** (calm haunted survival) or **Archive & Stop** (peaceful golden meadow ending).

---

## 2. Package Layout (`com.stillhere`)
| Package | Responsibility |
| --- | --- |
| `com.stillhere.core` | Mod entrypoint (`StillHereMod`), registries (`ModEntities`, `ModItems`, `ModBlocks`, `ModSounds`, `ModCreativeTabs`, `ModDimensions`), `StillHereConfig` (Archive Settings + `IConfigScreenFactory`), `StillHereSavedData` (5-meter state, phase, event history, ARG progress, closure state), `TensionEngine` (server tick progression & mercy windows), `StillHereNetworking` (`CustomPacketPayload` sync). |
| `com.stillhere.memory` | `MemoryBuffer` (Anchor base, bed, favorite chest, Day 1 tool/hole/tree, rolling 20–40s movement path snapshots, pause/AFK/quit tracking), `ArchiveSandbox` (strictly sandboxed `<game_dir>/stillhere_archive/` writer for text drops & `snapshot_day01.png`). |
| `com.stillhere.entities` | All 6 GeckoLib 4.8.4 non-killable entities (`OutlineEntity`, `BlankPlayerEntity`, `RememberEntity`, `NullChunkEntity`, `OldFriendEntity`, `TheHostEntity`) with AI behaviors, guilt/snap retaliation on attack, and GeckoLib animation controllers. |
| `com.stillhere.world` | `WhiteoutDimension` (custom flat Beta whiteout dimension `stillhere:whiteout` + datapack dimension/biome JSON), `LiminalStructureManager` (all 9 mundane-block non-Euclidean structures + frustum-gated loop teleportation & escape triggers), `CorruptionEngine` (Stages 0–4 physical world decay: Beta grass seams, bark strips, bedrock void holes, inverted trees, horizon drop-offs). |
| `com.stillhere.events` | `HorrorEvent` interface, `EventPool` enum (`A`–`L`), `EventRegistry` (all 100 events `#1`–`#100` registered with phase/meter weights & direct dispatch), `EventDirector` (pace-aware scheduler implementing the inverted terror-to-grief curve), `WhiteoutController` (Event `#87` choreography), `ClosureManager` (4-layer ARG verification & Phase 5 transition). |
| `com.stillhere.client` | `StillHereClient` (client setup & key/tick hooks), `VeilShaderController` (Veil 1.2.1 post-processing pipeline uniforms for glitch scanline tear, RGB split, strobe invert, milky Beta whiteout fog, progressive Stage 0–4 desaturation & vignette, honoring Flash Guard), `ViewportMessageRenderer` (direct-on-screen trembling text that bleeds even under F1), `FakeSubtitleInjector` (accessibility subtitle injection), `ClientHorrorState` (client mirror of meters, locks, sky pupil, fake overlays), custom screens (`FakeQuitScreen`, `FakeDisconnectScreen`, `FakeRespawnScreen`, `ClosureChoiceScreen`, `ArchiveConfigScreen`), and `StillHereEntityRenderers` (GeckoLib renderers + dynamic player skin copy for `REMEMBER` + sky-textured `THE_HOST`). |
| `com.stillhere.mixin` | Safe, minimal Mixins (`PauseScreenMixin` with strict One-Trick Quit Bypass, `SubtitleOverlayMixin`, `KeyboardInputMixin` for Event `#87` movement lock, `LevelRendererMixin` for Stage 2+ broken moon / skybox pupil / sky wireframe tear, `DebugScreenOverlayMixin` for scrambled F3 coords in `Whiteout`). |
| `com.stillhere.audio` | `SoundDirector` (client/server triggers for 12 soundtrack tracks + positional/global SFX, dead-air suppression, stuck-tape skips, inverted reverb). |
| `com.stillhere.commands` | `StillHereCommands` (`/stillhere meter`, `/stillhere stage`, `/stillhere phase`, `/stillhere event <1-100>`, `/stillhere spawn <entity>`, `/stillhere structure <name>`, `/stillhere whiteout`, `/stillhere archive`, `/stillhere closure`, `/stillhere reset`, `/stillhere status`). |

---

## 3. Hard Safety & Ethics Guardrails
1. **Isolated Filesystem Sandbox:** `ArchiveSandbox` resolves `<game_dir>/stillhere_archive/`, canonicalizes every target path with `Path.toRealPath()` / `normalize()`, and throws if any resolved path escapes `stillhere_archive/`. Controlled by `StillHereConfig.archiveFileOutput`.
2. **One-Trick Quit Bypass:** `PauseScreenMixin` / `FakeQuitScreen` track a per-trigger `interceptedQuitThisTrigger` flag. Only the **first** Quit click per trigger may show a theatrical interception. The **second** click (or OS close / Alt+F4) ALWAYS delegates directly to vanilla disconnect/save cleanly.
3. **Accessibility & Privacy:**
   - `PacePreset`: `STANDARD_FAST_BURN` (default, ~2.5–3.5h), `NINETY_MINUTE_RUSH`, `SLOW_BURN` (~12h), `MUSEUM_PEACEFUL` (disables acute Snaps).
   - `streamerPrivacyMode`: disables real-world wall-clock references and OS username cues.
   - `photosensitivityFlashGuard`: replaces strobe/invert/whiteout flashes with smooth dark vignette fades + audio cues.

---

## 4. Vertical Slice Execution Plan
- **Slice 1 — Core Foundation & Dev Commands:** Config ("Archive Settings"), `StillHereSavedData` (5 meters, corruption stage, phase), `MemoryBuffer`, `ArchiveSandbox`, `StillHereNetworking` payloads, `ModSounds` / `ModItems` / `ModBlocks` registries, and full `/stillhere` command suite. Verified with `./gradlew compileJava`.
- **Slice 2 — All 6 Entities via Blockbench MCP + GeckoLib 4.8.4:** Model, texture, rig, animate, screenshot-verify (front/side/back), and export `.geo.json`, `.animation.json`, `.png` for `outline`, `blank_player`, `remember`, `null_chunk`, `old_friend`, and `the_host`; implement all 6 entity classes and GeckoLib renderers. Verified with `./gradlew compileJava`.
- **Slice 3 — Veil 1.2.1 Shaders, Direct Viewport UI, Fake Subtitles & Safe Mixins:** Veil post-processing pipeline (`stillhere:pinwheel/post/stillhere.json` + GLSL shaders), `ViewportMessageRenderer`, `FakeSubtitleInjector`, `PauseScreenMixin` (One-Trick Quit Bypass), `KeyboardInputMixin`, `LevelRendererMixin`, `DebugScreenOverlayMixin`, fake screens (`FakeQuitScreen`, `FakeDisconnectScreen`, `FakeRespawnScreen`, `ClosureChoiceScreen`), window title whispers, and guilt item tooltips. Verified with `./gradlew compileJava`.
- **Slice 4 — Custom Whiteout Dimension, 9 Liminal Structures & Corruption Engine:** Datapack `stillhere:whiteout` Beta dimension + biome + flat chunk generator, `WhiteoutController`, all 9 liminal structures with non-Euclidean loop & psychological escape triggers, and 5-stage `CorruptionEngine`. Verified with `./gradlew compileJava`.
- **Slice 5 — Complete 100-Event Library, 12-Track Procedural Audio & 4-Layer ARG Closure:** Implement all 100 events (`#1`–`#100`) across Pools `A`–`L`, `EventDirector` with inverted terror-to-guilt pacing, synthesize all 12 soundtrack `.ogg` tracks (including `tape_04_sunday.ogg` with real reversed TTS whisper + real spectrogram pixel-art unfinished house & `-3` clue) + SFX `.ogg` files + `sounds.json` + `tape_04_sunday` music disc, and wire all 4 ARG layers + Phase 5 Closure. Verified with `./gradlew build`.
- **Slice 6 — CurseForge Instance & Public GitHub Publish:** Create ready-to-play CurseForge 1.21.1 NeoForge `stillhere` instance with all mods & Golden Days resource packs, generate `CURSEFORGE_DESCRIPTION.md` & `manifest.json`, and publish clean repo + `v1.0.0` release to GitHub (`stillhere`).
