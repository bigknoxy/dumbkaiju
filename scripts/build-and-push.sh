#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

PHONE_ADDR="${PHONE_ADDR:-}"
WATCH_ADDR="${WATCH_ADDR:-}"

usage() {
    cat <<EOF
Usage: $(basename "$0") [OPTIONS]

Validates watchface.xml, builds debug APKs for :app, :watchface, and :wear,
and optionally deploys them via ADB over TCP/Wi-Fi.

Options:
  --phone <IP:PORT>   Connect and install :app debug APK to phone (or set PHONE_ADDR)
  --watch <IP:PORT>   Connect and install :watchface & :wear debug APKs to watch (or set WATCH_ADDR)
  -h, --help          Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --phone)
            [[ $# -ge 2 ]] || { echo "Error: --phone requires an <IP:PORT> argument." >&2; exit 1; }
            PHONE_ADDR="$2"
            shift 2
            ;;
        --watch)
            [[ $# -ge 2 ]] || { echo "Error: --watch requires an <IP:PORT> argument." >&2; exit 1; }
            WATCH_ADDR="$2"
            shift 2
            ;;
        -h|--help)
            usage
            exit 0
            ;;
        *)
            echo "Unknown argument: $1" >&2
            usage >&2
            exit 1
            ;;
    esac
done

# 1. Verify ANDROID_HOME
if [[ -z "${ANDROID_HOME:-}" ]]; then
    if [[ -d "$HOME/android-sdk" ]]; then
        export ANDROID_HOME="$HOME/android-sdk"
    else
        echo "Error: ANDROID_HOME is not set and \$HOME/android-sdk does not exist." >&2
        exit 1
    fi
fi
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

echo "Using ANDROID_HOME=$ANDROID_HOME"

# 2. Validate watchface.xml
WATCHFACE_XML="$ROOT_DIR/watchface/src/main/res/raw/watchface.xml"
if ! command -v xmllint >/dev/null 2>&1; then
    echo "Error: xmllint not found. Install libxml2-utils or run scripts/setup-headless-env.sh." >&2
    exit 1
fi
if [[ ! -f "$WATCHFACE_XML" ]]; then
    echo "Error: Missing $WATCHFACE_XML" >&2
    exit 1
fi
echo "[1/3] Validating watchface/src/main/res/raw/watchface.xml..."
xmllint --noout "$WATCHFACE_XML"

# 3. Build all debug APKs
if [[ ! -x "$ROOT_DIR/gradlew" ]]; then
    echo "Error: ./gradlew not found or not executable in $ROOT_DIR." >&2
    exit 1
fi
echo "[2/3] Building :app, :watchface, and :wear debug APKs..."
./gradlew :app:assembleDebug :watchface:assembleDebug :wear:assembleDebug

APP_APK="$ROOT_DIR/app/build/outputs/apk/debug/app-debug.apk"
WATCHFACE_APK="$ROOT_DIR/watchface/build/outputs/apk/debug/watchface-debug.apk"
WEAR_APK="$ROOT_DIR/wear/build/outputs/apk/debug/wear-debug.apk"

# 4. Deploy via ADB if targets are specified
echo "[3/3] Deployment..."
if [[ -n "$PHONE_ADDR" || -n "$WATCH_ADDR" ]]; then
    if ! command -v adb >/dev/null 2>&1; then
        echo "Error: adb not found in PATH or \$ANDROID_HOME/platform-tools." >&2
        exit 1
    fi
fi

if [[ -n "$PHONE_ADDR" ]]; then
    echo "Connecting to phone at $PHONE_ADDR..."
    adb connect "$PHONE_ADDR"
    echo "Installing :app APK to $PHONE_ADDR..."
    adb -s "$PHONE_ADDR" install -r "$APP_APK"
fi

if [[ -n "$WATCH_ADDR" ]]; then
    echo "Connecting to watch at $WATCH_ADDR..."
    adb connect "$WATCH_ADDR"
    echo "Installing :watchface APK to $WATCH_ADDR..."
    adb -s "$WATCH_ADDR" install -r "$WATCHFACE_APK"
    echo "Installing :wear APK to $WATCH_ADDR..."
    adb -s "$WATCH_ADDR" install -r "$WEAR_APK"
fi

if [[ -z "$PHONE_ADDR" && -z "$WATCH_ADDR" ]]; then
    echo "No --phone / --watch target provided. Built APKs:"
    echo "  - $APP_APK"
    echo "  - $WATCHFACE_APK"
    echo "  - $WEAR_APK"
fi

echo "Done."
