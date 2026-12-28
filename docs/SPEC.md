# Shelf: what to build

## Why this app exists

I find books in reels and posts, take a screenshot, and forget why. Three years later it is just a photo in my album. Shopping lists do not help, because items get delisted. I also own a lot of books and sometimes nearly buy one twice.

So the app must do three things well:

1. Catch a book in seconds, **with the reason I wanted it**.
2. Tell me in a bookshop whether I already own it, down to the volume.
3. Look like a real bookshelf that I enjoy opening.

Physical books only. The working name is **Shelf** and the package name is `app.shelf.books`. Ask me once, before `v0`, whether I want others.

## The design files

- `docs/design/*.png`: the approved design at 390 x 844. Treat the numbers as dp.
- `docs/design/prototype.html`: the prototype's source. It will not run by itself, but its logic and measurements are exact. Use it as a reference, not as code to port line by line.
- The art of waves and a sun in the pictures is a **placeholder** for books with no cover. *Lantern Street*, *Iron Tide*, *The Quiet Swordsmith*, *Library Dragon*, *Moon Courier* and the two textbooks are invented samples. **Do not ship them.**

## Data

### Book

One row for each title **in one language**.

| Field | Notes |
|---|---|
| `id` | |
| `title`, `author` | Author may be empty |
| `category` | Free text, never a fixed list. Empty shows as "Unsorted" |
| `subCategory` | Optional free text |
| `language` | Optional. Matters when I own a title in more than one |
| `isSeries` | Has volumes |
| `volumesOut` | Series only: how many are out so far |
| `owned` | Single books only. A series is owned when it has at least one volume |
| `isGift` | A copy I want to buy for someone else |
| `why` | Why I bought it, or want it |
| `opinion` | Optional |
| `rating` | 0 to 5, where 0 is unrated |
| `link` | The reel or post |
| `isbn` | Single books only |
| `coverPath`, `spinePath` | Files in the app's private storage |
| `spineColor`, `spineTextColor` | Taken from the cover |
| `pageCount` | Optional, sets how thick the spine is |
| `createdAt`, `updatedAt` | |

### Volume

`bookId`, `number`, `owned`, `isbn` (optional), `spinePath` (optional). The pair `bookId` and `number` is unique.

Two languages of a series are two books with the same title. They share one row on the shelf and are linked on the series page.

### Matching titles

To compare titles, make them lower case, remove a leading "the", and remove everything except letters and digits **of any script**. Japanese titles must work. Categories and sub-categories match without regard to case, so typing "manga" joins the existing "Manga".

### Starter books

On first launch, add these 26 real books. All are **to buy**: not owned, unrated, with an empty reason. Reasons and ratings in the pictures are samples, so do not copy them. If I delete one, it must never come back.

| Category | Sub-category | Books |
|---|---|---|
| History | | The Gallic War (Julius Caesar), The Histories (Herodotus) |
| Novels | Classics | Emma (Jane Austen), Great Expectations (Charles Dickens), Middlemarch (George Eliot), Moby-Dick (Herman Melville), Notes from Underground (Fyodor Dostoevsky) |
| Novels | Gothic | Dracula (Bram Stoker), Frankenstein (Mary Shelley), Jane Eyre (Charlotte Brontë), Wuthering Heights (Emily Brontë) |
| Novels | Modernist | Dubliners (James Joyce), The Trial (Franz Kafka) |
| Novels | Science fiction | The Time Machine (H. G. Wells) |
| Philosophy | | Beyond Good and Evil (Friedrich Nietzsche), Ethics (Baruch Spinoza), Meditations (Marcus Aurelius), The Republic (Plato), Tao Te Ching (Laozi), Walden (Henry David Thoreau) |
| Science | | Micrographia (Robert Hooke), On the Origin of Species (Charles Darwin), Opticks (Isaac Newton), Relativity (Albert Einstein) |
| Strategy | | The Art of War (Sun Tzu), The Prince (Niccolò Machiavelli) |

Fetching their covers is optional and happens quietly. The app must be fully usable if it fails.

## Moving around

Three tabs, in this order: **Shelf, Add, Search**.

