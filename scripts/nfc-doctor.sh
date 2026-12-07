#!/usr/bin/env bash
# Prints the checks that explain why NFC injection may not work.
#
#   nfc-doctor.sh <package>
#
# Checks adb/device, API level, package installation, debuggable flag, the
# nfc-test components/DUMP permission, hidden API policy, NFC service state and
# the last NfcTest log lines. Warnings do not fail the script; a missing adb,
# device or package exits non-zero.

set -u
set -o pipefail

ADB=${ADB:-adb}
PACKAGE=${1:-}

usage() {
    cat <<'EOF'
usage: nfc-doctor.sh <package>

  <package>  applicationId of the debug build under test

Set ADB to use a different adb binary. Honors ANDROID_SERIAL.
EOF
}

if [ "${1:-}" = "--help" ] || [ "${1:-}" = "-h" ]; then
    usage
    exit 0
fi

if [ -z "$PACKAGE" ]; then
    usage >&2
    exit 2
fi

info() { printf '[ok]   %s\n' "$1"; }
warn() { printf '[warn] %s\n' "$1"; }
fail() { printf '[fail] %s\n' "$1" >&2; }

if ! command -v "$ADB" >/dev/null 2>&1; then
    fail "adb not found: $ADB"
    exit 1
fi

if ! "$ADB" get-state >/dev/null 2>&1; then
    fail "no adb device; run 'adb devices' or set ANDROID_SERIAL"
    exit 1
fi
info "adb device: $("$ADB" get-state 2>/dev/null | tr -d '\r')"

API=$("$ADB" shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r')
if [ -n "$API" ]; then
    info "API level: $API"
    if [ "$API" -lt 26 ]; then
        warn "NFC Kit requires API 26 or newer"
    fi
else
    warn "could not read ro.build.version.sdk"
fi

PACKAGES=$("$ADB" shell pm list packages 2>/dev/null | tr -d '\r')
if ! grep -qx "package:$PACKAGE" <<< "$PACKAGES"; then
    fail "package is not installed: $PACKAGE"
    exit 1
fi
info "package installed: $PACKAGE"

DUMP=$("$ADB" shell dumpsys package "$PACKAGE" 2>/dev/null)
if grep -q "DEBUGGABLE" <<< "$DUMP"; then
    info "package is debuggable"
else
    warn "package is not debuggable; nfc-test refuses to install (use a debug build)"
fi

if grep -q "NfcTestReceiver" <<< "$DUMP"; then
    info "NfcTestReceiver is present"
else
    warn "NfcTestReceiver not found; is nfc-test on the debug classpath?"
fi

if grep -q "NfcTestInitProvider" <<< "$DUMP"; then
    info "NfcTestInitProvider is present"
else
    warn "NfcTestInitProvider not found; injection will not install"
fi

if grep -q "NfcTestLaunchActivity" <<< "$DUMP"; then
    info "NfcTestLaunchActivity is present"
else
    warn "NfcTestLaunchActivity not found; --cold will not work"
fi

if grep -q "android.permission.DUMP" <<< "$DUMP"; then
    info "DUMP permission is declared for the adb-only components"
else
    warn "DUMP permission not found; check the manifest merger"
fi

POLICY=$("$ADB" shell settings get global hidden_api_policy 2>/dev/null | tr -d '\r')
if [ -n "$POLICY" ] && [ "$POLICY" != "null" ]; then
    info "hidden_api_policy=$POLICY"
else
    info "hidden_api_policy=default"
fi

NFC_STATE=$("$ADB" shell dumpsys nfc 2>/dev/null | tr -d '\r' |
    grep -E "mState|State:|NFC is|enabled" | head -5)
if [ -n "$NFC_STATE" ]; then
    printf '[info] NFC service:\n%s\n' "$NFC_STATE"
else
    warn "could not read NFC service state (common on emulators without NFC)"
fi

LOGS=$("$ADB" shell logcat -d -s NfcTest 2>/dev/null | tr -d '\r' | tail -20)
if [ -n "$LOGS" ]; then
    printf '[info] last NfcTest log lines:\n%s\n' "$LOGS"
else
    warn "no NfcTest log lines; launch the app once and retry"
fi

info "doctor finished; warnings above are the next things to check"
info "helpers: scripts/nfc-tap.sh --help, docs/TROUBLESHOOTING.md"
