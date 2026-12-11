# Copyright headers

CardPlus uses git history as the authoritative record of authorship. You own the copyright of your
contributions whatever the header says, and a copyright header is optional.

Open an issue if anything here is unclear.

## Applying a copyright header

You may add a copyright header to work you created or nontrivially modified. Your name may be a
pseudonym, and the email is optional.

The copyright line goes at the end of the header, formatted like this:

```diff
// SPDX-License-Identifier: GPL-3.0-or-later
// SPDX-FileCopyrightText: 2023 Existing Contributor <email@example.com>
// SPDX-FileCopyrightText: 2026 New Contributor Name <email@example.com>

package com.ichi2.anki
```

Other formats are listed at https://reuse.software/faq/#copyright-symbol.

You can ask for a header to be added to your work afterwards, ideally in a pull request.

## Collective copyright

For licence-compliance tooling, `.kt` files carry one collective copyright line:

`SPDX-FileCopyrightText: Contributors to the AnkiDroid project and the CardPlus project`

Most of the Kotlin code came from AnkiDroid and its contributors, and this line keeps their
attribution on it. It is informational only and does not change who owns what; git history is the
record. See [REUSE.toml](../../REUSE.toml) for the implementation.

## Removing copyright headers

An existing copyright notice is preserved **as-is** and **must not** be removed. The one exception
is a header on work that is yours.
