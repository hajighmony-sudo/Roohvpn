package dev.cluvex.zedsecure.core.aether

/** Canonical host/port pair used by Aether's endpoint scanner. */
data class AetherEndpoint(val host: String, val port: Int) {
    override fun toString(): String = if (':' in host) "[$host]:$port" else "$host:$port"

    companion object {
        fun parse(value: String?): AetherEndpoint? {
            val text = value?.trim().orEmpty()
            if (text.isEmpty()) return null
            val split = if (text.startsWith("[")) {
                val close = text.indexOf(']')
                if (close <= 1 || text.getOrNull(close + 1) != ':') return null
                close
            } else {
                val colon = text.lastIndexOf(':')
                if (colon <= 0 || ':' in text.substring(0, colon)) return null
                colon
            }
            val host = if (text.startsWith("[")) text.substring(1, split) else text.substring(0, split)
            val portStart = if (text.startsWith("[")) split + 2 else split + 1
            val portText = text.substring(portStart)
            val port = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            if (!validHost(host)) return null
            return AetherEndpoint(host.lowercase(), port)
        }

        private fun validHost(host: String): Boolean {
            if (host.isBlank() || host.any(Char::isWhitespace)) return false
            if (':' in host) {
                return host.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' || it == ':' || it == '.' || it == '%' }
            }
            if (host.length > 253 || host.startsWith('.') || host.endsWith('.')) return false
            return host.split('.').all { label ->
                label.isNotEmpty() && label.length <= 63 &&
                    label.firstOrNull()?.let { it.isLetterOrDigit() } == true &&
                    label.lastOrNull()?.let { it.isLetterOrDigit() } == true &&
                    label.all { it.isLetterOrDigit() || it == '-' }
            }
        }
    }
}
