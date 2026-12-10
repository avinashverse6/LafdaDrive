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

## Tech stack

- Kotlin, Jetpack Compose, Material 3
- MVVM + Hilt (dependency injection)
- Room + SQLCipher (encrypted local database)
- EncryptedSharedPreferences, BiometricPrompt
- Storage Access Framework + DocumentFile (read-only folder access)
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
│   ├── FileStore.kt          # private file storage (attachments/photos)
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
