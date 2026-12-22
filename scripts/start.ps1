param([ValidateSet('baseline', 'optimized', 'cluster')][string]$Mode = 'optimized')
$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$env:MODE = if ($Mode -eq 'baseline')
{
    'baseline'
}
else
{
    'optimized'
}
$env:COMPOSE_PROJECT_NAME = if ($Mode -eq 'baseline')
{
    'miaosha-baseline'
}
else
{
    'miaosha'
}
$env:PORT = if ($Mode -eq 'baseline')
{
    '8081'
}
else
{
    '8080'
}
$count = if ($Mode -eq 'cluster')
{
    2
}
else
{
    1
}
docker compose up -d --build --scale "app=$count" --wait
if ($LASTEXITCODE -ne 0)
{
    throw 'Compose startup failed'
}
Invoke-RestMethod "http://localhost:$env:PORT/api/health"
