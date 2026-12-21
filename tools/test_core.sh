#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/core-test
javac -d build/core-test app/src/main/java/com/anchor/focus/CoreRules.java tests/CoreRulesTest.java
java -cp build/core-test com.anchor.focus.CoreRulesTest
