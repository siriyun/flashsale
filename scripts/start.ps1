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
$env:MYSQL_PORT = if ($Mode -eq 'baseline') { '3308' } else { '3307' }
$env:REDIS_PORT = if ($Mode -eq 'baseline') { '6381' } else { '6380' }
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
