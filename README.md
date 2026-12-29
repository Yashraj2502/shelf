# Shelf

<img src="docs/design/icon/app-icon-512.png" width="96" alt="The app icon: three book spines that share one picture of a sun over waves.">

A personal Android app that organises physical books, manga and light novels.

Current version: **1.0.2**

<p>
  <img src="docs/screenshots/shelf-spines.png" width="260" alt="The shelf with spines. All books are pale with a dashed edge, because none have been bought yet.">
  <img src="docs/screenshots/shelf-covers.png" width="260" alt="The same shelf as a grid of covers.">
  <img src="docs/screenshots/book-page.png" width="260" alt="The page of a book to buy, with fields for the reason, a link and its shelf, and the button I bought it.">
  <img src="docs/screenshots/add-suggestions.png" width="260" alt="Typing akira on Add, with four suggestions from Open Library under the title.">
  <img src="docs/screenshots/search-volume.png" width="260" alt="Searching for akira 4. The answer is: You don’t have volume 4, with a button to say I got it.">
  <img src="docs/screenshots/add-series.png" width="260" alt="Adding a series, with the volumes I have written as 1-5,7.">
</p>

## What it does today

- Shows the books on shelves by category and sub-category, A to Z, as spines or as covers. A book to buy is pale and nearly grey, with a dashed edge. It gets its full colour when you buy it.
- Turns one book to show its cover, with the reason for wanting it, when a shelf has room.
- Adds a book by hand. Only a title is needed. The reason, a link, the author, the shelf and the language are optional. What you typed is still there after the app is closed.
- Adds a series with the volumes you have, written like `1-5, 7`.
- Suggests books from Open Library while you type a title. If you pick one, it fills in the author and a shelf, but only where you typed nothing, and fetches the cover after you save. Without a connection you type it all yourself.
- Scans the barcodes of books, one after another. It says whether you own the book, which volume of which series it is, and where it will go. Nothing is added until you confirm, and it can be undone. If the camera is not allowed or does not work, you can type the ISBN.
- Takes links and text from the share menu of other apps. A link goes into the link field of a new book and other words into the reason. You type the title yourself, because a post seldom names the book.
- Looks up the cover and details of a saved book again when you ask for it on its page.
- Gives a spine the main colour of its cover.
- Warns as soon as you type a title you already own, collect or want to buy. A second copy can be saved as a gift, which leaves the list when bought.
- Draws a series as a row of numbered volumes, pale with a dashed edge where one is missing and for the next one to buy. Two languages share a row.
- Opens a page for each book, to change its title, author, reason, opinion, rating, link and shelf. Nothing is stored until you press Save, and an unfinished change is still there after the app is closed.
- Marks a book as bought with one tap, and removes a book. Both can be undone for a few seconds. A book marked by mistake can go back on the list later.
- Has a page for a series, with its cover and a grid of volumes to tick.
- Closes and opens shelves, one by one or all together.
- Remembers the view, the closed shelves and the place in the list, also after a restart.
- Finds books by title, author, category, sub-category and language as you type. Accents do not matter. "to buy" lists everything still to get.
- Answers questions such as "lantern 6": whether you have that volume, and in which language. If not, one tap marks it as bought, and it can be undone.
- Offers to add a book that it cannot find.
- Three tabs, Shelf, Add and Search. Switch by swiping or with the pill at the bottom.
- Saves everything to one backup file, where you choose, and restores it. See "Backup and restore" below.
- Reminds you when a month has passed without a backup, if you switch that on.
- Light and dark, following the phone until you use the switch in Settings.
- Shows a strip of letters down the side of the shelf, to jump between categories. It is a setting, and turns itself on past 15 categories.
- Starts with 26 books, all to buy, and fetches their covers the first time it is online.

Tried on a Pixel 7a with Android 16, including scanning books, and moving the library to a new installation with a backup. A separate copy with 1,000 made-up books scrolled smoothly on the same phone.

## Planned

Ideas for later versions:

- A cover for every volume of a series, on the shelf and on the series page. Today a series has one cover, from the first volume that was looked up. Scanned volumes would get their own cover. For volumes ticked by hand, the app would send the series title and the volume number to Open Library. This changes the database.
- Tapping the cover on the page of a series shows it larger.
- No more turning sideways: the app stays upright when the phone is turned.

Checks still to do:

- A fresh review of the fix in version 0.15.35, for backup files with hundreds of languages of one series. The fix has a test.
- Trying TalkBack, the largest text size, and typing with the phone sideways on a real phone. So far these were only checked on the computer.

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
3. Optional: add the line `openLibrary.contact=you@example.com` to `local.properties`. Open Library asks apps for a contact address. It is sent with each question, and it stays out of the repository. Without it, the app asks more slowly.
4. Run `./gradlew assembleDebug`. The app file is then in `app/build/outputs/apk/debug/`.
5. Run the tests with `./gradlew testDebugUnitTest`.

To install it, connect the phone with USB debugging switched on and run `./gradlew installDebug`. These steps have been run as written.

`./gradlew assembleRelease` makes the smaller and faster release version, without a signature. To sign and install it, use Build > Generate Signed App Bundle or APK in Android Studio, with a key of your own. Android does not install it over a version with another signature. In that case, save a backup, uninstall the old one, and restore the backup in the new one.

## How the code is organised

One module, `app`, with everything under `app/src/main/java/app/shelf/books`:

