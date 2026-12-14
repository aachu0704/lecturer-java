#!/bin/bash
# ==========================================================
# Lecturer Availability Management System - Compilation Script
# ==========================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

mkdir -p bin

JAVAC_BIN="javac"
if [ -x "/opt/homebrew/opt/openjdk/bin/javac" ]; then
    JAVAC_BIN="/opt/homebrew/opt/openjdk/bin/javac"
fi

echo "Compiling Java source files (target JDK 21) with $JAVAC_BIN..."
"$JAVAC_BIN" --release 21 -encoding UTF-8 -cp "lib/*" -d bin src/*.java

echo "Compilation successful! Class files are in bin/"
