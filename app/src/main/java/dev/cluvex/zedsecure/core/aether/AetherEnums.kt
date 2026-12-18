package dev.cluvex.zedsecure.core.aether

/** Protocol modes supported by the Aether core. */
enum class AetherProtocol(val value: String) {
    WG("wg"),
    MASQUE("masque"),
    GOOL("gool"),
    MIM("mim");

    val overMasque: Boolean get() = this == MASQUE || this == GOOL || this == MIM

    companion object {
        fun fromString(s: String?): AetherProtocol =
            entries.find { it.value.equals(s?.trim(), ignoreCase = true) } ?: WG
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
        fun fromString(s: String?): AetherTor =
            entries.find { it.value.equals(s?.trim(), ignoreCase = true) } ?: OFF
    }
}

/** How Psiphon is combined with the Aether tunnel. */
enum class AetherPsiphon(val value: String) {
    OFF("off"),
    INSIDE("inside"),
    REVERSE("reverse"),
    ONLY("only");

    companion object {
        fun fromString(s: String?): AetherPsiphon =
            entries.find { it.value.equals(s?.trim(), ignoreCase = true) } ?: OFF
    }
}

/** Scan mode for endpoint discovery. */
enum class AetherScanMode(val value: String) {
    FAST("fast"),
    FULL("full");

    companion object {
        fun fromString(s: String?): AetherScanMode =
            entries.find { it.value.equals(s?.trim(), ignoreCase = true) } ?: FAST
    }
}

/** IP version preference. */
enum class AetherIpVersion(val value: String) {
    AUTO("auto"),
    V4("v4"),
    V6("v6");

    companion object {
        fun fromString(s: String?): AetherIpVersion =
            entries.find { it.value.equals(s?.trim(), ignoreCase = true) } ?: AUTO
    }
}

/** WARP identity sets understood by Aether's --register command. */
enum class AetherKeyKind(val nativeValue: String) {
    ALL("all"),
    WIREGUARD("wg"),
    MASQUE("masque"),
    GOOL("gool"),
    MIM("mim"),
}
