[CmdletBinding()]
param([Parameter(Mandatory = $true)][string]$BackupFile)
. (Join-Path $PSScriptRoot 'Common.ps1')
if (-not (Test-Path -LiteralPath $BackupFile -PathType Leaf)) { throw 'Arquivo de backup não encontrado.' }
$source = (Resolve-Path -LiteralPath $BackupFile).Path
if ([IO.Path]::GetExtension($source) -ne '.dump') { throw 'Selecione um backup .dump criado pelo script Backup.ps1.' }
if (Test-Path -LiteralPath "$source.sha256" -PathType Leaf) {
    $expected = (Get-Content -LiteralPath "$source.sha256" -Raw).Trim()
    $actual = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
    if ($actual -ne $expected) { throw 'Checksum inválido. A restauração foi cancelada.' }
} else {
    Write-Warning 'Arquivo .sha256 ausente. A integridade será verificada pelo pg_restore.'
}
Assert-DatabaseReady
$remote = '/tmp/financas-' + [guid]::NewGuid().ToString('N') + '.dump'
$stopped = $false
try {
    Invoke-Compose -DockerArguments @('cp', $source, "db:$remote")
    Invoke-Compose -DockerArguments @('exec', '-T', 'db', 'pg_restore', '--list', $remote)
    Write-Warning 'A restauração substituirá os dados do banco desta instalação. Faça um backup atual antes de continuar.'
    $confirmation = Read-Host 'Digite RESTAURAR para confirmar a substituição dos dados'
    if ($confirmation -cne 'RESTAURAR') { Write-Host 'Restauração cancelada. Nenhum dado foi substituído.'; return }
    $stopped = $true
    Invoke-Compose -DockerArguments @('stop', 'app')
    Invoke-Compose -DockerArguments @('exec', '-T', 'db', 'sh', '-c', 'exec pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists --single-transaction --exit-on-error --no-owner --no-acl "$1"', 'restore', $remote)
    Write-Host 'Restauração concluída. Os objetos presentes no backup foram restaurados.'
} finally {
    try {
        Invoke-Compose -DockerArguments @('exec', '-T', 'db', 'rm', '-f', '--', $remote)
    } catch {
        Write-Warning 'Não foi possível limpar o arquivo temporário do container. Nenhum backup do host foi removido.'
    }
    if ($stopped) { Invoke-Compose -DockerArguments @('start', 'app') }
}
