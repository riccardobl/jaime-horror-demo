# Asset Credits & Provenance

All runtime game assets shipped with **Jaime's Horror** live under `game-assets/src/main/assets/`.

## Textures & Visual Assets

| Asset Path | Title / Description | Provenance / Creator | License / Rights | Modifications |
| --- | --- | --- | --- | --- |
| `Textures/concrete_wall_albedo.png` | Dark weathered industrial concrete wall albedo | Generated for Jaime's Horror via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/concrete_wall_normal.png` | Concrete wall tangent-space normal map | Procedurally derived via Sobel height-to-normal script from `concrete_wall_albedo.png` | Project-original generated asset | Linear tangent-space normal map |
| `Textures/concrete_wall_roughness.png` | Concrete wall roughness map | Procedurally derived from `concrete_wall_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/factory_floor_albedo.png` | Worn industrial concrete floor slab albedo | Generated for Jaime's Horror via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/factory_floor_normal.png` | Factory floor tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/factory_floor_roughness.png` | Factory floor roughness map | Procedurally derived from `factory_floor_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/rusted_steel_albedo.png` | Chipped teal-grey painted steel with rust patina | Generated for Jaime's Horror via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/rusted_steel_normal.png` | Rusted steel tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/rusted_steel_roughness.png` | Rusted steel roughness map | Procedurally derived from `rusted_steel_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/wooden_crate_albedo.png` | Weathered industrial shipping crate planks | Generated for Jaime's Horror via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/wooden_crate_normal.png` | Wooden crate tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/wooden_crate_roughness.png` | Wooden crate roughness map | Procedurally derived from `wooden_crate_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/biscuit_albedo.png` | Golden-brown chocolate chip biscuit surface | Generated for Jaime's Horror via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/biscuit_normal.png` | Biscuit tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/biscuit_roughness.png` | Biscuit roughness map | Procedurally derived from `biscuit_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/summon_circle.png` | Mystical cyan-violet summoning circle sigil | Generated for Jaime's Horror via AI image generation tool (`generate_image`) | Project-original generated asset | Luminance-to-alpha transparency applied, 512×512 RGBA PNG |
| `Textures/trap_sigil.png` | Spectral snare trap floor sigil | Procedurally rendered via Pillow (`PIL.ImageDraw`) for Jaime's Horror | Project-original generated asset | 256×256 RGBA PNG |
| `Textures/particle_glow.png` | Soft radial glow particle sprite | Procedurally rendered via Python for Jaime's Horror | Project-original generated asset | 64×64 RGBA PNG |

## Audio Assets

All sound effects under `game-assets/src/main/assets/Sounds/` (`factory_ambience.wav`, `footstep.wav`, `biscuit_crunch.wav`, `locker_door.wav`, `flashlight_click.wav`, `breaker_pull.wav`, `spirit_summon.wav`, `spirit_whisper.wav`, `trap_drop.wav`, `trap_snap.wav`, `monster_step.wav`, `monster_growl.wav`, `gate_unlock.wav`, `caught_sting.wav`) were procedurally synthesized in 16-bit mono PCM WAV (22050 Hz) using Python standard-library DSP specifically for **Jaime's Horror** (project-original assets, no third-party attribution required).

## Starter Icon

| Asset Path | Title / Description | Provenance / Creator | License / Rights | Modifications |
| --- | --- | --- | --- | --- |
| `icon.png` | Application icon | Bundled with jMonkeyEngine starter (`jMonkeyEngine/jme-initializer`) | BSD-3-Clause (jMonkeyEngine starter template) | Unmodified |

## Milestone 4 — Industrial Horror UI, Factory Props & Atmospheric Additions

| Asset Path | Title / Description | Provenance / Creator | License / Rights | Modifications |
| --- | --- | --- | --- | --- |
| `Textures/UI/panel_frame.png` | Riveted corroded-iron 9-slice UI menu frame | Generated via AI image generation tool (`generate_image`) for Jaime's Horror | Project-original generated asset | Cropped and resized to 256×256 RGBA PNG |
| `Textures/UI/hud_frame.png` | Compact rusted-iron translucent HUD border plaque | Procedurally rendered via Pillow (`PIL.ImageDraw`) for Jaime's Horror | Project-original generated asset | 128×128 RGBA PNG |
| `Textures/UI/button_normal.png` | Hammered iron & rusted bronze corner-riveted UI button plaque | Generated via AI image generation tool (`generate_image`) for Jaime's Horror | Project-original generated asset | Tightly cropped to plaque bounds, 384×96 RGBA PNG |
| `Textures/UI/button_hover.png` | Warm amber-lit hover/pressed button plaque variant | Derived from `button_normal.png` via Pillow brightness/tint pass | Project-original generated asset | 384×96 RGBA PNG |
| `Textures/hazard_albedo.png` | Grimy yellow-black industrial safety hazard stripe albedo | Generated via AI image generation tool (`generate_image`) for Jaime's Horror | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/hazard_normal.png` | Industrial hazard stripe tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/hazard_roughness.png` | Industrial hazard stripe roughness map | Procedurally derived from `hazard_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/boot_footprint.png` | Dusty frosty industrial boot tread footprint decal | Procedurally rendered via Pillow (`PIL.ImageDraw`) for Jaime's Horror | Project-original generated asset | 128×256 RGBA PNG |
| `Textures/frost_mist.png` | Soft cold-breath frost vapor mist sprite | Procedurally rendered via Python for Jaime's Horror | Project-original generated asset | 128×128 RGBA PNG |
| `Sounds/horror_music.wav` | Looping dark D-Phrygian industrial horror soundtrack | Procedurally synthesized 16-bit mono PCM WAV for Jaime's Horror | Project-original generated asset | 16s seamless loop |
| `Sounds/breath_exhale.wav` | Soft cold breath exhale sound | Procedurally synthesized 16-bit mono PCM WAV for Jaime's Horror | Project-original generated asset | 0.55s mono WAV |
| `Sounds/prop_bump.wav` | Metallic/wooden movable prop bump clatter | Procedurally synthesized 16-bit mono PCM WAV for Jaime's Horror | Project-original generated asset | 0.28s mono WAV |

