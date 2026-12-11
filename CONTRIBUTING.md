# Contributing

CardPlus is a personal fork of AnkiDroid with a few features of its own. One person maintains it.
Bug reports, feature ideas and pull requests are all welcome.

CardPlus is not affiliated with the AnkiDroid project. The [README](README.md) says what this fork
is and where it differs.

## Before you start

- Bugs and feature requests go to https://github.com/mahm0udtarek/CardPlus/issues.
- For anything larger than a small fix, open an issue first, so the approach can be agreed
  before you write the code.
- Translation fixes belong upstream. The translations in this fork come from the AnkiDroid Crowdin
  project, and CardPlus does not run a translation project of its own. Report a wrong or missing
  translation at https://crowdin.com/project/ankidroid instead of editing the `values-*` folders
  here, where the fix would not reach the translators and the next translation update from
  AnkiDroid would replace it.
- AI use is covered by [AI_POLICY.md](AI_POLICY.md). A commit message or comment written with an AI
  tool carries an `Assisted-by:` trailer.

## Fork and branch

Work in your own fork or clone, on a branch, and open the pull request against the branch you
branched from. Nothing goes into `main` directly.

```sh
git clone https://github.com/mahm0udtarek/CardPlus.git
cd CardPlus
git switch -c my-change
```

Branch from the branch your change belongs on. The features CardPlus adds and its rebrand live on
`cardplus/rebrand`, which is stacked on the security work in `security/phases-1-3`.

## Build and run

The [Build and run](README.md#build-and-run) section of the README has the JDK, the SDK platform and
the Gradle commands.

## Before you push

```sh
./gradlew ktlintCheck                 # code style
./gradlew testFullDebugUnitTest       # unit tests
./gradlew lintAll lint-rules:test     # Android lint, this repo's lint rules and their tests
```

- ktlint is pinned at 1.8.0 and reads its rules from `.editorconfig`. `./gradlew ktlintFormat` fixes
  most of what it reports.
- `./gradlew installGitHook` installs a pre-commit hook that runs ktlint over the Kotlin files you
  stage.
- Kotlin warnings fail the build. Warnings are errors unless you set `fatal_warnings=false` in
  `local.properties`.

### House rules the checks catch

The repo carries its own Android lint rules in `lint-rules/`, and a few unit tests check conventions
that are easy to miss:

- A stream is opened with `openInputStreamSafe`, not `openInputStream`, so a media read stays inside
  the app's own directories.
- Android lint's KTX checks want `toUri()` in place of `Uri.parse()`, and `edit { }` in place of
  `edit().apply()`.
- Preference keys start with `PREF_`.
- A string used as a preference or menu title carries a matching `maxLength` attribute, so a
  translation that runs long is rejected upstream instead of breaking the layout.
  `PreferenceTitleLengthTest` sets the limits: 41 characters for a preference title, 28 for a menu
  title.
- A new source file starts with a licence header. See [Licence](#licence).
- Tests and fixtures build paths from the app's context instead of hardcoding `/data/` or
  `/sdcard/`.

## Commits

- One concern per commit. A commit that fixes a bug and reformats a file is two commits.
- Each commit should build on its own, so that a bisect lands somewhere useful.
- Keep the history linear. Rebase rather than merge, and force-push your own branch while the pull
  request is open. Merge commits are not accepted.
- A formatting-only change goes in its own commit, and only if it is worth the review noise.
- Subject line: short and imperative, no full stop, for example "Cap the backup menu title at 28
  characters". The body says why the change is needed.

## What CI runs

Every pull request runs these:

| Workflow | What it checks |
| --- | --- |
| Code Quality Checks | `ktlintCheck`, `lintAll`, the lint rules' own tests, the `buildSrc` tests, that the versionCode did not go down, Prettier over the app's JavaScript, and the localization tooling's lint. |
| Unit Tests | The JVM unit tests, on Linux, macOS and Windows. |
| Emulator Tests | The instrumented tests on an Android emulator. |
| Screenshots: Compare | Compares screenshots against a baseline that lives on the base branch. |

Three more run in narrower cases:

- Build debug APK runs on a push to `main` and by manual dispatch, and uploads the arm64 APK as the
  `CardPlus-arm64` artifact.
- CardPlus play build check runs on a push to `cardplus/rebrand` and by manual dispatch. It builds
  the Play flavor and checks the merged manifest for the package id, the provider authorities
  and the permission list.
- CardPlus emulator UI check is manual dispatch only, with a choice of scenarios.

Some of the emulator and screenshot checks fail on this fork for reasons that predate your change.
Before you go looking for a cause in your own diff, run the same workflow on the branch you branched
from and compare.

## Licence

CardPlus is free software under the GNU General Public License v3.0, the licence AnkiDroid uses. The
full text is in [`COPYING`](COPYING). The parts inherited from Anki are under AGPL-3.0, and the API
library in `api/` is under LGPL-3.0.

- A new source file needs a licence header. For Kotlin and Java the first line is
  `// SPDX-License-Identifier: GPL-3.0-or-later`, or `LGPL-3.0-or-later` for the API. For images
  and other files that cannot carry a header, follow `REUSE.toml`.
- Do not remove or reword an existing copyright header. You own the copyright of your own work,
  and a `SPDX-FileCopyrightText` line for yourself is optional. See
  [docs/contributing/copyright-headers.md](docs/contributing/copyright-headers.md).
- By opening a pull request you agree that your change ships under these licences. Do not add code,
  images or fonts you cannot license that way, and say what licence anything new carries in the pull
  request.

## When the bug is in AnkiDroid's code

Most of the code here came from AnkiDroid unchanged. If the bug is in that code, it is worth
reporting it to the AnkiDroid project as well, at https://github.com/ankidroid/Anki-Android/issues,
so it gets fixed for everyone. A fix here and a fix there are separate changes.
