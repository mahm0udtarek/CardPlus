# Agent instructions

These apply to any coding agent working in this repository.

- Follow [AI_POLICY.md](AI_POLICY.md). A commit message or comment an agent wrote with an AI tool
  carries the `Assisted-by:` trailer, and a contribution stays something a person can explain.
- Keep changes focused on the requested task. Avoid unrelated refactors, formatting and settings
  changes.
- Keep branch history linear. Do not create merge commits.
- For a bug fix, write a regression test that fails for the expected reason before the fix, then
  confirm it passes with the fix.
- [CONTRIBUTING.md](CONTRIBUTING.md) lists the checks a change has to pass.
