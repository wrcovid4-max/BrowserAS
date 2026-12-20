# Progress tracker — Android only

**Project scope:** Hydrogen / BrowserAS is an Android and Android XR browser. This repository contains Android code only; all project planning and implementation are Android-only.

**Working rule (set by the project owner):** take the most complete unfinished area to 100%, then pick the next most complete one and take it to 100%. New requests join the tracker and wait their turn.

"100%" means code written, wired into the UI, unit tests written and documented. It does **not** mean compiled or device-tested. Treat all source-level completion claims as unverified until the Android build and device checks pass.

| # | Area | Status |
|---|---|---|
| 1 | Original browser, Security & Privacy spec, Hydrogen logos | 100% in source |
| 2 | Agent platform: model gateway, injection defence, permission rules, tool list | 100% in source; tests not run |
| 3 | External agent control (Claude, ChatGPT, Muse… via MCP) | 100% in source; real-client tests outstanding |
| 4 | Wi-Fi speed in toolbar | 100% in source |
| 5 | Backgrounds and colour themes | 100% in source |
| 6 | PDF viewer and editor | 100% in source |
| 7 | Continuity between Android devices | not started |
| 8 | Specialist-agent details (scheduling, marketplace, OAuth connectors) | not started; some require credentials |
| 9 | Final single-file bundle and Android code-size report | not regenerated after rendering-engine work |
| 10 | Rendering-engine switch (Chromium / Gecko) and safety hardening | written; Android build and device verification outstanding |

## Area 2 — Agent platform
- **Model gateway** (core/ai/Providers.kt): Gemini, OpenAI-compatible providers (OpenAI, OpenRouter, Ollama, LM Studio, vLLM) and Anthropic adapters behind one interface; default and ordered fallback; one retry on transient errors; provider-reported token usage; model listing; provider keys in Android Keystore.
- **Settings → AI:** add/enable/delete providers, base URL, model selection, model listing, connection test, default/fallback choices, usage totals and reset.
- **Injection defence** (core/agent/Safety.kt): common injection-phrase scanner, untrusted web-text fencing and card-number/secret redaction.
- **Permission rules:** PolicyEngine runs before tool calls; tool allow-list, scopes, read-only mode, domain allow/block, password/card field denial, purchase restrictions, approval-gated send/delete/publish and form submit; SSRF guard for server-side fetches.
- 17 typed browser tools with scopes, MCP and provider-neutral exports.
- Tests written but not run: policy matrix, injection, redaction, SSRF, catalogue schemas, gateway fallback/retry/usage.
- Known limits: real provider-server integration has not been verified.

## Area 3 — External agent control
- MCP server over HTTP (JSON-RPC 2.0): version negotiation, tools/list filtered by scopes, tools/call, ping, text and image results.
- 256-bit pairing tokens (hash-only storage), scopes, expiry, revoke, rate limit, loopback-only default, optional Wi-Fi access and refusal of browser-originated requests.
- Agents use their own **Agent Space** unless the user permits all tabs; private tabs are not reachable.
- Policy checks on every call; page-element risk checks; password/card fields unreadable and unwritable; purchases blocked by default; destructive/sending/payment actions require approval; security warnings cannot be bypassed; saved-login fill requires biometrics and never reveals the password; approvals auto-decline after 90 seconds.
- Stop, Stop-all/Resume, auto-pause, activity log and per-agent revoke controls.
- stdio bridge: agent/hydrogen_mcp_bridge.py; Settings → Agents UI.
- Tests written but not run. Server runs only while Hydrogen is running; remote access requires configured Wi-Fi access or a user-managed tunnel. Streamable-HTTP SSE and OAuth for remote connectors are not implemented.

## Area 4 — Wi-Fi speed
Settings option (off by default) shows a toolbar speed chip. Android supports negotiated Wi-Fi link rate or measured speed (about 2 MB HTTPS download from a configurable test URL). Includes Wi-Fi-only switch, interval, honest labels and failure messages. Unit tests written, not run.

