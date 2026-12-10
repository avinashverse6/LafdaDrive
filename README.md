# LafdaDrive

A personal, **fully offline** Android organiser for recording details of
online drama/disputes ("lafda") and the people involved in them.

Everything stays on your device: there is **no server, no account, no
network access and no analytics** in this app. The database is encrypted
at rest and the app can be protected with a PIN or biometrics.

> **Use fake data only.** Do not enter real phone numbers, addresses,
> school details or anything you would not want stored on a phone.
> LafdaDrive deliberately has no fields for phone numbers, addresses or
> school details.

## Features

- **Lafda records** — title, date, status (ongoing / resolved / archived),
  summary and tags.
- **Profiles** — name, nickname, social-media link and photo for each
  person involved. Profiles and lafdass are linked many-to-many.
- **Attachments** — screenshots/photos, videos, audio, links and
  plain notes, shown in a **date-wise timeline** on the Lafda detail
  screen.
- **Search & tags** — full-text search over title/summary/tags plus
  tag filter chips.
- **Share-sheet target** — share images, videos, **audio** (e.g. a
  WhatsApp voice note) or links from any app straight into a Lafda
  ("Add to LafdaDrive").
- **Import audio** — pick any audio file with the system file picker
  (`audio/*`) and attach it to a Lafda. It is copied into private
  storage, SHA-256 hashed, deduplicated, and plays back in the timeline
  with its name and duration.
- **Import call recordings** — grant your dialer's recordings folder
  **once** through the Storage Access Framework. LafdaDrive lists the
  audio files in it, newest first, with name, date, duration and size,
  and attaches one to a chosen **Lafda or Profile** with a single tap.
  Read-only: originals are never moved, renamed or deleted.
- **Optional "record via mic"** — speakerphone capture as a foreground
  service with an ongoing notification. Quality is **not guaranteed**;
  this is not call-audio capture.
