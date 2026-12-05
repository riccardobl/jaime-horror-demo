# Jaime's Horror — Game Design & Implementation Plan

## Overview

**Jaime's Horror** is a first-person 3D survival horror game built with **jMonkeyEngine 3.10.0-stable** for **Desktop (Linux, Windows, macOS)**. Trapped after hours inside a dark, abandoned biscuit factory, the player must explore dim industrial corridors, pull three power breakers to unlock the exit gate, hide inside steel lockers to evade a relentless stalking monster, eat scattered biscuits to keep from starving, and decide when to risk summoning a fickle ghost at mystical floor circles.

## Player Experience & Core Loop

1. **Explore & Survive**: Navigate a dark multi-room factory illuminated by a toggleable handheld flashlight and sparse amber emergency lamps. Hunger drains continuously (and faster when sprinting); find and eat biscuits to survive.
2. **Evade & Hide**: A tall industrial stalker patrols the factory and hunts by sight and sound. Break line of sight, turn off your flashlight, and duck inside steel lockers (`E`) to watch the monster pass through the door slats.
3. **Summon the Fickle Spirit**: Activate mystical summoning circles (`E`) on the factory floor to call a floating ghost that follows you for 28 seconds before vanishing. The ghost reveals the monster's current direction so you can steer the opposite way—but because it is mischievous and not purely benevolent, it occasionally drops crackling spectral snare traps in your path that root you and alert the monster if triggered.
4. **Escape or Perish**: Pull all 3 power breakers (`E`) to unlock the factory Exit Gate and reach the gate to win. Being caught by the monster or letting Hunger drop to 0% ends the run with a summary and instant restart.

## Mechanics & Rules

- **First-Person Movement & Camera**:
  - Perspective camera (~90° horizontal FOV, computed vertically from viewport aspect ratio) with `flyCam` disabled during gameplay.
  - JBullet physics (`BulletAppState` + capsule `CharacterControl`) sized so the eye and all four corners of the near clipping plane remain safely inside the collider with wall clearance.
  - Controls: `W/A/S/D` or Arrow keys to move, Mouse to look, `Shift` to sprint, `E` to interact (lockers, biscuits, summoning circles, breakers, exit gate), `F` to toggle flashlight, `Esc` to pause. Physical gamepads supported when connected.
- **Lockers (Stealth)**:
  - 8 metal lockers placed across corridors and side rooms. Pressing `E` steps the player inside with a louvered-slat view and hides the player from normal monster sight. If the monster has direct close-range sight of the player entering, it investigates the locker; otherwise it patrols past.
- **The Monster (Factory Stalker)**:
  - Deterministic AI state machine (`PATROL`, `INVESTIGATE`, `CHASE`, `SEARCH`) with BFS grid pathfinding over the factory layout.
  - Detects the player via line of sight (longer range when the flashlight is on) and noise events (sprinting nearby, breaker switches, snapped spirit traps).
- **The Fickle Ghost (Summoned Companion)**:
  - 3 floor summoning circles with cooldowns. Only one spirit can be active at a time (28-second duration).
  - Follows behind/beside the player, orbiting a directional wisp toward the monster's location and reporting relative direction (Ahead, Behind, Left, Right, etc.) on the HUD.
  - Periodically rolls to drop a **Spectral Snare Trap** on the floor. After a 1.2-second arming grace period, stepping on the trap immobilizes the player for 3.5 seconds and broadcasts a loud noise alert to the monster.
- **Biscuits (Survival)**:
  - Hunger starts at 100% and drains at 1.4%/s walking/idle and 3.4%/s sprinting.
  - Eating a biscuit (`E`) restores 35% Hunger. Empty biscuit trays replenish slowly over time so cautious players are not soft-locked.

## Visual Direction, Rendering & Audio

- **Art Direction**: Grimy industrial horror—weathered dark concrete walls, oil-stained factory tiles, teal-rusted steel lockers, warm golden-brown biscuits under amber emergency lights, sickly orange monster eyes, and cold cyan-violet spectral magic.
- **PBR & Post-Processing**:
  - `Common/MatDefs/Light/PBRLighting.j3md` on all lit world geometry with tileable diffuse, tangent-space normal, and roughness maps (tangents generated via `MikktspaceTangentGenerator`).
  - GPU-baked `EnvironmentProbeControl` captured from a dedicated dimly lit industrial capture room for subtle indirect reflections.
  - `FilterPostProcessor` with `SoftBloomFilter` (toggleable in Options), `KHRToneMapFilter` (always enabled), `FogFilter`, and `TranslucentBucketFilter(true)` for soft spectral particles.
  - Optional real-time shadows configurable in Graphics Options (**Low**, **Medium**, **High** presets).
