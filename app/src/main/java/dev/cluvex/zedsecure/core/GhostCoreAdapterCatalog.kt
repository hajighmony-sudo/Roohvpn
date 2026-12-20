package dev.cluvex.zedsecure.core

import dev.cluvex.zedsecure.core.aether.AetherProfile
import dev.cluvex.zedsecure.core.aether.AetherTlsFingerprint
import dev.cluvex.zedsecure.core.aether.AetherTransport
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Locale

/**
 * Truthful capability inventory for GHOST MOD adapters.
 *
 * CONFIGURED means an option is present in the generated configuration. It is not proof that
 * the remote peer accepted it or that a real-device data-plane test succeeded.
 */
object GhostCoreAdapterCatalog {

    enum class State {
        CONFIGURED,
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
                    featureLabel(status.feature) + ": " + stateLabel(status.state) + " — " + status.detailFa
                },
            )
        }
    }

    private val allFeatures = Feature.entries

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
        State.CONFIGURED -> "در کانفیگ فعلی درج شده؛ اجرای سمت سرور هنوز تأیید نشده"
        State.CONDITIONAL -> "پشتیبانی مشروط؛ در کانفیگ فعلی فعال نیست"
        State.DELEGATED -> "واگذارشده به عضو زنجیره"
        State.LIFECYCLE_ONLY -> "فقط چرخه نشست"
        State.NOT_SUPPORTED -> "پیاده‌سازی نشده / در این مسیر پشتیبانی ندارد"
        State.UNKNOWN -> "هسته ناشناخته"
    }

    fun unknownReport(coreNameFa: String, adapterId: String): Report = Report(
        coreNameFa = coreNameFa,
        adapterId = adapterId,
        lifecycleManaged = false,
        features = allFeatures.map {
            FeatureStatus(it, State.UNKNOWN, "کانفیگ قابل‌خواندن نبود؛ وضعیت این قابلیت مشخص نیست.")
        },
    )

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

    private fun reportFromConfig(
        coreNameFa: String,
        adapterId: String,
        configured: Map<Feature, String>,
        conditional: Map<Feature, String>,
        lifecycleManaged: Boolean = true,
    ): Report = Report(
        coreNameFa = coreNameFa,
        adapterId = adapterId,
        lifecycleManaged = lifecycleManaged,
        features = allFeatures.map { feature ->
            val configuredDetail = configured[feature]
            val conditionalDetail = conditional[feature]
            val state = when {
                configuredDetail != null -> State.CONFIGURED
                conditionalDetail != null -> State.CONDITIONAL
                else -> State.NOT_SUPPORTED
            }
            FeatureStatus(
                feature = feature,
                state = state,
                detailFa = configuredDetail ?: conditionalDetail
                    ?: "آداپتور اجرایی برای این قابلیت در این مسیر وجود ندارد.",
            )
        },
    )

    private val xray = report(
        coreNameFa = "Xray",
        adapterId = "xray-fragment-utls",
        supported = mapOf(
            Feature.TLS_FRAGMENTATION to "Xray Fragment outbound را در صورت سازگاری پروفایل می‌سازد.",
            Feature.TLS_FINGERPRINT to "Fingerprint فقط روی TLS/Reality سازگار قرار می‌گیرد.",
        ),
    )

    private val singBox = report(
        coreNameFa = "sing-box",
        adapterId = "sing-box-tls",
        supported = mapOf(
            Feature.TLS_FRAGMENTATION to "فقط outboundهای TLS فعال و سازگار؛ QUIC و Naive مستثنا هستند.",
            Feature.TLS_FINGERPRINT to "فقط outboundهای TLS فعال و سازگار؛ QUIC و Naive مستثنا هستند.",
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

    private val lifecycleOnlyCores = mapOf(
        "wireguard" to ("WireGuard" to "wireguard-lifecycle"),
        "amneziawg" to ("AmneziaWG" to "amneziawg-lifecycle"),
        "openconnect" to ("OpenConnect" to "openconnect-lifecycle"),
        "psiphon" to ("Psiphon" to "psiphon-lifecycle"),
        "tor" to ("Tor" to "tor-lifecycle"),
        "ssh" to ("SSH" to "ssh-lifecycle"),
        "dnstunnel" to ("DNS Tunnel" to "dns-tunnel-lifecycle"),
        "masterdns" to ("MasterDNS" to "masterdns-lifecycle"),
    )

    private val knownUnsupportedCores = mapOf(
        "hysteria2" to ("Hysteria2" to "hysteria2-no-ghost-adapter"),
        "hysteria" to ("Hysteria" to "hysteria-no-ghost-adapter"),
        "tuic" to ("TUIC" to "tuic-no-ghost-adapter"),
        "naive" to ("Naive" to "naive-no-ghost-adapter"),
    )

    /** Generic capability matrix when no concrete generated configuration is available. */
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
                            detailFa = "هر عضو فقط آداپتور مخصوص موتور خودش را دریافت می‌کند؛ عضو ممکن است فاقد آن قابلیت باشد.",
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
                val unsupported = knownUnsupportedCores.entries.firstOrNull { normalized.contains(it.key) }
                val match = lifecycleOnlyCores.entries.firstOrNull { normalized.contains(it.key) }
                when {
                    unsupported != null -> report(
                        coreNameFa = unsupported.value.first,
                        adapterId = unsupported.value.second,
                        lifecycleManaged = false,
                    )
                    match != null -> Report(
                        coreNameFa = match.value.first,
                        adapterId = match.value.second,
                        lifecycleManaged = true,
                        features = allFeatures.map {
                            FeatureStatus(
                                feature = it,
                                state = State.LIFECYCLE_ONLY,
                                detailFa = "شروع/پایان نشست مدیریت می‌شود؛ تنظیم اختصاصی GHOST به این هسته تزریق نمی‌شود.",
                            )
                        },
                    )
                    else -> Report(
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

    /** Inspect actual generated Xray/SNI-Spoof config instead of inferring from its switch. */
    fun forXrayConfig(configJson: String, sniSpoof: Boolean = false): Report {
        val root = parseObject(configJson)
            ?: return unknownReport(if (sniSpoof) "SNI Spoof / Xray" else "Xray", "xray-config-unreadable")
        val xrayRoot = root["xray"] as? JsonObject ?: root
        val outbounds = xrayRoot["outbounds"] as? JsonArray
            ?: return unknownReport(if (sniSpoof) "SNI Spoof / Xray" else "Xray", "xray-outbounds-missing")

        val hasFragmentOutbound = outbounds.any { element ->
            val outbound = element as? JsonObject ?: return@any false
            val tag = text(outbound, "tag")
            val protocol = text(outbound, "protocol")
            val settings = outbound["settings"] as? JsonObject
            tag == "fragment" && protocol == "freedom" && settings?.get("fragment") is JsonObject
        }

        val tlsOutbounds = outbounds.mapNotNull { it as? JsonObject }.count { outbound ->
            val stream = outbound["streamSettings"] as? JsonObject ?: return@count false
            tlsSettingsOf(stream) != null
        }
        val fingerprintOutbounds = outbounds.mapNotNull { it as? JsonObject }.count { outbound ->
            val stream = outbound["streamSettings"] as? JsonObject ?: return@count false
            val tls = tlsSettingsOf(stream) ?: return@count false
            !text(tls, "fingerprint").isNullOrBlank()
        }

        val configured = buildMap {
            if (hasFragmentOutbound) {
                put(Feature.TLS_FRAGMENTATION, "Fragment outbound در کانفیگ فعلی وجود دارد.")
            }
            if (fingerprintOutbounds > 0) {
                put(Feature.TLS_FINGERPRINT, "Fingerprint در " + fingerprintOutbounds + " outbound از کانفیگ فعلی درج شده است.")
            }
        }
        val conditional = buildMap {
            if (!hasFragmentOutbound && outbounds.isNotEmpty()) {
                put(Feature.TLS_FRAGMENTATION, "Xray امکان ساخت Fragment outbound دارد؛ در کانفیگ فعلی وجود ندارد.")
            }
            if (fingerprintOutbounds == 0 && tlsOutbounds > 0) {
                put(Feature.TLS_FINGERPRINT, "در " + tlsOutbounds + " outbound TLS/Reality امکان اعمال fingerprint وجود دارد؛ مقدار فعلی درج نشده است.")
            }
        }
        return reportFromConfig(
            coreNameFa = if (sniSpoof) "SNI Spoof / Xray" else "Xray",
            adapterId = "xray-fragment-utls",
            configured = configured,
            conditional = conditional,
        )
    }

    /** Inspect active TLS-enabled sing-box outbounds, excluding QUIC and Naive. */
    fun forSingBoxConfig(configJson: String): Report {
        val root = parseObject(configJson)
            ?: return unknownReport("sing-box", "sing-box-config-unreadable")
        val outbounds = root["outbounds"] as? JsonArray
            ?: return unknownReport("sing-box", "sing-box-outbounds-missing")
        val compatibleTls = outbounds.mapNotNull { it as? JsonObject }.filter { outbound ->
            val type = text(outbound, "type")?.lowercase()
            val tls = outbound["tls"] as? JsonObject
            val enabled = tls?.let { text(it, "enabled") == "true" } == true
            enabled && type != "naive" && type !in QUIC_TYPES
        }

        val configuredFragment = compatibleTls.count { outbound ->
            val tls = outbound["tls"] as? JsonObject ?: return@count false
            text(tls, "fragment") == "true" || text(tls, "record_fragment") == "true"
        }
        val configuredFingerprint = compatibleTls.count { outbound ->
            val tls = outbound["tls"] as? JsonObject ?: return@count false
            val utls = tls["utls"] as? JsonObject ?: return@count false
            text(utls, "enabled") == "true" && !text(utls, "fingerprint").isNullOrBlank()
        }

        val configured = buildMap {
            if (configuredFragment > 0) {
                put(Feature.TLS_FRAGMENTATION, "TLS fragment/record_fragment در " + configuredFragment + " outbound فعلی درج شده است.")
            }
            if (configuredFingerprint > 0) {
                put(Feature.TLS_FINGERPRINT, "uTLS fingerprint در " + configuredFingerprint + " outbound فعلی درج شده است.")
            }
        }
        val conditional = buildMap {
            if (compatibleTls.isNotEmpty() && configuredFragment == 0) {
                put(Feature.TLS_FRAGMENTATION, "در " + compatibleTls.size + " outbound TLS سازگار امکان اعمال وجود دارد؛ در کانفیگ فعلی درج نشده است.")
            }
            if (compatibleTls.isNotEmpty() && configuredFingerprint == 0) {
                put(Feature.TLS_FINGERPRINT, "در " + compatibleTls.size + " outbound TLS سازگار امکان اعمال وجود دارد؛ fingerprint فعال نیست.")
            }
        }
        return reportFromConfig(
            coreNameFa = "sing-box",
            adapterId = "sing-box-tls",
            configured = configured,
            conditional = conditional,
        )
    }

    /** Refine Aether status using the actual selected protocol and generated profile. */
    fun forAetherProfile(profile: AetherProfile): Report {
        if (!profile.protocol.overMasque) {
            return reportFromConfig(
                coreNameFa = "Aether / WireGuard",
                adapterId = "aether-wireguard-no-tls-adapter",
                configured = emptyMap(),
                conditional = emptyMap(),
            )
        }
        val configured = buildMap {
            if (profile.fragment && profile.transport == AetherTransport.HTTP2) {
                put(Feature.TLS_FRAGMENTATION, "fragment برای MASQUE/HTTP2 در پروفایل فعلی فعال است.")
            }
            if (AetherTlsFingerprint.supports(profile.tlsFingerprint)) {
                put(Feature.TLS_FINGERPRINT, "Fingerprint '" + profile.tlsFingerprint + "' در فهرست پشتیبانی‌شدهٔ Aether CLI قرار دارد.")
            }
        }
        val conditional = buildMap {
            if (Feature.TLS_FRAGMENTATION !in configured) {
                put(Feature.TLS_FRAGMENTATION, "MASQUE از Fragmentation فقط روی HTTP/2 پشتیبانی می‌کند.")
            }

        }
        return reportFromConfig(
            coreNameFa = "Aether / MASQUE",
            adapterId = "aether-masque",
            configured = configured,
            conditional = conditional,
        )
    }

    private fun parseObject(value: String): JsonObject? =
        runCatching { Json.parseToJsonElement(value) as? JsonObject }.getOrNull()

    private fun tlsSettingsOf(stream: JsonObject): JsonObject? = when (text(stream, "security")?.lowercase()) {
        "tls" -> stream["tlsSettings"] as? JsonObject
        "reality" -> stream["realitySettings"] as? JsonObject
        else -> null
    }

    private fun text(obj: JsonObject, key: String): String? =
        (obj[key] as? JsonPrimitive)?.content

    private val QUIC_TYPES = setOf("tuic", "hysteria", "hysteria2")
}
