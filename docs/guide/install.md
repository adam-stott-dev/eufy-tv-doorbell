---
title: Install
summary: Put the app on your TV and follow its setup guide.
order: 1
---

# Install

## What you need

- An Android TV or Google TV box running Android 8.0 or later. The same APK works on 64-bit ARM boxes, such as the NVIDIA SHIELD TV, and on 32-bit ARM ones, such as the Chromecast with Google TV and many cheaper boxes. 32-bit support is new and has not been tested on a 32-bit box yet, so please [report any problem](https://github.com/adam-stott-dev/eufy-tv-doorbell/issues). Boxes with an Intel or AMD processor aren't supported.
- A Eufy doorbell or camera that works in the Eufy Security app. It has been tested with a Video Doorbell E340 on a HomeBase S380.
- On some TVs, including the NVIDIA SHIELD, a computer with [adb](https://developer.android.com/tools/releases/platform-tools) for one or two one-off commands. The app's setup guide tells you if your TV needs them.

## 1. Install the APK

### On the TV (Downloader)

1. Install **Downloader** from the Play Store on the TV and allow it to install unknown apps when asked.
2. In Downloader, enter `adam-stott-dev.github.io/eufy-tv-doorbell/download`. It always fetches the latest version.
3. Install the APK when Downloader offers.

### From a computer (adb)

Set up adb first (see [Using adb](#using-adb) below). Download the latest `eufy-tv-doorbell-*.apk` from [the latest release](https://github.com/adam-stott-dev/eufy-tv-doorbell/releases/latest), then:

```
adb install -r eufy-tv-doorbell-*.apk
```

## 2. Open the app and follow the setup guide

Open **Eufy TV Doorbell** from the apps row. The first time, a setup guide walks you through everything, one screen at a time. Each step has a button that opens the right screen on the TV, and shows a green tick once it's done.

| Step | What it's for | Needed? |
|---|---|---|
| Eufy account | Signs in to see your doorbell. See [Sign in](sign-in.md). | Yes |
| Show over other apps | Lets the pop-up appear over Netflix, YouTube and so on. | Yes |
| Put the TV back to sleep | Puts the TV back to sleep after a ring woke it. | Optional |
| Stay fast after standby | Stops Android delaying doorbell events after the TV has been asleep. | Optional |
| Install updates | Lets the app install its own updates. | Optional |

**Some TVs have no settings screen for a step**, so no button in any app can turn it on. The NVIDIA SHIELD is one of them for **Show over other apps** and usually for **Stay fast after standby**. When that happens the guide says so, and shows the command to run once from a computer (see [Commands from a computer](#commands-from-a-computer)) and a QR code that opens this page on your phone. The guide notices by itself when the command has worked.

![The setup guide on a TV with no settings screen for Show over other apps, showing the adb command and a QR code.](../screenshots/setup.png)

The last screen shows what's on and off, lists any commands still to run, and has a **Show a test pop-up** button. You can run the guide again any time from **Check and test > Setup guide**.

The app starts by itself when the TV turns on, so you only need to open it again to change settings.

## Commands from a computer

Only needed for steps the setup guide couldn't do on the TV. Each is a one-off: it stays set through updates and restarts.

### Using adb

1. Install [adb](https://developer.android.com/tools/releases/platform-tools) on your computer.
2. On the TV, open **Settings > Device Preferences > About** and select **Build** seven times.
3. Go back to **Device Preferences > Developer options** and turn on **USB debugging** (on a SHIELD, also **Network debugging**).
4. Find the TV's IP address in **Settings > Network & Internet**, then on the computer run `adb connect <TV IP address>`.
5. The first time, the TV asks you to allow the computer. Tick **Always allow** and select **OK**.

### Show over other apps

```
adb shell appops set io.github.adamstottdev.eufytv SYSTEM_ALERT_WINDOW allow
```

Don't skip this. Without it, Android usually stops the pop-up from appearing over other apps, and the app reminds you on screen until it's done.

### Put the TV back to sleep

Try the TV first: **Settings > Device Preferences > Accessibility > Eufy TV Doorbell sleep**, turn it on. It only puts the TV to sleep and reads nothing on screen.

From a computer, only if `adb shell settings get secure enabled_accessibility_services` prints `null` or nothing (otherwise this switches your other accessibility services off):

```
adb shell settings put secure enabled_accessibility_services io.github.adamstottdev.eufytv/.service.SleepService
adb shell settings put secure accessibility_enabled 1
```

### Stay fast after standby

```
adb shell dumpsys deviceidle whitelist +io.github.adamstottdev.eufytv
```

### Install updates

```
adb shell appops set io.github.adamstottdev.eufytv REQUEST_INSTALL_PACKAGES allow
```

## Updating

The app checks for a new version once a day and offers it on screen (see [Settings](settings.md#updates)). Android asks you to confirm each update. Your sign-in and settings are kept.

The first time, Android needs your OK for the app to install updates. The setup guide asks for it, or select **Settings > Updates > Allow installing updates**. If your TV has no screen for that, use the [command](#install-updates) above.

You can also update by hand: new versions appear on this website and on [GitHub Releases](https://github.com/adam-stott-dev/eufy-tv-doorbell/releases). Install over the top with `adb install -r` or Downloader.

## Uninstalling

```
adb uninstall io.github.adamstottdev.eufytv
```

Or on the TV: **Settings > Apps > Eufy TV Doorbell > Uninstall**.