## Milestone 5 — OpenGameArt.org CC0 Audio Remaster & Credits

All sound effects and loops below were sourced from **OpenGameArt.org** under **CC0 1.0 Universal (Public Domain)**, converted to 22050 Hz 16-bit mono PCM WAV, trimmed cleanly, warm-EQ filtered (35 Hz–8.5 kHz), RMS loudness-normalized, and soft peak-limited (`<= -3.0 dBFS`) to ensure balanced listening dynamics.

| Asset Path | Source Title & Creator | Original Page | License | Modifications |
| --- | --- | --- | --- | --- |
| `Sounds/factory_ambience.wav` | *Abandoned passages (horror ambience loop)* by `congusbongus` (`freezer.ogg`) | https://opengameart.org/content/abandoned-passages-horror-ambience-loop | CC0 1.0 | 28s mono WAV loop, crossfaded, RMS-normalized (-20 dBFS) |
| `Sounds/horror_music.wav` | *Lost in a bad place (horror ambience loop)* by `congusbongus` (`lost_1.ogg`) | https://opengameart.org/content/lost-in-a-bad-place-horror-ambience-loop | CC0 1.0 | 36s mono WAV loop, crossfaded, RMS-normalized (-21 dBFS) |
| `Sounds/footstep.wav` | *42 Snow and Gravel Footsteps* by `Corsica_S` | https://opengameart.org/content/42-snow-and-gravel-footsteps | CC0 1.0 | Single concrete/gravel step slice (0.28s), RMS-normalized |
| `Sounds/monster_step.wav` | *Metal footsteps on concrete* by `Thimras` (`metal_steps.ogg`) | https://opengameart.org/content/metal-footsteps-on-concrete | CC0 1.0 | Single heavy metallic stomp pitched 0.85x, RMS-normalized |
| `Sounds/monster_growl.wav`, `Sounds/caught_sting.wav` | *16 Monster Growls* by `StarNinjas` (`monster.3.ogg`, `monster.11.ogg`) | https://opengameart.org/content/16-monster-growls | CC0 1.0 | Mono WAV, subtle echo on catch roar, peak-limited (-3 dBFS) |
| `Sounds/evil_laugh.wav`, `Sounds/trap_drop.wav` | *Evil Cackle Laugh 1* by `Nocturnal_Vanguard` (`evil_cackle_laugh_1.ogg`) | https://opengameart.org/content/evil-cackle-laugh-1 | CC0 1.0 | Hall echo added for ghostly betrayal laugh, RMS-normalized |
| `Sounds/biscuit_crunch.wav` | *Crunch sounds (burnt toast)* by `cogitollc` (`crunch_7.ogg`) | https://opengameart.org/content/crunch-sounds-burnt-toast | CC0 1.0 | Mono WAV, warm EQ & RMS-normalized |
| `Sounds/locker_door.wav` | *Door Open, Door Close Set* by `qubodup` | https://opengameart.org/content/door-open-door-close-set | CC0 1.0 | Single 0.75s door creak/latch slice, RMS-normalized |
| `Sounds/flashlight_click.wav`, `Sounds/breaker_pull.wav` | *10 Clicks and Switches* by `StarNinjas` (`click.2.ogg`, `click.8.ogg`) | https://opengameart.org/content/10-clicks-and-switches | CC0 1.0 | Mono WAV, RMS-normalized |
| `Sounds/prop_bump.wav`, `Sounds/trap_snap.wav`, `Sounds/gate_unlock.wav` | *Metal Impact Sounds* by `BMacZero` (`clink2.wav`, `clink1_0.wav`, `bong1.wav`) | https://opengameart.org/content/metal-impact-sounds | CC0 1.0 | Mono WAV, echo added on snare snap & gate unlock, peak-limited |
| `Sounds/spirit_summon.wav`, `Sounds/spirit_whisper.wav`, `Sounds/spirit_rescue.wav` | *Ghostmonster sounds* by `iletzy` | https://opengameart.org/content/ghostmonster-sounds | CC0 1.0 | Sliced, pitch/reverse-swept with spectral hall reverb, RMS-normalized |
| `Sounds/breath_exhale.wav` | Project-original cold breath exhale | Project-original | Project-original | Re-leveled softly (-22.8 dBFS RMS, -10.7 dBFS peak) |
