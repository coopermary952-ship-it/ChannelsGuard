# ChannelsGuard · 视频号守门员

> ✅ **Use the latest release [v2.11.01](https://github.com/coopermary952-ship-it/ChannelsGuard/releases/tag/v2.11.01)**
> Earlier versions have known defects: the "sensitivity" setting did not take effect (the UI showed 1 swipe while the service still used 2), and v2.0–v2.6 required 4 swipes within one second to trigger — so "I scrolled through several videos and nothing was blocked" is a known symptom. Old builds remain downloadable, but please upgrade.

> **One line: tap a Channels (视频号) link and watch it — swipe for the next one and you get kicked out.**
>
> A tiny Android accessibility service for "I only meant to watch one, then lost two hours".

No root, no Xposed, no WeChat modification, no network, no runtime permissions.

🌐 [简体中文](./README.md) | English

---

## Contents

- [Why](#why)
- [Features](#features)
- [Quick start](#quick-start)
- [Usage](#usage)
- [How it works](#how-it-works)
- [Known limitations](#known-limitations)
- [FAQ](#faq)
- [Build it yourself](#build-it-yourself)
- [Privacy](#privacy)
- [Roadmap](#roadmap)
- [Contact & feedback](#contact--feedback)
- [License](#license)

---

## Why

WeChat has no "only allow this one video" switch. Even with the Channels entry hidden from the Discover page, links sent by friends or posted in groups are still the most convenient way in: you tap, you watch, you swipe up — and you're in the recommendation feed.

This tool targets exactly that one gesture: **it breaks the automatic chain of "watch this one → swipe to the next"**, without getting in the way of actually watching.

---

## Features

| Feature | Description |
| --- | --- |
| Strict mode | Swipe to change video inside Channels → exits immediately, back to the chat |
| Commitment period | **1 day / 7 days / 2 weeks / 1 month / 6 months** — once confirmed, the mode cannot be changed inside the app until it expires |
| Timed mode | Watch freely for 5 / 10 / 20 minutes; reminder at 1 minute left; auto-exit when time's up |
| Paused | Temporarily disable blocking without turning off the system accessibility service |
| Multiple links in a row | Tapping different Channels links in a chat works normally — **only swiping exits** |
| Adjustable sensitivity | Trigger the exit after 1 swipe (aggressive) / 2 (recommended) / 4 (relaxed) |
| Back-action fallback | Some ROMs swallow the back action; it is re-sent up to three times |
| Persistent notification | The service runs in the foreground with an ongoing notification (showing today's block count), which markedly lowers the chance of being killed |
| Background-protection check | Shows whether the app is on the battery-optimisation whitelist, with a one-tap jump to grant it |
| Startup-manager shortcut | One-tap jump to Huawei's "App launch manager" to enable auto-start, secondary launch and background activity |
| Last-stopped timestamp | Records when the service was last killed by the system, so you can see at a glance whether it was cleaned from the background |
| Blocking stats | Blocks today, total blocks, days guarded |
| Debug log | Last 30 events, **one-tap copy** — so you can paste the log when reporting a problem |
| Raw event log | Records every window class name and scroll event. **When a WeChat update breaks detection, this log makes the fix precise instead of guesswork** |

---

## Quick start

### 1. Download and install

Grab the latest APK (e.g. `ChannelsGuard-v2.3-debug.apk`) from [Releases](https://github.com/coopermary952-ship-it/ChannelsGuard/releases), transfer it to your phone and install it.

> Requires Android 8.0 (API 26) or higher. Allow "install from unknown sources" when prompted.

### 2. Enable the accessibility service (the only required step)

Open ChannelsGuard → tap **Go to accessibility settings** → find **ChannelsGuard** in the list → turn it on.

The path varies slightly by manufacturer, usually:

```
Settings → Accessibility → Installed services / Downloaded apps → ChannelsGuard → On
```

Come back to the app; the top should read **Status: running ✔**. (The button tries to open this app's accessibility details page directly instead of making you hunt through a list; ROMs that don't support it fall back to the list.)

### 3. Pick a mode

- Want results now → **Strict mode**, and choose a commitment period
- Prefer a daily quota over a hard cut → **Timed mode**, 10 minutes

Done. Just use WeChat as usual; it watches in the background.

### 4. Stop swiping it away from Recents (important)

**Removing the app from Recents is the number one cause of "it stopped working".** Huawei states this officially: after clearing background apps **or rebooting the device**, third-party apps get cleaned up, their services can't start, and the system therefore shows the accessibility switch as off — **this is system behaviour, not a bug in this app** ([Huawei's official guidance](https://consumer.huawei.com/cn/support/how-to/detail-troubleshooting/zh-cn00410039)).

The three steps Huawei itself recommends:

1. **Lock the app card**: in Recents, pull down the ChannelsGuard card and tap the **lock icon**. A locked app survives "Clear all".
2. **App launch manager → manual management → all three switches on**:
   - HarmonyOS 4.x: **Phone Manager → App launch manager**
   - HarmonyOS 5.x / Next: **Settings → Apps → App launch manager**
   - Find this app → turn **off "Auto management"** → in the dialog, enable **Auto-launch, Secondary launch and Background activity**
3. **Add to the battery-optimisation whitelist**: use the button in the app.

> ⚠️ **Uninstalling wipes all of the above.** Redo all three steps after installing a new version. Note that on Huawei devices a reboot also switches off third-party accessibility services, so you'll need to re-enable it after every restart.

> Extra: a third-party app **cannot enable the accessibility switch for you** — that's an Android restriction, so "auto-recover after being dropped" is impossible; the goal is to keep it from being dropped. Since v2.8 the app records when the service is stopped, and the main screen shows "Last stopped: MM-DD HH:MM" so you don't have to guess.

## Usage

### Which mode should I pick?

| Mode | For | Behaviour |
| --- | --- | --- |
| **Strict** | Already hooked; want it cut off now | Swipe to change video → exit immediately. Each video must be opened fresh from its link |
| **Timed** | Want less, but not zero | Countdown starts on entering Channels; swipe freely; reminder at 1 minute left; auto-exit at zero |
| **Paused** | Temporarily need to browse | No blocking at all — the service stays on so you can switch back instantly |

### About the commitment period

Strict mode requires choosing a period first: **1 day / 7 days / 2 weeks / 1 month / 6 months**. After confirming:

- **Timed mode** and **Paused** become greyed out and untappable
- The top of the screen shows **"Strict mode locked, X days X hours until you can change it"**
- It unlocks automatically when the countdown ends

This is not just a UI trick: even if you bypass the interface and edit the local config directly, the service re-evaluates on every event and still enforces strict mode while the commitment is active.

> ⚠️ Honest boundary: it locks **this app's own settings only**. You can still work around it by turning off the accessibility service, uninstalling the app, or clearing app data. The tool handles your reflex; the final line of defence is yours.

### Layout, top to bottom

1. **Service status** — whether it's enabled in the system
2. **Go to accessibility settings** — one-tap jump to system settings
3. **Stats** — blocks today / total blocks / days guarded
4. **Lock notice** — remaining commitment time (hidden when not locked)
5. **Guard mode** — the three modes
6. **Strict commitment period** — shown when Strict is selected and not yet locked
7. **Timed duration** — shown when Timed is selected
8. **Sensitivity** — shown in Strict mode; how many swipes count as "you're scrolling"
10. **Debug log** — last 30 events + a **Copy debug log** button

### Why "I scrolled through many videos and nothing was blocked" (fixed in v2.11)

**Two leak paths compounded; both are fixed in v2.11 (version number unchanged):**

1. **The guard state was cleared by mistake**
   The "clearly outside Channels" test used to include `conversation` — and
   `ConvBoxServiceConversationUI` (**the very chat page you open video links from**)
   contains that word. When WeChat throws that page's window event while you are
   swiping inside Channels, the guard state is cleared and **every subsequent scroll
   event is filtered out** — so nothing gets blocked. Now only the launcher and the
   WeChat home screen count as "outside".
2. **The swipe counter was reset over and over**
   Once the state was wrongly cleared, the next Channels window event reset
   `scrollAccumulator = 0` and restarted the entry grace period, wiping the swipes
   you had already accumulated. Now a **jitter detector** treats a repeat entry to
   the same class within 1.5 s as internal noise and keeps the counter.
3. The sticky window was extended from 8 s to **60 s**.

### Three steps when it fails to block

1. Open the **Debug log** at the bottom and look for lines like `滑动 ΔY=… 第n次` (`swipe ΔY=… #n`).
2. **Log exists but no exit** → events do arrive, just below threshold. Set sensitivity to **1 (aggressive)**.
3. **No log at all** → your WeChat build doesn't emit standard scroll events. Since v2.7 this app deliberately **does not read screen content**; send us the raw log and we'll find another way.

### Broken after a WeChat or system update?

This is the case most likely to waste your time. Check in this order:

1. **Look at the service status first.** If it says not running, re-enable it — system updates often reset the accessibility switch.
2. **Check whether the debug log contains an "entered Channels" line.**
   - **No** → WeChat renamed its internal classes and the detection rules need updating. Copy the **Raw event log** and send it over: it contains the real class names, so the rules can be fixed on evidence instead of guesswork.
   - **Yes** → detection is fine; check for "swipe" lines and follow the three steps above.

> Since v2.5 the app ships with a **raw event log** (every window class name and scroll event). Its purpose is simple: the next time a WeChat update breaks detection, one log is enough to locate the problem without trial and error.

> The 12-hour and 3-day options were removed on request — **the shortest commitment is now 1 day**.

---

## How it works

Everything runs through the standard `AccessibilityService`. Nothing is injected or hooked.

```
                  ┌──────────────────────────────────────┐
  you swipe in    │  WeChat window event                 │
  WeChat Channels │  (typeWindowStateChanged)            │
               →  │  class name contains "finder"        │
                  │  → judged to be the Channels screen  │
                  └──────────────┬───────────────────────┘
                                 │
                  ┌──────────────▼───────────────────────┐
                  │  scroll event (typeViewScrolled)     │
                  │  within 2s of entering → ignored     │
                  │  cumulative count ≥ sensitivity      │
                  │  → judged "you're scrolling"         │
                  │  default 2, configurable 1/2/4       │
                  └──────────────┬───────────────────────┘
                                 │
                  ┌──────────────▼───────────────────────┐
                  │  performGlobalAction(                │
                  │      GLOBAL_ACTION_BACK)             │
                  │  re-check at 0.7s / 1.5s, re-send if │
                  │  still inside Channels               │
                  │  + toast + block counter +1          │
                  └──────────────────────────────────────┘
```

Key parameters (all at the top of `GuardService.java`, tweak as you like):

| Parameter | Default | Meaning |
| --- | --- | --- |
| `ENTER_GRACE_MS` | 900 | The single scroll WeChat emits when restoring your last position on entry is not counted |
| `GRACE_BURST_LIMIT` | 3 | Three swipes inside the grace window still mean deliberate scrolling, so they get blocked |
| `KEY_SENSITIVITY` | 2 | Cumulative swipes needed to trigger exit (configurable in-app) |
| `BLOCK_DEBOUNCE_MS` | 1200 | Minimum gap between two blocks, to avoid exiting repeatedly |
| `STICKY_WINDOW_MS` | 8000 | Sticky window after a Channels hit, so half-screen/sub-layer windows don't break the guard |
| `BACK_RETRY_DELAY_MS` | 600 | Wait before re-sending the back action; **skipped entirely** if leaving Channels was confirmed meanwhile |

**Why cumulative counting instead of "4 scrolls within 1 second"?**
v2.1 tightened the rule to "≥4 scrolls inside a 1-second window" to fix a false positive. On real devices that never holds: one swipe emits only 1–2 events, and several seconds of watching between swipes reset the counter every time — so scrolling through five or six videos triggered nothing.

v2.3 instead **counts cumulatively after entering and exits once the threshold is hit** (default 2, adjustable). The 2-second entry grace is kept, so WeChat's single restore-scroll when you open a second link still doesn't trigger a false exit.

---

## Known limitations

All real and unsolved — stated up front:

1. **Fast scrolling in the comments area triggers a false exit**
   Strict mode does not yet distinguish the main feed from the comment panel. Fixing it requires capturing `event.getSource()` class names screen by screen on a real device.

2. **The timed-mode countdown can be killed by the system**
   It runs on a `Handler` inside the service; if the process is killed by battery optimisation it restarts the countdown. A proper fix needs a foreground service plus `AlarmManager`.

3. **It may break after a major WeChat update**
   "Class name contains `finder` or `channels`" is WeChat's internal implementation with no public guarantee. Since v2.5 the app **records every real window class name**, so when detection breaks you can send the raw log and the rules can be updated precisely. An 8-second "sticky window" was also added, so the half-screen/sub-layer windows WeChat throws while you swipe no longer knock the guard out of its state.

4. **It cannot stop deliberate circumvention**
   Turning off the accessibility service, uninstalling, or clearing app data all defeat it. That's an Android boundary, not a bug in this app.

5. **Only affects package `com.tencent.mm` (WeChat)**
   Other short-video apps are not whitelisted, and are not planned.

6. **Blocking fails if WeChat emits no scroll events at all**
   To tighten privacy, v2.7 removed the "read screen content" fallback (see Privacy). If your WeChat build never sends `typeViewScrolled`, interception won't work — send the raw log and we'll adapt.

---

## FAQ

**Q: Will it affect other WeChat features?**
A: The service subscribes to only two event types (window state changes and view scrolls) from one package, and intervenes only on screens judged to be Channels. Likes, typing comments and pausing playback emit no scroll events, so they never trigger a block — though fast scrolling in comments can be misjudged (see limitation 1).

**Q: Could it get my account banned?**
A: **It cannot read screen content even in principle** — `canRetrieveWindowContent` is not requested, so Android never grants that capability. It also modifies no WeChat data and injects no code: it reads public window-class and scroll events, and calls the standard system "back" action. Accessibility tools carry platform-policy uncertainty; judge the risk yourself and use it only on your own device.

**Q: Why does blocking stop working after I swipe the app away from Recents?**
A: OEM ROMs put the app into a **force-stopped** state when you swipe its card away, and Android disables every service of a force-stopped app — **including the system-granted accessibility service**. So you have to turn it back on in Settings. That's manufacturer behaviour; an app cannot change it. Mitigations are in [step 4](#4-stop-swiping-it-away-from-recents-important): pin the Recents card, add the battery whitelist, allow background activity. Also, apps cannot enable the accessibility switch on your behalf, so "auto-recover" is not possible.

**Q: Can I hide the notification in the status bar?**
A: You can, but you shouldn't. That notification is the proof of a foreground service; it raises the process priority and measurably reduces the chance of being killed. Hiding the notification does not mean the process survives — many ROMs kill background processes without one first.

**Q: I scrolled through five or six videos and nothing happened.**
A: Run the [three steps](#three-steps-when-it-fails-to-block) above, starting from the debug log. Setting sensitivity to "1 (aggressive)" fixes it in most cases.

**Q: Can it cap my total daily watch time?**
A: Not yet. It can cap a single session and forbid swiping entirely. A daily quota is on the roadmap.

**Q: Why isn't my usage data uploaded anywhere?**
A: Because there is no networking at all — see Privacy below.

**Q: New phone or reinstall — do stats survive?**
A: They live in local `SharedPreferences`, and `allowBackup` is off in the manifest, so uninstalling clears them.

---

## Build it yourself

Requirements: **Android 8.0+ device**, **JDK 17+**, **Android SDK**.

```bash
git clone https://github.com/coopermary952-ship-it/ChannelsGuard.git
cd ChannelsGuard

# point local.properties at your SDK
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

# ship the release variant (debuggable=false, properly signed)
./gradlew assembleRelease
```

Output lands in `app/build/outputs/apk/release/`, and a versioned copy is written to `dist/ChannelsGuard-v<version>-release.apk`.

> ⚠️ **Why release is mandatory**: AGP force-injects `android:debuggable=true` into debug builds — writing `false` in the manifest or using `tools:replace` does **not** work (verified experimentally). A debuggable APK lets anyone attach a debugger over adb and read your process memory, so **never distribute the debug variant**.
>
> The signing key lives at `~/.android/channelsguard-release.jks`, with the credentials in `app/build.gradle` under `signingConfigs.release`. **Losing this key means you can no longer publish upgradeable builds** — back it up.

Project layout:

```
ChannelsGuard/
├── app/src/main/
│   ├── java/com/xingyuan/channelsguard/
│   │   ├── GuardService.java   # screen detection, swipe recognition, blocking, stats
│   │   └── MainActivity.java   # status, mode, commitment, sensitivity, log
│   └── res/xml/accessibility_service_config.xml  # subscription config
└── dist/                       # build output (gitignored)
```

---

## Privacy

- **It structurally cannot read screen content**
  The accessibility config **does not request `canRetrieveWindowContent`**. This isn't "we choose not to read" — Android simply doesn't grant the app that capability, so even a reverse-engineered, tampered build cannot read your chats, contacts or Moments.
- **Only two event types, WeChat only**: `typeWindowStateChanged` (window class name) and `typeViewScrolled`. No click events, no content-change events, no other apps (the whitelist is pinned to `com.tencent.mm`).
- **No network**: no network permission in the manifest, no network calls in the code — uploading is physically impossible.
- **No device identifiers**: no IMEI, Android ID, location, contacts, camera, microphone or clipboard-read APIs anywhere.
- **Nothing leaks on a locked screen**: no Toasts while the screen is locked, and the notification uses privacy mode — the lock screen shows only "ChannelsGuard · running"; mode and block counts appear after you unlock.
- **Local data only**: mode, commitment, stats and logs live in the app's private `SharedPreferences`, with `allowBackup="false"` (blocks adb backup), cleared on uninstall.
- **The APK can't be debugged**: released builds are properly signed (v2 signature scheme) with `debuggable=false`, so nobody who gets the APK can attach a debugger and read your process memory.
- **No third-party SDKs**: depends on the Android SDK alone. No analytics, no push, no ads.

> **History**: v2.3–v2.6 shipped an experimental "content-change detection" switch that walked the visible text of the WeChat UI to build a fingerprint. It only ran when you opted in and the fingerprint never left memory, but it still **gave the app the ability to read text across all of WeChat**. v2.7 removes that capability at the permission level.

## Roadmap

- [ ] Tell the main feed apart from the comment area (needs per-screen class-name capture on a real device)
- [ ] Daily total time quota
- [ ] Move the timed countdown to a foreground service + `AlarmManager` so it survives process death
- [ ] A 3-second "calm down" confirmation instead of an immediate exit
- [ ] Weekly view: block-count trend
- [ ] Screenshots in the README

---

## Contact & feedback

Comments, ideas and suggestions are welcome — reach out:

- **X**: [@star_source1w](https://x.com/star_source1w)
- **WeChat**: `star_source1w`

Issues and PRs on [the repository](https://github.com/coopermary952-ship-it/ChannelsGuard/issues) are equally welcome.

> When reporting a problem, please paste the **debug log** from the app (tap **Copy debug log** at the bottom of the main screen). It makes diagnosis far faster — especially for "it didn't block" or "it blocked when it shouldn't have" cases.

## Version numbering

| Series | Meaning |
| --- | --- |
| `2.0` ~ `2.11` | Main line, one per feature iteration |
| **`2.11.01` ~ `2.11.99`** | **Revisions on the 2.11 line** (bug fixes, packaging adjustments). Only the third segment increments: `2.11.01` < `2.11.02` < … < `2.11.99` |

Revisions and the main line share the same signing key, so they can overwrite each other.

> Historical releases (v2.0 ~ v2.10) were **rebuilt with the final fixed code and re-uploaded on 2026-11-08**, so downloading any of them now gets a working build. v2.0 ~ v2.6 were originally debug-signed; since the hotfix is release-signed, uninstall the old build before installing.

## License

[MIT License](LICENSE) — use and modify freely; the author accepts no responsibility for consequences of use.

WeChat and Channels are products of Tencent. This project is not affiliated with them in any way.
