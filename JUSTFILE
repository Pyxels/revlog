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
