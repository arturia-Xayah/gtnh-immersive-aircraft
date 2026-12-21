#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
source .local-env
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -XX:ActiveProcessorCount=2"
export JAVA_HOME="$IA_JDK25" GRADLE_USER_HOME="$IA_GRADLE_CACHE"
exec taskpolicy -b nice -n 10 "$IA_GRADLE/bin/gradle" "$@" --max-workers=2 --no-configuration-cache --console=plain "-Porg.gradle.java.installations.paths=$IA_JDK25,$IA_JDK8,$IA_JDK17"
