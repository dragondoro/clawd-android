# Clawd for Android

Clawd for Android is an unofficial community project exploring a small,
user-controlled coding companion that can float above other Android apps. It
uses native Android and Jetpack Compose; it is not affiliated with or endorsed
by Anthropic or Zlaxrr.

## Features

- Compose-based home screen for controlling the floating pet.
- Opt-in floating overlay hosted by an Android foreground service, with a
  persistent notification; the home screen provides a stop action.
- Manual lookup of the latest public commit for a GitHub repository.
- A lightweight, locally drawn character; no third-party character artwork is
  bundled.

This repository is an early prototype. The roadmap below describes planned
work and should not be read as implemented functionality.

## Architecture

- `app/src/main/java/dev/voomix/clawd/MainActivity.kt` contains the Compose
  interface and starts/stops the overlay service.
- `app/src/main/java/dev/voomix/clawd/pet/PetOverlayService.kt` owns the
  `WindowManager` overlay and foreground-service notification.
- `app/src/main/java/dev/voomix/clawd/github/GitHubWatcher.kt` performs
  cancellable, timeout-bounded requests to the public GitHub API.
- `app/src/main/AndroidManifest.xml` declares the app components and their
  required permissions.

## Requirements

- JDK 17
- Android SDK Platform 35 and Android Build Tools available through Android
  Studio or the Android SDK command-line tools
- Gradle wrapper (the wrapper downloads the configured Gradle distribution)

## Build

From the repository root, run:

```sh
./gradlew assembleDebug
```

The APK is written to
`app/build/outputs/apk/debug/app-debug.apk`. To run the available Gradle
verification tasks:

```sh
./gradlew check
```

On Windows, use `gradlew.bat` in place of `./gradlew`.

## Download an APK from GitHub Actions

1. Open the repository on GitHub and select **Actions**.
2. Select the **Android CI** workflow and open a successful run on `main`, a
   pull request, or a manually dispatched run.
3. In the run summary, download the `clawd-android-debug.apk` artifact.
4. Extract the artifact to retrieve the debug APK.

Debug APKs are for development and testing, not Play Store distribution.

## Permissions and privacy

- **Display over other apps:** Required only when the user chooses to enable
  the floating pet. Android presents the special-access settings screen; the
  app does not silently grant or bypass this access.
- **Foreground service and notifications:** Keep the pet's active service
  visible to the operating system. Notification behavior is subject to Android
  version and the user's notification settings.
- **Internet:** Used when the user manually checks the latest public commit for
  the entered `owner/repository`. No GitHub token is required.

The app does not request accessibility, notification-listener, microphone, or
screen-capture access. It does not collect prompts, source code, terminal
output, command arguments, credentials, or other local development-tool data.
The repository name entered for GitHub lookup is used for that request and is
not sent elsewhere by the app.

## Development roadmap

- Improve overlay lifecycle reliability and controls.
- Develop an animation engine and battery-conscious idle behavior.
- Expand GitHub repository activity and workflow status support.
- Consider an optional, privacy-preserving desktop companion bridge.
- Improve settings, accessibility, and device QA.

## License and asset attribution

No license has been specified for this repository. Unless a license is added,
all rights remain with their respective authors; do not assume permission to
reuse or redistribute the source. The character is currently drawn in code and
no external artwork is included. Obtain and document redistribution rights
before adding third-party sprites, fonts, or other assets. Clawd is an
unofficial community project and is not affiliated with Anthropic or Zlaxrr.
