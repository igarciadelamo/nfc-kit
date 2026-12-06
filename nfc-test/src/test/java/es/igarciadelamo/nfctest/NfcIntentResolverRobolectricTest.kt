package es.igarciadelamo.nfctest

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.nfc.NfcAdapter
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** JVM coverage for the NDEF -> TECH -> TAG resolution cascade. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@Suppress("DEPRECATION")
class NfcIntentResolverRobolectricTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val packageManager = shadowOf(context.packageManager)
    private val spec = TagSpecParser.parse(
        """{"uid":"01020304","records":[{"type":"uri","value":"https://example.com"}]}""",
    )
    private val tag = spec.toTag()

    @Test
    fun resolvesNdefFirstWhenItsFilterMatches() {
        packageManager.setResolveInfosForIntent(ndefIntent(), listOf(resolveInfo()))

        val resolution = NfcIntentResolver(context).resolve(spec, tag)

        assertEquals(NfcAdapter.ACTION_NDEF_DISCOVERED, resolution?.action)
        assertEquals("https://example.com", resolution?.intent?.data.toString())
    }

    @Test
    fun fallsBackToTechWhenNdefDoesNotMatch() {
        packageManager.setResolveInfosForIntent(techIntent(), listOf(resolveInfo()))

        val resolution = NfcIntentResolver(context).resolve(spec, tag)

        assertEquals(NfcAdapter.ACTION_TECH_DISCOVERED, resolution?.action)
        assertNull(resolution?.intent?.data)
        assertNull(resolution?.intent?.type)
    }

    @Test
    fun fallsBackToTagWhenNdefAndTechDoNotMatch() {
        packageManager.setResolveInfosForIntent(tagIntent(), listOf(resolveInfo()))

        val resolution = NfcIntentResolver(context).resolve(spec, tag)

        assertEquals(NfcAdapter.ACTION_TAG_DISCOVERED, resolution?.action)
    }

    @Test
    fun returnsNullWhenNoFilterMatches() {
        assertNull(NfcIntentResolver(context).resolve(spec, tag))
    }

    private fun ndefIntent(): Intent = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED).apply {
        setPackage(context.packageName)
        data = Uri.parse("https://example.com")
    }

    private fun techIntent(): Intent = Intent(NfcAdapter.ACTION_TECH_DISCOVERED).apply {
        setPackage(context.packageName)
    }

    private fun tagIntent(): Intent = Intent(NfcAdapter.ACTION_TAG_DISCOVERED).apply {
        setPackage(context.packageName)
    }

    private fun resolveInfo(): ResolveInfo = ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
            packageName = context.packageName
            name = "es.igarciadelamo.nfctest.TestActivity"
        }
    }
}
