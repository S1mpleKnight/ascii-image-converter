$ErrorActionPreference = "Stop"

$dockerBin = "C:\Program Files\Docker\Docker\resources\bin"
if (Test-Path $dockerBin) {
	$env:Path = "$dockerBin;" + $env:Path
}

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
docker compose -f compose.yaml -f compose.home.yaml down
