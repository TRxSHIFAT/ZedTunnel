<p align="center">
  <img src="docs/assets/icon.png" width="104" alt="ZedTunnel">
</p>

<h1 align="center">ZedTunnel</h1>

<p align="center">SSH, OpenVPN and OpenConnect, without the clutter.</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-C7F24E?style=flat-square&labelColor=15170B" alt="Android">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0-C7F24E?style=flat-square&labelColor=15170B" alt="AGPL-3.0"></a>
  <img src="https://img.shields.io/badge/Made%20with%20love-from%20Bangladesh-C7F24E?style=flat-square&labelColor=15170B" alt="Made with love from Bangladesh">
</p>

## What is ZedTunnel?

ZedTunnel is a personal Android fork of [ZedSecure](https://github.com/CluvexStudio/ZedSecure) by
CluvexStudio. It puts SSH, OpenVPN and OpenConnect up front, adds an SSH payload engine and a data
usage screen, and leaves out what its maintainer does not use. Package: `com.trxshifat.tunnel`.

## Engines in the app

| Engine | Carries |
|---|---|
| SSH | direct, with a custom payload, through an HTTP proxy, with an optional TLS SNI |
| sing-box | OpenVPN `.ovpn` files |
| OpenConnect | Cisco AnyConnect and compatible gateways |

## What this fork adds

- **SSH payload and bypass:** tags `[host]` `[port]` `[host_port]` `[method]` `[protocol]` `[crlf]`
  `[cr]` `[lf]` `[split]` `[split=ms]`, reply handling (auto, untouched, strict) and saved presets
- **Data usage:** VPN traffic by day, week and month, plus per-app Wi-Fi and mobile usage with a
  detail screen (needs Android's Usage access permission)
- **Backup:** *Back up everything* also carries payload presets and VPN usage history
- **Swipe** between the bottom tabs
- About page with this project's links

## What it changes

- Renamed to ZedTunnel, with its own package name and the `zedtunnel://` link scheme
- Subscriptions, Vault and Map tabs, the AI assistant and unused add-server types are hidden
- Tor, its transports and SNI spoofing are not packaged in the Android build
- CI signs with this repository's own keystore

The shared core binary still contains Xray, sing-box, Psiphon and the other upstream engines; hiding
a screen does not remove its code. Desktop builds are inherited from upstream and are not tested here.

## Building

```sh
./tools/get-cores.sh android
./gradlew :app:assembleRelease   # one APK per ABI
```

Or run the `android-release` workflow from the Actions tab. It needs four repository secrets:
`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Most phones take the
`arm64-v8a` APK.

## Vibe coded

This fork was vibe coded. **Tariq Bin Mostafiz** set the direction, designed by screenshot and tested
every build on a real phone; **[Claude](https://claude.ai) by Anthropic** helped write the code,
the patches and this README.

- GitHub: [TRxSHIFAT](https://github.com/TRxSHIFAT)
- Telegram: [t.me/tariqbinhafiz](https://t.me/tariqbinhafiz)

## Credits

The app underneath is [ZedSecure](https://github.com/CluvexStudio/ZedSecure), Copyright (C) 2026
[CluvexStudio](https://github.com/CluvexStudio). Its engines are built in
[ZedSecure-Cores](https://github.com/CluvexStudio/ZedSecure-Cores). The tunnel's main ideas come from
[SlipNet](https://github.com/anonvector/SlipNet) by anonvector, and the DNS tunnel uses
[VayDNS](https://github.com/net2share/vaydns), a fork of [dnstt](https://www.bamsoftware.com/software/dnstt/).

It also stands on [Xray-core](https://github.com/XTLS/Xray-core),
[sing-box](https://github.com/SagerNet/sing-box),
[Psiphon](https://github.com/Psiphon-Labs/psiphon-tunnel-core), [Tor](https://www.torproject.org/),
[MasterDnsVPN](https://github.com/masterking32/MasterDnsVPN),
[AmneziaWG](https://github.com/amnezia-vpn/amneziawg-go),
[OpenConnect](https://www.infradead.org/openconnect/),
[hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel) and
[zeptun](https://github.com/Noisemux/zeptun). Their licences are in [NOTICE](NOTICE).

## License

[AGPL-3.0](LICENSE), the same as ZedSecure. Modified from the original in December 2026. The core also
links sing-box, Psiphon and sing-openvpn, which are GPL-3.0; each keeps its own licence.

<p align="center">Made with ❤️ from Bangladesh 🇧🇩</p>
