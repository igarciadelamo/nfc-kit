package es.igarciadelamo.nfctest

import android.nfc.NdefMessage
import android.nfc.Tag
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.Parcel
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Test-only experiment for #78, not a supported tag strategy.
 *
 * Tag.CREATOR builds the hidden INfcTag proxy from a public Binder/Parcel pair.
 * The transaction order comes from AOSP INfcTag.aidl on API 26, 30, 34 and 36;
 * it is an internal protocol, not an Android compatibility guarantee.
 */
internal class BinderNdefTag(discoveryMessage: NdefMessage, readMessage: NdefMessage = discoveryMessage) {
    val service = NdefReadBinder(readMessage)

    val tag: Tag = run {
        check(Build.VERSION.SDK_INT in setOf(26, 30, 34, 35, 36)) {
            "Binder NDEF experiment does not cover API ${Build.VERSION.SDK_INT}"
        }
        val uid = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val techCodes = TagFactory.techCodesFor(discoveryMessage)
        val extras = TagFactory.techExtrasFor(discoveryMessage, readOnly = false)
        val parcel = Parcel.obtain()
        try {
            parcel.writeInt(uid.size)
            parcel.writeByteArray(uid)
            parcel.writeInt(techCodes.size)
            parcel.writeIntArray(techCodes)
            parcel.writeTypedArray(extras, 0)
            parcel.writeInt(SERVICE_HANDLE)
            if (Build.VERSION.SDK_INT >= 34) parcel.writeLong(COOKIE)
            parcel.writeInt(0) // Not the discovery-only mock layout: a Binder follows.
            parcel.writeStrongBinder(service)
            parcel.setDataPosition(0)
            Tag.CREATOR.createFromParcel(parcel)
        } finally {
            parcel.recycle()
        }
    }

    internal class NdefReadBinder(private val message: NdefMessage) : Binder() {
        val calls = CopyOnWriteArrayList<String>()

        init {
            // API 26 dereferences the descriptor in queryLocalInterface(). A null
            // owner makes Stub.asInterface use its proxy, not a hidden local type.
            attachInterface(null, DESCRIPTOR)
        }

        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            if (code == IBinder.INTERFACE_TRANSACTION) {
                requireNotNull(reply).writeString(DESCRIPTOR)
                return true
            }
            val response = requireNotNull(reply)
            data.enforceInterface(DESCRIPTOR)
            when (code) {
                CONNECT -> {
                    calls += "connect"
                    checkHandle(data)
                    val technology = data.readInt()
                    response.writeNoException()
                    response.writeInt(if (technology == TECH_NDEF) SUCCESS else ERROR_NOT_SUPPORTED)
                }

                RECONNECT -> {
                    // BasicTagTechnology.close() resets timeouts and reconnects.
                    calls += "reconnect"
                    checkHandle(data)
                    response.writeNoException()
                    response.writeInt(SUCCESS)
                }

                IS_NDEF, IS_PRESENT -> {
                    calls += if (code == IS_NDEF) "isNdef" else "isPresent"
                    checkHandle(data)
                    response.writeNoException()
                    response.writeInt(1)
                }

                NDEF_READ -> {
                    calls += "ndefRead"
                    checkHandle(data)
                    response.writeNoException()
                    response.writeInt(1) // AIDL nullable Parcelable presence marker.
                    message.writeToParcel(response, 0)
                }

                NDEF_WRITE -> {
                    calls += "ndefWrite"
                    checkHandle(data)
                    if (data.readInt() != 0) NdefMessage.CREATOR.createFromParcel(data)
                    response.writeNoException()
                    response.writeInt(ERROR_IO)
                }

                RESET_TIMEOUTS -> {
                    calls += "resetTimeouts"
                    response.writeNoException()
                }

                IS_TAG_UP_TO_DATE -> {
                    calls += "isTagUpToDate"
                    val cookie = data.readLong()
                    response.writeNoException()
                    response.writeInt(if (cookie == COOKIE) 1 else 0)
                }

                else -> {
                    calls += "unsupported:$code"
                    response.writeException(
                        UnsupportedOperationException("INfcTag transaction $code is outside the NDEF-read experiment"),
                    )
                }
            }
            return true
        }

        private fun checkHandle(data: Parcel) {
            check(data.readInt() == SERVICE_HANDLE) { "Unexpected tag service handle" }
        }
    }

    private companion object {
        const val DESCRIPTOR = "android.nfc.INfcTag"
        const val SERVICE_HANDLE = 1
        const val COOKIE = 0L
        const val TECH_NDEF = 6
        const val SUCCESS = 0
        const val ERROR_IO = -1
        const val ERROR_NOT_SUPPORTED = -21

        // AIDL assigns transaction codes in declaration order, starting at 1.
        const val CONNECT = IBinder.FIRST_CALL_TRANSACTION
        const val RECONNECT = IBinder.FIRST_CALL_TRANSACTION + 1
        const val IS_NDEF = IBinder.FIRST_CALL_TRANSACTION + 3
        const val IS_PRESENT = IBinder.FIRST_CALL_TRANSACTION + 4
        const val NDEF_READ = IBinder.FIRST_CALL_TRANSACTION + 6
        const val NDEF_WRITE = IBinder.FIRST_CALL_TRANSACTION + 7
        const val RESET_TIMEOUTS = IBinder.FIRST_CALL_TRANSACTION + 14
        const val IS_TAG_UP_TO_DATE = IBinder.FIRST_CALL_TRANSACTION + 18
    }
}
