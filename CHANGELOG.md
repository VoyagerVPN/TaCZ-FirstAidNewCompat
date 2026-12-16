# Changelog

All notable changes to this project will be documented in this file.

Categories order: `🧱 Compatibility` → `🎯 Combat & Hitboxes` → `🛡️ Armor & Mods`.

## [1.1.0] - 2026-12-16

### 🧱 Compatibility

✦ **New** — Added a dedicated Minecraft 1.21.1 NeoForge 21.1.268 build for TaCZ 1.2.0-hotfix2 and First Aid New 1.3.7.

↻ **Changed** — Updated the 1.20.1 Forge build to Forge 47.4.28, TaCZ 1.2.0-hotfix2, and First Aid New 1.3.7.

### 🎯 Combat & Hitboxes

✓ **Fixed** — Bullets now respect TaCZ 1.2.0 damage-ignore rules and team friendly-fire settings.

✓ **Fixed** — Bullet damage now consumes global absorption (such as Golden Apples and adrenaline) before reducing body-part health.

✓ **Fixed** — Vital body parts now apply First Aid New 1.3.7's 0.1× incoming damage multiplier while critically downed.

✓ **Fixed** — Limb damage spillover now respects friendly-mode protection instead of draining the torso below 1 HP.

### 🛡️ Armor & Mods

↻ **Changed** — Updated and verified compatibility with LesRaisins Armor (LRarmor) 0.1.4.4 on 1.20.1 Forge, including Defender and Medic suit effects.

> **Upstream note (1.21.1):** In First Aid New `1.3.7+neoforge1.21.1`, `LOCAL_ENCHANTMENTS` mode currently does not reduce incoming damage due to an upstream bug in First Aid New itself. `GLOBAL_ENCHANTMENTS` works as expected.
