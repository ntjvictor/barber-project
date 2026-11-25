# Restaura o banco a partir de um backup (APAGA os dados atuais e põe os do arquivo no lugar).
#
# Como usar:   powershell -ExecutionPolicy Bypass -File scripts\restaurar-banco.ps1 backups\barber-2026-11-23_2100.dump
#
# Antes de restaurar, PARE o backend (para ninguém gravar no meio).

param([Parameter(Mandatory = $true)][string]$Arquivo)

$ErrorActionPreference = "Stop"
$container = "barber-postgres"

if (-not (Test-Path $Arquivo)) { throw "Arquivo não encontrado: $Arquivo" }

$resposta = Read-Host "Isto APAGA os dados atuais do banco e coloca os do backup. Digite RESTAURAR para continuar"
if ($resposta -ne "RESTAURAR") { Write-Output "Cancelado."; exit 0 }

docker cp $Arquivo "${container}:/tmp/restaurar.dump" | Out-Null
docker exec $container sh -c 'pg_restore -U "$POSTGRES_USER" -d "$POSTGRES_DB" --clean --if-exists --no-owner /tmp/restaurar.dump'
$codigo = $LASTEXITCODE
docker exec $container rm -f /tmp/restaurar.dump | Out-Null
if ($codigo -ne 0) { throw "pg_restore terminou com código $codigo (veja as mensagens acima)." }
Write-Output "Banco restaurado a partir de $Arquivo. Pode ligar o backend de novo."
