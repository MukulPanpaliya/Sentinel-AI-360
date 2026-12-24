param([switch]$AI,[switch]$Monitoring)
$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { throw "Docker CLI not found. Install Docker Engine in WSL2 or Docker Desktop if eligible for free personal use." }
docker info *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker is not running. Start your Docker Engine." }
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
if (-not $env:COMPOSE_PARALLEL_LIMIT) { $env:COMPOSE_PARALLEL_LIMIT = "2" }
$composeArgs = @("compose")
if ($AI) { $composeArgs += @("--profile","ai") }
if ($Monitoring) { $composeArgs += @("--profile","monitoring") }
if ($AI) { 
    $env:AI_ENABLED = "true"
    docker compose --profile ai up -d ollama
    if ($LASTEXITCODE -ne 0) { throw "Ollama startup failed." }
    $line = Get-Content .env | Where-Object { $_ -match '^OLLAMA_MODEL=' } | Select-Object -First 1
    $model = if ($line) { $line.Split("=",2)[1] } else { "qwen2.5:3b" }
    $pulled = $false
    for ($i=0;$i -lt 3;$i++) {
        docker compose --profile ai exec -T ollama ollama pull $model
        if ($LASTEXITCODE -eq 0) { $pulled=$true;break }
        Start-Sleep -Seconds 5
    }
    if (-not $pulled) { throw "Ollama model pull failed." }
} else { $env:AI_ENABLED = "false" }
docker @composeArgs up -d --build
if ($LASTEXITCODE -ne 0) { throw "Compose startup failed." }
Write-Host "Waiting for Sentinel to respond..."
$line = Get-Content .env | Where-Object { $_ -match '^OPERATOR_PASSWORD=' } | Select-Object -First 1
$password = if ($line) { $line.Split("=",2)[1] } else { "sentinel-demo" }
$auth = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("operator:$password"))
$ready = $false
for ($i=0;$i -lt 60;$i++) {
    try {
        $r=Invoke-RestMethod -Uri "http://localhost:8090/api/sentinel/overview" -Headers @{Authorization="Basic $auth"} -TimeoutSec 5
        if ($null -ne $r.services) { $ready=$true;break }
    } catch {}
    Start-Sleep -Seconds 3
}
if (-not $ready) { docker compose ps; throw "Services did not become ready. Run docker compose logs --tail 100." }
Write-Host "Sentinel dashboard: http://localhost:8090"
Start-Process "http://localhost:8090"
