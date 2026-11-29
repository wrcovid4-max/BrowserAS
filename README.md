# Hydrogen — Android browser

Hydrogen is a privacy-first, Arc-inspired browser for **Android and Android XR**. It uses Android System WebView (Chromium) by default, with an optional GeckoView engine.

> **Verification status:** source code has been authored, but builds and device tests must be treated as unverified until the Android CI workflow and real-device checks pass. Security-critical behaviour—including certificate warnings, Safe Browsing, permission prompts, vault unlock, private-session deletion and extension scoping—must be tested before relying on it.

## Android project

- Android Studio / Gradle
- AGP 9.1, Gradle 9.3, Kotlin 2.4
- Jetpack Compose 1.12, Material 3 Expressive 1.5
- compileSdk 37, minSdk 30

## Repository layout

    core/             Kotlin library: model, Air Traffic Control, shield engine, URL cleaning,
                      lookalike checks, page scripts, stats, password tools, Keystore vault,
                      extension runtime, sync, Gemini client and reader
    engine-chromium/  Chromium engine: HTTPS-First, SSL and Safe Browsing interstitials,
                      tracker/ad/CNAME blocking, permissions and scripts
    engine-gecko/     Optional GeckoView engine
    app/              Android Compose UI, ViewModel, Security & Privacy Centre,
                      Permission Centre, Passwords, PDF tools and Little window
    branding/         Hydrogen branding and Android launcher assets

## Android capabilities (source-level inventory; verify on device)

| Area | Android |
|---|---|
| Vertical and horizontal tabs, Spaces, groups, pinned/favourites/temporary tabs, command bar, shortcuts, split view, previews and drag-and-drop | Implemented in source |
| Air Traffic Control with wildcards, exceptions and profile-change confirmation | Implemented in source |
| Profiles and isolated browsing data | Implemented; WebView profile isolation requires device verification |
| Standard / Aggressive / Custom shields and per-site controls | Implemented in source |
| Tracker, ad and social blocking with event counters | Implemented in source |
| Filter lists, custom lists and updates | Implemented; domain-rule based |
| Third-party cookie blocking and fingerprinting protections | Implemented in source |
| WebRTC controls, referrer minimisation, GPC/DNT, cookie-banner and ad-slot hiding | Implemented in source |
| Tracking-parameter removal, redirect unwrapping and suspicious-redirect warnings | Implemented in source |
| CNAME-cloaking protection | Implemented in source |
| HTTPS-First / Strict, HTTP warnings, certificate interstitials and IDN/lookalike warnings | Implemented in source |
| Safe Browsing and dangerous-download warnings | Implemented in source |
| Private browsing, biometric lock and clear-all | Implemented in source |
| Password manager, generator, strength/reuse checks, breach check, CSV import/export and autofill | Implemented in source; Keystore-backed |
| Website Permission Centre | Implemented in source |
| Extensions | Content-script-based runtime with per-site approval |
| Security & Privacy Centre, current-site panel, event stats and Security Check | Implemented in source |
| Reader, offline reading, notes/research boards, bookmarks import/export, downloads, history, find, print and Little window | Implemented in source |
| Gemini sidebar, translation, tab comparison and history | Implemented in source |
| File sync with optional passphrase | Implemented in source |
| Material 3 Expressive, dynamic colour, adaptive window sizes, predictive back, PiP, shortcuts and share/process-text targets | Implemented in source |
| Chromium / Gecko engine selection | Implemented in source; Gecko is optional |

## Gemini

The Gemini key is stored outside source code, using Android Keystore or a user-configured proxy (GEMINI_PROXY_URL). Page text is sent only after the user confirms a dialog listing the content; private-tab content, passwords and form fields are excluded. Confirm the configured model and API behaviour against the live provider before release.

## Build and verification

The Android CI workflow is in .github/workflows/android-build.yml. A successful CI run and on-device testing are required before describing the app as build-verified or production-ready.
