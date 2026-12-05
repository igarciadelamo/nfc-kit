package es.igarciadelamo.nfctest

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the fail-closed check used by [NfcTestRuntime.install]. */
class DebuggablePredicateTest {

    @Test
    fun debugFlagIsDebuggable() {
        assertTrue(NfcTestRuntime.isDebuggable(ApplicationInfo.FLAG_DEBUGGABLE))
    }

    @Test
    fun noFlagsIsNotDebuggable() {
        assertFalse(NfcTestRuntime.isDebuggable(0))
    }

    @Test
    fun unrelatedFlagsAreNotDebuggable() {
        val otherFlags = ApplicationInfo.FLAG_ALLOW_BACKUP or ApplicationInfo.FLAG_HAS_CODE
        assertFalse(NfcTestRuntime.isDebuggable(otherFlags))
    }

    @Test
    fun debugFlagCombinedWithOthersIsDebuggable() {
        val flags = ApplicationInfo.FLAG_ALLOW_BACKUP or ApplicationInfo.FLAG_DEBUGGABLE
        assertTrue(NfcTestRuntime.isDebuggable(flags))
    }
}
