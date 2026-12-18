# Aether Stage 3 – Link Parser & Profile Conversion

Added:

| File | Purpose |
|------|--------|
| `AetherLinkParser.kt` | Parse `aether://` links → `AetherProfile` and the reverse |

## Supported link shape (examples)

```
aether://MyWARP@engage.cloudflareclient.com:2408?protocol=wg&private-key=...&public-key=...
aether://?protocol=masque&transport=h3&tor=reverse&psiphon=off&endpoint=...
aether://?protocol=gool&private-key=...&scan=full
```

## API

```kotlin
val profile = AetherLinkParser.parse(linkString)   // AetherProfile?
val link    = AetherLinkParser.toShareLink(profile)
val isAether = AetherLinkParser.isAetherLink(anyString)
```

## Still isolated

- No changes to the main Server / Profile / Subscription models
- No UI changes yet
- No registration inside StartPlanner / ZedVpnService yet

Next (Stage 4): Aether editor UI  
Next (Stage 5): Engine registration so Aether can be selected and started like other engines
