<img src="AnkiDroid/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="72" align="right" alt="CardPlus">

# CardPlus

CardPlus is a flashcard app for Android built on spaced repetition. You review cards at the
intervals that make them stick, and the app works those intervals out from how you answer. Your
decks, notes, media and review history stay on your device.

It is an independent, unofficial fork of [AnkiDroid](https://github.com/ankidroid/Anki-Android),
which is a port of [Anki](https://apps.ankiweb.net/) to Android. CardPlus is not affiliated with,
endorsed by or sponsored by the AnkiDroid project, Anki or Ankitects Pty Ltd.

- Package name: `com.mahmoudtarek.cardplus`. Debug builds install beside it as
  `com.mahmoudtarek.cardplus.debug`.

## What the app does

CardPlus carries the AnkiDroid feature set: spaced repetition scheduling including FSRS, decks and
subdecks, the note editor with text, images and audio, statistics, night mode, text-to-speech,
AnkiWeb sync, `.apkg` import and export, and the AnkiDroid API that lets other apps add cards.

## What this fork adds

### AI card and quiz generator

Choose a PDF, Markdown or text file and ask for cards or a quiz. CardPlus extracts the text and
sends it to the provider you picked, with your own key:

- Google Gemini
- any OpenAI-compatible service (the default address is `https://api.openai.com/v1`)
- a local or self-hosted model server on your own network, such as Ollama or LM Studio

Cloud providers must use `https://`. Plain `http://` is accepted only for a server on your own
network, and you confirm that host once. The key is encrypted with an Android Keystore key and kept
out of app backups. Every generated item can be unchecked before you save, and "Report this output"
opens a prefilled GitHub issue in your own browser so you can edit or cancel it. The app sends
nothing by itself.

### Back up to a folder

**More, then Back up to a folder** writes two things into a folder you pick with the system file
picker:

- the deck you choose, or the whole collection, as `<deck>-<timestamp>.apkg`
- your quizzes and their progress as `cardplus-quizzes-<timestamp>.zip`, a zip holding a manifest
  and the quiz and meta files

The folder grant is persisted, so the choice survives a restart, and the screen shows where the last
backup went. CardPlus uploads nothing. Restore reads a backup back in and never replaces a quiz you
already have with different content: the incoming quiz is saved under a new id, both are kept, and
the result line says how many arrived as new copies.

### Security and reviewer layout

- Card content links are checked against a URL policy before the reviewer opens them, and WebView
  access is restricted.
- Media picked for a note is validated before it is read, which blocks path traversal and access to
  the app's private storage.
- Debug information and logs are scrubbed before you copy them to the clipboard.
- The reviewer answer area adapts to short screens, so a phone in landscape keeps the buttons and
  the answer visible together.

Google Drive backup is not part of this fork. It is not built.

## Build and run

What you need:

- JDK 21
- the Android SDK with platform 37 (`compileSdk 37`, `minSdk 24`, `targetSdk 36`); Android Studio
  installs it for you
- nothing else for Gradle: the wrapper in the repo pins 9.8.0

```sh
git clone https://github.com/mahm0udtarek/CardPlus.git
cd CardPlus
./gradlew :AnkiDroid:assembleFullDebug
```

The APK is written to `AnkiDroid/build/outputs/apk/full/debug/`: one file per ABI plus a universal
APK. For an arm64 device that is `AnkiDroid-full-arm64-v8a-debug.apk`. Install it on a connected
device with:

```sh
adb install -r AnkiDroid/build/outputs/apk/full/debug/AnkiDroid-full-arm64-v8a-debug.apk
```

The other commands the workflows use:

```sh
./gradlew :AnkiDroid:assemblePlayDebug   # Play flavor
./gradlew testFullDebugUnitTest          # unit tests
./gradlew ktlintCheck                    # code style
```

`.github/workflows/build.yml` builds the debug APK on every push to `main` and on manual dispatch,
and uploads it as the `CardPlus-arm64` artifact. `.github/workflows/cardplus-play-build.yml` builds
the Play flavor and checks the merged manifest for the package id, the content provider authorities
and the permission list.

## Privacy

CardPlus has no accounts of its own, no developer-run server, no analytics and no crash reporting.
What leaves the device is what you send yourself: your AnkiWeb account, and the AI provider you
choose. The policy is at https://mahm0udtarek.github.io/CardPlus/privacy and in
[`docs/privacy.md`](docs/privacy.md).

## License

CardPlus is free software under the GNU General Public License v3.0, the licence AnkiDroid uses. The
full text is in [`COPYING`](COPYING), and each source file carries its own license header.

- [GPL-3.0](COPYING) for the app
- [AGPL-3.0](https://github.com/ankitects/anki/blob/main/LICENSE) for the parts of the back end
  inherited from Anki
- [LGPL-3.0](https://github.com/ankidroid/Anki-Android/blob/main/api/COPYING.LESSER) for the
  AnkiDroid API library in `api/`

If you distribute a modified CardPlus, the GPL asks you to publish your version under the same
license.

## Credits

CardPlus exists because of the [AnkiDroid](https://github.com/ankidroid/Anki-Android) project and
its contributors, and because of Anki and the AnkiWeb sync service from
[Ankitects Pty Ltd](https://apps.ankiweb.net/). The translations that ship with CardPlus were made
by the AnkiDroid community through the
[AnkiDroid Crowdin project](https://crowdin.com/project/ankidroid); this fork does not run a
translation project of its own, so translation fixes belong upstream.

## Trademarks

"Anki", "AnkiDroid" and the Anki logo are trademarks of their respective owners, and are used here
only to say what this app is compatible with. CardPlus is not affiliated with, endorsed by or
sponsored by AnkiDroid, Anki or Ankitects Pty Ltd.

## Issues

Bugs and feature requests go to https://github.com/mahm0udtarek/CardPlus/issues. The
[AnkiDroid user manual](https://docs.ankidroid.org/) describes most of the day to day use of the app
and applies here except where this README says otherwise.
