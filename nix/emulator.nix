# Android emulator with an API 35 system image, for `just emulator`. A separate package,
# not part of the dev shell, so only who runs the emulator downloads the image.
{
  nixpkgs,
  system,
}: let
  pkgs = import nixpkgs {
    inherit system;
    config = {
      android_sdk.accept_license = true;
      allowUnfreePredicate = pkg: let
        name = pkgs.lib.getName pkg;
      in
        pkgs.lib.hasPrefix "android-sdk-" name
        || pkgs.lib.hasPrefix "system-image-" name
        || builtins.elem name ["x86_64" "build-tools" "cmdline-tools" "emulator" "platforms" "platform-tools"];
    };
  };
in
  (pkgs.androidenv.composeAndroidPackages {
    platformVersions = ["35"];
    toolsVersion = null;
    includeEmulator = true;
    includeSystemImages = true;
    systemImageTypes = ["default"];
    abiVersions = ["x86_64"];
    includeCmake = false;
    includeNDK = false;
  }).androidsdk
