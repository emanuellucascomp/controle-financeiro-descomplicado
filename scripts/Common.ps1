Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$script:ProjectRoot = Split-Path $PSScriptRoot -Parent
$script:ComposeFile = Join-Path $script:ProjectRoot 'compose.yaml'
$script:EnvFile = Join-Path $script:ProjectRoot '.env'

function Invoke-Compose {
    param([Parameter(Mandatory = $true)][string[]]$DockerArguments)
    & docker compose --project-directory $script:ProjectRoot --env-file $script:EnvFile -f $script:ComposeFile @DockerArguments
    if ($LASTEXITCODE -ne 0) { throw "Docker Compose falhou (código $LASTEXITCODE)." }
}

function Assert-DatabaseReady {
    if (-not (Test-Path -LiteralPath $script:EnvFile -PathType Leaf)) { throw 'Crie o arquivo .env antes de executar.' }
    Invoke-Compose -DockerArguments @('exec', '-T', 'db', 'sh', '-c', 'exec pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB"')
}
