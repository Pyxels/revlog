# revlog

## Releases

release-please keeps the version in `version.txt`. The app's `versionName` is that version and its `versionCode` is `major * 10000 + minor * 100 + patch` (minor and patch below 100).

### Signing with a release key

The release build signs with a key of your own when four Gradle properties name it, and with the debug key when none is set; a release build with only some of them set, or with a key that does not open, fails before it signs (debug builds and tests are not affected). Keep them outside the repository, in `~/.gradle/gradle.properties` (never the committed `gradle.properties`):

```properties
revlog.keystore=/absolute/path/outside/the/repo/revlog-release.jks
revlog.keystore.password=...
revlog.key.alias=revlog
revlog.key.password=...
```

The same names work as environment variables, set through `env` because the shell cannot export names with dots (`env 'ORG_GRADLE_PROJECT_revlog.keystore=...' ... just apk`). Create the key once with `keytool -genkeypair -v -keystore <path> -alias revlog -keyalg RSA -keysize 4096 -validity 10000`; its default PKCS12 store has one password, so `revlog.key.password` is the same as `revlog.keystore.password`. Use an ASCII password without leading whitespace: Gradle reads properties files as ISO-8859-1. Keep a backup of the key and its password: an app signed with a lost key can never be updated.

`just apk` builds the release APK into `app/build/outputs/apk/release/` (it names the signing key when it packages; an up-to-date build prints nothing). `"$ANDROID_HOME"/build-tools/37.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` shows the certificate. `just install` installs the release build, so a phone runs the same key as the APKs on GitHub.

When release-please creates a release, `.github/workflows/release-please.yml` builds the release APK with the release key and attaches it to the release as `revlog-<tag>.apk`. It reads the key from four repository secrets and fails when one is missing: `REVLOG_KEYSTORE_BASE64` (`base64 -w0 revlog-release.jks`), `REVLOG_KEYSTORE_PASSWORD`, `REVLOG_KEY_ALIAS` and `REVLOG_KEY_PASSWORD`.

Android installs an update only when it is signed with the same key, so switching keys (debug to release or back) means a reinstall that deletes the app's data:

1. In the installed app, Settings: export everything and keep the file.
2. Uninstall revlog (`adb uninstall de.revlog.app`).
3. `just install` with the new key.
4. Settings: import the file.
