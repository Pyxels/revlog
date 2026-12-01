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

# Turns the notes under Unreleased in WHATS-NEW.md into the section of <version>, as the release workflow does on the release PR
whats-new-release version:
    .github/whats-new-release.sh "$1"
