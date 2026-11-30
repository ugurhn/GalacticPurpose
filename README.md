# Galactic Purpose (`0.1.0-alpha.1` — Early Alpha / WIP)

> **⚠️ WORK-IN-PROGRESS NOTICE**
>
> This project is an **early work-in-progress (`0.1.0-alpha.1`) prototype**. Gameplay balance, visuals, textures, audio mixing, and UI are under active development and shared primarily for early playtesting and feedback.

> **🪐 GALACTICRAFT 5 (GC5) COMPATIBILITY ROADMAP**
>
> Until **Galacticraft 5 (GC5)** releases for Minecraft `1.21.1`, **Galactic Purpose** ships completely standalone with its own **built-in Mars dimension and planetary terraforming system**. Once Galacticraft 5 is released, Galactic Purpose will be updated for **full GC5 compatibility**.

---

## 📦 Requirements & Dependencies

Galactic Purpose has **no third-party library or content mod dependencies** beyond standard Fabric:

| Dependency | Status | Notes |
| --- | --- | --- |
| **Minecraft `1.21.1`** | Required | Target game version |
| **Java `21+`** | Required | Standard Minecraft 1.21 runtime |
| **Fabric Loader `0.20.1+`** | Required | [fabricmc.net](https://fabricmc.net/) |
| **Fabric API** (`0.116.17+1.21.1`+) | Required | Download from [Modrinth](https://modrinth.com/mod/fabric-api) or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/fabric-api) |
| **TeamReborn Energy `4.1.0`** | **Bundled** | Embedded directly inside the mod `.jar` — no separate download needed |

---

## ⭐ Recommended Companion Mods (Optional)

While not required, installing these quality-of-life mods makes crafting, navigation, and performance much smoother on `1.21.1` (Fabric):

| Mod | Purpose |
| --- | --- |
| **REI (Roughly Enough Items)** / **EMI** / **JEI** | Browse all custom crafting recipes, fuel tiers, armor sets, backpacks, and multiblock components in-game |
| **Sodium** + **Lithium** + **FerriteCore** | High FPS and lower RAM usage during live Mars terraforming, colossal wormholes, and multi-dimension flights |
| **Jade** (or **WTHIT**) | View block names, machine status, and energy levels directly in your HUD |
| **Xaero's Minimap** + **Xaero's World Map** | Track your Shipyard, Wormhole Observatory, exoplanet landmarks, and the 6 Mars Magnetosphere Spire sectors |
| **Mod Menu** | Easily inspect installed mods and descriptions from the title screen |

*(Optional: If you prefer external storage mods alongside Galactic Purpose's built-in 3-tier Expedition Backpacks, mods like **Traveler's Backpack** or **Sophisticated Backpacks** work cleanly side-by-side.)*

---

## 🚀 Key Features

- **9×6×9 Multiblock Starship Shipyard (Drydock Gantry):** Assemble a full gantry drydock with the **Structure Assembler** wand, load 8 spacecraft engineering modules + `100k RF`, and watch a 5-second overhead laser-welding sequence physically fabricate your **Horizon Lander** on the pad. Parked ships on the bay automatically receive hull repair and RF charging.
- **Physical 3D Horizon Lander Flight:** True Newtonian & hybrid VTOL/aerodynamic flight with per-planet gravity and atmosphere (including zero-atmosphere vacuum drift), `0–100%` gradual throttle, articulated `0°–81°` vectoring nozzles, `+9°` Center-of-Mass **Hover Mode (`[R]`)**, curved banking turns, dynamic fuel burn, hull damage/repair, and mid-air **Auto-Land (`[G]`)**.
- **Co-op Multiplayer & Fleet Landings:** Up to **4 players** can ride a single starship together, share the same walkable `orbital_transit` cabin, and arrive seated together on destination planets. Includes **world-shared co-op quest progression**, **26+ block de-conflicted multi-ship landings**, and **launch-origin return memory**.
- **3-Tier Astronaut Expedition Backpacks (`[B]`):** Upgradeable **27 / 45 / 54 slot** backpacks that preserve all stored items on upgrade; Tier 2 & 3 automatically feed RF from internal energy cells to your equipped hazard suit, and Tier 3 is fire/lava proof.
- **Solar Collapse, Live Mars Terraforming & 6-Sector Magnetosphere:** Overworld solar instability phases, live 3-stage Mars terraforming (melting polar ice, rising seas, greening biosphere), Red Giant CME solar storms, leak-checked Lead Concrete shelters, and a 6-sector planetary Magnetosphere Spire network.
- **4 Exoplanets, 7×7×7 Aether Reactor & Stellar Engineering Endgame:** Explore **Hephaestus-IV**, **Pelagia-9**, **Nyx-0**, and **Sanctuary** with Erebus Black Hole tidal gravity, assemble the 7×7×7 Aether Reactor with the Structure Assembler wand, exile the dying Red Giant star through a wormhole, ignite a new star spectrum, and restore Earth.

---

## 🎮 Controls Summary

- **Expedition Backpack:** `[B]` anywhere in inventory (rebindable) or Right-Click in hand
- **Board Ship / Cargo:** Right-Click to board (up to 4 crew) · `Shift + Right-Click` or `[I]` while seated for Cargo & Fuel
- **Manual Physical Flight:** `[Space / Ctrl]` Throttle · `[W / S]` Pitch · `[A / D]` Bank & Turn · `[Q / E]` RCS Yaw · `[R]` Hover Mode (`+9°`) · `[V]` VTOL / Cruise Jet · `[L]` Landing Skids · `[X]` Cut Throttle · `[G]` Auto-Land (airborne) / Launch (parked)
- **Orbital Transit Cabin (`orbital_transit`):** `[Shift]` Magnetic Boots · Right-Click bridge seats · Press `[G]` (or click the Helm) after arrival countdown to engage planetary descent or wormhole re-entry
- **Flight Director Transponder:** Right-Click a parked ship to bind, then Right-Click any target block (`6–1000 m`) for autonomous curved relocation flight
- **Structure Assembler Wand:** Right-Click a core block to assemble multiblocks from your inventory (Wormhole, Shipyard, Magnetosphere Spire, Solar Array, Fuel Turbine, Aether Reactor); `Shift + Right-Click` air to toggle Wormhole tier (`7×5×7` / `45×41×45`)

---

## 🧪 In-Game Test Commands

> Requires Cheats / OP (`permission level 2`).

### Instant Multiblock & Ship Setups
```mcfunction
# Powered & loaded 9x6x9 Starship Shipyard
/galacticpurpose shipyard build

# Fueled & cooled 7x7x7 Aether Reactor
/galacticpurpose reactor build

# 45x41x45 Colossal Wormhole + Magnetic Runway + Parked Horizon Lander
/galacticpurpose wormhole build colossal stable hephaestus_iv
/galacticpurpose wormhole build colossal stable pelagia_9
/galacticpurpose wormhole build colossal stable nyx_0
/galacticpurpose wormhole build colossal stable sanctuary
```

Additional Wormhole / Ship commands:
```mcfunction
/galacticpurpose wormhole build colossal unstable
/galacticpurpose wormhole build small stable hephaestus_iv
/galacticpurpose wormhole collapse colossal
/galacticpurpose ship spawn
/galacticpurpose transit hephaestus_iv
```

### Planet Travel, Tidal Orbit & Stellar Endgame
```mcfunction
/galacticpurpose goto mars
/galacticpurpose goto hephaestus_iv
/galacticpurpose goto pelagia_9
/galacticpurpose goto nyx_0
/galacticpurpose goto sanctuary
/galacticpurpose return

/galacticpurpose orbit zenith
/galacticpurpose orbit horizon
/galacticpurpose orbit nadir

/galacticpurpose testkit stellar
/galacticpurpose stellar void_orbit
/galacticpurpose stellar earth_orbit
```

### Overworld Collapse & Mars Terraforming
```mcfunction
/galacticpurpose codex
/galacticpurpose status
/galacticpurpose setday 30

/galacticpurpose mars status
/galacticpurpose mars testmode true
/galacticpurpose mars set 50 50 50
/galacticpurpose mars redgiant true
/galacticpurpose mars storm countdown
/galacticpurpose mars storm warning
/galacticpurpose mars storm active
```

### Quick Item Grants (`/give`)
```mcfunction
/give @s galacticpurpose:structure_assembler
/give @s galacticpurpose:expedition_backpack
/give @s galacticpurpose:cargo_backpack
/give @s galacticpurpose:ark_backpack
/give @s galacticpurpose:flight_director
/give @s galacticpurpose:starship_fuel_cell 16
/give @s galacticpurpose:mission_codex
```

---

## 🛠️ Building & Testing from Source

On Windows, double-click **[run-test-client.bat](run-test-client.bat)** to launch the development client directly, or run Gradle from the terminal:

```bash
# Launch development client
./gradlew runClient

# Build distributable mod JAR (outputs to build/libs/)
./gradlew build

# Run all JUnit unit tests + Fabric GameTests
./gradlew test runGameTest
```
*(Use `.\gradlew.bat` on Windows PowerShell.)*

---

## 📜 License & Audio Credits

- Source code and original assets are licensed under the **[MIT License](LICENSE)**.
- Rocket propulsion audio is derived from public-domain **NASA** recordings (`CC PDM 1.0`) — see [CREDITS.md](CREDITS.md) for full attribution.
