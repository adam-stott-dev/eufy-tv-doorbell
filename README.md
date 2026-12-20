# Eufy TV Doorbell

Pop up your Eufy doorbell's live video on Android TV when someone rings or motion is detected.

A lightweight background app for Android TV. When your Eufy doorbell rings, or a Eufy camera sees motion, the live view appears on top of whatever is on screen (including the screensaver), then hides itself after a while. No extra hardware: everything runs on the TV box.

> **Status: early.** Tested on an NVIDIA SHIELD TV with a Eufy Video Doorbell E340 and HomeBase S380. See the [plan](docs/PLAN.md).
>
> Needs a 64-bit ARM TV box (arm64-v8a), such as the SHIELD TV. Many cheaper boxes and the Chromecast with Google TV run 32-bit Android and can't install it. Check first with `adb shell getprop ro.product.cpu.abi`: it must say `arm64-v8a`.

## Features

- Pop-up on ring, motion or person detection, for the camera you choose.
- Picture-in-picture (size and corner of your choice) or full screen, set separately for when the TV is on and when the pop-up wakes it (full screen by default).
- Shows over apps, the home screen and the screensaver; can wake the TV, and put it back to sleep afterwards if the pop-up woke it.
- Configurable duration, audio, quiet hours and cooldown.
- Video stays on your home network (local P2P to the HomeBase).
- One APK, published automatically on GitHub Releases. Sign in with your Eufy account in the app.

## Install

1. Download the latest `eufy-tv-doorbell-*.apk` from [Releases](https://github.com/adam-stott-dev/eufy-tv-doorbell/releases).
2. Install it on the TV: `adb install -r eufy-tv-doorbell-*.apk` (or with an app like Downloader).
3. Open **Eufy TV Doorbell** from the apps row. A setup guide walks you through signing in to Eufy and allowing what the app needs, with a button for each step.
4. Some TVs, including the SHIELD, have no settings screen for **Show over other apps**, so no button can turn it on. The guide says when, and shows the command to run once from a computer:
   ```
   adb shell appops set io.github.adamstottdev.eufytv SYSTEM_ALERT_WINDOW allow
   ```
   Don't skip this: without it, Android usually stops the pop-up appearing over other apps. The other optional commands are in the [install guide](https://adam-stott-dev.github.io/eufy-tv-doorbell/docs/install.html#commands-from-a-computer).

If anything stops the pop-ups working later (Eufy signs you out, a verification code is needed, the connection drops for more than a few minutes), a red message appears on screen and repeats until it's fixed. You can change how often in **Advanced**.

## Testing from a computer

Show the test pop-up (your chosen camera, live) without touching the TV, optionally after a delay so you can start the screensaver or a video first:

```
adb shell am broadcast -a io.github.adamstottdev.eufytv.TEST_POPUP -n io.github.adamstottdev.eufytv/.service.TestTriggerReceiver --el delay_ms 0
```

For another camera, add `--es live <camera serial>`:

```
adb shell am broadcast -a io.github.adamstottdev.eufytv.TEST_POPUP -n io.github.adamstottdev.eufytv/.service.TestTriggerReceiver --es live <camera serial>
```

While the live video connects, the pop-up first shows a small card saying what happened ("Ringing" with a bell, "Motion", "Person"). To see a particular card in a test, add `--es look ring` (or `motion`, `person`):

```
adb shell am broadcast -a io.github.adamstottdev.eufytv.TEST_POPUP -n io.github.adamstottdev.eufytv/.service.TestTriggerReceiver --es look ring
```

## How it works

Eufy has no official API. The app embeds the open-source [eufy-security-client](https://github.com/bropat/eufy-security-client) library, running on a Node.js runtime built into the APK ([aosp-node-runtime](https://github.com/fellow99/aosp-node-runtime)), to sign in, receive ring and motion events, and open the livestream from your HomeBase. The video and sound are decoded natively on the TV. The connection code is in [`bridge/`](bridge/).

Your Eufy password stays on the TV, encrypted with a key held by the Android Keystore, and is only sent to Eufy.

Use a **secondary Eufy account** with your cameras shared to it. Signing in with your main account elsewhere can log your phone app out.

## Licence

MIT, see [LICENSE](LICENSE). The app bundles other open-source software, listed in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

## Not affiliated

This project is not affiliated with or endorsed by Eufy or Anker. Eufy is a trademark of Anker Innovations.
