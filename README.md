<div align="center">

<img src="docs/brand/logo.svg" width="112" alt="Eufy TV Doorbell logo">

# Eufy TV Doorbell

**Pop up your Eufy doorbell's live video on Android TV when someone rings or motion is detected.**

[Website](https://adam-stott-dev.github.io/eufy-tv-doorbell/) ·
[Download](https://github.com/adam-stott-dev/eufy-tv-doorbell/releases/latest) ·
[Install guide](https://adam-stott-dev.github.io/eufy-tv-doorbell/docs/install.html) ·
[Settings](https://adam-stott-dev.github.io/eufy-tv-doorbell/docs/settings.html) ·
[Troubleshooting](https://adam-stott-dev.github.io/eufy-tv-doorbell/docs/troubleshooting.html)

<img src="docs/screenshots/popup-live.png" width="860" alt="A film playing on the TV, with the doorbell's live video in the top right corner showing a courier holding a parcel.">

</div>

A lightweight background app for Android TV. When your Eufy doorbell rings, or a Eufy camera sees motion, the live view appears on top of whatever is on screen (including the screensaver), then hides itself after a while. No extra hardware: everything runs on the TV box.

> **Status: early.** Tested on an NVIDIA SHIELD TV with a Eufy Video Doorbell E340 and HomeBase S380. See the [plan](docs/PLAN.md).
>
> Works on 64-bit and 32-bit ARM TV boxes with Android 8.0 or later, from the same APK. 32-bit support is new and has not been tested on a 32-bit box yet: if you try one, please [say how it went](https://github.com/adam-stott-dev/eufy-tv-doorbell/issues).

## Features

- Pop-up on ring, motion or person detection, for the camera you choose.
- Picture-in-picture (size and corner of your choice) or full screen, set separately for when the TV is on and when the pop-up wakes it (full screen by default).
- Shows over apps, the home screen and the screensaver; can wake the TV, and put it back to sleep afterwards if the pop-up woke it.
- Configurable duration, audio, quiet hours and cooldown.
- Video stays on your home network (local P2P to the HomeBase).
- One APK, published automatically on GitHub Releases. Sign in with your Eufy account in the app.

## Screenshots

| | |
|---|---|
| ![A small Ringing card in the corner of the TV](docs/screenshots/popup-ringing.png)<br>**Someone rings:** a small card shows while the live video connects. | ![The doorbell's video filling the height of the TV](docs/screenshots/popup-full-screen.png)<br>**Full screen:** the default when the pop-up wakes the TV. |
| ![A setup guide step with an adb command and a QR code](docs/screenshots/setup.png)<br>**Setup guide:** one step at a time, with the command to run if the TV has no screen for it. | ![The sign-in screen with a QR code](docs/screenshots/sign-in.png)<br>**Sign in:** scan the code to type on your phone, or use the remote. |
| ![The main settings screen](docs/screenshots/settings.png)<br>**Settings:** the essentials on one screen. | ![Pop-up style, size, position, time and sound settings](docs/screenshots/settings-tv-on.png)<br>**Your size, your corner:** style, size, position, time and sound. |

<table>
<tr>
<td align="center"><img src="docs/screenshots/phone-sign-in-light.png" width="200" alt="The phone sign-in page in light mode"><br><b>Phone sign-in</b>, light</td>
<td align="center"><img src="docs/screenshots/phone-sign-in-dark.png" width="200" alt="The phone sign-in page in dark mode"><br><b>Phone sign-in</b>, dark</td>
<td align="center"><img src="docs/screenshots/website-phone.jpg" width="200" alt="The website on a phone in dark mode"><br><b>Website</b> on a phone</td>
</tr>
</table>

| | |
|---|---|
| ![The website in light mode](docs/screenshots/website-light.jpg)<br>**Website**, light | ![The website in dark mode](docs/screenshots/website-dark.jpg)<br>**Website**, dark |
| ![The settings page of the documentation](docs/screenshots/website-docs.jpg)<br>**Documentation** | |

The screenshots use sample data: the account and cameras are made up, and the film and camera picture are drawn artwork. The app's screens are rendered from its own code.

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
