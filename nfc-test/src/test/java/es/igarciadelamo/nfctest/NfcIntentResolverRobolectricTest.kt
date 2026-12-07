package es.igarciadelamo.nfctest

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.os.Bundle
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
    private val uriSpec = TagSpecParser.parse(
        """{"uid":"01020304","records":[{"type":"uri","value":"https://example.com"}]}""",
    )
    private val mimeSpec = TagSpecParser.parse(
        """{"uid":"01020304","records":[{"type":"mime","mime":"text/vcard","valueBase64":"QkVHSU46VkNBUkQ="}]}""",
    )
    private val textSpec = TagSpecParser.parse(
        """{"uid":"01020304","records":[{"type":"text","lang":"en","value":"hello"}]}""",
    )
    private val uriTag = uriSpec.toTag()
    private val mimeTag = mimeSpec.toTag()
    private val textTag = textSpec.toTag()
    private val nfcAOnlyTag = TagFactory.createNfcAOnly(byteArrayOf(0x01, 0x02, 0x03, 0x04), TagStrategy.PARCEL)

    @Test
    fun resolvesNdefForUriWithDefaultFilter() {
        val component = addActivity("NdefActivity", NfcAdapter.ACTION_NDEF_DISCOVERED) {
            addDataScheme("https")
            addDataAuthority("example.com", null)
        }

        val resolution = NfcIntentResolver(context).resolve(uriSpec, uriTag)

        assertEquals(NfcAdapter.ACTION_NDEF_DISCOVERED, resolution?.action)
        assertEquals("https://example.com", resolution?.intent?.dataString)
        assertEquals(component, resolution?.intent?.component)
    }

    @Test
    fun resolvesNdefForMimeWithDefaultFilter() {
        addActivity("MimeActivity", NfcAdapter.ACTION_NDEF_DISCOVERED) {
            addDataType("text/vcard")
        }

        val resolution = NfcIntentResolver(context).resolve(mimeSpec, mimeTag)

        assertEquals(NfcAdapter.ACTION_NDEF_DISCOVERED, resolution?.action)
        assertEquals("text/vcard", resolution?.intent?.type)
    }

    @Test
    fun textOnlyFallsBackToTagDiscovered() {
        val component = addActivity("TagActivity", NfcAdapter.ACTION_TAG_DISCOVERED)

        val resolution = NfcIntentResolver(context).resolve(textSpec, textTag)

        assertEquals(NfcAdapter.ACTION_TAG_DISCOVERED, resolution?.action)
        assertNull(resolution?.intent?.data)
        assertNull(resolution?.intent?.type)
        assertEquals(component, resolution?.intent?.component)
    }

    @Test
    fun filterWithoutCategoryDefaultIsIgnored() {
        addActivity("NoDefaultActivity", NfcAdapter.ACTION_TAG_DISCOVERED, withDefault = false)

        assertNull(NfcIntentResolver(context).resolve(textSpec, textTag))
    }

    @Test
    fun matchesTechListWhenAllTechsArePresent() {
        val component = addActivity(
            "TechActivity",
            NfcAdapter.ACTION_TECH_DISCOVERED,
            techListResource = R.xml.nfc_tech_filter_test,
        )

        val resolution = NfcIntentResolver(context).resolve(uriSpec, uriTag)

        assertEquals(NfcAdapter.ACTION_TECH_DISCOVERED, resolution?.action)
        assertEquals(component, resolution?.intent?.component)
    }

    @Test
    fun techListWithMissingTechnologyDoesNotMatch() {
        addActivity(
            "TechActivity",
            NfcAdapter.ACTION_TECH_DISCOVERED,
            techListResource = R.xml.nfc_tech_filter_test,
        )

        assertNull(NfcIntentResolver(context).resolve(uriSpec, nfcAOnlyTag))
    }

    @Test
    fun fallsBackToTagWhenTechListDoesNotMatch() {
        addActivity(
            "TechActivity",
            NfcAdapter.ACTION_TECH_DISCOVERED,
            techListResource = R.xml.nfc_tech_filter_test,
        )
        val tagComponent = addActivity("TagActivity", NfcAdapter.ACTION_TAG_DISCOVERED)

        val resolution = NfcIntentResolver(context).resolve(uriSpec, nfcAOnlyTag)

        assertEquals(NfcAdapter.ACTION_TAG_DISCOVERED, resolution?.action)
        assertEquals(tagComponent, resolution?.intent?.component)
    }

    @Test
    fun missingTechListMetadataDoesNotMatch() {
        addActivity("TechActivity", NfcAdapter.ACTION_TECH_DISCOVERED)

        assertNull(NfcIntentResolver(context).resolve(uriSpec, uriTag))
    }

    @Test
    fun foregroundUriUsesNdefDiscovered() {
        val intent = NfcIntentResolver.foregroundIntent(uriSpec, uriTag)

        assertEquals(NfcAdapter.ACTION_NDEF_DISCOVERED, intent.action)
        assertEquals("https://example.com", intent.dataString)
    }

    @Test
    fun foregroundMimeUsesNdefDiscovered() {
        val intent = NfcIntentResolver.foregroundIntent(mimeSpec, mimeTag)

        assertEquals(NfcAdapter.ACTION_NDEF_DISCOVERED, intent.action)
        assertEquals("text/vcard", intent.type)
    }

    @Test
    fun foregroundTextUsesTagDiscovered() {
        val intent = NfcIntentResolver.foregroundIntent(textSpec, textTag)

        assertEquals(NfcAdapter.ACTION_TAG_DISCOVERED, intent.action)
        assertNull(intent.data)
        assertNull(intent.type)
    }

    private fun addActivity(
        name: String,
        action: String,
        withDefault: Boolean = true,
        techListResource: Int? = null,
        configure: IntentFilter.() -> Unit = {},
    ): ComponentName {
        val component = ComponentName(context.packageName, name)
        val info = packageManager.addActivityIfNotPresent(component)
        if (techListResource != null) {
            info.metaData = Bundle().apply {
                putInt(NfcAdapter.ACTION_TECH_DISCOVERED, techListResource)
            }
        }
        val filter = IntentFilter(action).apply {
            if (withDefault) addCategory(Intent.CATEGORY_DEFAULT)
            configure()
        }
        packageManager.addIntentFilterForActivity(component, filter)
        return component
    }
}
