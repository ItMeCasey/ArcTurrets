# Arc Turrets

Modular articulated defense turrets powered by Forge Energy and Arc Driller upgrade chips.

- Mod id: `arcturrets`
- First target: NeoForge 26.3, on Barely Core. Other loaders and versions are ported after the first release, when asked.
- License: MIT

## What it does
Arc Turrets adds modular, articulated automated defense turrets built in the Arc Driller style. Players craft a Turret Mount and four swappable barrel heads (Railgun, Chain-Tesla, Pulse Repeater, Cryo-Beam) on the Arc Driller Assembly Table, power them with Forge Energy or the Arc Wireless Charger, and slot Arc Driller Upgrade Chips that appear as 3D attachments on the turret. All beams, arcs, cryo streams, pulses, flashes, impacts, and sounds render through Arc Effects.

## Content
- **Blocks:**
  - `turret_mount`: Modular Turret Mount (floor, wall, or ceiling mounted; articulated base mount + rotating yaw yoke + pitching barrel head; preserves stored energy, installed barrel, chips, and settings when broken or wrenched).
- **Items:**
  - 4 swappable barrel heads: `railgun_barrel`, `tesla_barrel`, `pulse_barrel`, `cryo_barrel`.
  - Crafting parts (made on Arc Driller's Assembly Table): `mount_frame`, `tracking_servo`, `coil_housing`.
  - Guide book: `field_manual` (Arc Turrets Field Manual — vanilla Minecraft book texture recolored to match the Arc look; covers crafting, mounting, barrel types, power, upgrade chips, and settings).
- **Screen / UI:**
  - BarelyCore-styled Turret Screen opened by right-clicking a placed turret: Status/Power bar, installed barrel head slot, BarelyCore Upgrade tab for Arc Driller Upgrade Chips, and Settings (color wheel for core/plasma glow, volume slider, targeting filter, redstone mode, on/off toggle).
- **Effects & Audio:**
  - All beams, chain lightning, cryo streams, pulse bolts, muzzle flashes, impacts, and lock-on ring rendered via Arc Effects (plus smooth client-side tracking interpolation, idle scan sweep, and recoil kick).
  - Clean sound effects per barrel and lock/mode feedback.

## How it plays
- Players craft Mount Frame, Tracking Servo, Coil Housing, and the 4 Barrel Heads on Arc Driller's Assembly Table, then assemble the complete turret.
- Turret mounts cleanly on floor, wall, or ceiling with 360-degree yaw and pitch oriented to the mount face.
- Barrel heads can be swapped both through the UI barrel slot and by sneak-right-clicking a placed turret with a barrel head item.
- Powered via Forge Energy (pipes/cables/translocators) or Arc Wireless Charger in range.
- Supports Arc Driller Upgrade Chips: Targeting, Range, Speed / Overdrive, Capacity, Efficiency, Looting, Collector, and Static Stun. Fitted chips add visible 3D attachment parts on the turret.
- Targeting defaults to sparing players, pets, villagers, golems, and named mobs. Turrets never damage blocks.
- Sneak-wrench pickup or breaking drops the turret cleanly with stored energy and chips preserved.
- Redstone mode (Always On, High Signal, Low Signal, Disabled) and on/off toggle.
- Barrel behaviors:
  - **Railgun:** instant single-target high-damage piercing plasma beam.
  - **Chain-Tesla:** crackling lightning arc jumping between nearby mobs.
  - **Pulse Repeater:** rapid-fire energy bolts ramping up with Overdrive.
  - **Cryo-Beam:** continuous freezing stream that slows/chills incoming mobs.

## First iteration
- NeoForge 26.3 module (`neoforge-26.3`) with `Identifier` and `iconFile`/`bannerFile` in `META-INF/neoforge.mods.toml`.
- Modular Turret Mount (floor/wall/ceiling), all 4 barrel heads (Railgun, Chain-Tesla, Pulse Repeater, Cryo-Beam), crafting parts, and Arc Turrets Field Manual guide book.
- Assembly Table recipes + BEI/JEI/REI visibility and basic ModJS hooks (where available on 26.3).
- Arc Driller Upgrade Chips integration with visible 3D attachment parts.
- BarelyCore-styled UI (Status/Power, Barrel Slot, Upgrade tab, Settings).
- Arc Effects beams/arcs/cryo/pulses/impacts/muzzle flashes and sound effects.
- Commit and pass all five modflow gates: `lint`, `review`, `server`, `client`, `join`.

## Later
- Port across the Arc version/loader matrix (26.4, 26.2, 26.1.2, 1.21.1, 1.20.1; Forge & Fabric) after playtesting.
- Branding, Diorama gallery, CurseForge listing, wiki, and shared CI/release when Casey says so.

## Dependencies
- Required (strictly from `https://itmecasey.com/maven`):
  - `barelycore`
  - `arcdriller`
  - `arceffects`
- Optional (runtime/compat when available on 26.3):
  - BEI / JEI / REI
  - ModJS
  - Show Me What This Is (SMWTI)

## Look
- Arc Driller visual style (`minecraft-model-style`): dark gunmetal chassis, riveted brass/steel brackets, wound copper coils, subtle hazard bands, glowing color-wheel core and barrel accents, beveled 64px-per-block procedural textures.
- Articulated base mount + rotating yaw yoke + pitching barrel head with smooth interpolation, idle scan sweep, recoil kick, and glowing lock-on ring.
- Field Manual uses the vanilla Minecraft book texture recolored to fit the Arc Turrets gunmetal/copper/cyan palette.

## Questions asked
- Q: Should the GitHub repository for Arc Turrets (`ItMeCasey/ArcTurrets`) be public or private? A: Public repository (standard for CurseForge releases and wiki links).
- Q: NeoForge 26.4 is available and BarelyCore, ArcDriller, and ArcEffects all have 26.4 builds. Stick with 26.3 only for the first build? A: NeoForge 26.3 only (port to 26.4 and the rest of the Arc matrix after playtesting).
- Q: Does Arc Turrets need Arc Effects and is it an addon of Arc Driller? A: Required dependencies are `barelycore`, `arcdriller`, and `arceffects` strictly from `https://itmecasey.com/maven`; optional compat with BEI/JEI/REI, ModJS, and SMWTI (from the request).
- Q: Should Arc Turrets include an in-game guide book item? A: Yes — add an Arc Turrets Field Manual (vanilla book texture recolored to match the Arc look).
- Q: How should players swap barrel heads on a placed turret mount? A: Both — barrel head slot in the UI AND sneak-right-click in-world swap with a barrel item.
- Q: What blocks, items, power, upgrades, and visual style are included? A: Modular Turret Mount (floor/wall/ceiling), 4 barrel heads (Railgun, Chain-Tesla, Pulse Repeater, Cryo-Beam), Assembly Table crafting parts, FE + Arc Wireless Charger power, Arc Driller Upgrade Chips with 3D attachments, BarelyCore UI with color wheel/volume/filter/redstone, Arc Driller style, and Arc Effects rendering (from the request).

## Compatibility (required for the first release)

- [x] BEI, JEI, REI, EMI (recipes use `arcdriller:assembly` so BEI/JEI/REI show them automatically via Arc Driller; Field Manual clicks into BEI)
- [x] SMWTI (`ArcTurretsSmwtiPlugin` implemented across NeoForge/Forge `26.3`, `26.2`, `26.1.2`, `1.21.1`, `1.20.1`)
- [x] Datapack JSON done (16 `arcdriller:assembly` recipes + `field_manual.json` across `26.x`, `1.21.1`, and `1.20.1` plural `recipes/` + `loot_tables/`); ModJS/KubeJS scripting bridge deferred to a follow-up update
