# ZedTunnel

A personal Android build for SSH, OpenVPN and OpenConnect, forked from
[CluvexStudio/ZedSecure](https://github.com/CluvexStudio/ZedSecure).

## Kept
- SSH, OpenVPN (`.ovpn` import through the bundled sing-box core), OpenConnect
- Routing, per-app proxy, backup and restore from upstream

## Added
- SSH custom payload, HTTP proxy, SNI, and saved payload presets
- Day, week and month data usage tab
- Swipe between bottom tabs

## Hidden
Subscriptions, Vault, Map, AI assistant, other add-server types and their settings.
The shared core binary still contains Xray, sing-box, Psiphon and other engines.

## Removed from the Android package
Tor, its transports and geo data, and SNI spoof.

## Credits and licence
ZedSecure by CluvexStudio (AGPL-3.0). See `LICENSE`, `NOTICE` and `COPYRIGHT` for
the licences of the bundled engines.
