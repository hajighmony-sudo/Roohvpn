# ZX and Flasher integration boundaries

## GHOST ZX

The ZX extension remains inside `ghost-mod/android/src/main/java/com/roohvpn/ghost/zx/`.
It is an optional GHOST MOD enhancement and must not replace the existing GhostModManager,
GhostConnectInterceptor, VPN service, settings schema, or engine configuration.

## Flasher is a separate Android feature

Flasher is **not part of GHOST MOD**. Its Android implementation lives in:

`app/src/main/java/dev/cluvex/zedsecure/flasher/FlasherController.kt`

Its user-facing controls belong in a dedicated **Flasher** group inside
**Settings > Advanced**. The group is independent from every GHOST MOD control and
must remain available regardless of whether GHOST MOD is enabled.

The settings are persisted as dedicated `flasher*` fields in `AppSettings`.
`AppSettings.toFlasherConfig()` maps those values into the Android controller. A caller
that constructs `FlasherController` can supply an up-to-date `AppSettings` provider;
the legacy SharedPreferences store remains only as a fallback.

## Runtime event wiring

The controller exposes separate lifecycle hooks:
- `onTunnelStarting()` resets its one-shot successful-connection signal.
- `onTrafficObserved(downBytes, upBytes)` signals connection after real traffic is observed.
- `playManualDisconnect()` signals a user-requested disconnect.

Wire those hooks from the app's VPN lifecycle on a background dispatcher. Do not call
the blocking torch methods from the Compose main thread. Unexpected tunnel failures
should remain silent. No GHOST MOD state should enable, disable, or modify Flasher.

## Validation status

The UI and settings model provide an independent Advanced-settings section. Runtime
lifecycle wiring and device-level flashlight testing must be verified separately;
adding the section does not claim the feature is already active on every device.