## Area 5 — Appearance and themes
Settings → Appearance supports light/dark/system, solid colours, gradients, user pictures, darkness adjustment, Space tint, translucent sidebar, accent override and reset. Android Material You wallpaper colours remain optional. Backdrop appears behind browser chrome and start page; web pages retain their own backgrounds. Tests written, not run.

## Area 6 — PDF viewer and editor
PDFs open in Hydrogen's viewer using the signed-in tab's cookies, or through "Open PDF…". Android uses platform PdfRenderer for viewing, zoom and text-layer search; AcroForm fill; pen, freehand highlighter, signature and text; undo; rotate/delete pages; print; and Save copy via PDFBox. Edits are flattened into the saved copy; original remains untouched. Limits: highlighter is freehand (not text selection), form fields are filled from a list rather than direct field taps, scanned PDFs have no searchable text, no OCR and no certificate-based digital signatures. Coordinate/page-order tests are written, not run.

## Area 10 — Agent runtime and rendering engines
Agent runtime includes planning, typed tools, policy and approvals, pause/resume/cancel, step log, verification, error recovery and foreground-service execution. Multi-agent teams support supervisor/dependency-aware workers, independent cross-checking and consolidated reports. Deep research supports search, fetch, numbered citations and Markdown/PDF reports. Agent Studio supports custom agents, permissions, domains, tools and test runs. User-controlled memory supports add/edit/delete and retention controls. Integrations include MCP servers and webhooks. Adaptive UI supports eight states, avoids covering typing/touch and keeps hidden jobs running. Tests are written but not run.

Not built: scheduled tasks, agent marketplace, OAuth sign-in connectors, system notifications, sandboxed code execution, spreadsheet/slide/image generation, page-change monitoring and semantic history search.

### Chromium / Gecko engine switch and hardening
- Settings → About → Rendering engine offers Chromium and optional Gecko. WebKit is not an Android engine and is not part of this project.
- Engine choice is stored in SharedPreferences and applied after restart. If Gecko fails to start, Hydrogen falls back to Chromium and explains why.
- GeckoView module supports navigation, progress, titles, downloads, permissions, file chooser, find, snapshots, popup handling, tracking-parameter stripping and content blocking mapped from shield settings. Gecko limitations include no page-script evaluation (therefore no password fill, extensions or agent page tools), no print and no cookie read for authenticated downloads. Gecko updates with the app.
- Hardening includes SSRF checks for IPv6 unique-local, CGNAT, 0/8, benchmarking/reserved ranges, local names and embedded credentials; relative redirects are resolved and capped; agent click risk derives the host from the tab; vault origin index stores salted hashes.
- Tests written but not run. DNS rebinding risk is reduced, not eliminated; injection scanner is phrase-based.

## Android launcher icon
- Adaptive icon with background, foreground and Android 13+ monochrome layer; light/night variants; mark fits the safe-zone circle.
- Android 12+ splash icon and 512px Play Store icon.
- Themed monochrome icon has a known line/bar merge; colour versions are unaffected. Not yet checked on a real launcher.

## Android feature additions
- **Hide Distracting Items:** picker, larger-parent selection, hide/undo/done, per-site persistence and restore controls. Private tabs hide for that visit only. Requires page scripts and does not work in Gecko mode. Picker was tested in jsdom, not on a phone.
- **Horizontal tabs:** Settings → Appearance → Tab layout; scrollable strip with pinned tabs first, long-press menu and add button.
- **Hover preview:** mouse, trackpad or stylus hover shows preview, title and address; touch screens do not hover.
- **Tab memory display:** shows JavaScript heap, page element count and Active/Background/Sleeping state; heap is labelled as a lower bound.
- **Passkeys:** WebAuthn through Credential Manager; browser mode first, app mode fallback. App mode depends on site Digital Asset Links; private tabs do not support it. Status shown in Settings.

