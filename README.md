# Shelf

<img src="docs/design/icon/app-icon-512.png" width="96" alt="The app icon: three book spines that share one picture of a sun over waves.">

A personal Android app that organises physical books, manga and light novels.

Current version: **0.6.1** (early; no search and no backup yet)

<p>
  <img src="docs/screenshots/shelf-spines.png" width="260" alt="The shelf with spines. All books are dashed outlines, because none have been bought yet.">
  <img src="docs/screenshots/shelf-covers.png" width="260" alt="The same shelf as a grid of covers.">
  <img src="docs/screenshots/book-page.png" width="260" alt="The page of a book to buy, with fields for the reason, a link and its shelf, and the button I bought it.">
  <img src="docs/screenshots/add-series.png" width="260" alt="Adding a series by hand, with the volumes I have written as 1-5,7.">
</p>

## What it does today

- Shows the books on shelves by category and sub-category, A to Z, as spines or as covers. A dashed outline is a book to buy.
- Turns one book to show its cover, with the reason for wanting it, when a shelf has room.
- Adds a book by hand. Only a title is needed. The reason, a link, the author, the shelf and the language are optional. What you typed is still there after the app is closed.
- Adds a series with the volumes you have, written like `1-5, 7`.
- Warns as soon as you type a title you already own, collect or want to buy. A second copy can be saved as a gift, which leaves the list when bought.
- Draws a series as a row of numbered volumes, with a dashed outline where one is missing and for the next one to buy. Two languages share a row.
- Opens a page for each book, to change its title, author, reason, opinion, rating, link and shelf. Nothing is stored until you press Save, and an unfinished change is still there after the app is closed.
- Marks a book as bought with one tap, and removes a book. Both can be undone for a few seconds. A book marked by mistake can go back on the list later.
- Has a page for a series, with a grid of volumes to tick.
- Closes and opens shelves, one by one or all together.
- Remembers the view, the closed shelves and the place in the list, also after a restart.
- Three tabs, Shelf, Add and Search. Switch by swiping or with the pill at the bottom. Search is still empty.
- Light and dark, following the phone.
- Starts with 26 books, all to buy.

Tried on a Pixel 7a with Android 16.

## Planned

- Search that answers "do I have volume 6?"
- Looking up details and covers online
- Scanning barcodes, reading screenshots, and sharing links into the app
- Real spines from a photo
- Backup and restore

The full plan is in [docs/SPEC.md](docs/SPEC.md). The pictures in `docs/design/` are the design, not the finished app.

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

To install it, connect the phone with USB debugging switched on and run `./gradlew installDebug`. These steps have been run as written.

## How the code is organised

One module, `app`, with everything under `app/src/main/java/app/shelf/books`:

| Package | What is in it |
|---|---|
| `data` | The database, the 26 starter books, the one class that reads and changes the library, unfinished drafts, and small settings |
| `domain` | The rules, without any Android parts: matching titles, finding duplicates, volumes and gaps, sorting, and how books stand in a row |
| `ui` | The tabs, the pill, and the drawing of spines, volumes and covers |
| `ui.shelf` | The Shelf tab |
| `ui.add` | The Add tab |
| `ui.book` | The page of a book or series, and saving it |
| `ui.theme` | Colours, font and text sizes |

Parts that the whole app shares are made in `ShelfApplication.kt`. `app/schemas` records the database tables of every version.

Tests are in `app/src/test` and run on the computer. Some of them save pictures of the screens in `app/build/pictures`.

## Privacy

The app sends nothing and has no access to the internet. If you tap Open next to a link you saved, your browser or another app opens that link. Your books, settings and unfinished changes are stored inside the app's private storage. Android's automatic cloud backup is switched off for it. The plan is to keep everything on the phone and go online only to look up book details.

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
