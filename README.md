# Telegram Proxy Extractor (TGPE)

Android app for importing Telegram proxy share links, extracting MTProto and SOCKS5 entries, deduplicating and exporting configurations.

## Current implementation
- Import by paste or Android share intent (text).
- Parse Telegram proxy links and SOCKS5 URLs.
- Local history and duplicate detection.
- TCP port reachability check (not a full proxy throughput test).
- Export SOCKS5 entries to Clash YAML and sing-box JSON.
- Export original MTProto share links separately.
- Karing export currently emits sing-box-compatible JSON; validate with the installed Karing release.

## Important limitations
- A normal third-party app cannot read Telegram's private database or saved proxy list. Users must share or paste links.
- MTProto is Telegram-specific and is not converted into SOCKS5 or generic Clash/sing-box nodes.
- TCP connection timing only checks whether the endpoint port accepts a TCP connection. It does not prove authentication, proxy functionality, or real browsing speed.
- Exported SOCKS credentials are stored locally and included in exported files when present. Keep exported files private.

## Build
GitHub Actions builds a debug APK on pushes to main.
