# TickHub

[![CI](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml/badge.svg)](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml)
[![Release](https://img.shields.io/github/v/release/luxxcas/TickHub)](https://github.com/luxxcas/TickHub/releases)
[![License](https://img.shields.io/badge/license-GPL--3.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%2013%2B-green.svg)](#quick-start)

[简体中文](README.md) · English

**Turn your phone into a local scheduler for GitHub Actions.**

GitHub's `on.schedule` can be delayed or skipped during busy periods. TickHub moves the "when" to your device: when a rule is due, your phone calls GitHub's `workflow_dispatch`. Your workflows stay in GitHub unchanged.

## Why TickHub

- **Local scheduling**: daily, weekly, every N days, or one-time rules, with multiple time slots, randomized drift, and Chinese statutory holidays / makeup workdays.
- **Offline-safe**: after waking on time, if no usable network is available yet, TickHub waits up to 3 minutes for recovery instead of marking the slot as failed.
- **Catch-up runs**: slots missed while the device was off or offline are made up in order after recovery, with a hard cap against wake-up storms.
- **Trackable failures**: request failures and workflow failures are handled separately; retries only cover workflows that actually failed. A lost response is probed against GitHub runs before retrying to avoid duplicate check-ins.
- **Reviewable results**: planned/actual time, HTTP status, real duration, and the final GitHub Actions conclusion are recorded, with optional completion notifications.
- **One trigger source**: once `on.schedule` is disabled, TickHub is the only scheduled entry point — no double triggers.
- **Low overhead by default**: no always-on service, no Firebase/analytics/ad SDK; background work runs only on exact alarms, and debug logging is off unless you enable it.
- **Native Miuix look**: built on [Miuix](https://github.com/compose-miuix-ui/miuix) `0.9.5-rc06` glass chrome and official components, with light/dark themes and Chinese/English UI.

## Quick start

### 1. Disable `on.schedule` in your repository

If your repository already has `on.schedule`, comment it out or delete it. Otherwise GitHub and TickHub will both trigger the same workflow.

```yaml
on:
  # schedule:
  #   - cron: '0 0 * * *'
  workflow_dispatch:
```

Check again after syncing from upstream: a merge can bring `schedule` back.

<details>
<summary>Let a coding agent do it</summary>

```text
Check all workflow files in this GitHub repository, disable on.schedule (including cron), and keep only workflow_dispatch. Add a separate workflow whose only job is to check upstream for updates. When it finds one, merge it into the current branch, then disable any schedule the merge brought back. Use this standalone workflow as the single entry point to trigger the workflows that were previously scheduled, following their original timings via workflow_dispatch or workflow_call. Show me the diff before committing.
```

</details>

### 2. Install

Download the latest APK from [Releases](https://github.com/luxxcas/TickHub/releases). Android 13 or newer is required.

> 1.0.11 changed the signing key: uninstall 1.0.10 or older before installing. Versions from 1.0.11 onward can upgrade in place. Uninstalling clears local rules and sign-in state.
> When upgrading from a pre-1.2.0 beta to the stable release, you will need to sign in with GitHub once more because credential storage moved to direct Android Keystore encryption without data migration. Rules, trigger history, and repository selections are preserved.

### 3. Sign in with GitHub

Open the app, tap "Sign in with GitHub", enter the device code on GitHub's official page, authorize, and return to the app.

Seeing "GitHub CLI" as the app name is expected: TickHub uses GitHub's public OAuth client ID and embeds no secret.

### 4. Grant required permissions

In Settings, enable:

- Ignore battery optimizations / unrestricted battery usage
- Auto-start (on Chinese ROMs)
- Allow setting exact alarms

Without these, alarms may not fire on time after the app is swiped from the background.

### 5. Pick workflows and create rules

On the **Repos** tab, scan and select the workflows you want to manage. You can tap "Run now" first to verify the connection.

On the **Rules** tab, create a rule, choose workflows, time slots, and repeat pattern, and add drift or statutory-holiday logic if needed. One rule can contain several time slots.

### 6. Check results

The **History** tab records planned/actual time, HTTP status, and real duration. With "Execution result notification" enabled, you can also track the final GitHub Actions run state and receive a notification.

## How it works

```mermaid
flowchart LR
    A[AlarmManager / manual trigger] --> B[WorkManager]
    B --> C[DispatchEngine]
    C --> D[GitHub workflow_dispatch API]
    D --> E[RunTrackerWorker]
    E --> F[History & notifications]
    G[(DataStore single transaction)] <--> C
    G <--> F
```

- **DataStore is the source of truth**: rules, trigger logs, scan results, and settings are persisted locally; logs and rule transitions are committed atomically in one transaction.
- **AlarmManager only wakes the app**: lost alarms are repaired on app start, boot, timezone changes, and when holiday data arrives.
- **Network waiting is owned by DispatchEngine**: no WorkManager `NetworkType.CONNECTED` constraint, so the app wakes on time and waits up to 3 minutes offline.
- **State transitions are centralized**: scheduling, retries, catch-up, and manual triggers cannot overwrite each other. Package dependencies form a one-way graph `ui → di → session → scheduler/repository → domain/network/data → util` with no cycles.
- **Credential security**: the OAuth token is encrypted with Android Keystore AES-256-GCM before being stored in SharedPreferences — never logged, never uploaded.

## Card gestures

- Tap the top-bar selection icon to enter multi-select; Select All / Delete / Cancel appear in the top bar. There is no swipe-to-delete.
- Long-press the drag handle to reorder cards (Repos and Rules tabs). The order is persisted and applied on the very first frame after restart.
- Tap a repository card to expand/collapse its workflows; tap a rule card to edit it.

## Scope and limits

- Requires an Android 13+ device with exact alarms and background execution allowed.
- Data stays on the device; there is no cloud sync. Uninstalling clears local rules and sign-in state.
- Tasks still run on GitHub Actions; TickHub only triggers, catches up, and tracks them.
- For second-level precision or high-availability scheduling, use GitHub's native `on.schedule` or your own scheduler.

## Troubleshooting

Turn on "Debug log" in Settings, reproduce the issue, then inspect or export the log from the log screen.

The log records alarm registration and firing, network waiting, and the HTTP status of each attempt. It contains no token, device code, full repository name, or credentials, but it may include your GitHub username and workflow IDs — check before sharing. Debug logging is off by default and writes nothing until enabled, capped at 800 rolling lines.

## Privacy and security

- The token is encrypted with Android Keystore AES-256-GCM (fresh random IV per save) — never in logs, never uploaded.
- The app only makes HTTPS calls to GitHub when a rule fires, a scan runs, or you trigger manually.
- The OAuth client ID is GitHub's public value, not a secret.
- Debug logging is off by default and can be exported and reviewed manually.

## Project layout

```text
app/src/main/java/com/luxxcas/tickhub/
├── data/        models, TokenStore and keystore cipher format
├── di/          dependency graph and process services (composition root)
├── domain/      pure rule engine and holiday rules (no Android dependency)
├── network/     GitHub OAuth and REST API
├── repository/  DataStore, scan/rule/log/settings stores and pure transforms
├── scheduler/   alarms, WorkManager, dispatch engine, run tracking
├── session/     process-scoped session and preference state
├── ui/          Miuix Compose screens and ViewModels
└── util/        haptics, logging, notifications, localization, avatar cache
```

`domain` and key pure functions are directly unit-testable on the JVM. Every tag push runs unit tests, verifies critical R8 keep rules, checks the APK signature, and creates a GitHub Release.

## Contributing

JDK 21 and Android SDK are required.

```bash
./gradlew :app:test
./gradlew :app:assembleRelease -PtickhubDevBuild=true \
  -PversionName=1.2.0-dev-local -PversionCode=1
```

`-PtickhubDevBuild=true` uses the debug signing key and never touches the production key; it is for local debugging only. Official releases are produced by pushing a `v*` tag, which triggers GitHub Actions.

Full release notes are in [`CHANGELOG.md`](CHANGELOG.md), and third-party licenses are in [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

## Acknowledgments

- **[Miuix](https://github.com/compose-miuix-ui/miuix)**: the entire UI is built on its HyperOS-style components.
- **[Reorderable](https://github.com/Calvin-LL/Reorderable)**: long-press drag-to-reorder for cards.
- **[OkHttp](https://github.com/square/okhttp)**: all HTTPS communication with the GitHub API.
- **[kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization)** and **[kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines)**: data parsing and concurrency.
- **[Jetpack Compose](https://developer.android.com/jetpack/compose)**, **WorkManager**, **DataStore**: UI, background execution, and local storage.
- **[Lucide Icons](https://github.com/lucide-icons/lucide)**: several icons are derived from it (ISC license).

The full list and license details are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
