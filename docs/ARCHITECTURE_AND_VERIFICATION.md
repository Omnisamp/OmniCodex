# OmniCodex - Architecture, Provenance, and Verification

## Development Provenance

Originated in our July 29, 2026 OmniSMP RPG server build (39 of 42 source classes pre-dated December 2026) with structured YAML registries (`entries.yml`, `bundles.yml`, `milestones.yml`).

## Module Architecture

42 Java/Kotlin classes implementing unique discovery deduplication, silhouette discovery browser, themed bundle completion, milestone reward inbox, and SQLite persistence.

## Concurrency, Folia Safety, and Persistence

Folia-supported (`folia-supported: true`), local SQLite database (`data/codex.db`) on dedicated async executor with bounded loading queues, debounced inventory scanning (250ms), and death deduplication TTL.

## Project Icon Asset

The project icon (`assets/icon_3d.png`) is a deterministic 3D orthographic isometric render created in Blender 5.0.1 (`BLENDER_EEVEE`, `Closest` nearest-neighbor pixel filtering) using standard Minecraft 1.21.4 block and extruded 3D item geometry. Zero generative AI image models were used.

## Automated Testing and Live Verification

Verified with 8 JUnit 5 test suites, strict bytecode audit, and full 05:23 live Paper 1.21.4 + MMOItems + MythicMobs discovery walkthrough.

- Public Source Repository: https://github.com/Omnisamp/OmniCodex
- 3D Blender Icon Asset: https://github.com/Omnisamp/OmniCodex/blob/main/assets/icon_3d.png
- Live Paper 1.21.4 Gameplay Walkthrough: https://omnisamp.github.io/omni-media/videos/omnicodex_showcase.mp4?v=4
