#!/usr/bin/env bash
# Sends a fake NFC tag to an app that includes the debug-only :nfc-test module.
#
#   nfc-tap.sh [--cold] [--json] [--timeout <seconds>] <package> <json-file|-> [mode]
#   nfc-tap.sh --cold [--json] [--timeout <seconds>] <package> <json-file|-> [--keep-process]
#   nfc-tap.sh --help
#
# mode: auto (default) | reader | foreground | implicit
# --cold starts NfcTestLaunchActivity from the shell (cold process) and waits
# for the `cold id=... result=...` logcat line. Honors ANDROID_SERIAL.
# --timeout sets the cold-start wait in seconds; NFC_TAP_TIMEOUT is the default.
# --json prints one machine-readable object with result, code, message and pid.
# --help prints modes, result codes and examples, then exits 0.
#
# Exit codes:
#   0  delivered (result 1)
#   2  usage error
#   10 invalid tag (result 2)
#   11 no destination (result 3)
#   12 no reader (result 4)
#   13 unexpected error (result 5)
#   14 no result or timeout

set -u
set -o pipefail

COLD=0
JSON_OUTPUT=0
KEEP_PROCESS=0
TAG_BEHAVIOR=discovery_only
TIMEOUT=${NFC_TAP_TIMEOUT:-20}

usage() {
    cat <<'EOF'
usage: nfc-tap.sh [options] <package> <json-file|-> [mode]
       nfc-tap.sh --cold [options] <package> <json-file|-> [--keep-process]
       nfc-tap.sh --help

Options:
  --cold        start the cold-start trampoline and wait for its logcat line
  --json        print one JSON object instead of human-readable output
  --ndef-read   opt in to simulated NDEF connect/read/close (no writes/transceive)
  --timeout N   cold-start wait in seconds (default: NFC_TAP_TIMEOUT or 20)
  --help, -h    show this help

Modes:
  auto          reader if active, then a matching filter, then foreground (default)
  reader        deliver to the active reader-mode callback
  foreground    start the resumed Activity with the NFC intent
  implicit      resolve the NDEF/TECH/TAG intent cascade

Result codes (also the `result=` value from am broadcast):
  1  delivered or launched
  2  invalid tag or request
  3  no destination / no resumed Activity
  4  no active reader or flags exclude the tag
  5  unexpected error

Exit codes:
  0 delivered, 2 usage, 10 result 2, 11 result 3, 12 result 4,
  13 result 5, 14 no result or timeout

Examples:
  scripts/nfc-tap.sh com.example.app scripts/examples/uri-text.json
  scripts/nfc-tap.sh com.example.app scripts/examples/text-only.json reader
  scripts/nfc-tap.sh --cold com.example.app scripts/examples/uri-text.json
  scripts/nfc-tap.sh --json --timeout 30 com.example.app - <<'JSON'
  {"uid":"01020304","records":[{"type":"text","value":"hello"}]}
  JSON

Windows: run this script from WSL or Git Bash, or use the equivalent adb
commands from docs/TROUBLESHOOTING.md. The script requires bash, base64, awk,
grep and adb.
EOF
}

fail_usage() {
    echo "error: $1" >&2
    usage >&2
    exit 2
}

show_help() {
    usage
    exit 0
}

while [ $# -gt 0 ]; do
    case "$1" in
        --help | -h)
            show_help
            ;;
        --cold)
            COLD=1
            shift
            ;;
        --json)
            JSON_OUTPUT=1
            shift
            ;;
        --ndef-read)
            TAG_BEHAVIOR=ndef_read
            shift
            ;;
        --timeout)
            [ $# -ge 2 ] || fail_usage "--timeout needs a value"
            TIMEOUT=$2
            shift 2
            ;;
        --timeout=*)
            TIMEOUT=${1#*=}
            shift
            ;;
        --)
            shift
            break
            ;;
        -*)
            fail_usage "unknown option: $1"
            ;;
        *)
            break
            ;;
    esac
done

case "$TIMEOUT" in
    '' | *[!0-9]*) fail_usage "timeout must be a positive integer" ;;
esac
[ "$TIMEOUT" -gt 0 ] || fail_usage "timeout must be a positive integer"

