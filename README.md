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

## Only in CardPlus

These are the parts of this app that AnkiDroid does not have. Everything else comes from AnkiDroid.

- **Quiz tab**: builds a multiple choice quiz from a deck's cards, with a question count and a choice
  of practice or timed exam.
- **Saved quizzes**: a quiz you import is kept with your answers and the questions you flagged, so
  you can reopen, rename, restart or delete it later, and the Quiz screen shows how far you got in
  each one.
- **Retry and review**: after a quiz you can retry the questions you missed, look at the ones you
  flagged, and turn the missed ones into flashcards in a deck.
- **Quiz import**: reads a quiz from a plain text file (`Q:`, `A:` to `F:`, `Answer: B`), including
  questions with more than one correct answer.
- **Home dashboard**: a header on the home screen with your daily goal, how many cards you studied
  today and your streak, which collapses to a single line as you scroll.
- **Editable daily goal**: change the goal from the header, and the progress bar and streak follow it.
- **Start button**: names the deck it will open and how much is due in it, or says that nothing is due.
- **Quick add sheet**: the add button opens a sheet with New card, New deck and Import, and the new
  card form writes a Basic note to the selected deck without going through the full editor.
- **AI card and quiz generator**: builds cards or a quiz from a PDF, Markdown or text file, using your
  own key and the provider you pick.
- **Back up to a folder**: writes the deck you choose and your quizzes into a folder you pick, and
  restores the quizzes without replacing one you already have.
- **Two-button review**: a setting that shows only Again and Good once the answer is revealed.
- **Edit HTML**: a button on each note editor field that shows or hides the raw HTML tags of that field.
- **Reviewer layout**: count chips in the top bar, an ease dock with rounded pills, and a dock that
  gives space back to the card on short screens such as landscape or split screen.
- **New visual design**: card-style deck rows with count chips, placeholder rows while the deck list
  loads, and the CardPlus colours and shapes across the home screen, deck list, reviewer, note
  editor and the remaining screens.
- **Security work**: card links are checked against a URL policy before the reviewer opens them, media
  you pick for a note is validated before it is read, and logs and debug information are scrubbed
  before you copy them.
- **No analytics or crash reporting**: the opt-in dialog, the crash report endpoint and the analytics
  ID are gone, and no setting turns them back on.

## What the app does

CardPlus carries the AnkiDroid feature set: spaced repetition scheduling including FSRS, decks and
subdecks, the note editor with text, images and audio, statistics, night mode, text-to-speech,
AnkiWeb sync, `.apkg` import and export, and the AnkiDroid API that lets other apps add cards.

## Quiz mode

The Quiz tab takes a deck and builds multiple choice questions from it: a card's answer becomes the
right option and other cards in the deck supply the wrong ones, and cloze cards are turned into a
question with the cloze removed. A deck needs at least four cards with different answers before it
can make a quiz.

You pick how many questions you want and whether it is a practice quiz or a timed exam. During the
quiz you can flag a question and go back and forth between questions. At the end you see the score
and the questions you missed, and you can retry the missed ones, review the flagged ones, or add the
missed questions to a deck as new cards. Adding cards asks first, because it writes to your
collection.

A quiz you import is saved in the app's private storage, so the Quiz screen lists it with how far you
got and a progress bar, and you can reopen it, rename it, restart it or delete it. A quiz built from
a deck is not added to that saved list. A running quiz keeps its questions, the option order and your
place across rotation, split screen and the app being killed.

Quiz files are plain text. Questions are separated by a blank line:

```
Q: Capital of France?
A: Berlin
B: Paris
C: Rome
Answer: B
```

Choices go from `A` to `F`, and `Answer:` takes a letter, a number or the text of the choice. For
more than one correct answer, separate them with commas: `Answer: A,C`.

## AI card and quiz generator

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

## Back up to a folder

**More, then Back up to a folder** writes two things into a folder you pick with the system file
picker:

- the deck you choose, or the whole collection, as `<deck>-<timestamp>.apkg`
- your quizzes and their progress as `cardplus-quizzes-<timestamp>.zip`, a zip holding a manifest
  and the quiz and meta files

The folder grant is persisted, so the choice survives a restart, and the screen shows where the last
backup went. CardPlus uploads nothing. Restore reads a backup back in and never replaces a quiz you
already have with different content: the incoming quiz is saved under a new id, both are kept, and
the result line says how many arrived as new copies.

Google Drive backup is not part of this fork. It is not built.

## Home screen and note editor

The header card shows the daily goal, the number of cards you studied today and your streak. The
streak counts a day until Anki's 4 AM rollover and stays alive if you studied yesterday. Tapping the
goal opens a field to change it. When you scroll the deck list the header collapses to a one-line
pill so the decks get the space.

The add button opens a sheet with New card, New deck and Import. New card is a short form with a
front and a back; it adds a Basic note to the deck you have selected, keeps your text if the add
fails, and offers to add another or to open the full note editor.

In the note editor each field has a button that switches that field between its formatted text and
its raw HTML, for when you need to fix a tag by hand.

## Reviewer

The top bar shows the new, learning and review counts as chips. After you reveal the answer the ease
buttons sit in a dock of rounded pills. On a short window, such as a phone in landscape or a split
screen, the dock is capped at about half the window height so the card keeps room to be read.

If you turn on **Two-button review** in More, only Again and Good are shown after the answer is
revealed.

## Security work

- Card content links are checked against a URL policy before the reviewer opens them, and WebView
  access is restricted.
- Media picked for a note is validated before it is read, which blocks path traversal and access to
  the app's private storage.
- Debug information and logs are scrubbed before you copy them to the clipboard.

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
