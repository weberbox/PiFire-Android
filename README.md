<p align="center">
  <img src="app/src/main/res/mipmap-hdpi/ic_launcher.png" width="96" alt="" />
</p>

<h1 align="center">PiFire Android</h1>

<p align="center">A native Android app for <a href="https://github.com/nebhead/PiFire">PiFire</a>, the Raspberry Pi smoker
and grill controller:<br/>watch your cook, control the grill, manage recipes and pellets, and get alerts on your phone.</p>

> [!NOTE]
> **This is a hobby project.** I'm not a developer by trade, so you may find bugs or a crash now
> and then. If you see something in the code that could be done better, let me know; I'm always
> willing to learn more.

## What it does

Add your PiFire server by its address and the app connects to it live, on your home network or
from anywhere through a reverse proxy.

- **Dashboard:** grill and probe temperatures with targets, ETA and notify points, mode controls
  (startup, smoke, hold, shutdown, prime), Smart Start, hold temperature, timer, hopper level, lid
  open detection, and banners for PiFire's errors and warnings
- **Recipes:** browse your PiFire recipes with their steps, ingredients and photos
- **Pellet Manager:** the loaded pellets and hopper level, brands, woods, profiles and the pellet
  log
- **Event log and info:** PiFire's event history, and the server's platform, network, OS, health
  and Wi-Fi details
- **Settings:** PiFire's settings from the phone: probes, PWM fan, Smart Start, safety, work and
  PID, pellets, notifications (MQTT, InfluxDB, Apprise, Pushover, Pushbullet, IFTTT, WLED), and
  admin tools
- **Push alerts:** grill and probe targets, timers and low pellets on your phone, turned on per grill
- **Several smokers:** save as many PiFire servers as you like and switch between them, with
  optional basic auth, extra headers (for example a Cloudflare Access service token) and biometric
  lock
- **Clear errors:** when a connection fails, the app says why (unknown host, timeout, untrusted
  certificate, a proxy or login page answering instead of PiFire) so you know what to fix
- **Light and dark themes,** Dynamic Color on Android 12 and later, and portrait or landscape layouts

<table>
  <tr>
    <td><img src="docs/screenshots/dashboard.png" alt="Dashboard" /></td>
    <td><img src="docs/screenshots/recipes.png" alt="Recipes" /></td>
    <td><img src="docs/screenshots/pelletmanager.png" alt="Pellet Manager" /></td>
    <td><img src="docs/screenshots/drawer.png" alt="Drawer" /></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/eventlog.png" alt="Event log" /></td>
    <td><img src="docs/screenshots/settings.png" alt="Settings" /></td>
    <td><img src="docs/screenshots/admin.png" alt="Admin settings" /></td>
    <td></td>
  </tr>
</table>

## Requirements

- **The app:** Android 7.0 or later.
- **A PiFire server:** PiFire 1.10.0 build 29 or newer, reachable from the phone (LAN, VPN or a
  reverse proxy). Some features need a newer PiFire; the app turns them on when your server
  supports them.

## Installing

- **Google Play:** [PiFire on Google Play](https://play.google.com/store/apps/details?id=com.weberbox.pifire),
  updated in the app through Play.
- **GitHub:** `pifire-github-release-<version>.apk` on the [Releases page](../../releases). Sideload
  it; the app tells you when a newer release is out.

On first launch, setup asks for your server's address (and login, if it has one), then offers to
turn on push notifications for that grill.

## Warnings

The creator of this project takes no responsibility for any damage that you may do to your
personal property, including modifications to your smoker grill, if you choose to use this
project. The creator also takes no responsibility for any resulting harm or damages that may come
from issues with the hardware or software design. ***This project is provided for educational
purposes, and should be attempted only by individuals who wish to assume all risks involved.***

## Building

You need **Android Studio** (or the Android SDK). A clean clone builds as is: it uses a placeholder
`google-services.json`, and Sentry, OneSignal and push are off until you add their keys to
`local.properties` (see `local.defaults.properties` for the names).

```sh
git clone https://github.com/weberbox/PiFire-Android.git
cd PiFire-Android
./gradlew :app:installPlaystoreDebug   # build and install on a connected phone
```

There are two flavors: `playstore` (updates through Google Play) and `github` (updates from the
GitHub release). Debug builds install next to the release app with a `.debug` suffix.

| What | Command |
|---|---|
| Compile both flavors | `./gradlew :app:compileGithubDebugKotlin :app:compilePlaystoreDebugKotlin` |
| Unit tests | `./gradlew :app:testPlaystoreDebugUnitTest` |
| Lint | `./gradlew :app:lintPlaystoreDebug` |
| Format | `./gradlew spotlessApply` |
| Release builds | `./gradlew :app:assemblePlaystoreRelease :app:assembleGithubRelease` |

### Releases

GitHub Actions releases the app when a new version is merged to `master`: raise `vMajor` /
`vMinor` / `vPatch` in `app/build.gradle.kts` and add its entry to
`app/src/main/assets/changelog.json`. The workflow uploads the signed `playstore` bundle to Google
Play, publishes a GitHub release with the signed `github` APK, and pushes the update notice to
Firebase Remote Config. An unchanged version releases nothing. The workflow
(`.github/workflows/release.yml`) lists the repository secrets it needs.

## How it's built

Kotlin and Jetpack Compose (Material 3), MVI view models, Hilt, DataStore, Socket.IO for the live
connection to PiFire, Retrofit and OkHttp with kotlinx.serialization, and Coil for images. Every
user runs their own PiFire server at whatever version they installed, so app updates, the
supported PiFire versions and feature gating come from Firebase Remote Config. Push alerts go
through a small relay (`relay/`, a Cloudflare Worker) and Firebase Cloud Messaging, so no API key
ships in the app or on the Pi.

[CLAUDE.md](CLAUDE.md) has the project's conventions, [BACKLOG.md](BACKLOG.md) the standing
decisions and planned work, and [docs/PUSH.md](docs/PUSH.md) how push notifications work.

## Credits and license

PiFire Android is Copyright (c) 2021-2026 James Weber, released under the
[GNU General Public License v3.0](LICENSE).

It's built for [PiFire](https://github.com/nebhead/PiFire) and uses these open-source libraries,
or code inspired by them:

- [Socket.IO](https://github.com/socketio/socket.io-client-java)
- [Sentry](https://github.com/getsentry/sentry-java)
- [Timber](https://github.com/JakeWharton/timber)
- [ComposePreference](https://github.com/zhanghai/ComposePreference)
- [Compose Unstyled](https://github.com/composablehorizons/compose-unstyled)
- [Haze](https://github.com/chrisbanes/haze)
- [Compose Ratingbar](https://github.com/a914-gowtham/compose-ratingbar)
- [OkHttp](https://github.com/square/okhttp)
- [Retrofit](https://github.com/square/retrofit)
- [OneSignal](https://github.com/OneSignal/OneSignal-Android-SDK)
- [Lottie](https://github.com/airbnb/lottie-android)
- [MaterialDesign Icons](https://github.com/Templarian/MaterialDesign)
- [Coil](https://github.com/coil-kt/coil)
- [Zoomable](https://github.com/usuiat/Zoomable)
