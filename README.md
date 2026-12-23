# Clawd for Android

Clawd for Android is an unofficial community project exploring a small,
user-controlled coding companion that can float above Android apps. It uses
native Kotlin, Jetpack Compose, and an Android foreground service. It is not
affiliated with or endorsed by Anthropic or Zlaxrr.

## Features

- Custom-drawn floating pet with blinking, touch-driven eye tracking, idle
  behaviors, drag/fling physics, and screen-edge bouncing.
- Opt-in overlay with an ongoing foreground-service notification and stop
  actions in both the notification and settings screen.
- User-triggered GitHub commit checks and optional public-repository monitoring
  at a configurable 15-120 minute interval while the app is visible.
- Pet-size and monitoring controls in a dark Material 3 settings screen.

The Claude Code and Codex status bridge is design-only and is not implemented.
The app does not inspect local development tools or their data.

## Architecture

- `MainActivity.kt` hosts the Compose settings UI and a cancellable,
  user-controlled GitHub monitoring loop.
- `pet/PetOverlayService.kt` owns the permission-checked `WindowManager`
  overlay, foreground notification, and explicit stop lifecycle.
- `pet/PetCharacterView.kt` draws the character and handles touch and fling
  input; `PetPhysics.kt`, `PetAnimationEngine.kt`, and `OverlayLifecycle.kt`
  contain testable behavior and lifecycle models.
- `github/GitHubWatcher.kt` performs asynchronous, timeout-bounded calls to the
  public GitHub API and parses the latest commit.
- `docs/claude-codex-status-integration.md` records the privacy-first,
  not-yet-implemented status-bridge design.

## Requirements

- JDK 17
- Android SDK Platform 35 and Build Tools 35.0.0
- Android Studio or Android SDK command-line tools

## Build and tests

From the repository root:

```sh
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Run
`./gradlew check` for the project's verification tasks. On Windows, use
`gradlew.bat`.

The automated unit tests cover commit parsing, animation timing, drag/fling
physics, and overlay lifecycle state transitions. They do not replace
physical-device QA; no physical-device results are claimed by this project.

## Download an APK from GitHub Actions

The **Android CI** workflow runs for pushes to `main`, pull requests, and
manual dispatch. It validates the Gradle project, runs `assembleDebug`, and
uploads the APK as `clawd-android-debug.apk`.

To download it, open the repository's **Actions** tab, select a successful
Android CI run, and download the artifact from its summary. Extract the
artifact to access the debug APK. Debug APKs are for testing, not Play Store
distribution.

## Permissions and privacy

- **Display over other apps:** Requested only after the user chooses to enable
  the pet and confirms the explanation. The user grants access in Android
  settings; Clawd cannot grant or bypass it.
- **Foreground service:** Runs only while the pet is visible and includes
  stop actions in the app and notification.
- **Notifications:** Android 13 and later show an explanation before Clawd
  asks for notification permission. The pet can still be started without it;
  the in-app stop control remains available.
- **Internet:** Used for public GitHub API requests only. Monitoring is
  opt-in, uses no GitHub token, and stops when the app is no longer visible.

The app does not request accessibility, notification-listener, microphone, or
screen-capture access. It does not collect prompts, source code, terminal
output, command arguments, or credentials from Claude Code, Codex, or other
local tools. GitHub repository names and latest commit data are used only for
the feature the user enabled.

## Roadmap

- Verify overlay behavior and rendering across Android versions and device
  sizes.
- Refine animation timing and user-configurable idle behavior.
- Expand GitHub activity summaries without increasing polling by default.
- Implement the optional desktop bridge only after its pairing, transport, and
  security design has been reviewed and tested.
- Improve accessibility and device QA.

## License and asset attribution

No license has been specified for this repository. Unless a license is added,
all rights remain with their respective authors; do not assume permission to
reuse or redistribute the source. The pet is drawn in code and no external
artwork is included. Obtain and document redistribution rights before adding
third-party sprites, fonts, or other assets. Clawd is an unofficial community
project and is not affiliated with Anthropic or Zlaxrr.