[ $# -ge 2 ] || fail_usage "missing package or JSON file"
PACKAGE=$1
SOURCE=$2
shift 2

MODE=auto
if [ "$COLD" = "1" ]; then
    if [ "${1:-}" = "--keep-process" ]; then
        KEEP_PROCESS=1
        shift
    fi
    [ $# -eq 0 ] || fail_usage "--cold accepts only --keep-process after the JSON file"
else
    MODE=${1:-auto}
    [ $# -le 1 ] || fail_usage "too many arguments"
fi

ADB=${ADB:-adb}

# Best-effort PID lookup: pidof first, then ps -A. Empty when unavailable.
pid_of() {
    local package=$1
    local pid
    pid=$("$ADB" shell pidof "$package" 2>/dev/null | tr -d '\r' | awk '{print $1}')
    if [ -n "$pid" ]; then
        echo "$pid"
        return
    fi
    "$ADB" shell ps -A 2>/dev/null | tr -d '\r' |
        awk -v pkg="$package" '$NF == pkg {print $2; exit}'
}

json_escape() {
    local value=$1
    value=${value//\\/\\\\}
    value=${value//\"/\\\"}
    value=${value//$'\n'/\\n}
    value=${value//$'\r'/\\r}
    value=${value//$'\t'/\\t}
    printf '%s' "$value"
}

exit_code_for_result() {
    case "${1:-}" in
        1) echo 0 ;;
        2) echo 10 ;;
        3) echo 11 ;;
        4) echo 12 ;;
        5) echo 13 ;;
        *) echo 14 ;;
    esac
}

finish() {
    local result=$1
    local message=$2
    local pid=${3:-}
    local code
    code=$(exit_code_for_result "$result")

    if [ "$JSON_OUTPUT" = "1" ]; then
        local result_json=null
        local pid_json=null
        if [ -n "$result" ]; then
            result_json=$result
        fi
        if [ -n "$pid" ]; then
            pid_json="\"$(json_escape "$pid")\""
        fi
        printf '{"result":%s,"code":%s,"message":"%s","pid":%s}\n' \
            "$result_json" "$code" "$(json_escape "$message")" "$pid_json"
    elif [ "$result" != "1" ]; then
        echo "error: ${message} (result=${result:-none}, expected 1)" >&2
    fi

    exit "$code"
}

if [ "$SOURCE" = "-" ]; then
    JSON=$(cat)
else
    if [ ! -f "$SOURCE" ]; then
        fail_usage "no such file: $SOURCE"
    fi
    JSON=$(cat "$SOURCE")
fi

B64=$(printf '%s' "$JSON" | base64 | tr -d '\n')

if [ "$COLD" = "1" ]; then
    ID=$(uuidgen 2>/dev/null | tr '[:upper:]' '[:lower:]' || true)
    if [ -z "${ID:-}" ]; then
        ID=$(cat /proc/sys/kernel/random/uuid 2>/dev/null || true)
    fi
    if [ -z "${ID:-}" ]; then
        ID="$(date +%s)-$$"
    fi

    BEFORE=$(pid_of "$PACKAGE" || true)

    if [ "$KEEP_PROCESS" = "0" ]; then
        "$ADB" shell am force-stop "$PACKAGE" >/dev/null 2>&1 || true
    fi

    # No -W: when the trampoline closes without opening a destination, -W waits
    # forever for an activity that never becomes idle. The logcat line is the
    # result channel.
    OUTPUT=$("$ADB" shell am start \
        -n "$PACKAGE/es.igarciadelamo.nfctest.NfcTestLaunchActivity" \
        --es tag_b64 "$B64" \
        --es id "$ID" \
        --es tag_behavior "$TAG_BEHAVIOR" 2>&1)

    if [ "$JSON_OUTPUT" = "0" ]; then
        echo "$OUTPUT"
    fi

    LINE=""
    DEADLINE=$(($(date +%s) + TIMEOUT))
    while [ "$(date +%s)" -lt "$DEADLINE" ]; do
        LINE=$("$ADB" logcat -d -s NfcTest 2>/dev/null | grep -F "cold id=$ID " | tail -1)
        if [ -n "$LINE" ]; then
            break
        fi
        sleep 0.2
    done

    AFTER=$(pid_of "$PACKAGE" || true)
    if [ "$JSON_OUTPUT" = "0" ]; then
        echo "pid before=${BEFORE:-} after=${AFTER:-}"
    fi

    if [ -z "$LINE" ]; then
        finish "" "no cold log line for id=$ID within ${TIMEOUT}s" "${AFTER:-$BEFORE}"
    fi

    if [ "$JSON_OUTPUT" = "0" ]; then
        echo "$LINE"
    fi
    RESULT=$(printf '%s' "$LINE" | sed -n 's/.*result=\(-\{0,1\}[0-9][0-9]*\).*/\1/p' | head -1)
    finish "$RESULT" "$LINE" "${AFTER:-$BEFORE}"
fi

OUTPUT=$("$ADB" shell am broadcast \
    -a es.igarciadelamo.nfctest.TAP \
    -p "$PACKAGE" \
    -f 32 \
    --es tag_b64 "$B64" \
    --es mode "$MODE" \
    --es tag_behavior "$TAG_BEHAVIOR")

if [ "$JSON_OUTPUT" = "0" ]; then
    echo "$OUTPUT"
fi

RESULT=$(printf '%s' "$OUTPUT" | sed -n 's/.*result=\(-\{0,1\}[0-9][0-9]*\).*/\1/p' | head -1)
finish "$RESULT" "$OUTPUT" "$(pid_of "$PACKAGE" || true)"
