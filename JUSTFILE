# Tools come from the flake dev shell (direnv).

set shell := ["bash", "-euo", "pipefail", "-c"]
set positional-arguments

_default:
    @{{ just_executable() }} --list

# The commit gate: every flake check (the hooks among them), then the Android build, unit tests and lint
check: && build test lint
    nix flake check --keep-going

# Debug APK
build:
    ./gradlew assembleDebug

# JVM unit tests
test:
    ./gradlew testDebugUnitTest

# Android lint, warnings fail
lint:
    ./gradlew lintDebug

# Release APK (signed with the release key when set, else the debug key): app/build/outputs/apk/release
apk:
    ./gradlew assembleRelease

# Install the release APK on the device connected through adb (an install signed with another key cannot be updated in place)
install:
    ./gradlew installRelease

# Starts the "revlog" emulator (API 35, built once through nix) in the background and installs the debug APK on it
emulator:
    #!/usr/bin/env bash
    set -euo pipefail
    out="$(nix build .#emulator --no-link --print-out-paths)"
    sdk="$out/libexec/android-sdk"
    # The emulator's SDK only for these tools, the build keeps the dev shell's
    avd() { ANDROID_SDK_ROOT="$sdk" ANDROID_HOME="$sdk" "$@"; }
    if ! avd "$out/bin/avdmanager" list avd -c | grep -qx revlog; then
        echo no | avd "$out/bin/avdmanager" create avd -n revlog -d pixel_6 \
            -k "system-images;android-35;default;x86_64" > /dev/null
        printf 'hw.keyboard=yes\nhw.gpu.enabled=yes\nhw.gpu.mode=auto\n' >> "$HOME/.android/avd/revlog.avd/config.ini"
    fi
    serial=emulator-5554
    if ! adb devices | grep -q "^$serial"; then
        avd nohup "$out/bin/emulator" -avd revlog -port 5554 > /dev/null 2>&1 &
    fi
    adb -s "$serial" wait-for-device
    until [ "$(adb -s "$serial" shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 2; done
    ./gradlew -q assembleDebug
    adb -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk > /dev/null
    adb -s "$serial" shell monkey -p de.revlog.app -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
    echo "revlog runs on $serial"

# Pulls the newest feedback reports zip from the phone's Download folder and unzips it into docs/local/reports/<date>/, then offers to delete it from the phone
fetch-reports:
    #!/usr/bin/env bash
    set -euo pipefail
    if ! adb get-state > /dev/null 2>&1; then
        echo "No phone connected over adb."
        exit 1
    fi
    pattern='^revlog-feedback-[0-9]{4}-[0-9]{2}-[0-9]{2}( \([0-9]+\))?\.zip$'
    # One name per line, also when adb gives the shell a terminal.
    name=$(adb shell ls -1t /sdcard/Download | tr -d '\r' | grep -E "$pattern" | head -n 1 || true)
    if [ -z "$name" ]; then
        echo "No feedback reports zip in the phone's Download folder."
        exit 1
    fi
    date=$(echo "$name" | grep -oE '[0-9]{4}-[0-9]{2}-[0-9]{2}')
    mkdir -p docs/local/reports
    zip="docs/local/reports/revlog-feedback-$date.zip"
    # Only the unzipped folder stays, also when unzipping fails.
    trap 'rm -f "$zip"' EXIT
    adb pull "/sdcard/Download/$name" "$zip" > /dev/null
    # A second file of the same day goes next to the first, never into it.
    dest="docs/local/reports/$date"
    n=2
    while [ -e "$dest" ]; do
        dest="docs/local/reports/$date-$n"
        n=$((n + 1))
    done
    unzip -q "$zip" -d "$dest"
    echo "Unzipped $name into $dest"
    read -r -p "Delete the zip from the phone? [y/N] " answer || answer=""
    if [[ "$answer" == [yY]* ]]; then
        adb shell rm "'/sdcard/Download/$name'"
        echo "Deleted from the phone."
    fi

# Turns the notes under Unreleased in WHATS-NEW.md into the section of <version>, as the release workflow does on the release PR
whats-new-release version:
    .github/whats-new-release.sh "$1"
