# GlideKey — Architecture & Design Document (iOS 26 Style)

GlideKey is an iOS 26-inspired custom Input Method Service (`InputMethodService`) and companion Studio app built using modern Kotlin and Jetpack Compose.

---

## 1. Design Philosophy & iOS 26 Aesthetics

- **Authentic Apple Visual Language:**
  - Precision keycaps with iOS-standard drop shadows (`1.5dp`), dynamic translucency, rounded corners (`5.5dp` default), and active-press micro-scaling (`0.96f`).
  - Haptic feedback aligned with iOS Taptic Engine ticks.
  - Authentic acoustic keypress audio (synthesized iOS-style click sounds with separate pitch for letters, space, backspace, and control keys).
  - Sound muting on utility icons (strip toggle, mic, clipboard, settings) to avoid awkward auditory feedback.
- **Iconography & Function Keys:**
  - **Shift Key (`AppleShiftIcon`):**
    - Aspect ratio ~47:40.
    - `OFF`: Bold rounded outline arrow.
    - `SINGLE`: Solid filled accent arrow.
    - `CAPS_LOCK`: Solid filled arrow with a rounded underline bar.
  - **Delete Key (`AppleDeleteIcon`):**
    - Aspect ratio ~41:35.
    - Rounded badge outline with centered `×` cross.
  - **Return / Action Key (`AppleReturnIcon` / `DynamicEnterKeyContent`):**
    - Uses `ic_sf_return` SF VectorDrawable with dynamic tinting across keyboard and Studio preview surfaces.
  - **Emoji Key (`AppleIosEmojiIcon`):**
    - Aspect ratio 1:1.
    - Light Theme: Crisp bold circular outline, oval pill eyes, and wide open D-shaped smiling mouth.
    - Dark Theme: Solid filled face with punched-out oval eyes and open D-mouth using `PathFillType.EvenOdd`.
  - **Microphone Key (`AppleIosMicIcon`):**
    - Aspect ratio ~50:73.
    - Light Theme: Outlined microphone capsule with rounded U-cradle, vertical stem, and horizontal base bar.
    - Dark Theme: Solid filled capsule matching the emoji dark style.
  - **Globe / Language Switcher (`AppleIosGlobeIcon`):**
    - Aspect ratio ~56:57.
    - Outer circular outline, equator, central meridian, elliptical vertical longitudes, and curved top/bottom latitude arcs.
  - **Clipboard Key (`AppleIosClipboardIcon`):**
    - Aspect ratio ~38:46.
    - Light Theme: Outlined clipboard board with top clamp clip and horizontal document lines.
    - Dark Theme: Solid filled board with cut-out clip notch and document lines.
  - **Settings Gear (`AppleIosGearIcon`):**
    - Aspect ratio 1:1.
    - Light Theme: Outlined 6-tooth gear with rounded tooth valleys and center circular hole.
    - Dark Theme: Solid filled 6-tooth gear with punched-out center circular hole.
  - **Chevron Toggle (`AppleStripChevronIcon`):**
    - Aspect ratio ~9:14.
    - Minimalist iOS arrow that rotates dynamically when expanding/collapsing the toolbar.

---

## 2. Core Features & Capabilities

1. **Input Method Service (`GlideKeyImeService`):**
   - Direct integration with Android's `InputMethodService` and `InputConnection`.
   - Lifecycle-managed Compose window attachment with edge-to-edge system insets handling.
   - Snug, flush window docking with zero gap so browser toolbars and host app contents sit directly against the keyboard tray, combined with frosted background blur, dynamic transparency, and adaptive floating/docked layout modes.
   - **One-Handed & Floating Ergonomics (`OneHandedControls`):** Smooth spring-animated `LEFT <-> RIGHT` side switching with crossfading side gutter; anchored expansion back to full width (expands from the docked side into the free space rather than centering); non-jumping floating `OneHandedEditOverlay` positioned above the keyboard card with invariant frame padding; L-shaped outer corner brackets and outside edge resize bars; and full-screen floating travel backed by dynamic `MATCH_PARENT` touch-through IME insets.
2. **Gesture & Swipe Typing:**
   - Multi-point touch tracking, path decimation, and cosine-similarity dictionary scoring (`GestureWordDecoder`).
   - Dynamic real-time gesture trail overlays (Classic Ribbon, Neon Glow, Spark Dots).
3. **Google Voice Typing Integration (`GoogleVoiceTypingHelper`):**
   - Direct system handoff to Google Voice Typing / Google Speech Services.
   - Smooth fallback to the system voice input method or picker.
4. **Smart Suggestion & Quick-Paste Strip & Spacebar Trackpad Mode:**
   - 3-slot word prediction layout with Quick-Paste chip, contextual emoji pills, and collapsible utility bar (Clipboard, Translate, Voice Typing, One-Handed, Settings).
   - **iOS Spacebar Trackpad Navigation (`BottomControlRow`, `LocalKeycapContentAlpha`):** Long-pressing or sliding across the Spacebar enters precision cursor trackpad mode (`8dp` step per character for fast, Gboard-grade cursor travel) and fades all keycap glyphs and `SuggestionStrip` items out via GPU render layers with subtle iOS easing, restoring them cleanly on release.
