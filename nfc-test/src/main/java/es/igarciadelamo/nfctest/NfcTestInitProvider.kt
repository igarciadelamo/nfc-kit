package es.igarciadelamo.nfctest

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri

/**
 * Installs the debug runtime at process start without touching the host app's
 * source: registers the Activity tracker and replaces NfcReaders.factory.
 *
 * Declared with `initOrder=1000` and `exported=false` in the manifest. It runs
 * in the app's default process only; see `docs/ARCHITECTURE.md`.
 */
public class NfcTestInitProvider : ContentProvider() {

    public override fun onCreate(): Boolean {
        context?.let { NfcTestRuntime.install(it) }
        return true
    }

    public override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    public override fun getType(uri: Uri): String? = null

    public override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    public override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    public override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
