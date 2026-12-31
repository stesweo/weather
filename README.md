# Weather

A small weather app for the Qin F21 Pro, with no libraries, in the same monochrome SF Pro look as
the other apps.

## Keys

Down: this week. Up: the details (from the week, Up goes back to now). Left/Right: next city. `*`: cities (hold OK or `#` to remove one).
OK: the aqi.in widget, full screen. Tap the AQI panel to reload it; hold it to open the city on aqi.in.

## Data

Weather comes from [Open-Meteo](https://open-meteo.com) (CC BY 4.0, free for non-commercial use).
The AQI number and word are read from the user's own aqi.in widget, with aqi.in's permission as
the user reports it. The panel shows for Nagpur only.

## Icons

[Weather Now](https://github.com/Grabstertv/WeatherNowIcons) by Grabster, Erik Bucik and Marcus Bremen,
[CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/), saturation reduced and converted to PNG.

## Releases

A push to `main` builds a signed APK. It needs the repo secrets `KEYSTORE_BASE64`,
`KEYSTORE_PASSWORD` and `KEY_ALIAS`.
