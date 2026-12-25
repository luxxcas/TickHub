# TickHub

[![CI](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml/badge.svg)](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml)
[![Release](https://img.shields.io/github/v/release/luxxcas/TickHub)](https://github.com/luxxcas/TickHub/releases)
[![License](https://img.shields.io/github/license/luxxcas/TickHub)](LICENSE)
[![Platform](https://img.shields.io/badge/Android%2013%2B-3DDC84?logo=android&logoColor=white)](#quick-start)

[简体中文](README.md) · English

**Turn your phone into a local scheduler for GitHub Actions.**

[Download latest APK](https://github.com/luxxcas/TickHub/releases/latest) · Android 13+ · No root

> The app UI is available in **Simplified Chinese / English**, with light and dark themes switchable anytime in Settings.

GitHub's `on.schedule` can be delayed or skipped during busy periods. TickHub moves the "when" to your phone: when a rule is due, it calls `workflow_dispatch`. Your workflows stay in GitHub unchanged.

## Screenshots

<p align="center">
  <a href="assets/repos.webp"><img src="assets/repos.webp" width="17%" alt="Repositories"/></a><!--
--><a href="assets/rules.webp"><img src="assets/rules.webp" width="17%" alt="Rules"/></a><!--
--><a href="assets/history.webp"><img src="assets/history.webp" width="17%" alt="History"/></a><!--
--><a href="assets/settings.webp"><img src="assets/settings.webp" width="17%" alt="Settings"/></a><!--
--><a href="assets/rule-edit.webp"><img src="assets/rule-edit.webp" width="17%" alt="New rule"/></a>
</p>

## Features

- **On time**: daily, weekly, every N days, or one-time rules, with multiple time slots, randomized drift, and Chinese statutory holidays.
- **Offline-safe**: if there's no network when a rule fires, TickHub waits up to 3 minutes; missed slots are made up after reboot or reopening the app.
- **Retry only what failed**: request failures and workflow failures are handled separately, and a lost response is checked before retrying so you never get duplicate check-ins.
- **See every result**: planned/actual time, real duration, and completion notifications at a glance.
- **Light on your battery**: no always-on service, no ads or analytics, with a soft-glass UI.
- **Credentials stay on your device**: the sign-in token is encrypted in Android Keystore — never uploaded, never logged.

## Quick start

1. **Install**: download the latest APK from [Releases](https://github.com/luxxcas/TickHub/releases).

   <details>
   <summary>Upgrading from an older version?</summary>

   - 1.0.11 changed the signing key: uninstall 1.0.10 or older before installing.
   - Upgrading from `1.2.0-beta32` or earlier to the stable release requires **signing in with GitHub once more**; your rules, history, and selections are preserved.

   </details>

2. **Disable `on.schedule` in your repository** (otherwise GitHub and TickHub both trigger):

   ```yaml
   on:
     # schedule:
     #   - cron: '0 0 * * *'
     workflow_dispatch:
   ```

   <details>
   <summary>Let a coding agent do it</summary>

   ```text
   Check all workflow files in this GitHub repository, disable on.schedule (including cron), and keep only workflow_dispatch. Add a separate workflow whose only job is to check upstream for updates. When it finds one, merge it into the current branch, then disable any schedule the merge brought back. Use this standalone workflow as the single entry point to trigger the workflows that were previously scheduled, following their original timings via workflow_dispatch or workflow_call. Show me the diff before committing.
   ```

   </details>

3. **Sign in with GitHub**: tap "Sign in with GitHub" and enter the device code. Seeing "GitHub CLI" as the app name is expected.
4. **Grant permissions**: in Settings, enable "Ignore battery optimizations", "Auto-start" (Chinese ROMs), and "Allow setting exact alarms".
5. **Pick workflows and create rules**: scan and select on **Repos**, create a rule on **Rules**, and review results on **History**.

## More

- **Cards**: tap the top-bar selection icon to multi-select (no swipe-to-delete); long-press the drag handle to reorder — your order survives restarts; tap a repo card to expand, or a rule card to edit.
- **Troubleshooting**: enable "Debug log" in Settings, reproduce, then inspect or export from the log screen. The log contains no token, device code, full repository name, or credentials — still check before sharing. Off by default, capped at 800 rolling lines.
- **Privacy**: everything stays on your device; no cloud sync. Uninstalling clears local rules and sign-in state. The app only contacts GitHub when a rule fires, a scan runs, or you trigger manually.
- **Scope**: requires Android 13+ with exact alarms and background execution allowed. For second-level precision or high-availability scheduling, use GitHub's native `on.schedule` or your own scheduler.
- **Contributing**: JDK 21 + Android SDK, run `./gradlew :app:test`. See [CHANGELOG.md](CHANGELOG.md) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Acknowledgments

- **[Miuix](https://github.com/compose-miuix-ui/miuix)**: the entire UI is built on its HyperOS-style components.
- **[Reorderable](https://github.com/Calvin-LL/Reorderable)**: long-press drag-to-reorder for cards.

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for all other dependency licenses.

## License

[GNU General Public License v3.0](LICENSE)
