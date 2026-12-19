package dev.cluvex.zedsecure.domain.config

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SingBoxGhostTuningTest {

    @Test
    fun ghostTlsPolicyOverridesConflictingImportedValues() {
        val imported = """
            {
              "outbounds": [
                {
                  "type": "vless",
                  "tls": {
                    "enabled": true,
                    "fragment": false,
                    "record_fragment": false,
                    "utls": {
                      "enabled": true,
                      "fingerprint": "firefox"
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val tuned = SingBoxTuning.apply(
            imported,
            SingBoxTuning(
                tlsFragment = true,
                tlsRecordFragment = true,
                utlsFingerprint = "chrome",
                overrideTlsOptions = true,
            ),
        )
        val tls = Json.parseToJsonElement(tuned)
            .jsonObject["outbounds"]!!.jsonArray[0].jsonObject["tls"]!!.jsonObject

        assertTrue(tls["fragment"]!!.jsonPrimitive.boolean)
        assertTrue(tls["record_fragment"]!!.jsonPrimitive.boolean)
        assertTrue(tls["utls"]!!.jsonObject["enabled"]!!.jsonPrimitive.boolean)
        assertEquals("chrome", tls["utls"]!!.jsonObject["fingerprint"]!!.jsonPrimitive.content)
    }

    @Test
    fun nonGhostTuningPreservesExplicitImportedTlsValues() {
        val imported = """
            {
              "outbounds": [
                {
                  "type": "vless",
                  "tls": {
                    "enabled": true,
                    "fragment": false,
                    "record_fragment": false,
                    "utls": {
                      "enabled": true,
                      "fingerprint": "firefox"
                    }
                  }
                }
              ]
            }
        """.trimIndent()

        val tuned = SingBoxTuning.apply(
            imported,
            SingBoxTuning(
                tlsFragment = true,
                tlsRecordFragment = true,
                utlsFingerprint = "chrome",
            ),
        )
        val tls = Json.parseToJsonElement(tuned)
            .jsonObject["outbounds"]!!.jsonArray[0].jsonObject["tls"]!!.jsonObject

        assertFalse(tls["fragment"]!!.jsonPrimitive.boolean)
        assertFalse(tls["record_fragment"]!!.jsonPrimitive.boolean)
        assertEquals("firefox", tls["utls"]!!.jsonObject["fingerprint"]!!.jsonPrimitive.content)
    }

    @Test
    fun ghostTlsPolicyDoesNotAddUnsupportedQuicFragmentOptions() {
        val imported = """
            {
              "outbounds": [
                {
                  "type": "hysteria2",
                  "tls": {
                    "enabled": true,
                    "server_name": "example.com"
                  }
                }
              ]
            }
        """.trimIndent()

        val tuned = SingBoxTuning.apply(
            imported,
            SingBoxTuning(
                tlsFragment = true,
                tlsRecordFragment = true,
                utlsFingerprint = "chrome",
                overrideTlsOptions = true,
            ),
        )
        val tls = Json.parseToJsonElement(tuned)
            .jsonObject["outbounds"]!!.jsonArray[0].jsonObject["tls"]!!.jsonObject

        assertTrue("fragment" !in tls)
        assertTrue("record_fragment" !in tls)
        assertTrue("utls" !in tls)
    }
}
