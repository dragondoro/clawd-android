# Agent instructions

## Project goal

Build a polished, battery-conscious Android desktop-pet companion inspired by
Zlaxrr's Windows Clawd Pet. Keep the application native to Android and do not
add new pet features as part of build-system or repository-organization work.

## Architecture

- Use Kotlin and Jetpack Compose for the app interface.
- Keep Android application code in `app/src/main/java/dev/voomix/clawd/`.
- Keep overlay behavior in an Android `WindowManager`-backed foreground service.
- Keep GitHub activity access asynchronous, cancellable, and bounded by timeouts.
- Use Android's standard permission and service lifecycle APIs; do not bypass
  user consent or platform safeguards.

## Engineering standards

- Preserve existing behavior and source code when reorganizing or repairing the
  project. Do not create duplicate implementations or replace real code with
  placeholders.
- Keep changes focused, readable, and consistent with existing Kotlin and
  Gradle conventions.
- Add focused tests for state transitions, event parsing, animation timing, and
  overlay lifecycle when changing those behaviors.
- Run the narrowest relevant Gradle checks, then `./gradlew assembleDebug` when
  build configuration or application code changes. Report exact commands and
  results; never claim an unverified build or physical-device test.
- Do not add dependencies without checking compatibility and known advisories.
- Do not commit credentials, API tokens, signing keys, local configuration, or
  user data. Keep signing and machine-specific settings outside the repository.

## Privacy and permissions

- Keep the overlay opt-in and explain Android's special overlay permission
  before directing users to system settings.
- Run a foreground service while the pet is visible and provide a clear stop
  action.
- Never silently request accessibility, notification-listener, microphone, or
  screen-capture access.
- Never collect prompts, source code, terminal output, command arguments, or
  credentials from Claude Code, Codex, or other local development tools.
- Request network access only for disclosed features; do not transmit private
  repositories or user content.
- Avoid tight polling loops and make background intervals configurable.

## Agent responsibilities

- Z.ai is the primary implementation agent for this project.
- Other agents may assist with bounded research or review, but changes must
  follow these repository standards and be validated before handoff.
- Keep work reviewable and do not claim a feature is complete unless it is
  implemented and tested.
