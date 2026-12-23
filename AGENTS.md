# Agent instructions

## Project goal
Build a polished, battery-conscious Android desktop-pet companion inspired by Zlaxrr's Windows Clawd Pet.

## Required engineering rules
- Native Kotlin; Jetpack Compose for app UI; Android `WindowManager` overlay for the pet.
- Keep the overlay opt-in and explain the special permission clearly.
- Use a foreground service while the pet is visible; provide a clear stop action.
- Do not silently request accessibility, notification-listener, microphone, or screen-capture access.
- Never collect prompts, source code, terminal output, command arguments, or credentials from Claude Code/Codex.
- Do not commit API tokens, signing keys, local config, or user data.
- Keep network calls asynchronous, bounded by timeouts, and cancellable.
- Respect battery usage: no tight polling loops; make intervals configurable.
- Add tests for state transitions, event parsing, animation timing, and overlay lifecycle.
- Do not claim a feature is complete unless it is implemented and tested.

## Feature priorities
1. Reliable overlay lifecycle, drag, tap, and notification controls.
2. Animation engine and idle behavior.
3. GitHub repository activity and workflow status.
4. Optional desktop companion bridge for Claude Code and Codex status.
5. Settings, accessibility, battery optimization, and QA.

## Agent workflow
- Z.ai is the primary implementation agent.
- Claude Code may be used for a separate project; do not assume it is available as the main agent.
- Work in small, reviewable commits.
- Before changing architecture, explain the trade-off.
- Run Gradle tests/build when possible and report exact commands/results.
- Never invent physical-device test results.
