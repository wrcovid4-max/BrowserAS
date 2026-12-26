# Hydrogen on Linux, Windows and macOS

Audit and phased plan. **None of the desktop app exists yet.**

## What the code looks like today

| Module | Lines (approx.) | Desktop reuse |
|---|---|---|
| `core` | 7,000 | Mostly plain Kotlin. It builds as an Android library; six files import Android classes. |
| `app` | 13,000 | Jetpack Compose UI. Layout code can largely move; anything using `Context`, intents, notifications or `WebView` must be rewritten. |
| `engine-chromium` | 700 | Android System WebView. Not usable on desktop. `BrowserEngine` / `EngineSession` in `core` is the seam for a new engine. |

Files in `core` that need an Android replacement: `ai/SecretStore`, `engine/BrowserEngine`, `engine/EngineChoice`,
`vault/CredentialVault`, `sync/Sync`, `state/StateStore`.

## Phases (each one builds and is checked before the next starts)

1. **Shared core.** Turn `core` into Kotlin Multiplatform (Android + JVM). Put secrets, vault, file storage and the
   engine types behind interfaces. Done when the Android app behaves the same and the core tests pass on the JVM.
2. **Desktop shell.** New `desktop` module: Compose Multiplatform window, tabs, address bar, settings.
3. **Engine.** Implement `BrowserEngine` with JCEF (Chromium Embedded Framework), then downloads, find, zoom,
   permissions and private windows.
4. **Desktop features.** Keyboard shortcuts, multiple windows, menus, default-browser registration.
5. **Packaging.** `.deb`/AppImage, `.msi`, `.dmg` built by GitHub Actions. Windows and macOS signing need paid certificates.
6. **Encrypted sync.** Bookmarks, tabs, tab groups, settings and themes; each switchable; end-to-end encrypted with a key
   only the user holds; newest change wins per item, with deletions remembered so they don't come back.
   Needs a place to store the encrypted data (a synced folder first, a server later).

## New dependencies this will add

- Kotlin Multiplatform and Compose Multiplatform (JetBrains, Apache 2.0).
- JCEF, for example through `jcefmaven` (BSD). It downloads a Chromium build of well over 100 MB per platform.

## Open limits

- JCEF is not Google Chrome: it does not offer the Chrome Web Store, and extension support in it is very limited.
- Widevine-protected video (Netflix and similar) is not included in JCEF.
