# Shelf: instructions for Claude

You are building **Shelf**, a personal Android app that organises my physical books, manga and light novels. Read this file at the start of every session. Read `docs/SPEC.md` in full before you write any code: it is the source of truth for what the app does and how it looks. `docs/design/` holds screenshots of the approved design and the source of the clickable prototype.

I am the only user. The app is a tool, not a product: no accounts, no social features, no ads, no analytics.

## Non-negotiables

1. **Everything stays on the phone.** The only network use is looking up a book I am adding. Send only the title, the author or the ISBN, never my library, reasons, ratings or links.
2. **Never lose my data.** Every database change needs a tested migration. Never use destructive migration.
3. **Minimal.** If something on screen has no job, leave it out. Do not add features that are not in the spec. Suggest them to me instead.
4. **Honest states.** Never show "Saved" before the write has succeeded. Never fake progress.
5. **Follow the design.** Match the screenshots for layout, spacing and colour. If the spec and a screenshot disagree, the spec wins.

## Tech

- Kotlin, Jetpack Compose, Material 3 as a base with the custom theme from the spec.
- `minSdk`, `targetSdk` and `compileSdk` at least 36 (Android 16). If a newer stable SDK is out, compile against it and tell me.
- One `app` module. Packages: `data`, `domain`, `ui`, `lookup`, `scan`, `backup`.
- Room for data, DataStore for settings, coroutines and Flow, one ViewModel per screen, a simple manual dependency container (no Hilt unless you can justify it).
- CameraX for the camera, Coil for images, WorkManager for the backup reminder only.
- Look up the current stable version of every library before you add it. Do not rely on memory. Pin versions in `gradle/libs.versions.toml`.
- Every dependency must have a licence compatible with this project's (see Licence).

## Version numbers and commits

Commit after **every** change, using this format:

```
v<version> <what changed, in plain words>
```

The version is `X.Y.Z`:

| Part | Raise it when | Then |
|---|---|---|
| X, major | A complete release, or a change that breaks old data or backups | Y and Z go back to 0 |
| Y, minor | A new feature or a visible improvement | Z goes back to 0 |
| Z, fix | A bug fix, refactor, test, or documentation change | |

**Drop unused zeros from the end only.** A zero in the middle stays, because removing it would change the number.

| Full | Write |
|---|---|
| 0.0.0 | `v0` |
| 1.0.0 | `v1` |
| 1.3.0 | `v1.3` |
| 1.3.2 | `v1.3.2` |
| 1.0.2 | `v1.0.2` |
| 0.10.0 | `v0.10` (this is ten, not one) |

Rules:

- **Before any work, commit the starting state as `v0`:** the untouched project from Android Studio, this file, `docs/`, `.gitignore`, `LICENSE` and a first `README.md`. Check that it builds first. If there is no git repository yet, run `git init` with `main` as the branch.
- One change per commit. Do not bundle a fix with a feature.
- Before each commit: the project builds, the tests pass, and `README.md` is up to date. Never commit broken code.
- Set `versionName` to the same version without the `v`, and `versionCode` to `X * 10000 + Y * 100 + Z + 1`. Keep both in one place.
- Tag each commit with the same version, for example `git tag v0.3`.
- Never rewrite history, never force-push, and never push at all unless I ask.
- Never commit keystores, passwords, `local.properties`, API keys, my database or my backups. Put them in `.gitignore` before `v0`.

## README.md

Create `README.md` at `v0` and keep it true at every commit. Update it in the same commit as the change it describes. It must always contain:

1. The name, one sentence on what the app is, and the current version.
2. Real screenshots from the running app, once there are screens to show. Never present the design pictures in `docs/design/` as the finished app.
3. What it does today. List only what works. Put the rest under "Planned".
4. How to build and install it, with the exact Android Studio, JDK and SDK versions, tested by following the steps.
5. How the code is organised, in a short map of the packages.
6. Privacy: what is stored, what is sent, to whom, and when.
7. How to back up and restore.
8. Credits for data sources, libraries and the font, with their licences.
9. The licence.

