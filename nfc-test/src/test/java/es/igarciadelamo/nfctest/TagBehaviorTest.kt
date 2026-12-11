package es.igarciadelamo.nfctest

import android.content.Intent
import es.igarciadelamo.nfctest.internal.NdefReadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TagBehaviorTest {
    @Test
    fun absentBehaviorRemainsDiscoveryOnly() {
        assertEquals(TagBehavior.DISCOVERY_ONLY, Intent().tagBehavior())
    }

    @Test
    fun explicitBehaviorMatchesProgrammaticNamesCaseInsensitively() {
        assertEquals(TagBehavior.NDEF_READ, TagBehavior.from("ndef_read"))
        assertEquals(TagBehavior.DISCOVERY_ONLY, TagBehavior.from("DISCOVERY_ONLY"))
    }

    @Test
    fun onlyVerifiedApiLevelsAreAccepted() {
        for (sdk in listOf(26, 30, 34, 35, 36, 37)) NdefReadService.requireSupportedSdk(sdk)
        for (sdk in listOf(25, 27, 28, 29, 31, 32, 33, 38, 100)) {
            val error = assertThrows(UnsupportedOperationException::class.java) {
                NdefReadService.requireSupportedSdk(sdk)
            }
            assertTrue(error.message!!.contains("API $sdk"))
            assertTrue(error.message!!.contains("no fallback"))
        }
    }
}
