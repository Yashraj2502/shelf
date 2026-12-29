# Shelf

<img src="../docs/design/icon/app-icon-512.png" width="96" alt="The app icon: three book spines that share one picture of a sun over waves.">

An Android app for keeping track of physical books, manga and light novels: what you own, what you want to buy, and which volumes are missing.

It is a personal project, made for one user. There are no accounts, ads or analytics, and your library stays on your phone.

<p>
  <img src="../docs/screenshots/shelf-spines.png" width="240" alt="The shelf with spines. All books are pale with a dashed edge, because none have been bought yet.">
  <img src="../docs/screenshots/shelf-covers.png" width="240" alt="The same shelf as a grid of covers.">
  <img src="../docs/screenshots/search-volume.png" width="240" alt="Searching for akira 4. The answer is: You don’t have volume 4, with a button to say I got it.">
</p>

## Features

- **A shelf that looks like one.** Books stand as spines or covers, sorted by category. Books you still want to buy are faded.
- **Series.** Volumes stand side by side with the gaps visible, also in more than one language.
- **Quick answers in a shop.** Search for "akira 4" to see whether you have volume 4.
- **Easy adding.** Type a title, scan a barcode, or share a link from another app. Shelf warns you if you already have the book.
- **Notes.** Keep the reason you want a book, a link, your opinion and a rating.
- **Backup.** Save everything to one file, and restore it from there.

## Install

There is no ready-made download. You build the app yourself and need:

- Android Studio 2026.2.3, which includes the right JDK
- Android SDK Platform 37.2
- a phone with Android 16 or later, with USB debugging switched on

Then:

1. Clone this repository and open it once in Android Studio, so that it finds the Android SDK.
2. Connect the phone and press Run.

The [detailed README](../README.md#build-and-install) explains how to build from a terminal and run the tests.

## Privacy

Shelf goes online only to look up books and fetch covers from [Open Library](https://openlibrary.org). It sends a title, an author, an ISBN or the number of a cover, and never your notes, ratings, links or library. On first use it also fetches the covers of its 26 starter books.

Barcodes are read on the phone, and camera pictures are never stored or sent. [Exactly what is sent, and when](../README.md#privacy).

## Built with

Kotlin, Jetpack Compose, Material 3, Room, DataStore, CameraX, WorkManager, Coil and zxing-cpp.

More to read:

- [How the code is organised](../README.md#how-the-code-is-organised)
- [The specification](../docs/SPEC.md) and [later decisions](../docs/DECISIONS.md)
- [All credits](../README.md#credits)

## Licence

Copyright 2026 Yashraj2502. [Apache License 2.0](../LICENSE). The font [Outfit](https://github.com/Outfitio/Outfit-Fonts) is under the SIL Open Font License 1.1. Book covers belong to their publishers.
