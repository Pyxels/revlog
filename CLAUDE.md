# revlog

## Conventions

- Tooling comes from the flake dev shell (direnv). A missing tool goes into `nix/devshell.nix`, never installed globally.
- `just` lists the recipes; `just check` is the commit gate.
- Commits are Conventional Commits, with a scope (`type(scope): ...`) where one applies; release-please turns them into versions and `CHANGELOG.md`.
- History stays linear: master has no merge commits. Bring master into a branch with `git rebase origin/master`, never `git merge`; master only takes fast-forwards.
- Commit messages carry no `Claude-Session:` trailer. A short body is fine when the subject alone does not explain the change.
- A change a user sees or does adds one line under `## Unreleased` in `WHATS-NEW.md`, in the user's words. The commit-msg hook refuses a `feat` or `fix` commit that changes `app/src/main` without it; when nothing changes for a user, put `[no-whats-new]` in the commit body, never the subject (or use a non-user-facing type such as `perf` or `refactor` if applicable).
- Pre-commit hooks (prek via git-hooks.nix) live in `nix/git-hooks.nix` and also run in `nix flake check`. Run all: `prek run --all-files`.

## Product

- `docs/concept.md` is the source of truth for what revlog does and how it looks. Read it before changing behaviour.
- Keep it in sync: a change to behaviour, data model, navigation or a recorded decision updates the concept in the same commit.
- Keep it concise and brief: decisions only, no history or rationale essays. Replace outdated text, do not append to it.
- Screen designs are on the design canvas linked from the concept. A screen without a design is derived from the designed ones.

## Code

- No `INTERNET` permission, no Google Play Services, no DI framework.
- Colours, type and shapes come from theme tokens, never hardcoded in a screen. Dark only.
- Tests: only very fast JVM unit tests, and only for critical logic (reminder status, consumption, ride stats, track simplification, export format). No instrumented or UI tests for now.

## Workflow

- One build-order slice per branch: short plan, implement, `just check`, `reviewer` agent, fix, PR.
