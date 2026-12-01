# Requer Windows PowerShell 5.1+ ou PowerShell 7 e Docker Desktop.
[CmdletBinding()]
param([string]$BackupDirectory = (Join-Path (Split-Path $PSScriptRoot -Parent) 'backups'))
. (Join-Path $PSScriptRoot 'Common.ps1')
Assert-DatabaseReady
New-Item -ItemType Directory -Force -Path $BackupDirectory | Out-Null
$directory = (Resolve-Path -LiteralPath $BackupDirectory).Path
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss-fff'
$token = [guid]::NewGuid().ToString('N')
$remote = "/tmp/financas-$token.dump"
$destination = Join-Path $directory "financas-$stamp-$token.dump"
$partial = "$destination.partial"
try {
    # Arquivo binário: nunca passar pg_dump por redirecionamento ou pipeline do PowerShell.
    Invoke-Compose -DockerArguments @('exec', '-T', 'db', 'sh', '-c', 'exec pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" --format=custom --no-owner --no-acl --file="$1"', 'backup', $remote)
    Invoke-Compose -DockerArguments @('exec', '-T', 'db', 'pg_restore', '--list', $remote)
    Invoke-Compose -DockerArguments @('cp', "db:$remote", $partial)
    if ((Get-Item -LiteralPath $partial).Length -eq 0) { throw 'Backup vazio; arquivo não será publicado.' }
    Move-Item -LiteralPath $partial -Destination $destination
    $hash = (Get-FileHash -LiteralPath $destination -Algorithm SHA256).Hash
    Set-Content -LiteralPath "$destination.sha256" -Encoding ASCII -Value $hash
    Write-Host "Backup criado: $destination"
    Write-Host 'Copie o arquivo .dump e seu .sha256 para um dispositivo externo ou armazenamento seguro.'
} finally {
    # Remove apenas o arquivo temporário desta operação, nunca backups nem volumes.
    try {
        Invoke-Compose -DockerArguments @('exec', '-T', 'db', 'rm', '-f', '--', $remote)
    } catch {
        Write-Warning 'Não foi possível limpar o arquivo temporário do container. Nenhum backup do host foi removido.'
    }
}
