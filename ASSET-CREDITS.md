# Asset Credits & Provenance

All runtime game assets shipped with **Crumb Shift** live under `game-assets/src/main/assets/`.

## Textures & Visual Assets

| Asset Path | Title / Description | Provenance / Creator | License / Rights | Modifications |
| --- | --- | --- | --- | --- |
| `Textures/concrete_wall_albedo.png` | Dark weathered industrial concrete wall albedo | Generated for Crumb Shift via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/concrete_wall_normal.png` | Concrete wall tangent-space normal map | Procedurally derived via Sobel height-to-normal script from `concrete_wall_albedo.png` | Project-original generated asset | Linear tangent-space normal map |
| `Textures/concrete_wall_roughness.png` | Concrete wall roughness map | Procedurally derived from `concrete_wall_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/factory_floor_albedo.png` | Worn industrial concrete floor slab albedo | Generated for Crumb Shift via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/factory_floor_normal.png` | Factory floor tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/factory_floor_roughness.png` | Factory floor roughness map | Procedurally derived from `factory_floor_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/rusted_steel_albedo.png` | Chipped teal-grey painted steel with rust patina | Generated for Crumb Shift via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/rusted_steel_normal.png` | Rusted steel tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/rusted_steel_roughness.png` | Rusted steel roughness map | Procedurally derived from `rusted_steel_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/wooden_crate_albedo.png` | Weathered industrial shipping crate planks | Generated for Crumb Shift via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/wooden_crate_normal.png` | Wooden crate tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/wooden_crate_roughness.png` | Wooden crate roughness map | Procedurally derived from `wooden_crate_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/biscuit_albedo.png` | Golden-brown chocolate chip biscuit surface | Generated for Crumb Shift via AI image generation tool (`generate_image`) | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/biscuit_normal.png` | Biscuit tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/biscuit_roughness.png` | Biscuit roughness map | Procedurally derived from `biscuit_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/summon_circle.png` | Mystical cyan-violet summoning circle sigil | Generated for Crumb Shift via AI image generation tool (`generate_image`) | Project-original generated asset | Luminance-to-alpha transparency applied, 512×512 RGBA PNG |
| `Textures/trap_sigil.png` | Spectral snare trap floor sigil | Procedurally rendered via Pillow (`PIL.ImageDraw`) for Crumb Shift | Project-original generated asset | 256×256 RGBA PNG |
| `Textures/particle_glow.png` | Soft radial glow particle sprite | Procedurally rendered via Python for Crumb Shift | Project-original generated asset | 64×64 RGBA PNG |

## Audio Assets

All sound effects under `game-assets/src/main/assets/Sounds/` (`factory_ambience.wav`, `footstep.wav`, `biscuit_crunch.wav`, `locker_door.wav`, `flashlight_click.wav`, `breaker_pull.wav`, `spirit_summon.wav`, `spirit_whisper.wav`, `trap_drop.wav`, `trap_snap.wav`, `monster_step.wav`, `monster_growl.wav`, `gate_unlock.wav`, `caught_sting.wav`) were procedurally synthesized in 16-bit mono PCM WAV (22050 Hz) using Python standard-library DSP specifically for **Crumb Shift** (project-original assets, no third-party attribution required).

## Starter Icon

| Asset Path | Title / Description | Provenance / Creator | License / Rights | Modifications |
| --- | --- | --- | --- | --- |
| `icon.png` | Application icon | Bundled with jMonkeyEngine starter (`jMonkeyEngine/jme-initializer`) | BSD-3-Clause (jMonkeyEngine starter template) | Unmodified |

## Milestone 4 — Industrial Horror UI, Factory Props & Atmospheric Additions

| Asset Path | Title / Description | Provenance / Creator | License / Rights | Modifications |
| --- | --- | --- | --- | --- |
| `Textures/UI/panel_frame.png` | Riveted corroded-iron 9-slice UI menu frame | Generated via AI image generation tool (`generate_image`) for Crumb Shift | Project-original generated asset | Cropped and resized to 256×256 RGBA PNG |
| `Textures/UI/hud_frame.png` | Compact rusted-iron translucent HUD border plaque | Procedurally rendered via Pillow (`PIL.ImageDraw`) for Crumb Shift | Project-original generated asset | 128×128 RGBA PNG |
| `Textures/UI/button_normal.png` | Hammered iron & rusted bronze corner-riveted UI button plaque | Generated via AI image generation tool (`generate_image`) for Crumb Shift | Project-original generated asset | Tightly cropped to plaque bounds, 384×96 RGBA PNG |
| `Textures/UI/button_hover.png` | Warm amber-lit hover/pressed button plaque variant | Derived from `button_normal.png` via Pillow brightness/tint pass | Project-original generated asset | 384×96 RGBA PNG |
| `Textures/hazard_albedo.png` | Grimy yellow-black industrial safety hazard stripe albedo | Generated via AI image generation tool (`generate_image`) for Crumb Shift | Project-original generated asset | Resized to 512×512 PNG |
| `Textures/hazard_normal.png` | Industrial hazard stripe tangent-space normal map | Procedurally derived via Sobel height-to-normal script | Project-original generated asset | Linear tangent-space normal map |
| `Textures/hazard_roughness.png` | Industrial hazard stripe roughness map | Procedurally derived from `hazard_albedo.png` | Project-original generated asset | Packed roughness map |
| `Textures/boot_footprint.png` | Dusty frosty industrial boot tread footprint decal | Procedurally rendered via Pillow (`PIL.ImageDraw`) for Crumb Shift | Project-original generated asset | 128×256 RGBA PNG |
| `Textures/frost_mist.png` | Soft cold-breath frost vapor mist sprite | Procedurally rendered via Python for Crumb Shift | Project-original generated asset | 128×128 RGBA PNG |
| `Sounds/horror_music.wav` | Looping dark D-Phrygian industrial horror soundtrack | Procedurally synthesized 16-bit mono PCM WAV for Crumb Shift | Project-original generated asset | 16s seamless loop |
| `Sounds/breath_exhale.wav` | Soft cold breath exhale sound | Procedurally synthesized 16-bit mono PCM WAV for Crumb Shift | Project-original generated asset | 0.55s mono WAV |
| `Sounds/prop_bump.wav` | Metallic/wooden movable prop bump clatter | Procedurally synthesized 16-bit mono PCM WAV for Crumb Shift | Project-original generated asset | 0.28s mono WAV |
