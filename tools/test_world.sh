#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/world-test
javac -d build/world-test app/src/main/java/com/anchor/focus/RealmCatalog.java app/src/main/java/com/anchor/focus/IslandMesh.java tests/IslandMeshTest.java
java -Xmx512m -cp build/world-test com.anchor.focus.IslandMeshTest
