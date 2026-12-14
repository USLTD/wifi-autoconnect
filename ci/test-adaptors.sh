#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mapfile -t sources < <(find wifi-autoconnector/src/ge/usltd/autoconnect/adaptor -name '*.java' -type f | sort)
javac --release 8 -encoding UTF-8 -d "$tmp" "${sources[@]}" tests/AdaptorTest.java
java -cp "$tmp" AdaptorTest

javac --release 8 -encoding UTF-8 -d "$tmp" wifi-autoconnector/src/ge/usltd/autoconnect/UpdatePolicy.java tests/UpdatePolicyTest.java
java -cp "$tmp" ge.usltd.autoconnect.UpdatePolicyTest
