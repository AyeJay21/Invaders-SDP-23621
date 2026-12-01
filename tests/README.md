# Unit tests (`tests/`)

JUnit 5 unit tests for the game logic, written to match the Software Testing
lecture (`L12 Unit Testing`) point by point.

Run them with:

```bash
tests/run-unit-tests.sh          # whole suite
tests/run-unit-tests.sh CooldownTest   # one class
```

The script downloads `org.junit.jupiter:junit-jupiter:6.1.3` from Maven
Central into `tests/.junit/` (git-ignored), compiles `src/` plus the four test
classes, and runs the JUnit console launcher. Nothing in `src/` is touched.

## The four test classes

| Class | Class under test | What it covers |
| --- | --- | --- |
| `CooldownTest` | `engine.Cooldown` | Timer used for shooting, drawing and the level countdown |
| `ScoreTest` | `engine.Score` | One high-score entry and how entries are ordered |
| `GameSettingsTest` | `engine.GameSettings` | Level numbers, boundary values and invalid input |
| `DifficultyModeTest` | `engine.Difficulty` | Easy / Medium / Hard scaling on top of a level |

`DifficultyTest`, `SkipCountdownTest`, `TwoHitEnemyTest`, `FinalBossAttackTest`
and `EffectIntegrationTest` are older standalone `main()` harnesses kept for
the features they were written against. They are **not** part of the JUnit run.

## Lecture topic → where it is shown

| Lecture slide | Shown in |
| --- | --- |
| Why test: find defects, guard changes | Every test fails if the production behaviour changes |
| Unit testing: small testable behaviour | One behaviour per test method |
| Arrange → Act → Assert | Every test body is split into those three blocks |
| `@Test`, `@DisplayName` | All four classes |
| `assertEquals(expected, actual)` | `ScoreTest`, `GameSettingsTest`, `DifficultyModeTest` |
| `assertTrue` / `assertFalse` | `CooldownTest`, `DifficultyModeTest` |
| `assertArrayEquals` | `ScoreTest` (sorted score list), `DifficultyModeTest` (mode order) |
| `assertThrows` | `GameSettingsTest` (invalid two-hit counts) |
| `@BeforeEach` / `@AfterEach` | `CooldownTest` – a fresh cooldown per test |
| `@BeforeAll` / `@AfterAll` (static) | `CooldownTest` |
| `@Disabled("reason")` | `CooldownTest` – the 6-second real-time test |
| `@Timeout` | `CooldownTest` – a stuck test fails instead of hanging |
| `@Nested` | `DifficultyModeTest` – two-hit enemy rules |

## Normal, boundary and invalid cases

`GameSettings` is the clearest example, because its constructor is the only
place that can reject nonsense before a level starts:

* **normal** – every value is kept as given
* **boundary** – a 5 × 4 formation may have 19 two-hit enemies (one ordinary
  enemy must survive), but not 20
* **invalid** – a negative count, or a 1 × 1 formation whose only enemy becomes
  two-hit, throws `IllegalArgumentException`

`DifficultyModeTest` does the same for the mode scaling: Easy stops at 3
columns, Hard stops at 8 columns and 6 rows, and no mode shoots faster than
every 150 ms.

## IDE setup

The project has no build tool (no Maven/Gradle), so the editor does not know
about JUnit on its own and marks every `org.junit` import as unresolved. That
is an editor classpath problem, not a broken test: `run-unit-tests.sh` passes
the JAR explicitly and compiles cleanly.

Run the script once so the JAR exists, then:

* **VS Code** – `.vscode/settings.json` already points at it:
  `"java.project.referencedLibraries": ["tests/.junit/lib/*.jar"]`.
  After the first run use *Java: Clean Java Language Server Workspace*
  (Command Palette) once, then the imports resolve.
* **IntelliJ** – *Project Structure → Modules → Dependencies → + → JARs or
  Directories…* and pick `tests/.junit/lib/junit-platform-console-standalone-6.1.3.jar`.
  Optionally mark `tests` as a *Test Source Folder* in the same dialog.

## Running in CI

The `unit-tests` job in `.github/workflows/ci.yml` runs exactly the command
above on every pull request against `main` and on every push to `main`. The
launcher exits with `1` as soon as one test fails, so a red test blocks the
merge. See [docs/ci-cd.md](../docs/ci-cd.md) for the whole pipeline.

## Notes

* Tests run in well under a second and depend on no file, no Swing window and
  no network, so they give the same result on every machine.
* Each test builds its own object, so a test can be run alone and in any order.
* `CooldownTest` silences the game logger in `@BeforeAll` so the test output
  stays readable.
