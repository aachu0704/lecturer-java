#!/bin/bash
# ==========================================================
# Lecturer Availability Management System - Run Script
# ==========================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# Ensure compiled
./compile.sh

# Detect Java runtime
JAVA_BIN="java"
if [ -x "/opt/homebrew/opt/openjdk/bin/java" ]; then
    JAVA_BIN="/opt/homebrew/opt/openjdk/bin/java"
fi

PORT="${PORT:-8080}"
echo "Starting Lecturer Availability System on port $PORT..."
PORT="$PORT" "$JAVA_BIN" -cp "bin:lib/*" Server