Write it for a person who has just found the project. Short sentences, no marketing, no badges that mean nothing.

## Build order

Build in this order. Each step is at least one commit, more if it contains separate changes. After each step, tell me in two or three sentences what works and what I should try on my phone.

| Version | Step |
|---|---|
| `v0` | Starting state |
| `v0.1` | Theme, font, light and dark, the three tabs with swiping and the floating pill |
| `v0.2` | Database, starter books, unit tests |
| `v0.3` | Shelf with single books: spines, face-out book, covers view, collapsing |
| `v0.4` | Series rows: volumes, gaps, languages, name level |
| `v0.5` | Book page and series page, with drafts and Save |
| `v0.6` | Add a book by hand, duplicate warning, gifts |
| `v0.7` | Online lookup of details and covers, spine colours from the cover |
| `v0.8` | Search, including volume questions such as "lantern 6" |
| `v0.9` | Barcode scanning |
| `v0.10` | Sharing into the app, and reading screenshots |
| `v0.11` | Real spines from a photo |
| `v0.12` | Settings, backup, restore, reminder |
| `v0.13` | Polish: accessibility, large text, animation, speed with 1,000 books |
| | **Review by four sub-agents (below), then the fixes as `v0.13.1`, `v0.13.2` and so on** |
| `v1` | Final release build |

If you raise the version for extra commits along the way, carry on from there. The numbers above are a guide; the order is not.

## Review before the final build

**Do not start the `v1` build until this is finished.**

Launch **four independent review sub-agents in parallel**. Each one:

- starts fresh, gets this file, `docs/SPEC.md` and the whole codebase, and does **not** see the other reviewers' findings or your own opinion of the code;
- is read-only: it reports and does not edit;
- reads the whole codebase, with one main focus from the list below, and reports faults outside its focus too;
- tries to prove each fault, by tracing the code or writing a failing test in a scratch copy, instead of guessing.

| Reviewer | Main focus |
|---|---|
| 1. Data | Database, migrations, volume and duplicate logic, drafts and saving, backup and restore, anything that could lose or corrupt my books |
| 2. Interface | Every screen against the spec and screenshots, light and dark, rotation, large text, TalkBack, gesture conflicts, state after the app is killed, speed with 1,000 books |
| 3. Safety | Privacy promises, network calls, permissions, files and images shared into the app, malicious or damaged backup files, exported components, secrets in the repository |
| 4. Code health | Correct coroutine and lifecycle use, error handling, dead code, missing or meaningless tests, dependencies and licences, build setup, README accuracy |

Each finding must give: severity (critical, major, minor), file and line, what goes wrong, the exact steps or input that cause it, and a suggested fix. "Nothing found" is a valid answer. Reviewers must not invent faults to fill a list.

Then you:

1. Merge the four reports and remove duplicates.
2. Check every finding yourself. Reject the wrong ones, and say why.
3. Show me the list: what you accept, what you reject, and the reasons.
4. Fix every critical and major fault, each as its own commit with a test that would have caught it. Fix minor ones if they are quick, and list the rest for me.
5. If you fixed anything critical, have a fresh sub-agent check those fixes.
6. Run the full test suite and the manual checklist in the spec, then make the final build and commit `v1`.

If this environment cannot launch sub-agents, tell me. Do not quietly skip the review or do it as one pass and call it four.

For the release build, ask me to create the signing key in Android Studio. Never create, ask for, or store its password.

## Working with me

- Start by reading the spec, then tell me your plan and any contradiction or gap you found. Ask your questions in one go. After that, get going.
- Decide small things yourself and mention them. Ask me before you change the data model, add a permission, add a dependency that sends data anywhere, or leave something out.
- When something fails, tell me what failed and why. Do not hide it, disable the test, or claim something works that you have not run.
- Say which things you tested on an emulator or phone and which you only compiled.
- I am not an Android expert. Explain steps I have to do myself one at a time.

## Licence

Apache License 2.0. Put the full official text in `LICENSE`. Ask me which name to use in the copyright line. Keep the licence notices of bundled files, such as the Outfit font (SIL Open Font License).
