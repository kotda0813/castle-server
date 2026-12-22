#!/usr/bin/env bash
# Build CastleCore against Paper 1.8.8 (protocol 47, Minecraft 1.8.9 clients).
set -euo pipefail
cd "$(dirname "$0")"

JAVA_HOME_CANDIDATES=("${JAVA_HOME:-}" "$HOME/workspace/tools/jdk8")
JAVAC=""
JAR=""
for candidate in "${JAVA_HOME_CANDIDATES[@]}"; do
  if [ -n "$candidate" ] && [ -x "$candidate/bin/javac" ]; then
    JAVAC="$candidate/bin/javac"
    JAR="$candidate/bin/jar"
    break
  fi
done
if [ -z "$JAVAC" ]; then
  JAVAC="$(command -v javac)"
  JAR="$(command -v jar)"
fi

mkdir -p server/cache
if [ ! -f server/paper.jar ]; then
  echo "Downloading Paper 1.8.8 build 445..."
  curl -sL -o server/paper.jar \
    "https://fill-data.papermc.io/v1/objects/7ff6d2cec671ef0d95b3723b5c92890118fb882d73b7f8fa0a2cd31d97c55f86/paper-1.8.8-445.jar"
fi
if [ ! -f server/cache/mojang_1.8.8.jar ]; then
  echo "Downloading vanilla 1.8.8 server jar (Paperclip patch source)..."
  curl -sL -o server/cache/mojang_1.8.8.jar \
    "https://piston-data.mojang.com/v1/objects/5fafba3f58c40dc51b5c3ca72a98f62dfdae1db7/server.jar"
fi
JAVA_BIN="$(dirname "$JAVAC")/java"
if [ ! -f server/cache/patched_1.8.8.jar ]; then
  echo "Patching Paper (first run)..."
  (cd server && echo "eula=true" > eula.txt && echo stop | "$JAVA_BIN" -Xmx1G -jar paper.jar nogui > /dev/null 2>&1 || true)
fi

rm -rf build/classes
mkdir -p build/classes server/plugins
"$JAVAC" -encoding UTF-8 -source 8 -target 8 -cp server/cache/patched_1.8.8.jar -d build/classes \
  src/main/java/dev/sho/castle/CastleCore.java
cp src/main/resources/plugin.yml build/classes/
"$JAR" cf server/plugins/CastleCore.jar -C build/classes .
echo "Built server/plugins/CastleCore.jar"
