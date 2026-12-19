<!-- Defines concise performance and memory guidelines to follow when building or updating GlideKey features. -->

# GlideKey Performance Guidelines

Keep these rules in mind whenever adding or modifying features so typing stays instant, animations stay smooth, and background RAM stays low.

## 1. Core Principles (IME First)
- **Optimize for the typing path:** Key press, swipe tracking, haptic/sound feedback, and text commit must stay lightweight and non-blocking on the main thread.
- **Keep warm what's used often; release what isn't:** Never tear down the active language or `ComposeView` on every brief `onWindowHidden()`. Shed heavy resources in `onTrimMemory()` / `onLowMemory()`.
- **Lazy-load secondary features:** Panels like emoji, clipboard history, voice, translation, and custom themes must load data/resources only when opened—never eagerly inside `GlideKeyImeService.onCreate()`.

## 2. Memory & Caches
- **Bound every cache:** Do not add unbounded global `HashMap` / `ConcurrentHashMap` caches. Every new cache must have a `clearCache()` or eviction method wired into `GlideKeyImeService.onTrimMemory()`.
- **Avoid keeping derived indexes alive:** If a feature builds lookup maps/indexes from another dataset (e.g., search indexes), expose a clear method and drop them on severe trim.
- **Downsample bitmaps & media:** Always decode images with `inJustDecodeBounds` + `inSampleSize`, match the actual rendered size (never full-screen resolution for a keyboard-sized view), prefer `RGB_565` for opaque backgrounds, and call `recycle()` on temporary bitmaps you allocate.
- **Minimize window surface size:** Keep full-screen (`MATCH_PARENT × MATCH_PARENT`) windows and offscreen blur layers strictly limited to modes that require them (such as floating mode with active blur).

## 3. Jetpack Compose & Rendering
- **Minimize recompositions:** Read frequently changing state inside narrow scopes or `drawWithContent` / `graphicsLayer` lambdas instead of recomposing the full keyboard tree.
- **Cache computed objects:** Wrap theme resolution, layout geometry, regexes, and derived lists in `remember(...)` or `derivedStateOf { ... }`.
- **Keep keys & icons lightweight:** Prefer simple shapes, cached drawables, and Material symbols over heavy nested modifiers, unnecessary `alpha`/`blur` layers, or allocations inside `Canvas` / `onDraw`.
- **Cancel coroutines & listeners cleanly:** Tie background flows, timers, and system listeners to the active lifecycle/scope and avoid polling when the keyboard is hidden.

## 4. Threading & Storage
- **Keep I/O off the main thread:** Run file reads, bitmap decoding, DataStore writes, dictionary parsing, and clipboard hashing on `Dispatchers.IO` or `Dispatchers.Default`.
- **Debounce high-frequency work:** Debounce search queries, drag-persistence writes, and live-preview updates so disk/CPU work runs once per pause instead of every frame.

## 5. Build & Verification Checklist
Before shipping a new feature, verify:
- [ ] Does it load anything inside `onCreate()` that isn't needed for basic typing? (If yes, lazy-load it.)
- [ ] Does it introduce any static/singleton cache or listener? (If yes, wire eviction into `onTrimMemory()` / cleanup into `onDestroy()`.)
- [ ] Does it load bitmaps or blur effects? (If yes, downsample to target bounds and avoid extra GPU layers.)
- [ ] Does it stay smooth on rapid key taps and quick hide/show cycles?
- [ ] Profile real-world RAM and frame times on a **minified release build** (R8 enabled), not only debug builds.
