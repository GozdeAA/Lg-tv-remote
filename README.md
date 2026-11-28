# LG Remote (unofficial)

An Android remote control app for LG webOS TVs, built with Jetpack Compose. Developed and
tested against an LG QNED86A6 (webOS 25).

> **Disclaimer:** This is an independent, unofficial project. It is not affiliated with,
> endorsed by, or sponsored by LG Electronics. "LG" and "webOS" are trademarks of their
> respective owners and are used here only to describe which TVs the app works with.

## Features

- Automatic TV discovery (SSDP) or manual IP entry, one-time pairing on the TV
- Two control modes: **Buttons** (D-pad, media, color keys, number pad) and **Touchpad**
  (pointer, tap to click, two-finger scroll, hold for OK)
- **Apps** screen with icons, launch on tap, long-press to pin favorites
- Type on the TV from the phone keyboard (opens automatically when a TV text field is focused)
- Input source switching (HDMI, etc.)
- Turn the TV on with Wake-on-LAN
- Phone volume keys control the TV volume
- Notification remote and home screen widget (power, volume, mute)

## How it works

The app talks to the TV over the local network using the webOS SSAP protocol
(`wss://<tv-ip>:3001`). Pointer movement and remote keys use the TV's separate pointer input
socket. Nothing leaves your local network; there is no account, analytics or cloud service.

The TV uses a self-signed TLS certificate. The app accepts self-signed certificates **only**
for private-network IP addresses (see `LocalNetworkTls.kt`); all other connections use normal
certificate validation.

## Requirements

- Android 7.0 (API 24) or newer
- Phone and TV on the same Wi-Fi network
- For Wake-on-LAN: enable *Settings › General › Devices › External Devices › Turn on via Mobile*
  on the TV

## Build

```sh
./gradlew :app:assembleDebug        # build
./gradlew :app:testDebugUnitTest    # unit tests
./gradlew :app:installDebug         # install on a connected device
```

## Credits

The webOS registration manifest is based on
[aiowebostv](https://github.com/home-assistant-libs/aiowebostv) (Apache License 2.0).
