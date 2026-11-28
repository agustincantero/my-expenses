# My Expenses for Android

A small Android app to log personal expenses into a Google Sheets spreadsheet,
built with Jetpack Compose and Material 3 Expressive. Add an expense or an
adjustment in a few taps, browse each month and check the totals per month and
per year.

The spreadsheet stays the single source of truth. The app talks to it through a
short Google Apps Script published as a web app and protected by a key, so there
is no server or database in between, and the sheet can still be edited by hand.

## Features

- Month view with its total and every movement, newest first
- New, edit and delete movements, either expenses or adjustments that subtract
  from the total
- Yearly summary with the total of each month
- Script URL and key stored encrypted with a key that never leaves the Android
  Keystore
- Without a connection it keeps showing what was already loaded
- Dynamic color on Android 12 or newer, light and dark theme, and the Inter
  typeface
- English and Spanish, following the system language

## Requirements

Android 8.0 (API 26) or newer, and a Google account that owns the spreadsheet and
the script.

Tested on a Samsung Galaxy A55 (SM-A556E) with Android 17.

## Setting up the script

The script expects the sheets `Categorias`, `Plantilla` and `Resumen`, and
creates each month sheet by itself.

1. In the spreadsheet open Extensions > Apps Script and paste
   `apps-script/Code.gs`. In the project settings turn on "Show appsscript.json
   manifest file" and replace it with `apps-script/appsscript.json`.
2. Reload the spreadsheet. A "Mis Gastos" menu appears. Run "Generar clave
   nueva" and copy the key it shows.
3. Choose Deploy > New deployment > Web app, executing as yourself with access
   for anyone, and copy the web app URL.
4. In the app open Settings > Set up connection and paste the URL and the key.
   The app tests the connection before saving it.

## Building

You need Android Studio with its bundled JDK. The project compiles against SDK
37.1, which Gradle downloads the first time if it is missing.

```
./gradlew installDebug
./gradlew testDebugUnitTest
```

The script tests run on [Node.js](https://nodejs.org/) against a simulated
spreadsheet, in the spreadsheet time zone:

```
cd apps-script
TZ=America/Montevideo npm test
```

There is no signing configuration in the project. To release, open Build >
Generate Signed App Bundle or APK in Android Studio, choose APK and the
`release` variant. It writes `app/release/app-release.apk`.

## Credits

- [Inter](https://github.com/rsms/inter) typeface by The Inter Project Authors
  (SIL Open Font License 1.1). See `app/src/main/assets/licenses/inter-ofl.txt`.
- Icons from [Material Symbols](https://fonts.google.com/icons) by Google
  (Apache License 2.0).

## License

[MIT](LICENSE). The Inter typeface keeps its own SIL Open Font License.
