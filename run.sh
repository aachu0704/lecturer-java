#!/bin/bash
# ==========================================================
# Lecturer Availability Management System - Run Script
# ==========================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# Load local .env if present (never commit .env)
if [ -f ".env" ]; then
    set -a
    source .env
    set +a
fi

./compile.sh

JAVA_BIN="java"
if [ -x "/opt/homebrew/opt/openjdk/bin/java" ]; then
    JAVA_BIN="/opt/homebrew/opt/openjdk/bin/java"
fi

PORT="${PORT:-8080}"
echo "Starting Lecturer Availability System on 0.0.0.0:$PORT..."
PORT="$PORT" "$JAVA_BIN" -cp "bin:lib/*" Server