- **Per-record folders** — every attachment is filed under a folder for
  its record, with one sub-folder per type, so the app's storage is
  browsable and exportable (see [Storage layout](#storage-layout)).
- **Folder view & filters** — detail screens have filter chips (All,
  Screenshots, Videos, Voice notes, Call recordings, Links) with counts.
- **Export** — pick any folder with the Storage Access Framework and the
  whole structure is copied there, with a warning first.
- **Integrity & duplicates** — every file attachment is hashed with
  **SHA-256** when added; duplicates are detected and skipped.
- **PIN lock** — the PIN is never stored. It is hashed with
  **PBKDF2-HMAC-SHA256** (random salt, 200,000 iterations); salt and hash
  live in **EncryptedSharedPreferences**. **BiometricPrompt** (fingerprint/
  face) works as an alternative unlock.
- **Encrypted database** — Room is encrypted with **SQLCipher**; the
  passphrase is generated randomly and stored in EncryptedSharedPreferences
  (Android Keystore-backed).

## Recording: what it can and cannot do

LafdaDrive has **no** accessibility service, **no** call-audio capture
hack, and requests **no** `READ_PHONE_STATE`, `READ_CALL_LOG` or any call
log permission.

Instead:

| Method | How it works |
| --- | --- |
| Import audio | System file picker, `audio/*`. Any audio file from anywhere. |
| Import call recordings | One SAF folder grant. Files are read from that folder only. |
| Record via mic | Foreground service recording what the microphone hears on speakerphone. |

Normal Android apps **cannot** capture the call uplink audio. "Mic mode"
records the microphone while you are on speakerphone, so the other
person's voice is picked up through the air and quality depends on the
device, the room and the call volume.

### Consent notice

Before any call-recording feature can be used, a **one-time notice** is
shown and must be accepted. It states plainly that:

- recording someone without their knowledge or consent is illegal in
  many countries and may be a criminal offence;
- LafdaDrive never starts recording on its own;
- the feature is for personal records only, and only where recording is
  lawful for you.

The notice is shown once, before the first use, and it is never skipped
silently: declining it returns you to the previous screen and nothing is
recorded.

## Storage layout

All files live in app-private storage, in a folder per record with a
sub-folder per type:

```
files/lafdas/<lafdaId>_<safe-title>/
    screenshots/  videos/  voice_notes/  call_recordings/  links/
files/profiles/<profileId>_<safe-name>/
    screenshots/  videos/  voice_notes/  call_recordings/  links/
```

- Folders are created automatically on first use.
- The **id is what identifies** a folder; the title is cosmetic. Renaming
  a Lafda or Profile renames the folder in place (matched by the `id_`
  prefix) and rewrites the stored paths of its attachments in the same
  step, so nothing is orphaned. If the rename itself fails, both the
  folder and the stored paths are left untouched.
- Titles are sanitised to `[a-z0-9-_]`, which removes `/`, `\`, `..` and
  control characters, so a crafted title cannot escape the storage root.
- Every new attachment - picker, share sheet, call-recording import and
  mic recording - is routed into the matching sub-folder by type.

**Links are not files.** They stay canonical in the database; a small
`.txt` (URL, title, date) is also written into `links/` so an exported
folder is still readable without the app.

## Importing existing files (v2 -> v3)

Upgrading from the old flat `files/attachments/` layout moves every file
into the new folders inside the Room migration:

1. the file is moved to its record/type folder,
2. its SHA-256 is recomputed **at the destination** and compared with the
   digest stored in the database,
3. the row's path is updated **only if the digests match**.

If anything fails - the source is missing, the digest differs, the move
errors - the old file is kept and the row keeps its old path. The legacy
folder is deleted only once it is empty. The migration is idempotent and
is covered by tests in `Migration2to3Test`.

## Export

"Export" on a Lafda or Profile detail screen copies the same folder
structure to a destination you choose with the Storage Access Framework.
A confirmation is shown **first**, because exported copies are plain
files outside app-private storage:

- not protected by the PIN/biometric lock,
- not encrypted,
- readable by any app with access to that folder,
- possibly included in device or cloud backups.

Every exported file is read back and its SHA-256 compared with the
source, so a silently truncated copy is reported rather than trusted.

## Tech stack

- Kotlin, Jetpack Compose, Material 3
- MVVM + Hilt (dependency injection)
- Room + SQLCipher (encrypted local database)
- EncryptedSharedPreferences, BiometricPrompt
- Storage Access Framework + DocumentFile (read-only folder access)
- Room migrations that move files, verified by SHA-256
- AndroidX MediaMetadataRetriever for audio duration
- min SDK 26, target/compile SDK 34

## Project structure

```
app/src/main/java/io/github/avinashverse6/lafdadrive/
├── LafdaDriveApp.kt          # @HiltAndroidApp
├── MainActivity.kt           # launcher (FragmentActivity for biometrics)
├── ShareActivity.kt          # share-sheet target
├── di/AppModule.kt           # Hilt: prefs, SQLCipher DB, DAOs
├── data/
│   ├── storage/              # per-record folders, migration, export
│   │   ├── StoragePaths.kt   # folder names + path-traversal safety
│   │   ├── AttachmentStorage.kt # creates and writes the folder tree
│   │   ├── FolderExporter.kt # SAF export with SHA-256 verification
│   │   ├── Migrations.kt     # v2 -> v3 file move + schema migrations
│   │   └── LinkFileContent.kt# .txt mirror of each link
│   ├── AudioSourceStore.kt   # persisted SAF folder grant (read-only)
│   ├── CallRecordingScanner.kt # lists audio in the granted folder
│   ├── local/                # Room entities, DAOs, AppDatabase, converters
│   └── repository/           # Lafda / Profile / Attachment repositories
├── recording/                # mic foreground service + consent gate
├── security/PinManager.kt    # PBKDF2 PIN hashing & verification
├── util/                     # SHA-256, tags, dates, image loading
└── ui/
    ├── theme/                # Material 3 theme
    ├── navigation/           # NavGraph + routes
    ├── lock/                 # PIN / biometric lock screen
    ├── lafda/                # list, detail (timeline), add/edit
    ├── profile/              # list, detail, add/edit
    ├── recording/            # call-recording importer + consent notice
    ├── export/               # export confirmation + view model
    ├── share/                # share-target picker
    └── components/           # attachment item (image/video/audio/link/note)
```

## Build steps

Requirements: JDK 17 and the Android SDK (platform 34).

```bash
# 1. Clone
git clone https://github.com/avinashverse6/LafdaDrive.git
cd LafdaDrive

# 2. Point Gradle at your SDK (or set ANDROID_HOME)
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# 3. Build & install on a device/emulator
./gradlew assembleDebug
./gradlew installDebug
```

Or open the project in Android Studio and run the `app` configuration.

Unit tests: `./gradlew testDebugUnitTest`

## Privacy note

- **Data stays on the device.** No server, no sync, no network calls,
  no analytics, no crash reporting.
- Attachments and photos are stored in the app's private internal
  storage only.
- The Room database is SQLCipher-encrypted; the PIN is PBKDF2-hashed
  and never stored in plain text.
- Cloud backups of the database, attachments and secrets are excluded
  (see `res/xml/backup_rules.xml`).
- **Use fake data only** — never store real phone numbers, addresses or
  school details.

## License

GPL-3.0-or-later. See [LICENSE](LICENSE).