## First-build source fixes
- Repaired corrupted imports in BrowserViewModel.kt.
- Added missing ManageSection imports.
- Replaced cross-module smart cast in AgentController.kt.
- Added page property to PdfOp; corrected nested Box max-width read.
- Corrected named arguments for AndroidView.
- Script checks found no remaining duplicate or unresolved project imports. These changes have not yet been validated by a successful build.

## Device install and launch notes
- Debug applicationId is com.thebrowser.debug to avoid clashes with older signatures/versions.
- Gecko is disabled by default for a smaller first install; enable it after confirming the app launches.
- Crash details are saved and shown on next launch with Copy and Share actions.
- Exact install/launch failure cause still requires Android Studio or adb logs.

## UI refinement pass — Android
- **Design system:** Tokens.kt uses a 4dp spacing scale, consistent radii and touch sizes; Theme.kt defines neutral light/dark surfaces and accent; HComponents.kt standardises buttons, cards and headings.
- **Toolbar:** phone layout includes menu, address field, security/site/reload controls, tab counter and overflow menu. Bookmark, back, forward, share and Gemini are in the phone overflow sheet and remain in the toolbar on wide screens. Thin progress line replaces the wavy indicator.
- **Browser menu:** bottom sheet on phones; compact popover on wide screens, with consistent actions.
- **Command bar, sidebar and dialogs:** icon/text controls, consistent 48dp rows and themed dialog spacing.
- **Spaces, Profiles and Air Traffic:** compact bordered lists, overflow actions, Space appearance controls and delete confirmation.
- **App icon:** Settings → Appearance → App icon supports the white-H and black-H launcher aliases.
- **URL field:** long URLs can be horizontally panned rather than truncated.
- **Validation:** source changes exist, but Android builds and device UI checks remain required.

## User-requested Hydrogen upgrade — Android audit
Source inspection identified these existing Android capabilities: permanent Home action, Appearance and Security at the top of settings, bordered setting cards and info affordances, disabled/greyed unavailable actions with explanations, inline address editing, Gemini in the browser menu, semantic light/dark colours, Air Traffic Control, compact/hidden vertical tab restoration, profile-scoped favourites, preferred apps for music/navigation/documents, password-manager system hand-off, certificate inspector and fullscreen video controls with Picture-in-Picture.

Outstanding work:
- Verify Google Sans Flex with Roboto fallback, including font assets and licensing/build integration.
- Check settings borders and info affordances on every setting row.
- Test Apple, YouTube and other affected websites on Android devices and engines.
- Verify certificate details against real certificates; show only fields actually available from the platform.
- Test the full video experience, including playback controls and PiP.
- Compile and run Android builds; execute unit tests and device-level checks.

## UI quality pass — 2026-11-29
- Android management navigation: replaced the overcrowded horizontal strip of 22 settings destinations with a compact section selector in the panel header.
- Address field: restored horizontal panning for long URLs.
- Validation status: source changes were committed and read back from GitHub; no successful Android build or device UI test has yet been recorded.

## Android — scroll lag, (i) buttons, Home animation, Agents settings (Dec 2026)
- **Scroll lag on websites:** shield events are batched (one Compose state write per ~0.7 s instead of one per blocked request); stats/page counters copy once per batch; cookie-banner unlock CSS no longer forces `overflow` on `html` and `body` for every page (it created a second scroll container). Not profiled on a device.
- **(i) buttons:** every setting description sits inside an (i) dialog again (SettingSwitch, SettingCard, TitleWithInfo, InfoNote, section headings, menus).
- **Home → results:** start page fades out, a themed pulsing cover hides the empty black web view until the page starts drawing, then fades away.
- **Agents settings:** audited — every control is consumed by AgentController/Safety. Greyed out when the engine cannot run page scripts (Firefox) and for OAuth connectors that are not built. New: port, allowed-sites list, keep screen on, approval wait time, banner duration, log size, default code expiry and permissions, auto-pause can be turned off, one-tap name and permission presets (Muse, Claude Duet, GPT Dots), copy address / header / Claude Desktop setup.
- Not compiled or device-tested here.

