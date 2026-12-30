# Weather

A small weather app for the Qin F21 Pro, with no libraries, in the same monochrome SF Pro look as
the other apps.

## Keys

Down: next hours, then this week. Up: back. Left/Right: next city. `*`: cities (hold OK or `#` to remove one).
OK: the aqi.in widget, full screen.

## Data

Weather comes from [Open-Meteo](https://open-meteo.com) (CC BY 4.0, free for non-commercial use).
The AQI panel is the aqi.in widget itself, scaled down. It is for Nagpur only, and the app does
not read anything from it.

## Releases

A push to `main` builds a signed APK. It needs the repo secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD` and `KEY_ALIAS`.
