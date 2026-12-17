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
    - Aspect ratio ~59:52.
    - Authentic iOS hooked return arrow (top-bar hook curving 90° down, 90° left into a `<` chevron).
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
2. **Gesture & Swipe Typing:**
   - Multi-point touch tracking, path decimation, and cosine-similarity dictionary scoring (`GestureWordDecoder`).
   - Dynamic real-time gesture trail overlays (Classic Ribbon, Neon Glow, Spark Dots).
3. **Google Voice Typing Integration (`GoogleVoiceTypingHelper`):**
   - Direct system handoff to Google Voice Typing / Google Speech Services.
   - Smooth fallback to the system voice input method or picker.
4. **Smart Suggestion & Quick-Paste Strip:**
   - 3-slot word prediction layout.
   - Quick-Paste suggestion chip displaying recently copied snippets with one-tap paste and dismiss.
   - Collapsible utility bar with Clipboard Manager, Google Voice Typing, and Settings.
5. **Clipboard Manager (`ClipboardKeyboardPanel` & `ClipboardHistoryLogic`):**
   - Full-height in-keyboard clipboard page replacing the suggestion/toolbar strip with a single iOS header bar (enlarged back chevron, `Clipboard` count label, `Clear` action, and privacy toggle switch).
   - Responsive multi-column grid display (`LazyVerticalGrid`) for pinned and recent snippets, with lock masking for sensitive entries and one-tap paste.
6. **Emoji Keyboard (`EmojiKeyboardPanel` & `SystemEmojiCatalog`):**
   - Full-width iOS search pill across the top of the Emoji page, expanding into `EmojiSearchHeaderStrip` with a right-tucked clear (`×`) button.
   - Bottom navigation bar pairing containerless `ABC` and `Delete` actions with the scrollable/evenly distributed emoji category icons (`Recent`, `Smileys`, `People`, `Nature`, `Food`, `Travel`, `Activity`, `Objects`, `Symbols`, `Flags`).
   - Pre-indexed `SystemEmojiCatalog` (`byEmoji`, `searchWords`), pre-warmed catalog loading, hoisted category/grid scroll state, cached keycap shadow paths, and zero-overlap instant transitions between Emoji grid and Emoji Search for jank-free switching.
7. **Number & Symbols Layers (`GboardSymbolsLayout` & `NumberPadLayer`):**
   - Dedicated symbols (`?123`) and extended symbols (`=\<`) layers.
   - Dialpad/numberpad layer with continuous backspace repeater and sub-letter labels.
8. **Multi-Language Support (`KeyboardLanguage`):**
   - English (QWERTY), Arabic (العربية), Spanish (Español), French (AZERTY), German (QWERTZ).
   - Spacebar swipe to switch languages or switch keyboards.
9. **Companion Studio App:**
   - Appearance customization (Light, Dark, OLED Black, iOS Blue, Sunset, Forest, Neon).
   - Flash-free iOS toggle rows (`IosToggleRow` with `indication = null`), key height scaling, font selection, popup animations, gesture trail width, transparency adjustments.
   - Interactive keyboard playground screen to test layout, typing, and voice handoff.

---

## 3. Reliability & CI / CD Infrastructure

- **Robolectric Local JVM Tests:**
  - All Robolectric test classes are strictly pinned to `@Config(sdk = [36])`.
  - GitHub Actions workflow (`android-build.yml`) caches Robolectric jars (`~/.m2/repository/org/robolectric`) and prefetches the SDK 36 artifact using multi-retry `curl`, ensuring tests run 100% reliably in CI without `HttpURLConnection` network timeouts.
