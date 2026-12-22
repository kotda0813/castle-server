#!/usr/bin/env bash
# Start the Mini Castle test server (Minecraft 1.8.9 clients, port 25566).
set -euo pipefail
cd "$(dirname "$0")/server"

JAVA=""
for candidate in "${JAVA_HOME:-}" "$HOME/workspace/tools/jdk8"; do
  if [ -n "$candidate" ] && [ -x "$candidate/bin/java" ]; then
    JAVA="$candidate/bin/java"
    break
  fi
done
if [ -z "$JAVA" ]; then
  JAVA="$(command -v java)"
fi

echo "eula=true" > eula.txt
exec "$JAVA" -Xms512M -Xmx1G -jar paper.jar nogui
