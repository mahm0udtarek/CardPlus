---
title: CardPlus Privacy Policy
permalink: /privacy/
---

# CardPlus Privacy Policy

App: CardPlus (`com.mahmoudtarek.cardplus`)
Developer: Mahmoud Tarek
Last updated: 2026-12-10

CardPlus is an unofficial, modified version of the open-source AnkiDroid flashcard app. It is not affiliated with, endorsed by or sponsored by AnkiDroid, Anki or Ankitects Pty Ltd. Source code: https://github.com/mahm0udtarek/CardPlus

## Summary

- Your decks, cards, notes, media and review history are stored on your device.
- CardPlus has no user accounts of its own and no developer-run servers. The developer does not receive your data.
- Nothing leaves your device except what you send yourself: your own AnkiWeb sync account, your own AI provider when you run the AI generator or the English pack's AI enrichment, and the single word you look up, which goes to a free dictionary service.
- CardPlus has no crash reporting and no analytics.

## Data stored on your device

- Your collection (decks, notes, cards, review history, settings) and media files.
- Quiz data created in the app, and your daily goal and app preferences.
- AI settings, including any API key you type in. The key is stored on the device only.

You can delete all of this by clearing the app's storage or uninstalling the app.

## Optional: AnkiWeb sync

If you sign in to AnkiWeb, CardPlus sends your collection and media to AnkiWeb and downloads them from it. AnkiWeb is a third-party service operated independently by Ankitects Pty Ltd. Its terms and privacy policy apply to data you sync there: https://ankiweb.net/account/privacy

CardPlus does not receive your AnkiWeb username or password. They are sent only to AnkiWeb (or to a custom sync server if you configure one).

## Optional: AI card and quiz generator

When you choose a PDF, Markdown or text file and ask the generator to create cards or quizzes, CardPlus sends the text extracted from that file, plus your generation options, to the AI provider you picked in AI settings:

- Google Gemini (`generativelanguage.googleapis.com`), using your own API key.
- An OpenAI-compatible service (default `https://api.openai.com/v1`), using your own API key.
- A local or self-hosted server whose address you enter (for example on your own network).

Nothing is sent until you start a generation. The text is processed by that provider under its own terms and privacy policy. The developer does not receive it. Do not generate from documents containing information you are not allowed to share with the provider. AI-generated content may contain inaccuracies. Review and edit cards before saving.

## Optional: English word lookups

The English learning pack looks words up on demand. Nothing is looked up until you tap Auto-Fill, tap a word on the answer side of a card, or choose Look up from a text selection menu.

- What is sent: the word you looked up, and nothing else. The word goes in the request address itself, so the dictionary service sees it as part of the URL. No card, deck, note field, sentence, account, device identifier or setting goes with it. The app identifies itself as CardPlus in the request's user-agent header.
- Where it goes: `api.dictionaryapi.dev` first, then `en.wiktionary.org` (a Wikimedia service) if the first does not answer. Both are free public services that need no key and no account. Neither is run by the developer, and no request passes through a developer server, because CardPlus has none.
- What they keep: their own logs and privacy policies apply. The developer receives nothing.
- There is no separate switch for the dictionary tier. It is part of looking a word up, and nothing is sent unless you start a lookup.

If you have set up an AI provider and the dictionary has no translation or CEFR level for the word, CardPlus can ask your own provider for it. That request contains the word, the dictionary's definition (up to 160 characters) and part of speech for that word, and the name of the language you want translations in. It does not contain the card, its other fields, your deck names or anything else from your collection. The provider, the key and the terms are the same as in the AI generator section above.

## No crash reports, no analytics

CardPlus does not send crash reports or usage statistics to anyone. The crash reporting and analytics code inherited from AnkiDroid is switched off: it has no server address and no measurement ID, and there is no setting that turns it on. If the app crashes, the details stay on your device.

## Reporting AI output

The AI preview screen has a "Report this output" action under each generated item. It unchecks the item so it is not saved, on the device. It can also open a GitHub issue in your own browser with the item text filled in, which you can edit or cancel before anything is sent. The app itself sends nothing.

## Permissions

- Internet and network state: sync, AI generation, dictionary lookups and downloading shared decks.
- Microphone: only if you record audio for a card.
- Notifications: study reminders and sync status.
- Storage access to your collection folder, and the system file picker for imports and exports.
- Boot completed, foreground service, wake lock: scheduled reminders and background sync.

## Children

CardPlus is a general-audience study tool and does not knowingly collect personal data from anyone, including children.

## Sharing and selling

The developer does not sell data and does not share data with advertisers. There are no ads and no in-app payments.

## Your choices and deletion

Delete data by clearing app storage or uninstalling. Data stored with AnkiWeb, an AI provider or a dictionary service is controlled by that service. Ask them to delete it.

## Open-source licenses

CardPlus is released under the GPL-3.0 and AGPL-3.0 licenses, as is the software it is based on. "Anki" and "AnkiDroid" are trademarks of their respective owners.

## Contact

Email: Tmahmoud35526@gmail.com. You can also open an issue at https://github.com/mahm0udtarek/CardPlus/issues.

## Changes

Changes to this policy will be posted on this page with a new date.
