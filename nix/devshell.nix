{
  pkgs,
  git-hooks,
  android-sdk,
}:
pkgs.mkShell {
  inherit (git-hooks) shellHook;
  packages =
    git-hooks.enabledPackages
    ++ [android-sdk]
    ++ (with pkgs; [
      just # the JUSTFILE at the repo root
      jdk21 # runs Gradle through ./gradlew
      unzip # just fetch-reports
    ]);

  ANDROID_HOME = "${android-sdk}/libexec/android-sdk";
  ANDROID_SDK_ROOT = "${android-sdk}/libexec/android-sdk";
  JAVA_HOME = pkgs.jdk21.home;
}
