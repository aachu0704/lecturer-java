#!/bin/bash
# ==========================================================
# Lecturer Availability Management System - WAR Packaging Script
# ==========================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

# Ensure compiled
./compile.sh

JAR_BIN="jar"
if [ -x "/opt/homebrew/opt/openjdk/bin/jar" ]; then
    JAR_BIN="/opt/homebrew/opt/openjdk/bin/jar"
fi

WAR_DIR="target/war"
rm -rf target
mkdir -p "$WAR_DIR/WEB-INF/classes" "$WAR_DIR/WEB-INF/lib"

# Copy frontend web files
cp -r web/* "$WAR_DIR/"

# Copy compiled classes
cp -r bin/* "$WAR_DIR/WEB-INF/classes/"

# Copy runtime dependencies (exclude servlet-api which is provided by Tomcat)
cp lib/mysql-connector-j-*.jar "$WAR_DIR/WEB-INF/lib/" 2>/dev/null || true
cp lib/gson-*.jar "$WAR_DIR/WEB-INF/lib/" 2>/dev/null || true

# Package WAR
cd "$WAR_DIR"
"$JAR_BIN" -cvf ../lecturer-java.war *
cd "$SCRIPT_DIR"

echo "=================================================="
echo "WAR successfully created at: target/lecturer-java.war"
echo "Deploy this file by copying to Tomcat's webapps/ folder."
echo "=================================================="
