# Backup do banco de dados (Postgres no Docker).
#
# Como usar:   powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1
# Guarda em:   backups\barber-AAAA-MM-DD_HHmm.dump   (mantém só os 14 mais novos)
#
# O arquivo tem dados pessoais dos clientes (nome, CPF, e-mail): não mande para ninguém
# e não coloque no GitHub (a pasta backups\ já está no .gitignore).

$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $PSScriptRoot
$pasta = Join-Path $raiz "backups"
$container = "barber-postgres"
$manter = 14
New-Item -ItemType Directory -Force $pasta | Out-Null
$log = Join-Path $pasta "backup.log"

function Escrever-Log($texto) {
    $linha = "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')  $texto"
    Write-Output $linha
    Add-Content -Path $log -Value $linha -Encoding utf8
}

try {
    $rodando = docker ps --filter "name=^$container$" --format "{{.Names}}"
    if ($rodando -ne $container) {
        throw "O container $container não está rodando (abra o Docker Desktop)."
    }

    $nome = "barber-$(Get-Date -Format 'yyyy-MM-dd_HHmm').dump"
    # Gera o arquivo DENTRO do container e copia para fora (evita estragar o arquivo binário no PowerShell)
    docker exec $container sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc -f /tmp/backup.dump'
    if ($LASTEXITCODE -ne 0) { throw "pg_dump falhou (código $LASTEXITCODE)." }
    docker cp "${container}:/tmp/backup.dump" (Join-Path $pasta $nome) | Out-Null
    docker exec $container rm -f /tmp/backup.dump | Out-Null

    $tamanho = [math]::Round((Get-Item (Join-Path $pasta $nome)).Length / 1KB, 1)
    Escrever-Log "OK  $nome ($tamanho KB)"

    # Apaga os mais antigos, deixando só os $manter mais novos
    Get-ChildItem $pasta -Filter "barber-*.dump" | Sort-Object Name -Descending |
        Select-Object -Skip $manter | ForEach-Object {
            Remove-Item $_.FullName -Confirm:$false
            Escrever-Log "apagado (antigo): $($_.Name)"
        }
} catch {
    Escrever-Log "ERRO  $($_.Exception.Message)"
    exit 1
}
