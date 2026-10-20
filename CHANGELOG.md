# Changelog

All notable changes to this project are documented here. The format is based on
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project aims to
follow [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Gradle version catalog (`gradle/libs.versions.toml`).
- CI workflow (`.github/workflows/ci.yml`): engine tests, debug + release builds, lint.
- README and this changelog.
- Release hardening: R8 + resource shrinking, optional `keystore.properties` signing,
  backup/data-extraction rules, predictive-back support.
- Graph PNG export now writes to the system `Pictures` library (API 29+); graph
  **Share** sends the rendered image via the app's `ExportProvider`.
- `app_name` string resource and further string extraction.
- Compute mode now marks every empty math field (fraction parts, radicands,
  script slots, big-operator limits, matrix cells) with the placeholder box the
  GeoGebra renderer draws, filled in the Catppuccin `overlay0` token. GeoGebra's
  deliberately box-free cases (`log`, `ln`, `lg`, `exp`, and fenced/apply
  arguments) are matched exactly, so `log(` stays clean.
- Function names (`sin`, `log`, `ln`, `abs`, …) are treated as a single element
  by the caret. The cursor crosses the whole name in one press and **DEL removed
  a whole function call in one press** when the caret sits on the name or inside
  its still-empty `()`; ordinary characters keep their one-character delete.
  A function call followed by a filled argument still deletes the argument
  normally, character by character.

### Changed
- Integrals and summations now follow GeoGebra. A definite integral typesets as
  `\int\limits_{a}^{b} f\,\mathrm{d}x` — limits stacked over/under the sign and
  GeoGebra's `\,\mathrm{d}x` trailer after the integrand — and sums/products show
  the bound variable and start, `\sum_{k=1}^{n}` / `\prod_{k=1}^{n}`, using the
  dedicated `\sum`/`\prod` operators. Definite integrals are evaluated by
  GeoGebra's adaptive Gauss-Legendre quadrature (a 3-point rule compared against
  a 5-point rule, subdividing on disagreement) instead of adaptive Simpson;
  reversed bounds negate the result. The integral up/down caret now moves between
  the two limits rather than between the variable and the integrand.
- Graph sampling now runs on a background worker pool instead of the UI thread,
  so implicit/inequality plots no longer stall pan, zoom and slider drags. A
  worker count of `max(1, cores - 1)` keeps a core for the UI. Implicit curves
  and inequality regions are split into disjoint coarse-row bands (an exact
  partition of the single-pass grid, verified by tests) and fanned out across
  the pool; function/parametric/polar curves run on one worker each. A
  generation counter discards stale samples, and the last valid frame stays on
  screen while a new one is computed (`calc.graph.TileSampler`).
- Curve sampling is worker-safe: `Environment.copy()` snapshots the variable
  map, and `Expression.forEnv(env)` clones an expression onto a worker-local
  environment sharing the immutable parsed tree, so sampler threads never write
  the shared environment (`Expression` evaluation counter is now atomic).
- Graph export, table and analysis now run off the UI thread. Export resamples
  the fitted window in a single pass on a throwaway thread (no tiling) with its
  own paint/path set, so `onDraw` and the export never share mutable graphics
  state; the encoded PNG is written on the same worker and only the result is
  posted back.
- Simplified the integer-exponent guard in `Rational.pow` and made
  `DegreeMarked.equals`/`hashCode` mutually consistent.
- Graph sampling now follows GeoGebra's Euclidian plot package. Function,
  parametric and polar curves bisect until **both** the screen-space step
  (10 px) and the bend (10°, relaxed off-screen) are small, and every parameter
  value is evaluated once. Implicit curves and inequality regions are produced
  by a single adaptive marching-squares pass (coarse grid, then sub-division of
  the cells the contour crosses) instead of a uniform fine grid, so contours are
  several times finer at fewer evaluations.
- Graph renderer reworked along GeoGebra's Euclidian path code: each series is
  clipped to the viewport (with a small margin) and decimated (0.5 px) into a
  single reused `Path` drawn with one call; inequality regions are filled from
  merged horizontal run-lengths instead of per-cell rectangles; grid/axis lines
  are pixel-snapped with a faint 1/5 sub-grid and skip lines that sit on an axis;
  trace arrays are built only while trace is on and hit-testing prunes caches by
  their screen bounds. The clipping/decimation live in the pure-Java,
  unit-tested `calc.graph.PlotPath`.

- Main-calc text renderer (`MathView`) reworked: drawing reuses a shared
  scratch paint/path instead of allocating per frame, strokes are density-slaved
  to a 1 dp minimum, and colours come from the Catppuccin `Palette`. `abs`
  gets full-height stretchable bars (`Delimited`), identifiers support
  subscripts (`a_1`, `s_{ab}`), `sum`/`prod`/`integral` show upper/lower limits
  stacked against the operator with the body vertically centred, and rows space
  type-aware gaps (wide around binary operators, tight for implicit
  multiplication and unary signs) instead of a fixed gap. All new boxes
  contribute caret anchors.
