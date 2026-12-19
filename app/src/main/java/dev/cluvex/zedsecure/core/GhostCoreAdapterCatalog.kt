package dev.cluvex.zedsecure.core

import java.util.Locale

/**
 * Truthful capability inventory for the GHOST MOD adapters.
 *
 * This registry describes what the selected engine adapter can really configure.
 * It does not infer support from a UI switch, a config field, or a generic hint map.
 */
object GhostCoreAdapterCatalog {

    enum class State {
        CONDITIONAL,
        DELEGATED,
        LIFECYCLE_ONLY,
        NOT_SUPPORTED,
        UNKNOWN,
    }

    enum class Feature {
        TLS_FRAGMENTATION,
        TLS_FINGERPRINT,
        REALITY_OR_VISION_OVERRIDE,
        PACKET_DESYNCHRONIZATION,
        DECOY_OR_MORPHING,
        KERNEL_ZERO_COPY,
        QUEUE_DISCIPLINE,
        SOCKET_BATCH_TUNING,
    }

    data class FeatureStatus(
        val feature: Feature,
        val state: State,
        val detailFa: String,
    )

    data class Report(
        val coreNameFa: String,
        val adapterId: String,
        val lifecycleManaged: Boolean,
        val features: List<FeatureStatus>,
    ) {
        fun summaryFa(): String = buildString {
            append(coreNameFa).append(" / ").append(adapterId).append(" • ")
            append(
                features.joinToString("؛ ") { status ->
                    featureLabel(status.feature) + ": " + stateLabel(status.state)
                },
            )
        }
    }

    private fun featureLabel(feature: Feature): String = when (feature) {
        Feature.TLS_FRAGMENTATION -> "Fragmentation"
        Feature.TLS_FINGERPRINT -> "uTLS fingerprint"
        Feature.REALITY_OR_VISION_OVERRIDE -> "Reality/Vision override"
        Feature.PACKET_DESYNCHRONIZATION -> "Fake Packet/Desync"
        Feature.DECOY_OR_MORPHING -> "Decoy/Morphing"
        Feature.KERNEL_ZERO_COPY -> "Kernel Zero-Copy"
        Feature.QUEUE_DISCIPLINE -> "FQ-CoDel"
        Feature.SOCKET_BATCH_TUNING -> "TCP/UDP socket tuning"
    }

    private fun stateLabel(state: State): String = when (state) {
        State.CONDITIONAL -> "پشتیبانی مشروط"
        State.DELEGATED -> "وابسته به عضو زنجیره"
        State.LIFECYCLE_ONLY -> "فقط چرخه نشست"
        State.NOT_SUPPORTED -> "پیاده‌سازی نشده"
        State.UNKNOWN -> "هسته ناشناخته"
    }

    private val allFeatures = Feature.entries

    private fun report(
        coreNameFa: String,
        adapterId: String,
        supported: Map<Feature, String> = emptyMap(),
        lifecycleManaged: Boolean = true,
    ): Report = Report(
        coreNameFa = coreNameFa,
        adapterId = adapterId,
        lifecycleManaged = lifecycleManaged,
        features = allFeatures.map { feature ->
            val detail = supported[feature]
            FeatureStatus(
                feature = feature,
                state = if (detail == null) State.NOT_SUPPORTED else State.CONDITIONAL,
                detailFa = detail ?: "آداپتور اجرایی برای این قابلیت وجود ندارد.",
            )
        },
    )

    private val xray = report(
        coreNameFa = "Xray",
        adapterId = "xray-fragment-utls",
        supported = mapOf(
            Feature.TLS_FRAGMENTATION to "فقط روی outbound و transport سازگار با Fragment تنظیم می‌شود.",
            Feature.TLS_FINGERPRINT to "فقط وقتی پروفایل واقعاً TLS/Reality قابل تنظیم دارد.",
        ),
    )