## Android — Private window, fonts, Wi-Fi speed (Dec 2026)
- **Private window:** "+ Private", "New private window", the sidebar button, Shift+N and the launcher shortcut now open `PrivateWindowActivity` in its own task (its own card in Recents / own multi-window pane). Throw-away profile erased on close, FLAG_SECURE, no password saving, own start page titled "Private Tab" with no recents and a plain-language explanation. Needs a WebView with isolated profiles.
- **Fonts:** Settings → Appearance → Font (Google Sans Flex default, Roboto, Inter, Open Sans, Poppins, Montserrat, Nunito, Condensed, Light, Serif, Lora, Merriweather, Monospace, JetBrains Mono, Casual, Cursive). Applies to Hydrogen's own interface, not websites.
- **Wi-Fi speed:** the toolbar chip was only drawn on wide screens, so it never appeared on phones; now shown on every width. Link-rate mode falls back to WifiManager (ACCESS_WIFI_STATE added).
- **Build fixes:** stray brace in SecurityUi, `animateFloat` import.
- **iOS parity audit:** Android already has Home, hidden tabs/compact rail, Spaces, Profiles, Air Traffic, Security centre, reader, PDF, downloads, sync, little windows, DNS and speed chip. No further gaps found in the code compare.
- Not compiled or device-tested here.

## Android — feature list batch 1 (Dec 2026)
Added: #5 search-to-page (KnownSites, Settings → search toggle), #7 animated history timeline, #9 automatic inactive-tab archive (Settings → Archive: slider, search, restore), #12 voice search (🎤 in the address box; text editable before searching), #47 archived copy via the Wayback Machine (page menu).
Appear to exist already (found by code search, not re-tested): #1/#23 per-site changes and hiding elements, #3 Little windows / temporary tabs, #10/#13?/#14 AI and agents, #19 translate, #20 reader, #22 page capture, #24 add to home screen, #29 reading list, #30 shortcuts, #32–#34/#36–#38/#42/#43 protection and security check, #49/#50 autofill.
Not built yet: #4, #6, #8, #11, #13, #15, #16, #18, #21, #26–#28, #31, #40, #41, #44–#46, #48, #51, #52.
Not compiled or device-tested here.

## Android — feature list batch 2 (Dec 2026)
Added: #4 link previews (long-press a link → Preview here / Open in new tab / Copy; in-page overlay with "Open as tab"; not offered in private tabs), #11 summarise gesture (three-finger tap or two-finger hold; Settings), #16 natural-language history search ("Describe it to the AI instead" in History; shows the usual what-will-be-sent confirmation), #31 toolbar buttons can be hidden (Settings → Appearance → Toolbar buttons; reordering not built). #13 already existed as "Compare tabs…" in the assistant.
Not compiled or device-tested here.

