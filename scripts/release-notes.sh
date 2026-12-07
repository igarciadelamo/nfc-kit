#!/usr/bin/env bash
# Extracts the CHANGELOG section for a release version.
#
#   scripts/release-notes.sh <version>
#
# <version> may include the leading "v"; it is stripped. Prints the section body
# (without the "## [version]" heading) to stdout.

set -euo pipefail

if [ $# -ne 1 ]; then
    echo "usage: release-notes.sh <version>" >&2
    exit 2
fi

VERSION=${1#v}
CHANGELOG=${CHANGELOG:-CHANGELOG.md}

if [ ! -f "$CHANGELOG" ]; then
    echo "error: changelog not found: $CHANGELOG" >&2
    exit 1
fi

NOTES=$(awk -v version="$VERSION" '
    index($0, "## [" version "]") == 1 { in_section = 1; next }
    in_section && /^## \[/ { exit }
    in_section { print }
' "$CHANGELOG")

if [[ -z "${NOTES//[[:space:]]/}" ]]; then
    echo "error: no changelog section for [$VERSION] in $CHANGELOG" >&2
    exit 1
fi

printf '%s\n' "$NOTES"
