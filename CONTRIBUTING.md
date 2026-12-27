# Contributing to quoi!

Bug reports, fixes and new features are welcome. For larger changes, open an [issue](https://github.com/jcnlk/quoi/issues) or ask on [Discord](https://discord.gg/QCWgrQ57pN) before you start, so you don't build something that won't be merged.

## Reporting bugs

Check the [existing issues](https://github.com/jcnlk/quoi/issues?q=is%3Aissue) first, then use the [bug report form](https://github.com/jcnlk/quoi/issues/new?template=bug_report.yml). Include:

- your quoi! and Minecraft versions
- what you did, what you expected and what happened instead
- the crash report or `latest.log`, if there is one
- other installed mods, if they could be involved

## Setup

You need Git and JDK 25.

1. Fork the repository and clone your fork.
2. Create a branch from `multiversion`.
3. Enable the commit message hook:

   ```sh
   git config core.hooksPath .githooks
   ```

4. Start the game:

   ```sh
   ./gradlew runActive
   ```

In IntelliJ IDEA, you can use the shared run configurations from `.run/` instead of the terminal:

- `quoi [26.2] runClient`, `quoi [26.3] runClient` and `quoi [26.4.x] runClient` start the game
- `quoi format` formats the code
- `quoi reset version` switches back to 26.2
- `quoi check` runs the same check as CI
- `quoi build all` builds all versions without checking the formatting

On Windows, use `gradlew.bat` instead of `./gradlew`. The development client uses [DevAuth](https://github.com/DJtheRedstoner/DevAuth) to sign in with your Microsoft account. The login is stored in `.devauth/`. Never share or commit those files.

## Minecraft versions

quoi! supports Minecraft 26.2, 26.3 and 26.4.x from one source tree, using [Stonecutter](https://stonecutter.kikugie.dev/). The code in `src/` is written for 26.2, and Stonecutter adapts it for the newer versions.

You can start any version without switching, for example with `./gradlew :26.3:runClient` or its run configuration. To edit code for another version with full IDE support, make that version active:

```sh
./gradlew "Set active project to 26.3"
```

This rewrites version-specific code in `src/`. Switch back before you format or commit:

```sh
./gradlew "Reset active project"
```

### Version-specific code

Keep the 26.2 code readable and the version differences as small as possible. Use the first option that fits:

1. **Local swap:** the default when an expression, type, argument or single line differs. Put it directly above the line and replace only the part that changes:

   ```kotlin
   //~ if >=26.3 'cursor.select(mc.window)' -> 'cursor.select()'
   ```

2. **Shared replacement or swap:** for renames that affect several files, or a line that differs in all three versions. Define it in `stonecutter.gradle.kts`. Named replacements are enabled with `//~ name` at the top of the file, named swaps with `//$ name` above the line.
3. **Condition on one line:** for a line that exists only in some versions, such as an import. Use `//? if >=26.3` without braces.
4. **`if`/`else` block:** only when the logic or structure really differs. Don't repeat a whole block because one call in it changed.

Mixins whose target exists only in some versions are listed in `build.gradle.kts`. Those files must not contain version comments.

## Code

- Formatting is handled by Spotless. Run `./gradlew spotlessApply` instead of formatting by hand.
- Modules are `object`s that extend `Module`, inside a category package under `quoi.module.impl`. They are registered automatically.
- When you rename a module or setting, keep its old name as the config key so users don't lose their settings. Use `jsonName = "Old name"` for modules and `.json("Old name")` for settings.
- Update the README when you add, remove or rename a module or command.
- Add tests in `src/test` for logic that works without a running game.
- If you use code or assets from another project, check that its license is compatible with [GPL-3.0](LICENSE). Name the source in a comment at the top of the file and add it to [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Commits

Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/). Use the module or area as the scope:

```text
feat(Terminals): add terminal triggerbot
fix(AutoCroesus): correct loot summary totals
refactor(AutoLeap): remove dead code
```

Keep the subject within 72 characters and don't end it with a period. The accepted types are listed in [`.githooks/commit-types`](.githooks/commit-types).

## Pull requests

Before you open a pull request, run the same check as CI. It checks formatting, runs the tests and builds all three versions:

```sh
./gradlew checkAll
```

Then open the pull request against `multiversion`:

- Keep it to one fix or feature.
- Describe what changes and why, and link the related issue if there is one.
- Say which Minecraft versions you tested in game.
- Add a screenshot or video for visual changes.

By contributing, you agree that your work is licensed under [GPL-3.0](LICENSE).
