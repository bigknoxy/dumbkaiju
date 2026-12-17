#!/usr/bin/env bash
set -euo pipefail

echo "=== DumbKaiju Headless Linux Android Build Environment Setup ==="

# 1. System packages: curl, unzip, libxml2-utils (xmllint), and OpenJDK 21
echo "[1/4] Installing system packages (curl, unzip, libxml2-utils, OpenJDK 21)..."
export DEBIAN_FRONTEND=noninteractive
apt-get update -y
apt-get install -y --no-install-recommends \
    curl \
    unzip \
    libxml2-utils \
    ca-certificates

if ! command -v java >/dev/null 2>&1; then
    if apt-cache show openjdk-21-jdk >/dev/null 2>&1; then
        apt-get install -y --no-install-recommends openjdk-21-jdk
    else
        echo "openjdk-21-jdk not in apt repo; installing Eclipse Temurin 21 JDK..."
        JDK_DIR="/usr/local/jdk-21"
        mkdir -p "$JDK_DIR"
        ARCH="$(dpkg --print-architecture)"
        case "$ARCH" in
            amd64) ADOPT_ARCH="x64" ;;
            arm64) ADOPT_ARCH="aarch64" ;;
            *) ADOPT_ARCH="$ARCH" ;;
        esac
        curl -fSL "https://api.adoptium.net/v3/binary/latest/21/ga/linux/${ADOPT_ARCH}/jdk/hotspot/normal/eclipse" -o /tmp/temurin21.tar.gz
        tar -xzf /tmp/temurin21.tar.gz -C "$JDK_DIR" --strip-components=1
        rm -f /tmp/temurin21.tar.gz
        export JAVA_HOME="$JDK_DIR"
        export PATH="$JAVA_HOME/bin:$PATH"
        ln -sf "$JDK_DIR/bin/java" /usr/local/bin/java
        ln -sf "$JDK_DIR/bin/javac" /usr/local/bin/javac
        if ! grep -q 'JAVA_HOME=/usr/local/jdk-21' "$HOME/.bashrc" 2>/dev/null; then
            echo 'export JAVA_HOME="/usr/local/jdk-21"' >> "$HOME/.bashrc"
            echo 'export PATH="$JAVA_HOME/bin:$PATH"' >> "$HOME/.bashrc"
        fi
    fi
fi

# 2. Android SDK Command-Line Tools
export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
CMDLINE_TOOLS_DIR="$ANDROID_HOME/cmdline-tools/latest"

if [ ! -x "$CMDLINE_TOOLS_DIR/bin/sdkmanager" ]; then
    echo "[2/4] Installing Android SDK Command-Line Tools to $CMDLINE_TOOLS_DIR..."
    mkdir -p "$ANDROID_HOME/cmdline-tools"
    CMDLINE_ZIP="/tmp/commandlinetools-linux.zip"
    # Latest stable Android commandlinetools for Linux
    CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
    curl -fSL "$CMDLINE_URL" -o "$CMDLINE_ZIP"
    rm -rf "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$CMDLINE_TOOLS_DIR"
    unzip -q "$CMDLINE_ZIP" -d "$ANDROID_HOME/cmdline-tools"
    mv "$ANDROID_HOME/cmdline-tools/cmdline-tools" "$CMDLINE_TOOLS_DIR"
    rm -f "$CMDLINE_ZIP"
else
    echo "[2/4] Android SDK Command-Line Tools already installed."
fi

export PATH="$CMDLINE_TOOLS_DIR/bin:$ANDROID_HOME/platform-tools:$PATH"

# Persist environment variables in ~/.bashrc if not already present
if ! grep -q 'ANDROID_HOME' "$HOME/.bashrc" 2>/dev/null; then
    {
        echo ''
        echo '# Android SDK (DumbKaiju)'
        echo "export ANDROID_HOME=\"$ANDROID_HOME\""
        echo 'export ANDROID_SDK_ROOT="$ANDROID_HOME"'
        echo 'export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"'
    } >> "$HOME/.bashrc"
fi

# 3. Accept licenses & install SDK packages
echo "[3/4] Accepting Android SDK licenses and installing SDK packages..."
yes | sdkmanager --licenses >/dev/null 2>&1 || true
sdkmanager --install \
    "platform-tools" \
    "build-tools;35.0.0" \
    "platforms;android-35" \
    "platforms;android-34"

# 4. Verification
echo "[4/4] Verifying installation..."
java -version
adb version
xmllint --version
echo "ANDROID_HOME=$ANDROID_HOME"
echo "=== Headless Android environment is ready! ==="
