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

The app talks to the TV directly over the local network using the webOS **SSAP** (Simple
Service Access Protocol): JSON messages over a WebSocket. Nothing leaves your local network;
there is no account, analytics or cloud service.

### 1. Discovery: SSDP (`TvDiscovery.kt`)

An SSDP `M-SEARCH` is sent over UDP multicast to `239.255.255.250:1900` with
`ST: urn:lge-com:service:webos-second-screen:1`. Only responses mentioning
`webos-second-screen` are kept; the TV's friendly name is read from the `LOCATION` device
description. The IP can also be entered manually.

### 2. Control: SSAP WebSocket (`SsapClient.kt`, `SsapUris.kt`)

- OkHttp opens a TLS WebSocket to `wss://<tv-ip>:3001`.
- The first message is `register` with `pairingType: PROMPT`. The TV shows an "allow" prompt;
  once accepted, it returns a `client-key`.
- The client key is stored encrypted with the Android Keystore (`TvPrefs`, `SecretCipher`) and
  sent on later connections, so the TV does not prompt again.
- Commands are `ssap://` requests, for example `ssap://audio/volumeUp`,
  `ssap://system/turnOff`, `ssap://tv/channelUp`, `ssap://system.launcher/launch`,
  `ssap://com.webos.service.ime/insertText` and `ssap://media.controls/play`.

### 3. Pointer and keys: second WebSocket (`PointerClient.kt`)

The app requests `ssap://com.webos.service.networkinput/getPointerInputSocket`, and the TV
replies with the address of a separate socket. Over it, plain-text messages are sent, for
example `type:move\ndx:..\ndy:..`, `type:click`, `type:scroll` and `type:button\nname:HOME`.
The touchpad, D-pad, HOME/BACK and number keys use this channel.

### 4. Security: TLS and certificate pinning (`LocalNetworkTls.kt`, `CertificatePins.kt`)

The TV uses a self-signed TLS certificate, so the app uses trust on first use (TOFU):

- On first pairing, the certificate's SHA-256 fingerprint is saved as the pin.
- If the TV later presents a different certificate, the connection is refused and the user
  must pair again.
- This relaxed check applies **only** to private-network IP addresses; all other hosts use
  normal system certificate validation.

### 5. Turning the TV on: Wake-on-LAN (`WakeOnLan.kt`)

When the TV is off, the WebSocket cannot be reached, so the app sends a magic packet: 6 bytes
of `0xFF` followed by the TV's MAC address repeated 16 times. It goes over UDP to ports 9 and 7
on the broadcast addresses, three times. This requires the TV setting described under
[Requirements](#requirements).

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
