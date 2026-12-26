# 3. Leave the lock screen to Android

**Status:** accepted, 26 December 2026

## Context

The original specification wanted lock-screen display to be the app's own option, off by default. We found no public Android call that lets an app choose which screen a live wallpaper appears on. The app can only open Android's preview, and any choice between home and lock screen is made there.

## Decision

Have no lock-screen setting. Whatever the user picks on Android's wallpaper screen applies.

## Options not taken

- **Our own switch that shows a still frame on the lock screen:** the scene would still be visible there, so "off" would be misleading.
- **Support the lock screen only on Android 14 and later**, which tells a wallpaper which screen it's on: extra rules for little gain.

## Consequences

- We can't promise that Walkground stays off the lock screen. It may appear there when no separate lock picture is set.
- Behaviour may vary by manufacturer.