- A floating pill at the bottom switches between them. One dark marker glides to the active tab. Content fades out behind the pill.
- Swiping sideways also changes tab, and the next tab slides in under the finger.
- A swipe that starts on a row that can scroll sideways scrolls that row. It never changes tab.
- Once a title is typed on Add, swiping is off and the pill gives way to the Save button. What I typed stays until I save or cancel, even if the app is closed.
- Book page, Settings, Scan, Screenshots and Spine photo open over the tabs. System back and predictive back work everywhere.
- Returning to the shelf keeps my scroll position and which shelves are closed, also after a restart.

## Shelf

See `01-shelf.png`, `02-manga.png`, `03-collapsed.png`, `04-covers.png`, `11-dark.png`.

**Levels.** Category, then sub-category, then series name: for example Manga, Adventure, Iron Tide. Each level has a heading and collapses by itself. The sub-category level only appears in categories that use it; books without one go last, under "Other". The series level comes from the title, so there is nothing to fill in.

**Order.** Everything is A to Z at every level, ignoring a leading "The". "Unsorted" is last. The one exception is the face-out book.

**Rows.** One group, one full-width row. Never put two groups side by side. If a row is too wide, it scrolls sideways and runs to the screen edge.

**Single books, as spines**

- Natural width 39 to 50 dp, from the page count if known, otherwise a fixed value derived from the id so it never changes. Height 150 to 190 dp. The gap is 2 dp.
- The title runs down the spine from the top, with the author's surname at the foot if it fits.
- If the row has room, widen the spines by up to 1.4 times.
- If at least 78 dp is still free, turn one book **face-out** at the end of the row, 118 x 174 dp. Prefer one with a reason, then an owned one, then the best rated.
- If at least 96 dp is free beside it, show its reason there in grey, like a staff note in a bookshop. If there is a small gap instead, let the last book lean on its neighbour by up to 8 degrees.

**Books to buy** show their own cover, but faded: pale and nearly grey, with a dashed edge. Their spines have the faded colour of the cover. When I buy one, the full colour comes in. The page of a book always shows the real cover.

**Series rows**

- Heading: the series name, then the count, such as "3 of 22". With two languages: "EN 8 of 14, JA 3 of 14".
- Volumes stand side by side, 20 to 30 dp wide and 144 dp high, numbered at the foot. One picture runs across all of them, so a missing volume leaves a faded piece in it.
- Show volumes up to the highest I own, plus the next one. Missing ones are faded, with a dashed edge.
- Two languages stand in the same row, each with its name in small vertical text.
- If there is room, show the reason beside the volumes.

**Collapsed** groups become a thin strip in the colours of their books.

**Header:** the title "My books", a switch between Spines and Covers, a button that closes or opens all shelves, and Settings. Do not show totals for owned and to-buy books. I removed them on purpose.

**Covers view:** the same groups, as a grid of three covers per row. A series is one cover with its count.

**Letters down the side:** a strip of the letters that exist. Tap or slide to jump to a category. It is off by default, can be switched on in Settings, and turns itself on past 15 categories. It must not cover the arrows or books.

**After a save,** the shelf scrolls to that book only if it is off screen, and the book makes one small hop.

## Book page

See `05-book.png`.

Cover, title, author, stars (owned books only, with a word such as "Really liked it"), "Why I bought it" or "Why I want it", "My opinion (optional)" (owned books only), "Reel or post link" with an Open button, Category, Sub-category, Language, and Spine.

**Saving.** Everything I change on this page is a draft until I save it.

- No changes: the bottom button says "Everything is saved" and is quiet. For a book to buy it says "I bought it" instead.
- Unsaved changes: it says "Save changes".
- After a successful save it turns green and says "Saved" for about 0.7 seconds. Then the page **closes by itself** and returns to where I came from.
- If the save fails, stay on the page, keep my text, and say what happened.
- Leaving with unsaved changes asks: Discard or Save.
- "I bought it" and "I got volume 6" save at once and offer Undo.
- An unfinished draft survives the app being killed.

**Remove** is at the top right, away from Save. It works at once and offers Undo.

## Series page

See `06-series.png`.

Title, author, a language switch if there is more than one, the picture across all volumes, the count and gaps ("8 of 14, missing 6"), then a grid of volume numbers to tick, seven per row. The next one to get is highlighted. "+ new" adds a volume when one comes out. Below are the same fields as the book page. The bottom button says "I got volume 6" when nothing is unsaved.

## Add

See `07-add.png`, `08-add-series.png`.

