#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
docker compose -f compose.yaml -f compose.home.yaml down