## Android — requests of 6 Dec 2026 (evening)
- **Full screen while scrolling** (Appearance): toolbar, tabs and status/navigation bars hide on scroll down, return on scroll up, at the top, when editing the address, opening settings or switching tab. One layout change per toggle (no per-frame resize).
- **Address bar:** the site name now keeps the full width (ellipsis); the Wi-Fi speed sits under it in small type.
- **(i) buttons:** every menu item always explains what it does, with or without a website open.
- **Screenshots:** Settings → Privacy → Allow screenshots (FLAG_SECURE; also blanks the Recents preview).
- **Sidebar:** drawer swipe-to-open removed. Opens with the menu button or a firm swipe right from an 18 dp handle on the left edge; swipe closes it.
- **Launcher shortcuts:** Search, New tab, Private window, Ask AI, History, Downloads, Reading list (+ one per Space).
- **Scroll lag (second pass):** removed the drawer gesture detector that sat over the web view, turned off overscroll stretch. Not measured on a device. If it still lags: capture a trace (chrome://inspect → Performance while scrolling) or `adb logcat` during the lag.
- **Feature list batch 3:** #6 collections from RSS/Atom (Settings → Collections), #8 Library, #15 Write with AI (page menu), #18 picture search on long-press, #21 spelling help setting, #26 share/import tab groups as copies, #27 open tabs via sync + Sync now to a file, #28 send page via share sheet. No server or account exists for #26–#28.
- Not compiled or device-tested here.

## Android — 6 Dec 2026 (night)
- **Launcher shortcuts:** were dropped because shortcuts.xml targeted `com.thebrowser` while debug builds install as `com.thebrowser.debug`. Now `@string/shortcut_package` (debug override).
- **Video overlay:** one compact row (⏪10, ⏯, 10⏩, mute, speed ×, PiP, Rotate, Exit), no wrapping, sideways scroll on narrow screens, system bars hidden while full screen, Rotate button.
- **Passkeys:** tries "browser" mode, then "app" mode. Browser mode works on every site only after Google approves Hydrogen's package and signing key; app mode only on sites that list Hydrogen in their Digital Asset Links. Cannot be fixed in code alone.
- **Fun facts:** "Did you know?" under the logo on the loading cover; Settings → Appearance → Fun facts switch.
- **"Search or type address" → "Search"** (address bar, home, private window, shortcut).
- **Organize tabs by topic:** tab switcher "Organize", page menu, command palette. With AI (titles and sites only) or on this phone (word rules); review and rename, then Apply.
- **Not diagnosed:** the YouTube page layout in the screenshot (narrow text column, pillarboxed player).
- Not compiled or device-tested here.

## Android — 7 Dec 2026
- **Video:** the web page draws its own controls (YouTube etc.); Hydrogen only shows the video edge to edge. Back exits.
- **Home logo** 72 → 108 dp (+50%; 50x would be larger than the screen).
- **Recent ✕** on Home hides the list; Appearance → "Show recent pages on Home" brings it back.
- **Menu labels** no longer end in "…".
- **Chips** (Security level and every other choice chip): selected = filled accent colour + check mark, readable in dark mode.
- **Five-slot toolbar (phone):** hold a menu command → tap the slot to replace; in edit mode hold a slot and drag to reorder. "Customize toolbar" in the menu or Appearance. The menu button can't be removed (swap instead).
- **Settings reorganised:** sections grouped (Look & feel / Browsing / Privacy & security / Your content / AI & agents / Devices & app). New "Browsing" section holds search, links, spelling and the summarise gesture; wallpaper colours and Wi-Fi speed moved to Appearance; Privacy keeps screenshots, private browsing, DNS, cookies. Nothing removed.
- **Menu reordered:** page actions first; Organize tabs moved with tab actions; Downloads moved with browser actions.

## Dec 2026 — browser-chrome update
- **Loading bar colour** (Settings → Appearance): default, 10 presets or any #RRGGBB; used by main, Private and Little windows.
- **Search bar** (Appearance): top or bottom; standard, compact, or compact with the page's colour (theme-color meta tag, else page background; read on-device by a tiny script).
- **Import from another browser** (Settings → Import): bookmarks (HTML, Chromium, Firefox, Arc sidebar file), history (Takeout / Safari-style JSON), passwords (CSV) and ZIPs; preview before anything is added; duplicates skipped. Parsers are best effort and unit-tested with samples written from memory of each format; not checked against real exports.
- **History**: removed the duplicate settings search bar; list rows are precomputed, drawn without intrinsic measuring, selection disabled, entrance animation is draw-phase only.
- **Do not sell or share my data**: Global Privacy Control is now its own switch, separate from Do Not Track, and works with the tracker shield off.
- Status: code written and unit tests added; not compiled or device-tested here (CI result recorded in the commit checks).

## Missing-features pass + Hydrogen Weekly / Annual (status: WRITTEN, NOT COMPILED)

**Verification honesty.** No Android SDK or Gradle could be downloaded in the environment that wrote this. The pure-Kotlin
`core` logic (recap engine, badges, personalities, awards, tab switcher logic, shared sync merge, site appearance CSS,
privacy rules, blocking resolution, import preview) WAS compiled with kotlinc and its 41 unit tests were run on the JVM:
all passed (`core/src/test/.../RecapTests.kt`, `FeatureTests.kt`). Everything under `app/` (Compose UI, ViewModel hooks,
widgets, manifest, resources) was written but never compiled. Expect some compile fixes on the first Android Studio build.

### Done (code written)
- **Recaps**: separate local aggregate store (`recap.json`), session/dwell recording, Weekly (9 story cards, comparison only when last week has data), Annual (13 slides, 10 awards), 12 personalities from measurable patterns (needs 25 pages), 34 badges with 5 rarities, progress, unlock animation, archive, PNG/text/copy share cards with hide switches, home cards, opt-in notifications, privacy controls (off switch, clear data, private tabs never counted).
- **Tabs**: grid/list switcher, search, sort, multi-select, Duplicate Tab, keyboard navigation, tablet columns.
- **Privacy**: Always Private, independent Disable History/Bookmarks, Private Spaces, adult-site history exclusion, Reload Without Blocking (command bar, Ctrl+Shift+R).
- **Website appearance**: font, scale, minimum size, colours, dark pages (media re-inverted), per-site overrides, reset. Separate from Hydrogen UI theme.
- **Search/settings**: site search shortcuts, double-space arming in the command bar, Site settings page (blocking + permissions per site), searchable index extended (`ui/SettingsIndex.kt`).
- **Reader/media**: Night theme, serif/mono, justified; playback speed (command bar), applied to all media on page load.
- **Sync**: versioned shared document with newest-wins merge, conflict report, duplicate prevention, manual "Sync now" through a file.
- **Widgets**: search, bookmarks, frequent sites, quick actions; resizable; light/dark; per-widget accent.
- **Icons**: 16 new launcher icon variations (aliases + picker).
- **Shortcuts**: reference sheet (Ctrl+/), extra shortcuts, left-handed toolbar order, pinch-in summarise option.

### Follow-up pass (also written, app code not compiled)
- Recap notifications now fire from a daily inexact alarm (about 9 AM) plus boot rescheduling; the same check runs on app start. Opt-in, three separate switches, nothing leaves the device. Core rule `RecapNotify.due` is unit-tested.
- Import preview (new vs already-here counts, folders, sample list) is in the Import screen; import now skips duplicates by normalised address + folder.
- Mini Player: floating play/pause, ±10 s, speed for the media on the current page (reads the page's own player; `MiniPlayer.parse` is unit-tested).
- Per-site blocking: trackers, ads, cookie banners, third-party cookies, pop-ups and scripts overrides are folded into each tab's Shield config (refreshed when a page finishes loading). "Protection off" uses the existing site shield switch.
- 25 launcher icon variations in total (glitter, cosmic, titanium, purple, valentine, pink, heart added).

### Still partial / not done
- A site's blocking overrides apply from when its first page finishes loading; the very first request to a new site uses the previous config.
- Weekly/annual notifications depend on the phone allowing alarms and notifications; some makers delay inexact alarms.

- Home Screen "profile menu" entries: there is no avatar menu in this app; entries are in the command bar and Settings.
- Favicons in the tab switcher: letter avatars (the engine exposes no favicons).
- Left-handed mode only mirrors the toolbar buttons. Trackpad gesture setting is stored but no new gesture handling.
- Foldable posture: layout logic is in core; the WindowManager/FoldingFeature feed is not connected (width-based only).
- Import: tab-group import not added.
- App-link preference stored; not yet consulted when opening links.
- Not Android: Mac extension/companion, Apple Shortcuts, Spotlight, iOS share pinning, Apple Intelligence, iPhone Duo.