- Two large buttons at the top: "Scan barcode" and "Read screenshots".
- Title, with suggestions from the lookup as I type. Then "Series with volumes", "I already have it", the reason, link, category, sub-category and language.
- Category and sub-category are filled in from the book data, and I can change them. Tell me if the category will start a new shelf.
- For a series, replace "I already have it" with "Volumes I have" and "Out so far". Accept `1-5, 7`, spaces, and an en dash. Leaving it empty means none yet. Explain mistakes next to the field: "Write volumes as numbers, like 1-5, 7."
- **Already own it:** show "You already own this" as soon as the title matches, and block saving, unless I mark it as a gift. A gift goes on the to-buy list and leaves the list when bought.
- **Already collect it:** offer to open the series, or to fill in another language.
- Only a title is required. Everything must work with no connection.

## Search

See `09-search.png`. The heading is "Do I have it?".

- Matches title, author, category, sub-category and language as I type.
- "to buy" lists every book to buy, and every series with volumes still to get.
- **Volume questions:** "lantern 6", "lantern vol 6" and "lantern #6" answer directly: "You have volume 6" or "You don't have volume 6", with a button "I got volume 6". If I have it in one language only, say so: "You have 9 in English, not in Japanese".
- A title that ends in a number must still be found as a title.
- No match: "Not in your books", with a button to add it.

## Lookup

- Online only while I am adding a book, or when I ask for details again.
- **Open Library** for books, by ISBN, title or author. Send a User-Agent with the app name and a contact address. Ask me for the address, and keep it out of the repository.
- **AniList** (GraphQL, no key) for manga and light novels: author, volume count, genres. Volume counts are often missing for running series, so let me type them in.
- Read the current terms and rate limits of both before coding, and follow them. Wait after typing before searching, cache results, and respect "too many requests" answers.
- Do not add a source that needs a key without asking me.
- Results are suggestions. I always confirm.
- **Categories:** raw subjects are messy. Map them to one clear category and at most one sub-category. Reuse a shelf I already have if it fits. Never overwrite one that I set.

## Spines

See `12-spine-photo.png`.

There is no public database of book spines, so:

1. **Automatic.** Take the main colour from the cover and draw the spine with it. Text contrast must be at least 4.5 to 1. With no cover, use the palette and the wave picture.
2. **From a photo.** "Use real spine" on a book: I photograph or pick a picture, crop it, and it becomes the spine.
3. **From one photo of a whole row.** "Use real spines" on a series: I photograph the volumes side by side. Suggest the cut lines, with equal widths as the starting point. I drag any line that is off, and say which volume is first. Manga spines often form one picture, so keep the pieces the same height and cut without gaps.

Shrink photos before storing them. Always allow going back to the automatic spine.

## Getting books in

**Barcode.** Use an open-source on-device reader, such as zxing-cpp. Keep scanning one book after another. For a manga volume, work out the series and the volume number from the result, and let me confirm. Say so if I already own it. Offer typing the ISBN when the camera is refused or fails.

**Sharing into the app.** Shelf appears in Android's share menu for text and links, and for one or several images. A shared link opens Add with the link filled in. A reel link usually does not contain the book's title, so do not pretend to find one. Shared images go to the screenshot reader.

**Screenshots.** Pick several with the system photo picker, which needs no storage permission. Read the text on the device, look for likely titles, and show what was found so I can tick the right ones. Say so when nothing was found. Do not keep copies of the screenshots.

For text recognition use ML Kit with the **bundled** Latin and Japanese models. The images stay on the phone, but ML Kit does send usage metrics to Google. Tell me if there is a supported way to turn that off, and state it plainly in the README's privacy section. Do not use ML Kit for anything else.

## Settings

See `10-settings.png`.

- **Dark mode:** follows the phone until I use the switch.
- **Letters down the side.**
- **Backup:** when the last one was made, "Save a backup", "Restore from a file", and "Remind me every month".
- The version, small, at the bottom.

**Backup file.** One `.zip`, saved where I choose with the system file picker. It holds a JSON file with a format version, plus the cover and spine images. Restoring:

- checks the whole file before touching anything, and rejects damaged files, unsafe paths and absurd sizes;
- shows what is inside and asks before replacing my library;
- keeps a safety copy of the current library, and either succeeds completely or changes nothing;
- keeps reading files made by older versions.

