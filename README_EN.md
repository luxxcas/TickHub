# TickHub

[![CI](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml/badge.svg)](https://github.com/luxxcas/TickHub/actions/workflows/build-release.yml)
[![Release](https://img.shields.io/github/v/release/luxxcas/TickHub)](https://github.com/luxxcas/TickHub/releases/latest)
[![License](https://img.shields.io/github/license/luxxcas/TickHub)](LICENSE)
[![Platform](https://img.shields.io/badge/Android%2013%2B-3DDC84?logo=android&logoColor=white)](#quick-start)

[简体中文](README.md) · English

**A GitHub Actions scheduler that lives on your phone.**

[Download latest APK](https://github.com/luxxcas/TickHub/releases/latest) · Android 13+ · No root · UI in Simplified Chinese / English

> The release marked **Latest** is the stable build recommended for daily use. Entries marked **Pre-release** are stable-enough beta builds for early adopters who want to try upcoming changes.

GitHub's `on.schedule` is often delayed or skipped during peak hours — daily check-ins, scheduled scrapes, and reports just silently stop running.
**TickHub moves the "when" to your phone**: when a rule is due, your phone calls `workflow_dispatch`. You don't rewrite your workflows, and you don't depend on GitHub's cloud queue.

> **For whom**: anyone who needs to run GitHub Actions on a schedule (check-ins, scrapes, backups, reports).
> **Not for**: second-level precision or 24/7 server-grade high availability — use a server or GitHub's native scheduler for those.

## Screenshots

<p align="center">
  <a href="assets/repos.webp"><img src="assets/repos.webp" width="16%" alt="Repositories"/></a>&nbsp;&nbsp;<!--
--><a href="assets/rules.webp"><img src="assets/rules.webp" width="16%" alt="Rules"/></a>&nbsp;&nbsp;<!--
--><a href="assets/history.webp"><img src="assets/history.webp" width="16%" alt="History"/></a>&nbsp;&nbsp;<!--
--><a href="assets/settings.webp"><img src="assets/settings.webp" width="16%" alt="Settings"/></a>&nbsp;&nbsp;<!--
--><a href="assets/rule-edit.webp"><img src="assets/rule-edit.webp" width="16%" alt="New rule"/></a>
</p>

## Why TickHub

| | GitHub `on.schedule` | TickHub |
| --- | --- | --- |
| Who decides when | GitHub's cloud queue | Exact alarms on your phone |
| Peak-hour delays / missed runs | Common, never made up | Wakes on time, waits up to 3 min offline, catches up after reboot |
| Failure handling | Write your own retry logic | Request and workflow failures handled separately; retries only failed workflows |
| Checking results | Browse Actions pages | Planned/actual time, real duration, and completion notifications on your phone |

Also: multiple time slots per rule, randomized drift, Chinese statutory holidays, light/dark themes, bilingual UI, encrypted on-device credentials, no always-on service, no ads.

## Quick start

### Step 1: Turn off GitHub's built-in schedule (important)

**Don't skip this.** If `on.schedule` is still active in your repository, GitHub and TickHub will both trigger at the same time — every run happens twice.

Open the repository you want to manage → each `.yml` under `.github/workflows/` that has `schedule` → click the edit (pencil) button → comment out `schedule` and **keep `workflow_dispatch`**:

```yaml
on:
  # schedule:
  #   - cron: '0 0 * * *'   # disable GitHub's schedule, let TickHub handle it
  workflow_dispatch:        # keep this — TickHub triggers through it
```

Two easy traps:

- **Check conditionals inside the workflow**: if it has `if: github.event_name == 'schedule'`, that condition will be false for manual dispatches and the job will be skipped. Update it too.
- **Check every workflow file**: a repository can have several `.yml` files with their own `schedule`.

> If you sync / fork from an upstream repo, merges can bring `schedule` back — re-check after every merge.
>
> <details>
> <summary>Let a coding agent do it for you</summary>
>
> ```text
> Check all workflow files in this GitHub repository, disable on.schedule (including cron), and keep only workflow_dispatch; also check for conditionals such as if: github.event_name == 'schedule' and adjust them. Add a separate workflow whose only job is to check upstream for updates. When it finds one, merge it into the current branch, then disable any schedule the merge brought back. Use this standalone workflow as the single entry point to trigger the workflows that were previously scheduled, following their original timings via workflow_dispatch or workflow_call. Show me the diff before committing.
> ```
>
> </details>

### Step 2: Install and sign in

1. Download the latest APK from the [latest stable release](https://github.com/luxxcas/TickHub/releases/latest) and install it (Android 13+).
2. Open the app, tap "Sign in with GitHub", and enter the device code in your browser. Seeing "GitHub CLI" as the app name is expected.

   <details>
   <summary>Upgrading from an older version?</summary>

   - 1.0.11 changed the signing key: uninstall 1.0.10 or older before installing.
   - Upgrading from `1.2.0-beta32` or earlier to the stable release requires **signing in with GitHub once more**; your rules, history, and selections are preserved.

   </details>

### Step 3: Grant background permissions

In Settings, enable these three, or alarms may not fire after the app is swiped from the background:

- **Ignore battery optimizations / unrestricted battery usage**
- **Auto-start** (on Chinese ROMs)
- **Allow setting exact alarms**

### Step 4: Pick workflows and create rules

1. On **Repos**, tap "Scan repositories and workflows" and select the workflows to manage. Tap "Run now" first to verify the connection.
2. On **Rules**, tap `＋` to create a rule: pick workflows, time slots, and repeat pattern, plus optional drift or statutory-holiday logic.
3. On **History**, review planned/actual time, real duration, and status of every trigger. Enable "Execution result notification" to get completion alerts.

After one cycle, compare with your GitHub Actions run list: each rule should produce **one** run, confirming there is no duplicate trigger from `on.schedule`.

## More

- **Cards**: tap the top-bar selection icon to multi-select (no swipe-to-delete); long-press the drag handle to reorder — your order survives restarts; tap a repo card to expand, or a rule card to edit.
- **Troubleshooting**: enable "Debug log" in Settings, reproduce, then inspect or export from the log screen. The log contains no token, device code, full repository name, or credentials — still check before sharing. Off by default, capped at 800 rolling lines.
- **Privacy**: everything stays on your device; no cloud sync. Uninstalling clears local rules and sign-in state. The app only contacts GitHub when a rule fires, a scan runs, or you trigger manually.
- **Contributing**: JDK 21 + Android SDK, run `./gradlew :app:test`. See [CHANGELOG.md](CHANGELOG.md) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Acknowledgments

- **[Miuix](https://github.com/compose-miuix-ui/miuix)**: the entire UI is built on its HyperOS-style components.
- **[Reorderable](https://github.com/Calvin-LL/Reorderable)**: long-press drag-to-reorder for cards.

See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for all other dependency licenses.

## License

[GNU General Public License v3.0](LICENSE)
