package es.igarciadelamo.nfctest

import android.util.Xml
import java.io.StringReader
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

/** JVM coverage for the nfc_tech_filter.xml matching rules. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TechListMatcherTest {

    private val nfcA = "android.nfc.tech.NfcA"
    private val ndef = "android.nfc.tech.Ndef"
    private val nfcB = "android.nfc.tech.NfcB"

    @Test
    fun matchesWhenOneListContainsAllTagTechs() {
        val xml = """
            <resources>
              <tech-list>
                <tech>$nfcA</tech>
                <tech>$ndef</tech>
              </tech-list>
            </resources>
        """.trimIndent()

        assertTrue(TechListMatcher.matches(parser(xml), setOf(nfcA, ndef, "android.nfc.tech.NdefFormatable")))
    }

    @Test
    fun matchesTheSecondList() {
        val xml = """
            <resources>
              <tech-list><tech>$nfcB</tech></tech-list>
              <tech-list><tech>$nfcA</tech></tech-list>
            </resources>
        """.trimIndent()

        assertTrue(TechListMatcher.matches(parser(xml), setOf(nfcA)))
    }

    @Test
    fun doesNotMatchWhenARequiredTechIsMissing() {
        val xml = """
            <resources>
              <tech-list>
                <tech>$nfcA</tech>
                <tech>$ndef</tech>
              </tech-list>
            </resources>
        """.trimIndent()

        assertFalse(TechListMatcher.matches(parser(xml), setOf(nfcA)))
    }

    @Test
    fun emptyListDoesNotMatch() {
        val xml = """<resources><tech-list /></resources>"""

        assertFalse(TechListMatcher.matches(parser(xml), setOf(nfcA)))
    }

    @Test
    fun missingTechListDoesNotMatch() {
        val xml = """<resources><tech>$nfcA</tech></resources>"""

        assertFalse(TechListMatcher.matches(parser(xml), setOf(nfcA)))
    }

    private fun parser(xml: String): XmlPullParser = Xml.newPullParser().apply {
        setInput(StringReader(xml))
    }
}
