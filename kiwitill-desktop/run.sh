#!/usr/bin/env bash
# KiwiTill desktop - compile and start (macOS / Linux). Needs Java 21 (JDK).
#   ./run.sh          connect to the KiwiTill server (http://localhost:8080)
#   ./run.sh --demo   offline demo with sample data
set -e
cd "$(dirname "$0")"
mkdir -p out
javac -d out $(find src/main/java -name "*.java")
java -cp out nz.kiwitill.desktop.KiwiTillDesktop "$@"
