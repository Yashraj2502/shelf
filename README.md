# Shelf

A personal Android app that organises physical books, manga and light novels.

Current version: **0.2** (early; you cannot store books in it yet)

## What it does today

- Three empty tabs, Shelf, Add and Search. Switch by swiping or with the pill at the bottom.
- Light and dark, following the phone.
- The storage for books is built and tested, with 26 books to start from. No screen shows them yet.

This has been tested on a computer only, not on a phone yet.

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

One module, `app`, with everything under `app/src/main/java/app/shelf/books`:

| Package | What is in it |
|---|---|
| `data` | The database, the 26 starter books, and the one class that reads and changes the library |
| `domain` | The rules, without any Android parts: matching titles, volumes and gaps, sorting |
| `ui` | The screens and the tab pill |
| `ui.theme` | Colours, font and text sizes |

Parts that the whole app shares are made in `ShelfApplication.kt`. `app/schemas` records the database tables of every version.

Tests are in `app/src/test` and run on the computer. Some of them save pictures of the screens in `app/build/pictures`.

## Privacy

The app sends nothing and has no access to the internet. Your books will be stored in a database inside the app's private storage. Android's automatic cloud backup is switched off for it. The plan is to keep everything on the phone and go online only to look up book details.

## Backup and restore

Not built yet.

## Credits

- [Jetpack Compose, Room and AndroidX](https://developer.android.com/jetpack), Apache License 2.0
- [Kotlin](https://kotlinlang.org) and [its coroutines library](https://github.com/Kotlin/kotlinx.coroutines), Apache License 2.0
- [KSP](https://github.com/google/ksp), Apache License 2.0, used for building only
- [JUnit 4](https://junit.org/junit4/), Eclipse Public License 1.0, used for tests only
- [Robolectric](https://robolectric.org), MIT License, used for tests only
- [Outfit](https://github.com/Outfitio/Outfit-Fonts), the font, SIL Open Font License 1.1. Its [licence](app/src/main/assets/licences/Outfit-OFL.txt) is included in the app.

## Licence

Copyright 2026 Yashraj2502. [Apache License 2.0](LICENSE).
