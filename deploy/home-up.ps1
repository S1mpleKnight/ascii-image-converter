$ErrorActionPreference = "Stop"

$dockerBin = "C:\Program Files\Docker\Docker\resources\bin"
if (Test-Path $dockerBin) {
	$env:Path = "$dockerBin;" + $env:Path
}

$root = Split-Path -Parent $PSScriptRoot
$front = Join-Path (Split-Path -Parent $root) "ascii-converter-front"
$dockerfile = Join-Path $front "Dockerfile"
$files = Join-Path (Split-Path -Parent $root) "file-management-service"
$filesDockerfile = Join-Path $files "Dockerfile"

if (-not (Test-Path $dockerfile)) {
	Write-Error "Expected frontend Dockerfile at $dockerfile. Clone ascii-converter-front next to ascii-image-converter."
}

if (-not (Test-Path $filesDockerfile)) {
	Write-Error "Expected file-management Dockerfile at $filesDockerfile. Clone file-management-service next to ascii-image-converter."
}

Set-Location $root
docker compose -f compose.yaml -f compose.home.yaml up --build -d
docker compose -f compose.yaml -f compose.home.yaml ps