| Package | What is in it |
|---|---|
| `data` | The database, the 26 starter books, the one class that reads and changes the library, unfinished drafts, and small settings |
| `domain` | The rules, without any Android parts: matching titles, finding duplicates, volumes and gaps, sorting, and how books stand in a row |
| `backup` | Writing, checking and restoring backup files, and the monthly reminder |
| `lookup` | Everything that goes online: asking Open Library, and fetching and storing covers |
| `scan` | The camera, and reading barcodes from it |
| `ui` | The tabs, the pill, and the drawing of spines, volumes and covers |
| `ui.shelf` | The Shelf tab |
| `ui.add` | The Add tab |
| `ui.search` | The Search tab |
| `ui.settings` | The Settings page |
| `ui.scan` | The page for scanning, and what it does with a book |
| `ui.book` | The page of a book or series, and saving it |
| `ui.theme` | Colours, font and text sizes |

Parts that the whole app shares are made in `ShelfApplication.kt`. `app/schemas` records the database tables of every version.

Tests are in `app/src/test` and run on the computer. Some of them save pictures of the screens in `app/build/pictures`.

## Privacy

Your books, covers, settings and unfinished changes are stored inside the app's private storage. Android's automatic cloud backup is switched off for it. There are no accounts and no analytics.

The app goes online only for these things:

| When | What is sent | To whom |
|---|---|---|
| You type a title on Add and pause, or bring one there from Search. Not for a title that is already in your library, unless you have it only as a gift or in another language than the one you filled in. | The title as typed | openlibrary.org |
| You scan a book or type its ISBN. Not for one whose ISBN is already in your library, unless it is only there as a gift. | The ISBN | openlibrary.org |
| You press "Look up cover and details" on a book's page | Its title and author | openlibrary.org |
| You add a scanned book, save a book you picked from the suggestions, or pick one on a book's page | The number of its cover | covers.openlibrary.org |
| The app starts and some of the 26 starter books have no cover yet, without asking. Once each cover has been seen to, never again. | The cover numbers of those books, one after the other. Books you removed are left out. | covers.openlibrary.org |

Open Library is run by the Internet Archive and often passes the app on to archive.org for the picture. Like every website, they also see your internet address. Each request names the app and its version, and the contact address if you set one while building.

What you share into the app is kept on the phone like anything you type, and is not sent.

The camera is on only while the scan page is open. Barcodes are read on the phone. The pictures are never stored or sent. Android asks before the camera is used the first time, and you can say no.

The monthly reminder is off until you switch it on, and Android then asks whether Shelf may show notifications. Nothing is sent.

Searching your own books happens on the phone and sends nothing. Reasons, opinions, ratings, links and the rest of your library are never sent. If you tap Open next to a link you saved, your browser or another app opens that link.

## Backup and restore

Open Settings on the Shelf tab.

- **Save a backup** asks where to put the file. It is one `.zip` with every book, volume, reason, rating and link, and the covers. Settings and unfinished changes are not in it. The file is not encrypted, so anyone who has it can read it. If you choose a cloud folder, that service gets the file.
- **Restore from a file** first checks the whole file and refuses damaged ones. Then it shows what is inside and asks. A restore replaces all books on the phone. If anything fails, nothing changes.
- Before each restore, the app keeps a copy of the library as it was. "Go back to before the last restore" brings it back.
- **Remind me every month** shows a notification when 30 days have passed since you switched it on or last saved a backup. Tap it to open Settings. Shelf does not start by itself with the phone, so open it once after a restart, or no reminder comes.

Uninstalling the app deletes your books, so save a backup first.

If the file with your books is ever damaged, Shelf does not delete it. It puts the file aside inside its private storage, starts with an empty shelf, and asks you to restore your last backup.

## Credits

- Book details and covers come from [Open Library](https://openlibrary.org), a project of the Internet Archive. The covers belong to their publishers and are not part of this repository.
- [Coil](https://github.com/coil-kt/coil), for showing covers, Apache License 2.0
- [Jetpack Compose, Room and AndroidX](https://developer.android.com/jetpack), Apache License 2.0
- [CameraX](https://developer.android.com/jetpack/androidx/releases/camera), for the camera, Apache License 2.0
- [WorkManager](https://developer.android.com/jetpack/androidx/releases/work), for the monthly reminder, Apache License 2.0
- [zxing-cpp](https://github.com/zxing-cpp/zxing-cpp), for reading barcodes, Apache License 2.0
- [Kotlin](https://kotlinlang.org) and [its coroutines library](https://github.com/Kotlin/kotlinx.coroutines), Apache License 2.0
- Libraries that these bring along: [Okio](https://github.com/square/okio), [Accompanist](https://github.com/google/accompanist), [Guava](https://github.com/google/guava), [Dagger](https://github.com/google/dagger), [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) and a few with only annotations, Apache License 2.0
- Smaller parts inside the libraries: Protocol Buffers, libyuv and libzueci, BSD 3-Clause License; the Checker Framework's annotations and a UTF-8 decoder, MIT License
- [KSP](https://github.com/google/ksp), Apache License 2.0, used for building only
- [JUnit 4](https://junit.org/junit4/), Eclipse Public License 1.0, used for tests only
- [Robolectric](https://robolectric.org), MIT License, used for tests only
- [Outfit](https://github.com/Outfitio/Outfit-Fonts), the font, SIL Open Font License 1.1

All these [licences](app/src/main/assets/licences) are included in the app file.

## Licence

Copyright 2026 Yashraj2502. [Apache License 2.0](LICENSE).
