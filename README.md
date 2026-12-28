# Shelf

A personal Android app that organises physical books, manga and light novels.

Current version: **0.0.3** (the starting point; there is no app to use yet)

## What it does today

Nothing yet. This is the empty project from Android Studio, with the plan next to it.

## Planned

- A shelf that looks like a real one, with series, volumes and gaps
- Adding a book by hand, with the reason I wanted it
- Search that answers "do I have volume 6?"
- Looking up details and covers online
- Scanning barcodes, reading screenshots, and sharing links into the app
- Real spines from a photo
- Backup and restore

The full plan is in [docs/SPEC.md](docs/SPEC.md). The pictures in `docs/design/` are the design, not the finished app.

Screenshots of the running app will be added after it has been tried on a phone.

## Build and install

You need:

- Android Studio 2026.2.3
- JDK 25 (the one inside Android Studio works)
- Android SDK Platform 37.2 (the build downloads it if the SDK licences are accepted)
- For installing: a phone with Android 16 or later

To build it from a terminal on a Mac:

1. Point Java at Android Studio's copy:
   `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`
2. Tell the build where the Android SDK is. Opening the project in Android Studio once does this for you.
3. Run `./gradlew assembleDebug`. The app file is then in `app/build/outputs/apk/debug/`.
4. Run the tests with `./gradlew testDebugUnitTest`.

To install it, connect the phone with USB debugging switched on and run `./gradlew installDebug`. Building and testing have been run as written. Installing has not been tried yet.

## How the code is organised

One module, `app`. It holds only the Android Studio template for now.

## Privacy

The app stores nothing and sends nothing yet. Android's automatic cloud backup is switched off for it. The plan is to keep everything on the phone and go online only to look up book details.

## Backup and restore

Not built yet.

## Credits

- [Jetpack Compose and AndroidX](https://developer.android.com/jetpack), Apache License 2.0
- [Kotlin](https://kotlinlang.org), Apache License 2.0
- [JUnit 4](https://junit.org/junit4/), Eclipse Public License 1.0, used for tests only
- [Robolectric](https://robolectric.org), MIT License, used for tests only

## Licence

Copyright 2026 Yashraj2502. [Apache License 2.0](LICENSE).
