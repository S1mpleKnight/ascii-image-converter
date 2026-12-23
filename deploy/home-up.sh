#!/usr/bin/env bash
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
front="$(cd "$root/../ascii-converter-front" && pwd)"
files="$(cd "$root/../file-management-service" && pwd)"

if [[ ! -f "$front/Dockerfile" ]]; then
	echo "Expected frontend Dockerfile at $front/Dockerfile" >&2
	echo "Clone ascii-converter-front next to ascii-image-converter." >&2
	exit 1
fi

if [[ ! -f "$files/Dockerfile" ]]; then
	echo "Expected file-management Dockerfile at $files/Dockerfile" >&2
	echo "Clone file-management-service next to ascii-image-converter." >&2
	exit 1
fi

cd "$root"
docker compose -f compose.yaml -f compose.home.yaml up --build -d
docker compose -f compose.yaml -f compose.home.yaml ps
