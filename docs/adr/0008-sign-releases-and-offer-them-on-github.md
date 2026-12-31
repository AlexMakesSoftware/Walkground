# 8. Sign releases with our own key, and offer them on GitHub

**Status:** accepted, 31 December 2026. Replaces parts of [ADR 4](0004-publish-without-registering-with-google.md).

## Context

ADR 4 made F-Droid the only place to download Walkground, signed with F-Droid's key. F-Droid won't take the app yet: it wants six months of active development in public, or proof that the app has users. Until then, the only way to get Walkground would be to build it.

Android only installs an update if it's signed with the same key as the version already there.

## Decision

- **Sign releases with our own key.**
- **Offer them on this repository's GitHub releases page now, and on F-Droid later.** F-Droid is to be asked to offer our signed file, which it can do if its own build of the tag matches it exactly (`Binaries` and `AllowedAPKSigningKeys` in its build file).
- **Sign on the maintainer's computer,** with `release.sh`. It builds from the tag on GitHub and creates a draft release, which is tried out and then published by hand.

Never registering with Google stays as ADR 4 has it.

## Options not taken

- **A key for GitHub only, with F-Droid using its own:** simpler for F-Droid, but people switching between the two would have to reinstall.
- **Sign with GitHub Actions:** automatic, but GitHub would hold the key.
- **Have the app check GitHub for updates:** it would need internet permission, and the listing promises none.

## Consequences

- The key must never be lost or changed. Nobody could then be sent an update: they'd have to uninstall the app and install it again, which loses its settings. It's kept outside the repository, with a second copy on something other than the same computer, and its password in a password manager.
- F-Droid can only offer our file while its build is identical to ours. Two separate clones of the same tag gave identical files on one computer; whether F-Droid's computers do too is not yet known.
- Updates from GitHub don't arrive by themselves. People can download them by hand, or use an app that watches for new releases, such as Obtainium.
- The extra install step and Play Protect's prompt, described in ADR 4, apply to the download from GitHub as well.

## Sources

- F-Droid, [Reproducible builds](https://f-droid.org/docs/Reproducible_Builds/)
- Google, [Sign your app](https://developer.android.com/studio/publish/app-signing)
