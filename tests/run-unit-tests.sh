#!/usr/bin/env bash
#
# Runs the JUnit 5 unit tests in this directory.
#
# The project has no build tool: the game is compiled with javac and the CI
# only checks that it compiles and reaches the title screen. So this script
# does the three things a build tool would do for us:
#
#   1. fetch the JUnit console launcher (once, into tests/.junit/lib)
#   2. compile src/ plus the *Test.java files into tests/.junit/build
#   3. run the console launcher over those classes
#
# Usage:
#   tests/run-unit-tests.sh              # run every test
#   tests/run-unit-tests.sh CooldownTest # run one class (matches by pattern)
#
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$HERE/.." && pwd)"

# Version used in the Software Testing lecture.
JUNIT_VERSION="6.1.3"
JUNIT_JAR="$HERE/.junit/lib/junit-platform-console-standalone-$JUNIT_VERSION.jar"
JUNIT_URL="https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/$JUNIT_VERSION/junit-platform-console-standalone-$JUNIT_VERSION.jar"

CLASSES="$HERE/.junit/build/classes"
SELECTOR="${1:-}"

if [ ! -f "$JUNIT_JAR" ]; then
    echo "==> Downloading JUnit $JUNIT_VERSION"
    mkdir -p "$(dirname "$JUNIT_JAR")"
    curl -fsSL -o "$JUNIT_JAR" "$JUNIT_URL"
fi

echo "==> Compiling src and the unit tests"
rm -rf "$CLASSES"
mkdir -p "$CLASSES"
# Only the JUnit classes are compiled here; the older *Test.java files in this
# directory are standalone main() harnesses with their own run instructions.
# shellcheck disable=SC2046
javac -Xlint:all -d "$CLASSES" -cp "$JUNIT_JAR" \
    $(find "$ROOT/src" -name '*.java') \
    "$HERE/CooldownTest.java" \
    "$HERE/ScoreTest.java" \
    "$HERE/GameSettingsTest.java" \
    "$HERE/DifficultyModeTest.java"

echo "==> Running the tests"
if [ -n "$SELECTOR" ]; then
    exec java -jar "$JUNIT_JAR" execute \
        --class-path "$CLASSES:$ROOT/res" \
        --select-class "$SELECTOR" \
        --details=tree
fi

exec java -jar "$JUNIT_JAR" execute \
    --class-path "$CLASSES:$ROOT/res" \
    --scan-class-path "$CLASSES" \
    --details=tree
