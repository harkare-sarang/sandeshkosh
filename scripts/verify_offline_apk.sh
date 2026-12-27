#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 2 ]; then
    echo "Usage: $0 <apk-path> <output-dir>" >&2
    exit 2
fi

APK_PATH="$1"
OUT_DIR="$2"

if [ ! -f "$APK_PATH" ]; then
    echo "ERROR: APK not found at $APK_PATH" >&2
    exit 1
fi

mkdir -p "$OUT_DIR"

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
AAPT2=""
if [ -d "$SDK_ROOT/build-tools" ]; then
    AAPT2="$(find "$SDK_ROOT/build-tools" -maxdepth 2 -name aapt2 -type f 2>/dev/null | sort -V | tail -n 1 || true)"
fi
if [ -z "$AAPT2" ] && command -v aapt2 >/dev/null 2>&1; then
    AAPT2="$(command -v aapt2)"
fi

if [ -z "$AAPT2" ] || [ ! -x "$AAPT2" ]; then
    echo "ERROR: aapt2 not found under $SDK_ROOT/build-tools or PATH" >&2
    exit 1
fi

PERMS_FILE="$OUT_DIR/PERMISSIONS.txt"
"$AAPT2" dump permissions "$APK_PATH" > "$PERMS_FILE"

FORBIDDEN_PERMS=(
    "android.permission.INTERNET"
    "android.permission.ACCESS_NETWORK_STATE"
    "android.permission.ACCESS_WIFI_STATE"
    "android.permission.CHANGE_NETWORK_STATE"
    "android.permission.CHANGE_WIFI_STATE"
    "com.google.android.gms.permission.AD_ID"
    "android.permission.ACCESS_FINE_LOCATION"
    "android.permission.ACCESS_COARSE_LOCATION"
    "android.permission.CAMERA"
    "android.permission.RECORD_AUDIO"
)

FAILED=0
for perm in "${FORBIDDEN_PERMS[@]}"; do
    if grep -Fq "$perm" "$PERMS_FILE"; then
        echo "FAIL: Forbidden permission detected in $APK_PATH -> $perm" >&2
        FAILED=1
    fi
done

if [ "$FAILED" -ne 0 ]; then
    echo "Full permissions dump:" >&2
    cat "$PERMS_FILE" >&2
    exit 1
fi

echo "PASS: Zero network, location, or ad permissions found in release APK ($APK_PATH)"
echo "Allowed permissions:"
cat "$PERMS_FILE"
