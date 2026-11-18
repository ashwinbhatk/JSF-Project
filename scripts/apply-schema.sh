#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root"
# Java reads .env as properties. Do not source it as executable shell code.
mvn -B -ntp -f idp-server/pom.xml -DskipTests compile exec:java
