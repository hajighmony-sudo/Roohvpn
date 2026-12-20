package dev.cluvex.zedsecure.core.ghost

import kotlin.random.Random

object GhostStealthKit {
    data class DecoyPlan(
        val hosts: List<String>,
        val userAgents: List<String>,
        val paddingBytes: IntRange,
        val interRequestJitterMs: IntRange,
        val parallel: Int,
        val noteFa: String,
    )

    private val decoyHosts = listOf(
        "www.digikala.com",
        "www.aparat.com",
        "www.varzesh3.com",
        "www.microsoft.com",
        "www.apple.com",
        "www.samsung.com",
        "www.sony.com",
        "www.hetzner.com",
        "www.bbc.co.uk",
        "www.yandex.ru",
    )

    private val userAgents = listOf(
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36",
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_3) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.3 Safari/605.1.15",
        "Mozilla/5.0 (X11; Linux x86_64; rv:122.0) Gecko/20100101 Firefox/122.0",
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36",
    )

    fun planForLayer(layer: GhostLayer, underPressure: Boolean): DecoyPlan {
        val count = when {
            underPressure || layer.level >= GhostLayer.HARD.level -> 6
            layer.level >= GhostLayer.SOFT.level -> 4
            else -> 2
        }
        return DecoyPlan(
            hosts = decoyHosts.shuffled().take(count),
            userAgents = userAgents.shuffled().take(2),
            paddingBytes = if (underPressure) 32..256 else 8..96,
            interRequestJitterMs = if (underPressure) 15..80 else 40..160,
            parallel = if (underPressure) 3 else 2,
            noteFa = if (underPressure) "نویز سنگین چندفروشنده" else "نویز سبک چندفروشنده",
        )
    }

    fun randomUserAgent(): String = userAgents[Random.nextInt(userAgents.size)]
}
