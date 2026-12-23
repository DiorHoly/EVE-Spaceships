# EVE Spaceships

**EVE Online–inspired spaceships for Minecraft Forge 1.20.1.**

Pilot 158 EVE hulls with an EVE-style fitting system, EVE's real models, UVs and liveries, layered
combat, warp, a cyno jump drive — and a completely customisable HUD.

| | |
|---|---|
| **Minecraft** | 1.20.1 |
| **Loader** | Forge 47.x (47.3.0+) |
| **Environment** | Client + server (multiplayer works) |
| **Dependencies** | None (Forge only) |
| **License** | MIT |
| **Version** | 0.2.1 |

> This mod is about **ships & equipment gameplay**: it adds no ores, worldgen or crafting recipes.
> Take ships and modules from the **EVE Spaceships** creative tab or `/give`.

---

## Contents

- [Highlights](#highlights)
- [Controls](#controls)
- [Getting started](#getting-started)
- [UI customisation (`config/eveships-ui/`)](#ui-customisation-configeveships-ui)
- [Configuration](#configuration)
- [Build from source](#build-from-source)
- [Automated tests](#automated-tests)
- [Project layout](#project-layout)
- [Credits & license](#credits--license)

---

## Highlights

### 158 ships from the four empires

- **Amarr 39 · Caldari 39 · Gallente 39 · Minmatar 41** — including each empire's **Navy Issue / Fleet
  Issue** variants (Apocalypse Navy Issue, Raven Navy Issue, Megathron Navy Issue, Typhoon Fleet Issue, …)
- Every hull class: **Shuttle 4 · Frigate 37 · Destroyer 16 · Cruiser 25 · Battlecruiser 24 ·
  Battleship 20 · Dreadnought 8 · Carrier 4 · Supercarrier 4 · Titan 4 · Industrial 8 · Freighter 4**
- **EVE's real 3D models**: ship meshes rebuilt from TriExporter `.3ds` exports (true EVE UVs, smooth normals)
- **EVE original liveries**: client albedo / material-mask / glow textures + official `graphicMaterialSets`
  palettes (Amarr ivory+gold, Caldari steel blue, Gallente grey-teal, Minmatar rust; navy sets for navy hulls)
- **EVE SDE stats**: slots, PG, CPU, capacitor & recharge, shield/armor/hull, four resistances, max velocity,
  signature radius, mass, inertia/align time, cargo, warp speed
- **Scale from EVE `radius`**: **13–65 blocks** (frigate 11.7–16.7, cruiser 19–26, battleship 27–30,
  dreadnought 45–46, titan 65); the chase camera pulls back automatically; the hitbox is a fixed-size box
  that **swaps axes with heading** (slightly smaller than the model)

### 168 EVE modules & EVE-style fitting

- **High / Mid / Low / Rig** slots with strict slot types; PG/CPU overload is flagged in the fitting UI
- **33 turrets**: projectiles (autocannons, artillery), hybrids (railguns, blasters), energy (pulse & beam lasers)
- **12 missile launchers**: rockets, light/heavy/cruise missiles, torpedoes, HAMs, rapid launchers, T2 variants
- **Propulsion**: afterburners & microwarpdrives (1MN/10MN)
- **Shield / armor**: shield boosters & extenders, armor repairers & plates, damage control, resist hardeners/membranes
- **EWAR**: stasis webifiers, warp scramblers/disruptors, energy neutralizers / nosferatu
- **Drones / fighters**: light/medium/heavy drone bays and a fighter bay
- **Engineering / rigs**: cap rechargers & batteries, nanofiber, inertial stabilizers, overdrive injectors, rigs
- **Live fitting stats**: DPS, alpha, EHP, shield/armor/hull, speed, signature radius, mass, align time,
  capacitor balance, drone DPS

### EVE-style combat

- **Four damage types** (EM / thermal / kinetic / explosive), resolved **shield → armor → hull** with each layer's resists
- Turret hit chance from optimal range / falloff / tracking / target signature; missiles fly, explode on hit or impact, splash
- Passive shield recharge, capacitor recharge, cap-starved weapons stop firing; active modules cycle on capacitor
- **Fire control modes** (G): manual / auto-hostile / auto-all / targeted (V to lock)
- **EWAR**: webs (−55% speed), warp scramblers/disruptors (block warp, interrupt alignment)
- **Drones & fighters** (U to launch/recall): auto-engage, orbit & shoot, retarget on kill, auto-recall on
  warp / dismount / destruction / refit
- Ships explode on destruction, dropping hull & fitted modules; HUD shows shield/armor/hull/capacitor bars

### Piloting, warp, autopilot & cyno jump drive

- **Mouse steers the nose** (yaw + pitch with inertia); W/S along the view, A/D strafe, Space/Ctrl up/down
- **Mass/inertia**: align time = mass × agility drives turning, acceleration and coasting — frigates are nimble,
  battleships heavy, titans massive; armor plates make a hull heavier and more sluggish
- **Camera**: C / F5 cycles first person / chase orbit / front; **X** toggles third-person free-look
  (mouse turns the camera only, heading stays); first person hides the hull
- **Warp** (Z): align in place for your align time, then fly straight through terrain to the waypoint
- **Waypoint autopilot**: N add waypoint, Y start, B clear, **L** waypoint list (select / delete / page);
  terrain-following climb when the path is blocked
- **Cynosural fields & capital jump drive**: light a 120 s beacon with a Cyno Field Generator; capitals
  (dreadnought and up) press **J** to open the beacon list (within 1000 blocks) and jump to the chosen one
  (50% capacitor, 30 s cooldown)
- While piloting: the player model, hotbar and hand are hidden; E opens the fitting screen

### HUD & full UI customisation

- **EVE Online–style HUD**: circular capacitor ring with shield/armor/hull arcs, speed, HP readouts,
  module tile rack with hotkey tags, target plate with fire-control strip, ship banner with status chips
- **Visual themes** — 8 built-in templates at `config/eveships-ui/*.json`: classic deep-space cyan, Amarr
  black-gold, Caldari cold blue, Gallente teal, Minmatar rust, a flat bar-gauge theme, neon violet, and a
  widget-based example. A theme sets 24 colours **and** component variants
  (ring vs bar gauges, panel corners, frame, active-module glow, locked-target frame)
- **Fully custom HUD widgets** — a template can carry a `"hud"` array that defines the whole HUD
  widget by widget: ring, bars, speed, hp_text, module_rack, target, banner, **custom text** (with
  `{ship}`, `{speed}`, `{cap}`, … placeholders), **custom panel**, and **custom PNG image**
  (drop a file into `config/eveships-ui/images/`)
- **In-game editor (H)**: drag / mouse-wheel-scale any element or widget (Ctrl+wheel scales the whole UI),
  arrow keys nudge, plus a theme picker with colour swatches; everything saves to
  `config/eveships-ui.json` (and widget edits are written back to the template's own JSON)
- **Language**: English + Simplified Chinese

---

## Controls

| Input | Action |
|---|---|
| Right-click a block with a ship item | Deploy the ship |
| Right-click a ship (empty hand) | Board / pilot |
| **E** (piloting) | Open the fitting screen |
| **Shift** | Dismount (sneak + right-click an unmanned ship to pack it back, modules included) |
| Mouse | Steer the nose (with inertia) |
| **W / S / A / D** | Thrust forward/back along the view / strafe left-right |
| **Space / Ctrl** | Up / down |
| **X** | Third-person free-look toggle |
| **C / F5** | Cycle camera |
| **R** (hold) | Fire turrets / missiles |
| **G** | Cycle fire-control mode |
| **V** | Lock / unlock aim target |
| **U** | Launch / recall drones & fighters |
| **N / Y / B** | Add waypoint / toggle autopilot / clear waypoints |
| **L** | Waypoint list (select / delete / clear, scroll to page) |
| **Z** | Warp to the current waypoint |
| **J** | Cyno beacon list — capital jump drive |
| **H** | HUD layout editor (move / scale / theme picker) |
| **1–9, 0, -, =, [, ]** | Toggle active modules 1–14 |

---

## Getting started

1. Get a ship (e.g. a Rifter frigate) and some modules (250mm Railgun, 1MN Afterburner, Small Shield Booster …)
2. **Right-click a block with the ship item** to deploy it; **right-click the ship empty-handed** to board
3. Press **E** to open fitting, drag modules into slots
4. **R** fire · **G** fire-control mode · **V** lock target · **U** launch drones
5. **N** add waypoint → **Y** autopilot · **Z** warp · **C** camera · **X** free look
6. **Shift** to dismount; sneak + right-click an unmanned ship to pack it back (modules included)

---

## UI customisation (`config/eveships-ui/`)

The folder is generated on first launch:

```
config/
├── eveships-ui.json            # active layout: anchors, uiScale, active theme name
└── eveships-ui/
    ├── 01-classic.json         # EVE Classic — deep-space cyan (default)
    ├── 02-amarr-gold.json      # Amarr — black & gold
    ├── 03-caldari-blue.json    # Caldari — cold blue
    ├── 04-gallente-teal.json   # Gallente — teal green
    ├── 05-minmatar-rust.json   # Minmatar — rust red
    ├── 06-flat-bars.json       # Minimal — bar gauges, no corners/frame/glow
    ├── 07-neon-purple.json     # Neon — violet / magenta
    ├── 08-custom-widgets.json  # Widget-based HUD example ("hud" array)
    ├── README.txt              # field reference generated by the mod
    └── images/                 # custom PNGs for "image" widgets
```

**In game**

- Press **H** → HUD layout editor. Drag an element/widget to move it, mouse wheel to scale it,
  **Ctrl + wheel** (or the global ± buttons) to scale the whole UI, arrow keys to nudge (Shift = finer).
  `Reset`, `All ±`, `Sel ±`, `Done` buttons are at the bottom; the current theme name is shown top-left.
- **UI Templates ▸** (top-right) opens the theme picker: every `*.json` in the folder is listed with a
  colour-swatch preview. Click a row to apply it (saved immediately). **Rescan** re-reads the folder after
  you add or edit a file — no restart needed. **Default theme** restores the built-in classic look.
- Edits made in the editor are saved to `eveships-ui.json`; in widget mode they are written back into the
  active template's `*.json`.

### Theme JSON format

```json
{
  "name": "My theme",
  "description": "one-line description",
  "colors": {
    "panel": "#E6081219", "panelHead": "#D80E1F2A", "inset": "#66040A0E",
    "row": "#9910202A", "rowHover": "#D0163C4C", "rowActive": "#CC1A4556",
    "border": "#FF2A6072", "borderDim": "#882A6072",
    "accent": "#FF4FD8FF", "accentDim": "#994FD8FF",
    "text": "#FFD8EAF2", "dim": "#FF7F97A6",
    "gold": "#FFFFC65A", "green": "#FF6FF0A4", "red": "#FFFF5E5E", "orange": "#FFFFA23C",
    "shield": "#FF3E8FE8", "armor": "#FFD9A431", "hull": "#FFC84040", "cap": "#FF32D8D8",
    "btn": "#FF17303C", "btnHover": "#FF24566A", "track": "#FF16262E", "barTrack": "#FF0A141A"
  },
  "components": {
    "gauge": "ring",        // "ring" = capacitor ring + arcs, "bars" = stacked bar gauges
    "corners": true,        // panel corner brackets
    "frame": true,          // thin panel border
    "glow": true,           // bright double border on active module tiles
    "targetFrame": true     // gold pulsing frame on the locked-target plate
  }
}
```

Colours are hex strings: `RRGGBB` (opaque) or `AARRGGBB` (with alpha). Any missing field falls back to
the default value. Themes recolour the HUD **and** the fitting / waypoint / cyno / editor / picker screens.

### Custom HUD widgets (`"hud": [...]`)

Add a `"hud"` array to a template to define the whole HUD. (Without it, the legacy three-element layout
from `eveships-ui.json` is used.) Each entry is one widget; `type` is required, everything else is optional:

| `type` | Draws | Anchor |
|---|---|---|
| `ring` | capacitor ring + shield/armor/hull arcs + % | ring centre |
| `bars` | stacked shield/armor/hull/cap bars + speed | panel centre |
| `speed` | speed value + speed bar | top-left |
| `hp_text` | shield / armor / hull numbers (3 lines) | top-left |
| `module_rack` | module icon tiles with hotkey tags | top-left |
| `target` | fire-control strip + locked-target plate | plate centre |
| `banner` | ship name banner + status chips | top-left |
| `text` | custom text with `{placeholders}` | left / centre / right end (`align`) |
| `panel` | decorative panel box | top-left |
| `image` | custom PNG from `config/eveships-ui/images/` | top-left |

Per-widget fields: `x`, `y` (0–1 screen fraction), `scale`, `color` (text colour / panel border),
`align` (`left` | `center` | `right`), `width`, `height` (px for panel/image), `background`
(panel behind text), `columns` (module_rack tiles per row), `enabled`, `text`, `image`.

`text` placeholders: `{ship}` · `{class}` · `{race}` · `{speed}` · `{maxspeed}` · `{shield}` ·
`{armor}` · `{hull}` · `{cap}` · `{maxcap}` · `{waypoints}` · `{firemode}`

```json
"hud": [
  { "type": "ring", "x": 0.5, "y": 0.895, "scale": 1.0 },
  { "type": "speed", "x": 0.3875, "y": 0.839 },
  { "type": "module_rack", "x": 0.5604, "y": 0.857, "columns": 5 },
  { "type": "text", "x": 0.992, "y": 0.014, "align": "right",
    "text": "★ {ship} · {speed} m/s", "color": "#FF9FE8FF" },
  { "type": "image", "x": 0.01, "y": 0.90, "image": "logo.png", "scale": 0.5 }
]
```

Custom images: put PNG files in `config/eveships-ui/images/` and reference them by file name.

---

## Configuration

`config/eveships-common.toml` — balance settings:

| Key | Default | Meaning |
|---|---|---|
| `balance.damageScale` | 4.0 | multiplier on weapon volley damage (EVE numbers are balanced for long fights) |
| `balance.rangeScale` | 250.0 | EVE metres ÷ this = Minecraft blocks |
| `balance.speedDivisor` | 150.0 | EVE max velocity (m/s) ÷ this = blocks per second |
| `balance.autoAcquireRange` | 48.0 | auto fire-control acquisition radius (blocks) |
| `balance.warpSpeed` | 4.0 | warp flight speed (blocks per tick) |
| `balance.warpMinDistance` | 16.0 | minimum warp distance (blocks) |
| `balance.webFactor` | 0.45 | speed multiplier when stasis-webbed |

---

## Build from source

Requirements: **JDK 17** and **Gradle 8.8** (the Gradle wrapper is included). On Windows:

```bat
set JAVA_HOME=C:\Program Files\Zulu\zulu-17
gradlew.bat build               :: builds build/libs/eveships-0.2.1.jar
gradlew.bat runClient           :: launches a dev client
gradlew.bat runGameTestServer   :: runs the in-game test suite
```

On macOS / Linux use `./gradlew` instead. Install the built jar into your Forge 1.20.1 `mods/` folder.

---

## Automated tests

`runGameTestServer` runs **46 in-game tests** on a real Minecraft server: layered damage and resists,
kill drops, fitting math, capacitor starvation, fire-control modes, target locking, waypoint autopilot
flight, simulated pilot movement, turret kills, auto-acquire, missile flight & explosion, shield/armor
repairers, warp (align → cruise → arrival, close-range deny), warp disruption, stasis webs, quick-fit
and slot validation, mouse steering (pitch + climb + inertia lag), strafing and vertical thrust,
un-sticking when buried, active-module gating, propulsion bonus, turn inertia, hull-class turn-rate
differences, free-look behaviour, mass → inertia, waypoint-list select/delete, drones & fighters,
drone packet registration, pilot hitbox exclusion, content-expansion sanity checks, hull
mass/inertia regressions, UI theme parsing & application, and the widget-based HUD template.

---

## Project layout

```
src/main/java/com/eveships/
├── EveShipsMod.java           # main class: data load, registration, networking
├── core/                      # data model + fitting engine + JSON database
│   ├── ShipHull / ModuleDef   # hull and module definitions (EVE-style fields)
│   ├── Fitting / FittingCalculator / FittingStats
│   └── ShipDatabase           # loads JSON from data/eveships/ at startup
├── entity/ShipEntity.java     # drivable ship entity (flight, inertia, interaction)
├── menu/FittingMenu.java      # fitting menu (slot validation, stat sync)
├── network/                   # C2S/S2C packets
├── init/                      # registries (items, entities, menus, creative tab)
├── config/                    # common config
├── gametest/                  # in-game test suite
└── client/                    # renderers, HUD, screens, UI theme/widget system
src/main/resources/
├── data/eveships/             # hull & module JSON data (data-driven)
├── assets/eveships/lang/      # language files (English + Simplified Chinese)
├── assets/eveships/models/    # ship meshes (EVM2, gzip)
└── assets/eveships/textures/  # textures
```

---

## Credits & license

- Hull models / UVs: community TriExporter exports ([Drewzar/eve-stls](https://github.com/Drewzar/eve-stls)),
  converted to this mod's EVM2 mesh format
- Icons: official EVE ship / module icons (`images.evetech.net/types/<typeID>/icon`)
- Textures & colours: EVE client hull textures + EVE Static Data Export (SDE)
- All EVE Online names, models, icons and textures are © **CCP hf.** This is a non-commercial fan project,
  not affiliated with CCP.
- Code is open source under **MIT** — see [LICENSE.txt](LICENSE.txt). Author: **Starlinn**.
