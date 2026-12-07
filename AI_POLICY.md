# AI tool use policy

CardPlus is a fork of AnkiDroid, and this is its own AI policy. It keeps the rules the AnkiDroid
project applies, with the owner changed and the parts that depended on its mentorship programme left
out.

AI-generated contributions shift the work of checking correctness onto the person reviewing them.
This policy keeps that work visible, and keeps a contribution something its author can explain.

## New contributors

Before you have 3 merged pull requests here, you may **not** use AI tools to produce contributions.
That covers code, documentation and comments on issues and pull requests, including spelling and
grammar corrections.

If the maintainer suspects that any part of a contribution came from an AI tool, the pull request
may be closed. A second case may mean your contributions are no longer accepted.

## Contributors

- You **must** be able to explain all your contributions.
- When you review, you **may** use AI tools to draft review comments. Prefer a summary, with the
  exact AI-generated wording in a `<details>` block.
- AI tools **should not** be used for other comments, including filling in the pull request
  template.
- A contribution that makes nontrivial use of AI tools **must** be labelled, with the tool version.

AI-generated issues may be submitted at the maintainer's discretion.

## Asking about this policy

If you are not sure whether a tool or workflow counts as AI use, ask before you use it, in the issue
or the pull request itself.

If the maintainer raises a concern about AI use in your contribution, answer clearly and with facts.
Hiding AI use, arguing the policy in the pull request, or working around it can end with your
contributions being refused.

## Disclosure

Say which AI tools you used.

A **commit message** **must** carry the `Assisted-by:`
[git trailer](https://git-scm.com/docs/git-interpret-trailers#_description):

```
docs: example title

[Optional commit description]

Assisted-by: GPT-6-Astra xhigh
Assisted-by: Claude Opus 5.5
```

A **comment** **must** disclose AI use, in one of these forms:

```md
Assisted-by: Claude Opus 5.5
```

```md
[Summary of change]

<details>

<summary>Assisted-by: Claude Opus 5.5</summary>

Details of change

</details>
```