5. **On-Device Translator (`OnDeviceTranslatorEngine` & `TranslateKeyboardBar`):**
   - Powered locally by Google ML Kit On-Device Translation (`com.google.mlkit:translate`) and ML Kit Language ID (`com.google.mlkit:language-id`) for optional auto-detection—no API key, billing, or cloud transmission of typed text.
   - Smooth toolbar-only `AnimatedContent` transition (`fade` + vertical slide + clipped `SizeTransform`) when opening and closing Translate while keeping the keyboard keys below completely stationary.
   - Full-width draft input pill without a redundant insert box: streams live debounced (260 ms) translations directly into the target text field using atomic `beginBatchEdit`/`endBatchEdit` replacement; deleting or clearing the translation box deletes the live translation from the target field immediately, while pressing Enter/Done clears the translation box and leaves the translated text in the target field.
   - Displays an inline on-demand Download button with estimated pack size (`~30 MB`) when a language pack is missing; while downloading, shows the language and pack size, a `LinearProgressIndicator`, and a Cancel button (`×`), plus a full-height 2-column `TranslateLanguagePickerPanel` showing offline availability across 26 supported languages.
   - Selected source and target languages persist in DataStore via `KeyboardPreferencesRepository`.
6. **Clipboard Manager (`ClipboardKeyboardPanel` & `ClipboardHistoryLogic`):**
   - Full-height in-keyboard clipboard page matching `MAIN_TYPING` vertical geometry and replacing the suggestion/toolbar strip with a single iOS header bar (enlarged back chevron, `Clipboard` count label, `Clear` action, and privacy toggle switch), transitioning in/out with zero dual-tree overlap, single-sync clipboard refresh, and a GPU-only fade-and-settle reveal.
   - Responsive multi-column grid display (`LazyVerticalGrid`) for pinned and recent snippets, with lock masking for sensitive entries and one-tap paste.
7. **Emoji Keyboard (`EmojiKeyboardPanel` & `SystemEmojiCatalog`):**
   - Full-width iOS search pill across the top of the Emoji page, expanding edge-to-edge into `EmojiSearchHeaderStrip` without a Cancel button and with a right-tucked clear (`×`) button; the Return key dynamically becomes `Done` (`ImeActionType.DONE`) and dismisses Emoji Search back into the Suggestion strip + QWERTY keyboard in a single frame (zero IME window resize vibration or overlapping frames) with a subtle GPU fade-and-settle inside `SuggestionStrip`.
   - The `EmojiSearchHeaderStrip` horizontal results `LazyRow` resets automatically to index `0` on every search query change or clear, even when consecutive queries all have matches.
   - Horizontally scrolling continuous multi-row emoji grid (`LazyHorizontalGrid`, iOS-style swipe right across categories) with generous full-height category gap spacers separating distinct emoji groups, synchronized with the 9 custom iOS bottom category tab icons (`Recent`, `Smileys & People`, `Nature`, `Food`, `Activity`, `Travel`, `Objects`, `Symbols`, `Flags`) alongside containerless `ABC` and `Delete` keys.
   - Exact height parity with `MAIN_TYPING`, zero-overlap single-tree switching with a lightweight GPU-only reveal (eliminating cross-window blur `SizeTransform` lag in external apps), cached `HorizontalEmojiGridModel` (zero rebuild on panel reopen or category tab tap), direct synchronous row calculation, and guarded IME system-bar updates.
8. **Number & Symbols Layers (`GboardSymbolsLayout` & `NumberPadLayer`):**
   - Dedicated symbols (`?123`) and extended symbols (`=\<`) layers.
   - Dialpad/numberpad layer matching `MAIN_TYPING` vertical height with evenly distributed rows, zero-overlap single-tree switching (no `SizeTransform` IME window resize shake), conditional GPU-only reveal when switching from another surface, continuous backspace repeater, and sub-letter labels.
9. **Multi-Language Support (`KeyboardLanguage`):**
   - English (QWERTY), Arabic (العربية), Spanish (Español), French (AZERTY), German (QWERTZ).
   - Spacebar swipe to switch languages or switch keyboards, with a crisp bold corner language badge (`space_minimal_lang_badge`) in minimal spacebar mode.
10. **Companion Studio App:**
   - Cohesive iOS 26 floating liquid-glass bottom pill bar (`IosLiquidGlassBottomBar`) and tablet `NavigationRail` using paired outline/filled SF Symbol-style vector icons (`ic_sf_keyboard`, `ic_sf_paintpalette`, `ic_sf_gearshape`).
   - Minimal `GlideKey` top title bar in the Keyboard Playground alongside quick language and light/dark toggles.
   - Appearance customization (Light, Dark, OLED Black, iOS Blue, Sunset, Forest, Neon).
   - Flash-free iOS toggle rows (`IosToggleRow` with `indication = null`), key height scaling, font selection, popup animations, gesture trail width, transparency adjustments, and an About section crediting Mohammed Elsir with app info and a GitHub link.
   - Interactive keyboard playground screen to test layout, typing, and voice handoff.

---

## 3. Reliability & CI / CD Infrastructure

- **Robolectric Local JVM Tests:**
  - All Robolectric test classes are strictly pinned to `@Config(sdk = [36])`.
  - GitHub Actions workflow (`android-build.yml`) caches Robolectric jars (`~/.m2/repository/org/robolectric`) and prefetches the SDK 36 artifact using multi-retry `curl`, ensuring tests run 100% reliably in CI without `HttpURLConnection` network timeouts.
