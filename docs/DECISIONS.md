# Decisions

Answers I gave after the spec was written. Where they differ from `SPEC.md` or `CLAUDE.md`, these win.

| Date | Decision |
|---|---|
| 2026-12-28 | The app is called **Shelf** and its package name is `app.shelf.books`. |
| 2026-12-28 | Covers for the 26 starter books are fetched quietly on first launch. This sends their titles and authors to Open Library, and the README must say so. |
| 2026-12-28 | Add has an optional **Author** field. Title and author can be edited on the book page and the series page, as part of the same draft. |
| 2026-12-28 | No emulator. My phone is a Pixel 7a with Android 16. It is connected, and each step is tried on it. |
| 2026-12-28 | Shelf may use the internet permission, for the lookup only. |
| 2026-12-28 | A book marked as mine by mistake can be put back with a quiet "I don't have it", and the last volume can be taken away if it is not out yet. |
| 2026-12-28 | Open Library gets a contact address with each question. It is in `local.properties` and never in the repository. |
| 2026-12-28 | AniList is left out, because its terms seem to forbid use in apps like this one. Open Library is the only source. |
| 2026-12-28 | Shelf may use the camera permission, for scanning barcodes. Pictures are not stored or sent. |
| 2026-12-28 | No ML Kit, because it sends usage metrics to Google and that cannot be switched off. The screenshot reader is left out, so there is no "Read screenshots" button and Shelf takes only links and text from the share menu, not images. |
| 2026-12-28 | Books to buy are no longer empty outlines. The shelf shows their cover, or the colour of it, faded and nearly grey. `SPEC.md` says so now. The pictures in `docs/design/` still show the old look. |
| 2026-12-28 | No spine photos. A spine gets its colour from the cover. This replaces step `v0.11` in the build order. |
| 2026-12-28 | Shelf may show notifications, for the monthly backup reminder only. |
| 2026-12-29 | The reminder does without the permissions to start with the phone and to keep it awake. After a restart, it goes on once Shelf has been opened. |
| 2026-12-29 | The page of a series shows its cover. A cover for every volume, and a larger picture when I tap the cover, wait until after version 1. |

Note to the starter covers: the app has their cover numbers built in, so it sends only those numbers, not the titles and authors.