- **UI**: Lemur (`com.simsilica:lemur:1.16.0`) with a custom `"crumbshift"` industrial-horror style for Main Menu, Options, Pause, HUD, and End Screen. Default UI text in English.
- **Audio**: Spatialized mono WAV sound effects and looping factory ambience stored under `game-assets/src/main/assets/Sounds/`.

## Target Platforms & Build Environment

- **Targets**: Desktop (**Linux**, **Windows**, **macOS**) via `:platform-desktop`. Mobile launchers (`:platform-android`, `:platform-ios`) are commented out in `settings.gradle.kts` for this desktop-focused milestone.
- **Development Host**: Linux x86-64, OpenJDK 21 bootstrap with Gradle JDK 25 toolchain (Java 11 bytecode target), virtual X11 display (`:99`) with `xdotool` for live graphical playtesting.

## Scope & Deferred Features

- **In Scope (First Playable Version)**: Complete 15×15 tile dark factory, PBR textures + baked environment probe + Khronos PBR Neutral tone mapping + Soft Bloom, first-person movement/collision/flashlight, hiding in lockers, stalking monster AI with pathfinding, summoning circles + fickle ghost helper + spectral snare traps, edible biscuits + hunger survival, 3 power breakers + exit gate escape, audio cues, Lemur menus/options/HUD, deterministic unit tests, and live desktop playtest verification.
- **Deferred**: Mobile launchers and touch controls, multiple factory floors/levels, save/load mid-run persistence, custom `RenderPipeline` viewport optimization pass (to be offered once the game is complete).

## Implementation Plan

### Milestone 1: Project Setup, Assets & Core Simulation

- [x] Customize starter for **Jaime's Horror** (`com.crumbshift`, desktop-only build, Lemur + JUnit 5 dependencies) and verify clean Gradle compilation (`:app:jar :platform-desktop:jar`). *(Verified on Linux x86-64, OpenJDK 21 / Gradle 9.4.1 / JDK 25 toolchain.)*
- [x] Generate tileable PBR textures (concrete walls, factory floor, rusted steel, wooden crate, biscuit, mystical circle sigil), matching normal/roughness maps, and WAV sound effects under `game-assets/src/main/assets/`, and record provenance in `ASSET-CREDITS.md`. *(Verified: 18 textures/maps and 14 mono WAV assets generated and loaded cleanly.)*
- [x] Implement deterministic core simulation (`FactoryMap` layout/pathfinding/LOS, `MonsterBrain` AI, `GhostCompanionLogic` direction & trap logic, `SurvivalRules` hunger/biscuits/breakers) and pass JUnit 5 unit tests (`./gradlew :app:test`). *(Verified: 4/4 test suites passing.)*

### Milestone 2: First Playable Dark Factory & Visual Verification

- [x] Build the 3D PBR factory scene with baked `EnvironmentProbeControl`, `SoftBloomFilter` + `KHRToneMapFilter` + `FogFilter`, flashlight, lockers, biscuits, summoning circles, breakers, and exit gate. *(Verified on Linux x86-64, Mesa 25.2.8 llvmpipe OpenGL 4.5 Core via `LWJGL-OpenGL33`.)*
- [x] Visual check from the starting camera at 1280×720: confirm the warm amber lamp and golden biscuit on the nearby crate draw the eye against the dark industrial concrete and steel locker, while corridor floors and doorway cues remain readable in shadow. *(Verified via live frame inspection; refined PBR sconce intensities, biscuit emissive level, and corridor crate clearance.)*
- [x] Implement first-person movement, JBullet capsule wall collision, mouse look, flashlight toggle, and locker hiding/exiting. Playtest walking into walls and corners to verify zero near-plane clipping and clean doorway clearance. *(Verified live on `:99` via `xdotool`: movement, flashlight toggle `F`, wall collision without clipping, locker enter/exit `E` through louvered vent slats.)*

### Milestone 3: Stalker AI, Fickle Ghost, Traps, Audio & UI

