package com.roohvpn.aether

/** استخر DNS و SNI ایرانی برای اتر هوشمند (auto). */
object AetherIranCatalog {

    val DNS_IRAN: List<String> = listOf(
        "178.22.122.100",
        "185.51.200.2",
        "10.202.10.10",
        "10.202.10.11",
        "172.29.0.100",
        "172.29.2.100",
    )

    val DNS_FALLBACK: List<String> = listOf(
        "1.1.1.1",
        "8.8.8.8",
        "9.9.9.9",
    )

    val SNI_IRAN: List<String> = listOf(
        "www.digikala.com",
        "www.aparat.com",
        "www.torob.com",
        "www.sheypoor.com",
        "www.digikala.com",
        "rubika.ir",
        "www.irancell.ir",
        "mci.ir",
        "www.shaparak.ir",
        "www.banimode.com",
        "www.snapp.ir",
    )

    val SNI_CDN_SAFE: List<String> = listOf(
        "www.cloudflare.com",
        "www.chess.com",
        "www.microsoft.com",
        "www.samsung.com",
    )

    fun pickDns(preferIran: Boolean, indexSeed: Int = 0): List<String> {
        val primary = if (preferIran) DNS_IRAN else DNS_FALLBACK
        val secondary = if (preferIran) DNS_FALLBACK else DNS_IRAN
        val i = indexSeed.mod(primary.size)
        return listOf(primary[i]) + primary.filterIndexed { idx, _ -> idx != i } + secondary
    }

    fun pickSni(preferIran: Boolean, indexSeed: Int = 0): String {
        val pool = if (preferIran) SNI_IRAN else SNI_CDN_SAFE + SNI_IRAN
        return pool[indexSeed.mod(pool.size)]
    }
}
