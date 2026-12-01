# CI/CD for Invaders-SDP-23621

Reference document for the presentation topic **CI/CD**. Everything here
describes what this repository actually does, including the parts that are
currently not working. It is written so that it can be handed to a tool that
builds slides from it: each section is self-contained, states the concept, then
the concrete evidence from this repo.

![CI status](https://github.com/AyeJay21/Invaders-SDP-23621/actions/workflows/ci.yml/badge.svg)

---

## 1. The two words

**CI = Continuous Integration.** Every change is merged into `main` through a
pull request, and every pull request is automatically built and tested on a
clean machine before a human reviews it. The point is that integration problems
are found in minutes on a throwaway VM instead of days later on a teammate's
laptop.

**CD = Continuous Delivery / Continuous Deployment.** The same pipeline
produces a runnable artifact (here: `Invaders.jar`) and can publish it. Delivery
means "ready to ship at any time, a human presses the button"; deployment means
"it ships automatically".

**The rule of thumb used in this document:**

> Runs against the **source code** → CI.
> Runs against the **artifact that would be shipped** → CD.

Applied to this repo:

| Check | Against what | Therefore |
| --- | --- | --- |
| `javac` over `src/` | source | CI |
| JUnit suite in `tests/` | source | CI |
| Start the game from `bin/` and read its log | source build | CI |
| Start `Invaders.jar` and read its log | the release artifact | CD |

A pipeline that only ever compiles and tests source is CI. It becomes CD at the
moment something is packaged, versioned and handed to users.

---

## 2. The three objects in GitHub Actions

GitHub Actions has exactly three levels, and the vocabulary matters for the
slides:

| Level | What it is | Example here |
| --- | --- | --- |
| **Workflow** | one `.yml` file in `.github/workflows/` | `CI`, `Release` |
| **Job** | one unit of work on its own fresh VM, jobs run in parallel unless chained | `build`, `unit-tests`, `smoke` |
| **Step** | one command or one reusable action inside a job, steps run top to bottom | "Compile", `actions/setup-java@v4` |

```mermaid
flowchart TD
    E["Event<br/>pull_request / push"] --> W["Workflow<br/>.github/workflows/ci.yml"]
    W --> J1["Job: build<br/>own VM"]
    W --> J2["Job: unit-tests<br/>own VM"]
    W --> J3["Job: smoke<br/>own VM"]
    J1 --> S1["Step: checkout"]
    J1 --> S2["Step: setup-java 17"]
    J1 --> S3["Step: javac src"]
    J2 --> T1["Step: JUnit suite"]
    J3 --> U1["Step: xvfb + xdotool + run the game"]
    J3 --> U2["Step: grep the log"]
```

Two consequences that surprise people:

1. **Jobs do not share a disk.** `smoke` does not use the `bin/` that `build`
   produced. It checks out the repository again and compiles again. That is why
   a green pipeline costs more than one compile, and why the jobs are
   independent: one failing job does not hide the others.
2. **The VM is thrown away.** Nothing persists between runs except what you
   explicitly cache or upload. This repo caches only the JUnit launcher.

---

## 3. What happens on a pull request

```mermaid
sequenceDiagram
    participant Dev as Developer
    participant GH as GitHub
    participant VM as Fresh Ubuntu VM
    participant Rev as Reviewer

    Dev->>GH: open PR against main
    GH->>VM: start workflow "CI"
    VM->>VM: checkout, setup JDK 17
    VM->>VM: build / unit-tests / smoke (parallel)
    VM-->>GH: pass or fail per job
    GH-->>Dev: red or green check next to the commit
    Dev->>GH: push a fix (new commit)
    GH->>VM: start the whole pipeline again
    Rev->>GH: review, approve
    Dev->>GH: merge
    GH->>VM: start the pipeline once more on main
```

`ci.yml` listens to **two** events:

```yaml
on:
  pull_request:
    branches: [main]
  push:
    branches: [main]
```

So the same pipeline runs while the PR is open *and* again after the merge, on
`main`. The post-merge run is the one that proves the state of `main` is good,
because for a PR run GitHub tests the **merge result**, not your branch alone.

Run count for one feature branch with *n* pushes:

| Action | CI runs started |
| --- | --- |
| open the PR | 1 |
| every push to the branch | n |
| merge into `main` | 1 |
| **total** | **n + 2** |

---

## 4. The jobs in `ci.yml`

All three jobs use `ubuntu-latest` and `actions/setup-java@v4` with
`distribution: temurin`, `java-version: '17'`.

### 4.1 `build` — does it compile?

```bash
mkdir -p bin
javac -Xlint:all -d bin $(find src -name '*.java')
test -f res/graphics && test -f res/scores
```

`-Xlint:all` turns on every compiler warning, so sloppy code is visible in the
log. The second step is a cheap guard: the game loads `res/graphics` and
`res/scores` at runtime, and a compile-only check would not notice if those
folders disappeared.

### 4.2 `unit-tests` — is the logic still correct?

```bash
chmod +x tests/run-unit-tests.sh
./tests/run-unit-tests.sh
```

This is the job added for the Software Testing topic. It runs the JUnit 5 suite
in [`tests/`](../tests/README.md):

| Class | Class under test |
| --- | --- |
| `CooldownTest` | `engine.Cooldown` |
| `ScoreTest` | `engine.Score` |
| `GameSettingsTest` | `engine.GameSettings` |
| `DifficultyModeTest` | `engine.Difficulty` |

Current result: **32 tests found, 1 skipped (`@Disabled`), 31 successful,
0 failed**, about 300 ms.

Three details worth a slide each:

* **The exit code is the verdict.** The JUnit console launcher returns `1` as
  soon as one test fails; that is the entire mechanism by which a red test
  blocks a merge. Verified locally: a deliberately failing assertion produces
  exit code `1`.
* **JDK 17 is a floor, not a preference.** `run-unit-tests.sh` downloads
  `junit-platform-console-standalone-6.1.3.jar`, whose classes are compiled to
  Java 17 bytecode (class file major version 61). On JDK 11 the job would die
  with `UnsupportedClassVersionError` before running a single test.
* **Caching only saves seconds.**
  ```yaml
  - uses: actions/cache@v4
    with:
      path: tests/.junit/lib
      key: junit-console-${{ hashFiles('tests/run-unit-tests.sh') }}
  ```
  The key contains a hash of the script, and the JUnit version is a constant
  inside that script, so bumping the version automatically invalidates the
  cache.

`tests/run-unit-tests.sh` has no Maven or Gradle in front of it: it compiles
`src/**/*.java` plus the test sources with plain `javac` into
`tests/.junit/build/classes` and then calls the launcher. It downloads JUnit on
its own, so the workflow needs no extra setup step and the same command works on
a laptop and on the runner.

### 4.3 `smoke` — does the game actually start?

```bash
sudo apt-get install -y -q xvfb xdotool
xvfb-run -a bash -c '... java -cp bin:res engine.Core > game.log 2>&1 &
                     ... xdotool keydown Return / keyup Return ...'
grep -q "Exception" game.log            # fail if found
grep -q "player name screen" game.log   # fail if missing
grep -q "title screen" game.log         # fail if missing
```

This is the most interesting job to present, because the naive version of it
does not work. Four attempts, each failing for a different reason:

1. **"Compiles, therefore fine" is wrong.** A missing `res/font.ttf` made the
   game throw on the very first frame while the Swing window stayed open. The
   screen was blank white and the compile job was green.
2. **"The process is still running, therefore fine" is also wrong.** Swing keeps
   the event thread alive after the main thread dies, so `java` stays running
   even when the game has already thrown. The process staying alive proves
   nothing.
3. **A smoke test goes stale when the app changes.** The game later started
   opening a *player name* screen before the title screen, and that screen waits
   for a keypress. A headless run could never get past it, so the job went red
   on a perfectly healthy build. The fix is to drive it: `xdotool keydown
   Return`, wait 0.3 s, `keyup Return`. Not a tap — the game polls the keyboard
   60 times a second, so a single fast key event can fall between two reads. The
   job retries the key up to four times and stops as soon as the title screen
   appears.
4. **Only the log carries the verdict.** The game prints `player name screen`
   and then `title screen`. Both lines present and no `Exception` in the log is
   a real pass; anything else is a real failure.

That reasoning is a good quality-assurance argument for the slides: a test is
only worth its name if it *can* fail for the right reason. Note also that
`res/font.ttf` is git-ignored, so this job runs without it every time and
therefore also covers "fresh clone" and "IDE forgot `res` on the classpath".

---

## 5. The CD half: `release.yml`

Triggered on `push` to `main`:

```bash
mkdir -p bin && javac -Xlint:all -d bin $(find src -name '*.java')
cp -R res/. bin/
jar --create --file Invaders.jar --main-class engine.Core -C bin .
# then: start the jar under xvfb, press Enter with xdotool, read its log —
#       same reasoning as the smoke job, but against the artifact instead of
#       the source build
gh release delete latest --yes --cleanup-tag || true
gh release create latest Invaders.jar --prerelease ...
```

This is the CD part: it produces one versioned file that a user can download and
run, and it re-tests *that file*, not the sources. Deleting and recreating the
`latest` release makes it a rolling "always the newest build" channel rather
than a growing list of versions.

The jar check is a copy of the smoke job, not a shortcut: it presses Enter on
the player name screen and requires both screens in the log. That duplication
is deliberate — the smoke job proves the *sources* start, this one proves the
*packaged artifact* does, and `jar --main-class` or a missing `res/` resource
would only break the second.

---

## 6. The four workflows, honestly

`GITHUB_TOKEN` permissions, triggers and real run statistics for
`AyeJay21/Invaders-SDP-23621`:

| Workflow | Trigger | What it does | Runs | Result |
| --- | --- | --- | --- | --- |
| `ci.yml` | PR to `main`, push to `main` | build, unit tests, smoke test | 46 | 45 pass, 1 fail |
| `pr-title.yml` | PR opened/edited | enforces Conventional Commits in the title | 40 | active since the guard fix |
| `release.yml` | push to `main` | build the jar, smoke-test it, publish `latest` | 12 | active since the guard fix |
| `pr-review-reminder.yml` | cron `17 * * * *` | hourly reminder for PRs waiting > 6 h for review | 208 | dry run until enabled |

The single CI failure is a real, explainable one: run `44005288200` on the
branch `hanyang-space/player-profile` ("ask player name at game start") failed
the smoke job. That is exactly the class of bug the pipeline exists for — code
that compiles but breaks the first frame.

**A known defect worth a slide: all three non-CI workflows were dead for 260
runs.** Each carried the same job-level guard:

```yaml
if: github.repository == 'eoieiie/Invaders-SDP-23621'
```

That was the upstream course repo. It no longer exists, so the condition was
false in our fork and every job was skipped. GitHub reports "skipped" in a
friendly grey colour, which is why nobody noticed. The guard now names
`AyeJay21/Invaders-SDP-23621`, so the three workflows run for us and stay off
for anyone else's fork. Lesson for the slides: *a green pipeline is not a
tested pipeline* — skipped checks look harmless.

`release.yml` had a second defect on top: it timed the jar out after 10 s and
looked for the title screen, but the game now opens on a player name screen
that waits for a key. Fixing only the guard would have turned a silent skip
into a red build on a healthy jar. It now drives the name screen with
`xdotool`, exactly like the `smoke` job.

`pr-review-reminder.yml` additionally defaults to dry-run unless the repository
variable `PR_REMINDER_ENABLED` is `"true"`, and `pr-title.yml` enforces:

```
^(feat|fix|docs|refactor|test|ci|chore|style)(\([a-z0-9-]+\))?: [^ ](.*[^.])?$
```

i.e. `feat(score): add combo multiplier` — type, optional scope, colon, space,
description. That ties directly into the Git topic of the presentation.

---

## 7. "The run happened" vs "the merge is blocked"

Two different things that are easy to confuse:

| Question | Where it is decided | Status here |
| --- | --- | --- |
| Does the pipeline start on a PR? | `on:` in `ci.yml` | yes, automatic |
| Is a red pipeline a reason a human *should* not merge? | team agreement | yes |
| Is a red pipeline *technically prevented* from merging? | repository Settings → Branches → Branch protection / rulesets | **unverified** |

Only the third one is enforcement. It is a setting in the GitHub web UI, not a
file in the repo, which is why it cannot be reviewed in a pull request. If a
slide needs to claim "our pipeline blocks merges", that claim has to be checked
in Settings first, otherwise say "we treat red as blocking" — which is a
process, and a weaker statement.

---

## 8. Cost

GitHub Actions minutes are **unlimited and free for public repositories**. Even
the private-repo plan would not be reached: `n + 2` runs per feature branch, and
each run is roughly 30–60 s of a 2-core VM. Nothing here needs a paid runner.
Free minutes are the reason CI became standard practice: verification that used
to need a dedicated build server is now essentially free per commit.

---

## 9. Known gaps and next steps

Listed so the presentation can have an honest "what we would do next" slide:

1. **Branch protection.** Turn required status checks on for `main` so a red
   pipeline physically prevents the merge button from working.
2. **Test report in the PR.** The launcher can write JUnit XML
   (`--reports-dir`); a reporting action would then show failing test names
   directly in the PR instead of buried in the log.
3. **Split the download out of the test script** and add a proper dependency
   step, once the project grows a build tool. Today `tests/run-unit-tests.sh`
   is deliberately self-contained so it works on a laptop with nothing but a
   JDK.
4. **Merge queue**, if merges ever start colliding: GitHub re-runs the pipeline
   on the combined result before merging.
---

## 10. Live demo script (3 minutes)

1. Show the badge at the top of this page while on `main` → green.
2. Open `tests/DifficultyModeTest.java`, break one expected value, push to the
   PR branch.
3. Watch the `unit-tests` job go red; the log shows the failing assertion and
   `Process completed with exit code 1`.
4. Note that `build` and `smoke` stayed green in parallel — three jobs, three
   independent verdicts.
5. Revert, push, green again.
6. Merge, then open **Releases** → `latest` → download `Invaders.jar` and run
   it. That is the CD half: the same pipeline that tested the code published
   the artifact.
7. Optional honesty slide: open the Actions list and point at the 260 runs that
   say "skipped" — the three workflows were dead because their guard named a
   repository that no longer exists. Explain how you found it and how you fixed
   it. A real bug you caught scores better than a fake green pipeline.

---

## 11. Glossary

| Term | Meaning |
| --- | --- |
| Workflow | one `.yml` file, triggered by an event |
| Job | one VM, parallel by default |
| Step | one command or action inside a job |
| Runner | the machine that executes a job (`ubuntu-latest` here) |
| Action | reusable step published on the GitHub Marketplace (`actions/checkout`) |
| Artifact | a file a job produces and can upload (here `Invaders.jar`) |
| Cache | persisted directory between runs, restored by key |
| Branch protection | server-side rule that blocks merges until checks pass |
| Smoke test | shallow check that the thing starts at all |
| Flaky test | a test that passes and fails without a code change — the enemy of trust |

---

## 12. Files referenced

| File | Role |
| --- | --- |
| `.github/workflows/ci.yml` | CI: `build`, `unit-tests`, `smoke` |
| `.github/workflows/release.yml` | CD: jar + release |
| `.github/workflows/pr-title.yml` | Conventional Commits check |
| `.github/workflows/pr-review-reminder.yml` | hourly review reminder (dry run by default) |
| `tests/run-unit-tests.sh` | downloads JUnit, compiles, runs the suite |
| `tests/README.md` | what the four test classes cover, mapping to the lecture |