- The keypad menu key shows only its `⚙` icon; the "MENU" shift label is gone,
  so the face stays glyph-only like the mode key.

### Fixed
- Graph function plots now break at vertical asymptotes that never change sign
  (e.g. `1/(x-3)^2`) and stop tracing once a point is a full viewport height
  outside the window, instead of bridging the pole.
- Graph share caption no longer uses the old "AndCalc" name.
- `E` is now the storage slot and lowercase `e` is Euler's constant (they no
  longer collide in the environment).
- Non-finite literals (e.g. `1E400`) raise Math ERROR instead of leaking
  `Infinity` into results.
- `solve()` bisection no longer reverses its bracket and returns a non-root.
- `asinh`/`acosh` no longer overflow for large magnitudes; `acosh` is stable
  near 1.
- `int`/`intg` raise Range ERROR instead of saturating to `Long.MAX_VALUE`.
- `rnd` rounds on the decimal boundary (2.675 → 2.68 at 2 digits) rather than
  expanding the binary value.
- Poisson with λ = 0 is a valid degenerate distribution instead of NaN;
  hypergeometric CDF validates its parameters like the PDF.
- Base-N shifts outside the word size raise Range ERROR instead of silently
  wrapping (`n mod 64`).
- The quadratic solver's small root keeps full precision when `b² ≫ 4ac`.
- Graph analysis no longer reports vertical asymptotes as roots.
- Main calculator state (Ans chain, expression, replay) and the GRAPH session
  (plots + sliders) survive rotation; specialist modes keep their inputs.
- Variables edited on the VARIABLES screen are no longer reverted by a stale
  in-memory environment when returning to the calculator.
- Typing on the keypad no longer crashes with a `NullPointerException` in the
  TeX renderer's `CharBox.draw`: a freshly created `Graphics2DA` reported a
  `null` current font, which `CharBox` dereferences before setting its own.
  The Android binding now falls back to the paint's default font, matching the
  renderer's desktop graphics stub.

### Changed
- `MainActivity` is locked to portrait: the fixed 6-row keypad cannot offer
  usable touch targets in a short landscape window (graph and data screens
  still rotate). Dialogs are dismissed on teardown; graph edits are debounced.
- Release builds get a `calc.and.debug` application id so debug and release can
  be installed side by side; CI now uploads the release APK and reports.

### Notes
- Both the editable line (`MathView`) and read-only math (`MathText`) now typeset
  through the vendored GeoGebra TeX renderer (`LatexWriter` → `retEx`), so glyphs,
  spacing and caret geometry match GeoGebra directly. The earlier hand-rolled
  `MathLayout` constants (script factors, fraction gaps, big-op spacing, …) are
  therefore no longer on the drawing path; `MathLayout` remains only as an engine
  layout primitive used by tests. The app-side `MathRenderer` and `AndroidMetrics`
  it needed have been removed.
- **Structural caret (GeoGebra parity).** The editable caret is now a structural
  position over the display tree (`calc.math.CaretTree` + `FieldPos`), modelled on
  GeoGebra's `CursorController`, instead of a bare source index. A caret is a
  *field* plus an offset: left/right cross a construct prefix (a function name,
  a radical, a script) in a single press and step in and out of fields; up/down
  use each construct's declared up/down index and land at **offset 0** of the
  target field (fraction numerator↔denominator, power base↔exponent, subscript,
  big-operator limits, integral lower↔upper), bubbling out of nested constructs;
  empty fields (an empty numerator, an empty `sin()` argument) keep a caret stop
  so the caret can sit inside them. `MainActivity` re-anchors the position after
  every edit against the freshly built tree. The old index-based `CaretNav` and
  its `slot set` are superseded and removed.
- **Tap targeting and scroll padding (N5).** A tap now picks the caret with
  GeoGebra's `MathFieldInternal` cost — the Manhattan distance to the caret's own
  baseline point, scanned in reading order — and snaps back *before* an empty
  field marker (`moveCaretToClosestValidPoint`), so tapping just after an empty
  box lands inside it rather than after it. Horizontal scrolling mirrors
  `getHorizontalScroll`: the caret is kept `PADDING_LEFT_SCROLL` (20 dp, clamped
  to a third of the visible width) from either edge.

## Milestones (pre-release)

- **m1** pure-Java engine (exact rationals/decimals, lexer, Pratt parser, functions).
- **m2/m3** 991EX keypad, natural 2D textbook display, `MathView` renderer, themes.
- **m4** function parity, calculus special forms, constants, unit conversion, steps.
- **m5** STAT, DISTRIBUTION, TABLE.
- **m6** COMPLEX, BASE-N, MATRIX, VECTOR, EQUATION, RATIO.
- **m7** GRAPH tab (functions, implicit, inequalities, parametric, polar, sliders).
- **m8** persistence, variables tab, graph performance, accessibility.
- **m9** branding, Quick Settings tile, immersive mode, package split, i18n, lint.
