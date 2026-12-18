package dev.cluvex.zedsecure.core.aether

/**
 * WARP protocol selected by an Aether profile.
 *
 * GOOL is the older WireGuard-in-WireGuard mode. WG_OVER_MASQUE is the newer
 * WireGuard-inside-MASQUE mode; both map to the native CLI's "gool" protocol,
 * but only classic GOOL receives --gool-classic.
 */
enum class AetherProtocol(
    val value: String,
    val coreValue: String = value,
) {
    WG("wg"),
    MASQUE("masque"),
    GOOL("gool"),
    MIM("mim"),
    WG_OVER_MASQUE("wg-over-masque", "gool");

    val overMasque: Boolean
        get() = this == MASQUE || this == MIM || this == WG_OVER_MASQUE

    val twoHops: Boolean
        get() = this == GOOL || this == MIM || this == WG_OVER_MASQUE

    val distinctHops: Boolean
        get() = this == GOOL || this == MIM

    companion object {
        fun fromString(s: String?): AetherProtocol {
            val value = s?.trim()?.lowercase()
            return when (value) {
                "wireguard", "warp" -> WG
                "wireguard-over-masque", "wg-over-masque" -> WG_OVER_MASQUE
                else -> entries.find { it.value == value } ?: WG
            }
        }
    }
}

/** MASQUE transport. */
enum class AetherTransport(val value: String) {
    HTTP3("h3"),
    HTTP2("h2");

    companion object {
        fun fromString(s: String?): AetherTransport =
            entries.find { it.value.equals(s?.trim(), ignoreCase = true) } ?: HTTP3
    }
}

/** How Tor is combined with the Aether tunnel. */
enum class AetherTor(val value: String) {
    OFF("off"),
    INSIDE("inside"),
    REVERSE("reverse"),
    ONLY("only");

    companion object {
        fun fromString(s: String?): AetherTor = when (s?.trim()?.lowercase()) {
            "inside", "chain" -> INSIDE
            "reverse" -> REVERSE
            "only" -> ONLY
            else -> OFF
        }
    }
}

/** How Aether's own Psiphon child client is combined with the Aether tunnel. */
enum class AetherPsiphon(val value: String) {
    OFF("off"),
    INSIDE("inside"),
    REVERSE("reverse"),
    ONLY("only");

    companion object {
        fun fromString(s: String?): AetherPsiphon = when (s?.trim()?.lowercase()) {
            "inside", "chain" -> INSIDE
            "reverse" -> REVERSE
            "only" -> ONLY
            else -> OFF
        }
    }
}

/** Aether's native endpoint scan modes. FAST/FULL retain compatibility with early Aether links. */
enum class AetherScanMode(val value: String) {
    FAST("turbo"),
    BALANCED("balanced"),
    FULL("thorough"),
    VERIFIED("verified"),
    IRONCLAD("ironclad");

    companion object {
        fun fromString(s: String?): AetherScanMode = when (s?.trim()?.lowercase()) {
            "fast", "turbo" -> FAST
            "full", "thorough" -> FULL
            "verified" -> VERIFIED
            "ironclad" -> IRONCLAD
            "balanced" -> BALANCED
            else -> BALANCED
        }
    }
}

/** IP version preference. */
enum class AetherIpVersion(val value: String) {
    AUTO("auto"),
    V4("v4"),
    V6("v6");

    companion object {
        fun fromString(s: String?): AetherIpVersion = when (s?.trim()?.lowercase()) {
            "auto", "both" -> AUTO
            "v6", "ipv6", "6" -> V6
            "v4", "ipv4", "4", null, "" -> V4
            else -> V4
        }
    }
}

/** The identity set Aether's --register command creates. */
enum class AetherKeyKind(val nativeValue: String) {
    ALL("all"),
    WIREGUARD("wg"),
    MASQUE("masque"),
    /** Classic WireGuard-in-WireGuard; registers two WireGuard identities. */
    GOOL("gool-classic"),
    MIM("mim"),
    /** WireGuard carried inside MASQUE; registers MASQUE plus its inner WireGuard identity. */
    WG_OVER_MASQUE("gool"),
}
