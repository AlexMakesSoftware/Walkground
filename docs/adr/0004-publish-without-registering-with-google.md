# 4. Publish without registering with Google

**Status:** accepted, 28 December 2026. Parts were replaced by [ADR 8](0008-sign-releases-and-offer-them-on-github.md) on 31 December 2026, and are struck through.

## Context

Walkground is free and meant for F-Droid. Google is bringing in *developer verification*: Android phones with Google's certification will only install an app in the usual way if its developer has registered with Google.

- It was due to start on 30 September 2026 in a few countries, for a list of app stores that doesn't include F-Droid. Google says it will cover all apps worldwide in 2027. We found no month or country order.
- Registering needs the developer's legal name and address. A full account also needs proof of identity and costs $25. The free limited account allows only 50 devices, each approved one by one, so it doesn't suit a public release.

Separately, Play Protect, the malware scanner on most Android phones, may ask to send an app it doesn't recognise to Google for scanning.

## Decision

- **Never register with Google,** and give it none of the maintainer's personal data. Keeping that data private matters more than an easier install.
- ~~**Let F-Droid build and sign the app,** as it does by default.~~ Replaced by ADR 8.
- ~~**Make F-Droid the only place to download it.**~~ Replaced by ADR 8.

## Options not taken

- **Register a full or limited account:** both need the maintainer's legal name and address.
- ~~**Sign releases with our own key:** F-Droid allows this if its build matches ours exactly. That means more work and a key that must never be lost. Its main benefit was making it easier to register later.~~ Replaced by ADR 8.
- ~~**Offer our own download as well:** it would have a different signature from F-Droid's, so people couldn't switch between the two without reinstalling.~~ Replaced by ADR 8.

## Consequences

- Once verification reaches a user's country, they must turn on "Allow apps from unverified developers" before installing Walkground. It's set up once and includes a 24-hour wait. Updates fail if it's turned off again. Installing from a computer with `adb` avoids it.
- The README and the F-Droid listing must explain this.
- Users may see Play Protect's scanning prompt. We can't prevent that, and Walkground doesn't depend on their answer.
- Someone else could register our app ID with Google. We accept that risk.
- ~~Moving to our own signing key later could make existing users uninstall and reinstall.~~ Replaced by ADR 8.

## Sources

Read on 28 December 2026.

- Google, [Understanding Android developer verification](https://support.google.com/android-developer-console/answer/16561738), [verification FAQ](https://developer.android.com/developer-verification/guides/faq), [limited distribution accounts](https://developer.android.com/developer-verification/guides/limited-distribution) and [registering an app ID](https://developer.android.com/developer-verification/guides/android-developer-console)
- Google, [Allow app installs from unverified developers](https://support.google.com/android/answer/17588095)
- Google, [Developer guidance for Play Protect warnings](https://developers.google.com/android/play-protect/warning-dev-guidance)
- F-Droid, [Reproducible builds](https://f-droid.org/docs/Reproducible_Builds/), [Signing process](https://f-droid.org/docs/Signing_Process/) and [This Week in F-Droid, 18 September 2026](https://f-droid.org/en/2026/09/18/twif.html)
