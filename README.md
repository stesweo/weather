# Weather

A small weather app for the Qin F21 Pro, with no libraries, in the same monochrome SF Pro look as
the other apps.

## Keys

Down: this week. Up: now. Left/Right: next city. `*`: cities (hold OK or `#` to remove one).
OK: the aqi.in widget.

## Data

Weather and air quality (US AQI, PM2.5) come from [Open-Meteo](https://open-meteo.com) (CC BY 4.0,
free for non-commercial use). Its air quality is a model estimate, not a station reading.

## Releases

A push to `main` builds a signed APK. It needs the repo secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD` and `KEY_ALIAS`.
