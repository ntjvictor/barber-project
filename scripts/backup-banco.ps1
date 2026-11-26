# Backup do banco de dados (Postgres no Docker).
#
# Como usar:   powershell -ExecutionPolicy Bypass -File scripts\backup-banco.ps1
# Guarda em:   backups\barber-AAAA-MM-DD_HHmm.dump   (mantém só os 14 mais novos)
# Agendado:    todo dia às 3h (tarefa "Barber - backup do banco"). Se o PC estiver dormindo, o Windows
#              acorda ele; se estiver desligado, roda assim que ligar. O script espera o Docker abrir.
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

# Espera até $segundos por uma condição, testando a cada 5 s. Devolve $true se ficou pronta.
function Esperar($segundos, [scriptblock]$pronto) {
    $limite = (Get-Date).AddSeconds($segundos)
    while ((Get-Date) -lt $limite) {
        if (& $pronto) { return $true }
        Start-Sleep -Seconds 5
    }
    return (& $pronto)
}

function Docker-Pronto {
    $ErrorActionPreference = "Continue" # aqui erro é esperado (Docker ainda abrindo): só testamos
    docker info *> $null
    return $LASTEXITCODE -eq 0
}

try {
    # 1) Docker: logo depois de ligar o PC ele ainda está abrindo. Se nem abriu, abrimos.
    if (-not (Docker-Pronto)) {
        if (-not (Get-Process "Docker Desktop" -ErrorAction SilentlyContinue)) {
            $exe = Join-Path $env:ProgramFiles "Docker\Docker\Docker Desktop.exe"
            if (Test-Path $exe) { Start-Process $exe | Out-Null }
        }
        if (-not (Esperar 300 { Docker-Pronto })) {
            throw "O Docker não ficou pronto em 5 minutos (abra o Docker Desktop e rode o backup de novo)."
        }
    }

    # 2) Banco: se o container estiver parado, liga.
    $rodando = docker ps --filter "name=^$container$" --format "{{.Names}}"
    if ($rodando -ne $container) {
        Escrever-Log "banco estava parado: ligando o container $container"
        docker start $container | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "Não foi possível ligar o container $container." }
    }

    # 3) Espera o Postgres aceitar conexões (ele demora alguns segundos depois de ligar).
    $bancoPronto = Esperar 120 {
        $ErrorActionPreference = "Continue"
        docker exec $container sh -c 'pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB"' *> $null
        $LASTEXITCODE -eq 0
    }
    if (-not $bancoPronto) { throw "O banco não respondeu em 2 minutos." }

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
