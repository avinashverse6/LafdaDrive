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
- **Attachments** — screenshots/photos, videos, voice notes, links and
  plain notes, shown in a **date-wise timeline** on the Lafda detail
  screen.
- **Search & tags** — full-text search over title/summary/tags plus
  tag filter chips.
- **Share-sheet target** — share images, videos or links from any app
  straight into a Lafda ("Add to LafdaDrive").
- **In-app voice recording** — record voice notes with the microphone.
- **Integrity & duplicates** — every file attachment is hashed with
  **SHA-256** when added; duplicates are detected and skipped.
- **PIN lock** — the PIN is never stored. It is hashed with
  **PBKDF2-HMAC-SHA256** (random salt, 200,000 iterations); salt and hash
  live in **EncryptedSharedPreferences**. **BiometricPrompt** (fingerprint/
  face) works as an alternative unlock.
- **Encrypted database** — Room is encrypted with **SQLCipher**; the
  passphrase is generated randomly and stored in EncryptedSharedPreferences
  (Android Keystore-backed).

## Tech stack

- Kotlin, Jetpack Compose, Material 3
- MVVM + Hilt (dependency injection)
- Room + SQLCipher (encrypted local database)
- EncryptedSharedPreferences, BiometricPrompt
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
│   ├── local/                # Room entities, DAOs, AppDatabase, converters
│   └── repository/           # Lafda / Profile / Attachment repositories
├── security/PinManager.kt    # PBKDF2 PIN hashing & verification
├── util/                     # SHA-256, tags, dates, image loading
└── ui/
    ├── theme/                # Material 3 theme
    ├── navigation/           # NavGraph + routes
    ├── lock/                 # PIN / biometric lock screen
    ├── lafda/                # list, detail (timeline), add/edit
    ├── profile/              # list, detail, add/edit
    ├── share/                # share-target picker
    └── components/           # attachment item, voice recorder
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
