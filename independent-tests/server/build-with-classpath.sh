#!/usr/bin/env bash
set -euo pipefail
server_dir="$(cd -- "$(dirname -- "$0")" && pwd)"
: "${IA_TEST_COMPILE_CLASSPATH:?Set IA_TEST_COMPILE_CLASSPATH to the complete MCP/Forge 1.7.10 development compile classpath}"
ia_test_javac="${IA_TEST_JAVAC:-javac}"
mkdir -p "$server_dir/build/classes"
find "$server_dir/src/main/java" -name '*.java' -print > "$server_dir/build/sources.txt"
"$ia_test_javac" -source 8 -target 8 -encoding UTF-8 -cp "$IA_TEST_COMPILE_CLASSPATH" -d "$server_dir/build/classes" @"$server_dir/build/sources.txt"
cp -R "$server_dir/src/main/resources/." "$server_dir/build/classes/"
printf '%s\n' 'Compiled development classes only. Reobfuscate through the target RFG build before runtime installation.'