    private val singBox = report(
        coreNameFa = "sing-box",
        adapterId = "sing-box-tls",
        supported = mapOf(
            Feature.TLS_FRAGMENTATION to "فقط outboundهای TLS سازگار؛ QUIC و Naive مستثنا هستند.",
            Feature.TLS_FINGERPRINT to "فقط outboundهای TLS سازگار؛ QUIC و Naive مستثنا هستند.",
        ),
    )

    private val aether = report(
        coreNameFa = "Aether",
        adapterId = "aether-masque",
        supported = mapOf(
            Feature.TLS_FRAGMENTATION to "فقط MASQUE روی HTTP/2؛ با درخواست Fragment مسیر به HTTP/2 تغییر می‌کند.",
            Feature.TLS_FINGERPRINT to "فقط MASQUE و فقط presetهای شناخته‌شده در Aether CLI.",
        ),
    )

    /**
     * Refines the generic Aether catalog using the actual selected protocol and fingerprint.
     * Pure WireGuard is not reported as supporting TLS features.
     */
    fun forAetherProfile(profile: dev.cluvex.zedsecure.core.aether.AetherProfile): Report {
        val supported = linkedMapOf<Feature, String>()
        if (profile.protocol.overMasque) {
            supported[Feature.TLS_FRAGMENTATION] =
                "این پروفایل MASQUE است؛ Fragmentation فقط روی HTTP/2 قابل اعمال است."
            if (dev.cluvex.zedsecure.core.aether.AetherTlsFingerprint.supports(profile.tlsFingerprint)) {
                supported[Feature.TLS_FINGERPRINT] =
                    "Fingerprint فعلی با presetهای این نسخه از Aether CLI سازگار است."
            }
        }
        val routeName = if (profile.protocol.overMasque) "Aether / MASQUE" else "Aether / WireGuard"
        return report(
            coreNameFa = routeName,
            adapterId = if (profile.protocol.overMasque) "aether-masque" else "aether-wireguard-no-tls-adapter",
            supported = supported,
        )
    }

    private val lifecycleOnlyCores = mapOf(
        "openconnect" to ("OpenConnect" to "openconnect-lifecycle"),
        "psiphon" to ("Psiphon" to "psiphon-lifecycle"),
        "tor" to ("Tor" to "tor-lifecycle"),
        "ssh" to ("SSH" to "ssh-lifecycle"),
        "dnstunnel" to ("DNS Tunnel" to "dns-tunnel-lifecycle"),
        "masterdns" to ("MasterDNS" to "masterdns-lifecycle"),
    )

    fun forKind(kind: String): Report {
        val normalized = kind.lowercase(Locale.ROOT).filter(Char::isLetterOrDigit)
        return when {
            normalized.contains("crosschain") ->
                Report(
                    coreNameFa = "Cross-chain",
                    adapterId = "per-member-delegation",
                    lifecycleManaged = true,
                    features = allFeatures.map {
                        FeatureStatus(
                            feature = it,
                            state = State.DELEGATED,
                            detailFa = "هر عضو فقط آداپتور مخصوص موتور خودش را دریافت می‌کند.",
                        )
                    },
                )
            normalized.contains("snispoof") -> xray.copy(coreNameFa = "SNI Spoof / Xray")
            normalized.contains("singbox") -> singBox
            normalized.contains("aether") -> aether
            normalized.contains("xray") || normalized == "v2ray" -> xray
            normalized.contains("ikev2") ->
                report("IKEv2 سیستمی", "android-vpn-manager", lifecycleManaged = false)
            else -> {
                val match = lifecycleOnlyCores.entries.firstOrNull { normalized.contains(it.key) }
                if (match != null) {
                    report(match.value.first, match.value.second)
                } else {
                    Report(
                        coreNameFa = "هسته نامشخص",
                        adapterId = "unknown",
                        lifecycleManaged = false,
                        features = allFeatures.map {
                            FeatureStatus(it, State.UNKNOWN, "نوع هسته برای انتخاب آداپتور مشخص نیست.")
                        },
                    )
                }
            }
        }
    }
}
