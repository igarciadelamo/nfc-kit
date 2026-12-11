package es.igarciadelamo.nfctest.internal

import android.nfc.NdefMessage
import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.os.Process

/**
 * Minimal INfcTag wire protocol; no hidden types or reflection.
 *
 * AOSP declaration order/Parcelable encoding is internal, not an SDK contract.
 * Only explicitly verified versions are allowed. A fixed snapshot and stateless
 * service keep concurrent reads/copies independent: Android's Tag objects own
 * their connection state. No tag loss, RF state or mutable storage is simulated.
 */
internal class NdefReadService(message: NdefMessage) : Binder() {
    private val messageBytes = message.toByteArray()

    init {
        // A null owner forces Android's own INfcTag proxy. API 26 also requires
        // the descriptor to be initialized before queryLocalInterface().
        attachInterface(null, DESCRIPTOR)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code == IBinder.INTERFACE_TRANSACTION) {
            requireNotNull(reply).writeString(DESCRIPTOR)
            return true
        }
        if (code !in IBinder.FIRST_CALL_TRANSACTION..IBinder.LAST_CALL_TRANSACTION) {
            return super.onTransact(code, data, reply, flags)
        }
        val response = requireNotNull(reply) { "NDEF read operations require a reply" }
        data.enforceInterface(DESCRIPTOR)
        if (getCallingPid() != Process.myPid() || getCallingUid() != Process.myUid()) {
            response.writeException(SecurityException("Simulated NDEF reads support the app process only"))
            return true
        }

        when (code) {
            CONNECT -> {
                data.readHandle()
                val technology = data.readInt()
                data.requireEnd()
                response.writeNoException()
                response.writeInt(if (technology == TECH_NDEF) SUCCESS else ERROR_NOT_SUPPORTED)
            }

            RECONNECT, IS_NDEF, IS_PRESENT -> {
                data.readHandle()
                data.requireEnd()
                response.writeNoException()
                response.writeInt(if (code == RECONNECT) SUCCESS else 1)
            }

            NDEF_READ -> {
                data.readHandle()
                data.requireEnd()
                response.writeNoException()
                response.writeInt(1) // AIDL nullable Parcelable presence marker.
                NdefMessage(messageBytes).writeToParcel(response, 0)
            }

            NDEF_WRITE -> {
                data.readHandle()
                if (data.readInt() != 0) NdefMessage.CREATOR.createFromParcel(data)
                data.requireEnd()
                response.writeNoException()
                response.writeInt(ERROR_IO) // Platform Ndef translates this to IOException.
            }

            RESET_TIMEOUTS -> {
                // Platform close() resets timeouts and reconnects; neither
                // operation changes the immutable message or other Tag copies.
                data.requireEnd()
                response.writeNoException()
            }

            IS_TAG_UP_TO_DATE -> {
                val cookie = data.readLong()
                data.requireEnd()
                response.writeNoException()
                response.writeInt(if (cookie == COOKIE) 1 else 0)
            }

            else -> response.writeException(
                UnsupportedOperationException("INfcTag operation $code is not supported by simulated NDEF reads"),
            )
        }
        return true
    }

    private fun Parcel.readHandle() {
        require(readInt() == SERVICE_HANDLE) { "Invalid simulated NDEF tag handle" }
    }

    private fun Parcel.requireEnd() {
        check(dataAvail() == 0) { "Unexpected INfcTag arguments; simulated NDEF protocol mismatch" }
    }

    internal companion object {
        const val SERVICE_HANDLE = 1
        const val COOKIE = 0L
        private const val DESCRIPTOR = "android.nfc.INfcTag"
        private const val TECH_NDEF = 6
        private const val SUCCESS = 0
        private const val ERROR_IO = -1
        private const val ERROR_NOT_SUPPORTED = -21

        // AOSP INfcTag.aidl on API 26, 30, 34, 35, 36 and 37. See PARCEL_LAYOUTS.md.
        private const val CONNECT = IBinder.FIRST_CALL_TRANSACTION
        private const val RECONNECT = IBinder.FIRST_CALL_TRANSACTION + 1
        private const val IS_NDEF = IBinder.FIRST_CALL_TRANSACTION + 3
        private const val IS_PRESENT = IBinder.FIRST_CALL_TRANSACTION + 4
        private const val NDEF_READ = IBinder.FIRST_CALL_TRANSACTION + 6
        private const val NDEF_WRITE = IBinder.FIRST_CALL_TRANSACTION + 7
        private const val RESET_TIMEOUTS = IBinder.FIRST_CALL_TRANSACTION + 14
        private const val IS_TAG_UP_TO_DATE = IBinder.FIRST_CALL_TRANSACTION + 18

        fun requireSupportedSdk(sdkInt: Int) {
            if (sdkInt !in setOf(26, 30, 34, 35, 36, 37)) {
                throw UnsupportedOperationException(
                    "NDEF_READ supports API 26, 30, 34, 35, 36 and 37 only; got API $sdkInt. " +
                        "Discovery-only tags remain available; no fallback was applied.",
                )
            }
        }
    }
}