- [x] Integrate the articulated 3D Monster (`MonsterState`), Fickle Ghost (`GhostState`) with directional wisp and spectral snare traps, and `AudioManagerState` spatial/UI audio. *(Note: OpenAL audio output could not be auditioned on this headless Linux VM due to no ALSA sound card; all audio loading degrades gracefully without crashing.)*
- [x] Implement Lemur Main Menu (**New Game**, **Options**, **Quit**), Graphics Options (**Low/Medium/High**, Bloom, Shadows, Volume, Sensitivity), Pause menu, in-game HUD, and Win/Loss End Screen with full restart. *(Verified live: Main Menu, New Game, HUD updates, Pause menu, and clean Restart Run.)*
- [x] Format with `./gradlew spotlessApply && ./gradlew spotlessCheck`, run unit tests, and build `:platform-desktop:distZip`. *(Verified: all tasks pass cleanly.)*
- [x] Live desktop playtest on Linux (`DISPLAY=:99`, software Mesa llvmpipe, `JME_RENDERER=LWJGL-OpenGL33`): verified Main Menu -> New Game, flashlight toggle (`F`), eating biscuit (`E`, hunger & counter updated), hiding inside and exiting steel locker (`E`, louvered slat view), summoning Fickle Spirit at floor circle (`E`, dynamic monster direction callout & timed vanish), wall collision without clipping, Pause (`ESC`), and clean second-session Restart. *(Hardware GPU FPS, real audio output, physical gamepad, and native Windows/macOS playtests remain to be checked on target desktop machines.)*

### Milestone 4: Industrial Horror UI Skin, Rich Factory Dressing, Physics Props, Cold Breath, Footprints & Detailed Models

- [x] Upgrade Lemur `"crumbshift"` UI skin with bespoke 9-slice riveted iron panel frames (`TbtQuadBackgroundComponent`), hammered bronze-iron button plaques (normal + hover/pressed), custom visual Hunger progress bar, and shaped horror HUD framing. *(Verified live across Main Menu, Options, HUD, and Caught screen.)*
- [x] Enrich the factory interior so corridors feel lived-in and industrial: add steel storage shelves (`scaffali`) stocked with flour sacks/tins, overhead industrial pipes, safety hazard floor/wall trim strips, caged ceiling fixtures, and **movable dynamic physics props** (steel oil drums, small supply crates, and biscuit tins with positive-mass `RigidBodyControl`s that tumble when pushed!). *(Verified live: shelves, pipes, hazard trim rendered cleanly; metal biscuit canister physically toppled/pushed across the corridor floor.)*
- [x] Add freezing-factory atmospheric feedback: rhythmic **cold breath vapor puffs** in front of the player camera (`ParticleEmitter` using `frost_mist.png`) and **temporary dusty/frosty boot footprints** left behind each step that fade out cleanly after 14 seconds. *(Verified live: alternating left/right boot treads visibly fade over time; cold breath vapor tuned to delicate translucent wispy puffs below center sightline.)*
- [x] Upgrade audio with looping dark horror music (`horror_music.wav`), cold breath exhale, movable-prop clatter, footsteps with subtle pitch variation, and heavier spatial monster steps/growls. *(WAV assets generated and wired in `AudioManagerState`; live auditioning still requires a host with an audio output device.)*
- [x] Upgrade 3D models for **The Mill Stalker** (detailed furnace-ribcage horror figure with internal molten core glow, spine plates, caged welder-mask head, jagged jaw, multi-jointed shear arms) and **Biscuits** (multi-layer scalloped chocolate-chip biscuit with 3D raised chocolate chunks and crumbs on an embossed baking tray). *(Verified via close-up corridor screenshots in real PBR lighting.)*
- [x] Format (`spotlessCheck`), run unit tests (`:app:test`), package (`:platform-desktop:distZip`), and live-playtest on Linux desktop capturing screenshots of the new horror UI, dressed factory with movable physics props, cold breath & footprints, detailed Monster close-up, detailed Biscuit close-up, and Fickle Spirit. *(All Gradle checks and live captures passed.)*

### Milestone 5: Real CC0 Audio Remaster & Fickle Ghost AI Overhaul

- [x] Replace synthetic audio with real CC0 1.0 recordings from OpenGameArt.org (horror factory ambience, dark horror music, real footsteps, heavy metal-on-concrete monster steps, monster growls, evil ghostly cackle, biscuit crunch, locker door, switches, metal impacts, ghostly cries), remastered to mono 22050 Hz WAV with uniform RMS loudness normalization and soft peak limiting (`<= -3 dBFS`) so no sound is deafening or inaudible.
- [x] Overhaul Fickle Ghost behavior: wider airy floating orbit (`3.1m–4.2m` around the player's zone instead of clinging close), mischievous front-of-feet trap betrayal paired with an evil laugh and immediate vanish until re-summoned, and benevolent emergency rescue carry whisking an exposed player to the farthest safe walkable room if the monster closes within `5.8m`.
- [x] Verify with Spotless, JUnit 5 (`5/5` tests including orbit, betrayal-vanish, and emergency rescue), rebuild standalone `linux-x64` package, smoke-test the packaged launcher, commit to local `main`, and upload updated Linux archive.
