# Aether Stage 2 – Core Management Classes

Added in package `dev.cluvex.zedsecure.core.aether` (completely isolated):

| File | Purpose |
|------|--------|
| `AetherEnums.kt` | Protocol, Transport, Tor, Psiphon, ScanMode, IpVersion |
| `AetherProfile.kt` | Minimal profile data for starting the core |
| `AetherCoreManager.kt` | Owns the `libaether.so` process (start/stop/args/env) |
| `AetherController.kt` | High-level controller in the same style as PsiphonController / TorController |

## What is ready

- Process lifecycle for Aether
- Argument builder for the main modes (wg / masque / gool / mim + tor/psiphon combinations)
- Environment variables for Psiphon binary and lyrebird PT
- Ready / exit callbacks

## What is NOT done yet (later stages)

- Full editor UI
- `aether://` link parsing and profile storage in the main model
- Registration as a selectable engine inside `StartPlanner` / `ZedVpnService`
- Endpoint scanner UI and WARP key management screens
- Mention / tagging in the server list

No existing engine, service, UI or routing code was modified.
