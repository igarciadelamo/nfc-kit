package es.igarciadelamo.nfctest

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.XmlResourceParser
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.util.Log
import org.xmlpull.v1.XmlPullParser

/**
 * Resolves the platform's NDEF → TECH → TAG cascade against this app's own
 * intent filters and builds the Intent the platform would deliver.
 *
 * `TECH_DISCOVERED` evaluates the activity's `meta-data` tech-list: a tag
 * matches when it contains every technology of at least one `<tech-list>`.
 * Malformed or missing meta-data is skipped and resolution falls through to the
 * next action.
 */
@Suppress("DEPRECATION")
internal class NfcIntentResolver(private val context: Context) {

    data class Resolution(val action: String, val intent: Intent)

    /**
     * Returns the first action that resolves, or null when no filter matches.
     * The returned Intent is ready to be started by the caller; it carries the
     * same extras as the platform's discovered-tag Intent and is explicit to the
     * activity that matched.
     */
    fun resolve(spec: TagSpec, tag: Tag): Resolution? {
        val base = ndefIntent(spec, tag)
        for (action in CASCADE) {
            val intent = Intent(base).apply {
                this.action = action
                setPackage(context.packageName)
                if (action != NfcAdapter.ACTION_NDEF_DISCOVERED) {
                    data = null
                    type = null
                }
            }
            val match = firstMatch(intent, action, tag) ?: continue
            val info = match.activityInfo ?: continue
            val packageName = info.packageName ?: context.packageName
            val name = info.name ?: continue
            intent.component = ComponentName(packageName, name)
            return Resolution(action, intent)
        }
        return null
    }

    private fun firstMatch(intent: Intent, action: String, tag: Tag): ResolveInfo? {
        val flags = PackageManager.MATCH_DEFAULT_ONLY or PackageManager.GET_META_DATA
        val matches = context.packageManager.queryIntentActivities(intent, flags)
        return when (action) {
            NfcAdapter.ACTION_TECH_DISCOVERED ->
                matches.firstOrNull { matchesTechList(it.activityInfo, tag) }

            else -> matches.firstOrNull()
        }
    }

    private fun matchesTechList(info: ActivityInfo?, tag: Tag): Boolean {
        if (info == null) return false

        val parser: XmlResourceParser = try {
            info.loadXmlMetaData(context.packageManager, NfcAdapter.ACTION_TECH_DISCOVERED)
        } catch (e: Exception) {
            Log.w(TAG, "tech-list meta-data failed for ${info.name}: ${e.javaClass.name}: ${e.message}", e)
            return false
        } ?: run {
            Log.w(TAG, "no tech-list meta-data for ${info.name}")
            return false
        }

        return try {
            TechListMatcher.matches(parser, tag.techList.toSet())
        } catch (e: Exception) {
            Log.w(TAG, "tech-list XML failed for ${info.name}: ${e.javaClass.name}: ${e.message}", e)
            false
        } finally {
            parser.close()
        }
    }

    companion object {
        private const val TAG = NfcTestRuntime.LOG_TAG

        private val CASCADE = listOf(
            NfcAdapter.ACTION_NDEF_DISCOVERED,
            NfcAdapter.ACTION_TECH_DISCOVERED,
            NfcAdapter.ACTION_TAG_DISCOVERED,
        )

        /** Mirrors the extras the platform puts on a discovered-tag Intent. */
        fun ndefIntent(spec: TagSpec, tag: Tag): Intent {
            val intent = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED)
            intent.putExtra(NfcAdapter.EXTRA_TAG, tag)
            intent.putExtra(NfcAdapter.EXTRA_ID, tag.id)
            intent.putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, arrayOf(spec.toNdefMessage()))
            when (val first = spec.records.first()) {
                is TagRecord.Uri -> intent.data = Uri.parse(first.value)
                is TagRecord.Mime -> intent.type = first.mime
                else -> Unit
            }
            return intent
        }

        /**
         * Intent for foreground delivery: NDEF for URI/MIME payloads, and
         * TAG_DISCOVERED for text-only or other records.
         */
        fun foregroundIntent(spec: TagSpec, tag: Tag): Intent = when (spec.records.first()) {
            is TagRecord.Uri, is TagRecord.Mime -> ndefIntent(spec, tag)
            else -> tagIntent(tag)
        }

        /** TAG_DISCOVERED fallback with the same extras as the platform. */
        fun tagIntent(tag: Tag): Intent = Intent(NfcAdapter.ACTION_TAG_DISCOVERED).apply {
            putExtra(NfcAdapter.EXTRA_TAG, tag)
            putExtra(NfcAdapter.EXTRA_ID, tag.id)
        }
    }
}

/**
 * Parses an `nfc_tech_filter.xml` document and checks whether the tag contains
 * all technologies of at least one `<tech-list>`.
 *
 * Empty lists do not match. Malformed XML is handled by the caller.
 */
internal object TechListMatcher {

    fun matches(parser: XmlPullParser, techList: Set<String>): Boolean {
        var event = parser.eventType
        var inTechList = false
        var required = mutableSetOf<String>()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "tech-list" -> {
                        inTechList = true
                        required = mutableSetOf()
                    }

                    "tech" -> if (inTechList) {
                        val tech = parser.nextText().trim()
                        if (tech.isNotEmpty()) required += tech
                    }
                }

                XmlPullParser.END_TAG -> if (parser.name == "tech-list" && inTechList) {
                    if (required.isNotEmpty() && techList.containsAll(required)) return true
                    inTechList = false
                }
            }
            event = parser.next()
        }
        return false
    }
}