The reminder is off by default. Ask for the notification permission only when I switch it on. Turn off Android's automatic cloud backup, so the library never leaves the phone without me.

## Look

Calm, quiet, and only the books are colourful.

**Font:** Outfit, weights 400, 500 and 600, bundled in the app. Fall back to the system font for scripts it lacks, such as Japanese. Use sp for text sizes.

| Use | Light | Dark |
|---|---|---|
| Background | `#FFFFFF` | `#131315` |
| Text, main button | `#17171A` | `#F2F2F4` |
| Fields | `#F0F0F2` | `#26262A` |
| Secondary text | `#5C5C62` | `#B3B3BB` |
| Thin lines | `#E6E6EA` | `#2F2F34` |
| Shelf line | `#C9C9CF` | `#3F3F47` |
| Dashed outlines | `#9A9AA3` | `#74747D` |
| Remove, errors | `#B02C12` | `#FF9A82` |
| Focus ring | `#1F3FBF` | `#B9D3EE` |

Fixed colours: mustard `#E3B04B` (next volume, scan), sky `#B5CCE3` (screenshots, Open), brick `#B24B35` (you already own this), green `#37664F` (saved).

Spine palette when there is no cover, as background and text: `#2F4A9E` white, `#E3B04B` dark, `#B24B35` white, `#B5CCE3` dark, `#2B2B31` white (`#45454D` in dark mode), `#E4B3BA` dark, `#37664F` white, `#D9D5CC` dark. The wave and sun colours that go with them are in `HUES` in the prototype.

**Sizes:** 20 dp side margins, headings 32, categories 19, sub-categories 16, series names 17, body 16 to 17, nothing below 12. Main buttons are 56 dp high and fully rounded, fields 50 dp with 12 dp corners, the pill 66 dp high.

**Motion:** short and quiet. Tabs slide, the marker glides, shelves open smoothly, the saved book hops once. No decoration beyond that. Respect Android's "remove animations" setting.

**App icon:** three book spines sharing one picture, in `docs/design/icon/`. Build an adaptive icon: background colour `#E3B04B`, `ic_launcher_foreground.xml` as the foreground, and `ic_launcher_monochrome.xml` for themed icons. The drawings are 108 x 108 dp and fit the safe zone. `app-icon-512.png` is for the README and any store page. Replace every default Android icon, and use the same mark on the splash screen. Do this in `v0.1`.

**Leave out:** trading cards, foil, carousels, reading progress, lending, statistics, e-books. We tried or discussed these and decided against them.

## Accessibility

- Touch targets of at least 48 dp. Thin spines in a series open as one target.
- TalkBack reads a spine as "Emma, Jane Austen, owned", and a series as "Lantern Street, English, 8 of 14 volumes, missing 6".
- Owned and to-buy must differ by more than colour. The dashes do this.
- Works at 200% text size, in landscape, on small phones and on large screens.
- Draws edge to edge, clear of the system bars and the keyboard.

## Tests

Unit tests at least for: title matching including Japanese, volume parsing (`1-5, 7`, `5-1`, `0`, `x`, empty), gaps and next volume, volume questions in search, duplicates with languages and gifts, sort order, the row layout rules, migrations, and backup round trips including damaged files.

Interface tests at least for: save, close and return; unsaved changes; buying with Undo; and swiping on a wide row against swiping between tabs.

## Checklist before v1

On a real phone running Android 16 or later:

1. Install fresh: 26 books, all to buy.
2. Turn on flight mode. Add a book by hand, edit it, search for it.
3. Add a series with `1-5, 7`. The gap at 6 shows on the shelf, on its page and in search.
4. Add the same series in a second language. Search for a volume I have in only one.
5. Try to add a book I own. Then add it as a gift.
6. Edit a book, save, and see it close and land in the right place.
7. Edit a book, kill the app, reopen it: the draft is still there.
8. Share a reel link and a screenshot into the app from another app.
9. Scan three books in a row, one of which I already own.
10. Photograph a row of volumes, move a cut line, and use the result.
11. Back up, uninstall, reinstall, restore: everything is back, images included.
12. Try to restore a damaged file. It is refused and nothing changes.
13. Repeat the main screens in dark mode, at 200% text, and with TalkBack.
14. Scroll the shelf with 1,000 test books. It stays smooth.
