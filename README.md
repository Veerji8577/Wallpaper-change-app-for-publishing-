# Blue Sky Wallpaper

This is a standard Android Gradle project. Open the repository root in Android
Studio, or build it from the command line with the included Gradle wrapper:

```sh
./gradlew assembleDebug
```

The app source is under `app/src/main/`. To build a locally signed release,
provide a keystore path and credentials through environment variables (never
commit the keystore):

```sh
./gradlew assembleRelease
```

Set `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`,
and `ANDROID_KEY_PASSWORD` in your local shell before running that command.

Release builds from GitHub Actions use the repository secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`. The workflow decodes the
keystore only into the runner's temporary directory, signs the APK, and attaches
it to a GitHub Release when a `v*` tag is pushed.

The workflow sets `versionCode` from its run number, starting above earlier
builds so installed copies can be updated. For a manually built release, you
can set a higher code with `./gradlew -PversionCode=1000000001 assembleRelease`.
Increase that number for each manually published build. Keep the application ID
and signing key unchanged to let Android install updates without uninstalling.
