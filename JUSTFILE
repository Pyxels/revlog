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

# Install the debug APK on the device connected through adb
install:
    ./gradlew installDebug
