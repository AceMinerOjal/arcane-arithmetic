# Arcane Arithmetic

An offline scientific calculator for Android, written in **pure Java** — no Kotlin
and no third-party math libraries. It mirrors the Casio **fx-991EX "ClassWiz"**
workflow and the feature set of [MathDa CalcES](https://mathda.com/calculator/en-PH):
natural textbook display, exact-or-decimal results, and the full 991EX mode set.

The math core is a standalone, reusable Java library (`:engine`) shared by the
calculator UI, the table generator, the solver and the grapher (`:android-app`).

## Features

- **Natural textbook display** — stacked fractions, radicals, powers, big operators.
- **Exact ⇄ decimal** (S⇔D), scientific/engineering notation, degree/radian/grad.
- **Modes**: COMPUTE, COMPLEX, STAT, BASE-N, TABLE, MATRIX, VECTOR,
  EQUATION (simultaneous + polynomial), DISTRIBUTION, RATIO, UNIT CONVERSION.
- **Graph** — `y=f(x)`, implicit `f(x,y)=0`, inequalities (shaded), parametric and
  polar curves, constants-as-sliders, trace, table, roots/extrema/intersections,
  zoom/pan, PNG export and image share.
- **Step-by-step solver** ("Tales" style) for supported problem classes.
- **Keypad families**: ES PLUS, EX and CW; persistent history and variables.
- **Persistence** — variables, history and per-mode session state survive restart.
- **Accessibility** — TalkBack content descriptions and 48 dp touch targets.

## Repository layout

```
engine/       Pure-Java math engine + JUnit 5 tests (the only place with tests today)
  src/main/java/calc/engine/   lexer, parser, number types, functions, solver, stats, steps
  src/main/java/calc/graph/    graphing sampler/analyzer/sliders (UI-agnostic)
  src/test/                    unit + golden + fuzz tests
android-app/  Android application (framework-only; no AndroidX)
  src/main/java/calc/app/      ui / data / graph / keyboard / view
  src/main/res/                Catppuccin-Mocha theme, strings, draws
build.gradle, settings.gradle, gradle/  Gradle build + version catalog
calculator_java_guide.txt      Original build guide / parity spec
```

## Building

Requirements: JDK 21, Android SDK (compileSdk 36).

```bash
# Point the build at your SDK (or set ANDROID_HOME):
echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew :engine:test              # run the engine test suite
./gradlew :android-app:assembleDebug   # debug APK
./gradlew :android-app:assembleRelease # R8-shrunk release APK
./gradlew :android-app:lint
```

## On-device smoke test

With a phone or emulator connected over adb (debug APK installed):

```bash
python3 scripts/device_smoke.py
```

Drives the UI with uiautomator and checks compute, graph-session restore, PNG
export to Pictures, image share, provider URI security and the absence of
crashes. Reports `PASS`/`FAIL` per check and exits non-zero on failure.

### Release signing

Release builds are unsigned by default. To sign them, create
`keystore.properties` in the repo root (git-ignored):

```properties
storeFile=/absolute/path/to/release.jks
storePassword=…
keyAlias=…
keyPassword=…
```

## License

GPL-3.0-or-later. See [LICENSE](LICENSE). This project is not affiliated with Casio.
