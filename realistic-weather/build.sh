#!/usr/bin/env bash
# Builds the mod jar. Requires JDK 17 (NOT 21). Downloads Gradle 8.1.1 on first run.
set -e
if ! java -version 2>&1 | grep -q '"17\.'; then
  echo "[!] Default java is not 17. Install JDK 17 and point JAVA_HOME/PATH to it." >&2
  exit 1
fi
if [ ! -x .gradle-dist/gradle-8.1.1/bin/gradle ]; then
  mkdir -p .gradle-dist
  curl -L -o .gradle-dist/gradle.zip https://services.gradle.org/distributions/gradle-8.1.1-bin.zip
  unzip -q -o .gradle-dist/gradle.zip -d .gradle-dist
fi
.gradle-dist/gradle-8.1.1/bin/gradle build --no-daemon
echo "Done. Mod jar is in build/libs/"
