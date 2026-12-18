[CmdletBinding()]
param(
    [int]$ApiPort = 8080,
    [switch]$DownAfter
)

$ErrorActionPreference = "Stop"
$baseUrl = "http://localhost:$ApiPort"

function Invoke-Api {
    param(
        [Parameter(Mandatory)] [string]$Method,
        [Parameter(Mandatory)] [string]$Path,
        [string]$Token,
        [object]$Body
    )

    $httpRequest = [System.Net.HttpWebRequest]::Create("$baseUrl$Path")
    $httpRequest.Method = $Method
    $httpRequest.Timeout = 30000

    if ($Token) {
        $httpRequest.Headers.Add("Authorization", "Bearer $Token")
    }

    if ($null -ne $Body) {
        $payload = [System.Text.Encoding]::UTF8.GetBytes(
            ($Body | ConvertTo-Json -Depth 10 -Compress))
        $httpRequest.ContentType = "application/json; charset=utf-8"
        $httpRequest.ContentLength = $payload.Length
        $requestStream = $httpRequest.GetRequestStream()
        try {
            $requestStream.Write($payload, 0, $payload.Length)
        } finally {
            $requestStream.Dispose()
        }
    }

    try {
        $httpResponse = $httpRequest.GetResponse()
    } catch [System.Net.WebException] {
        $httpResponse = $_.Exception.Response
        if ($null -eq $httpResponse) {
            throw
        }
    }

    $responseStatus = [int]$httpResponse.StatusCode
    $reader = [System.IO.StreamReader]::new($httpResponse.GetResponseStream())
    try {
        $responseBody = $reader.ReadToEnd()
    } finally {
        $reader.Dispose()
        $httpResponse.Dispose()
    }

    return [PSCustomObject]@{
        Status = $responseStatus
        Body = $responseBody
    }
}

function Convert-JsonBody {
    param([string]$Body)

    if ([string]::IsNullOrWhiteSpace($Body)) {
        return $null
    }

    try {
        return $Body | ConvertFrom-Json
    } catch {
        return $Body
    }
}

function Assert-Status {
    param(
        [Parameter(Mandatory)] [object]$Response,
        [Parameter(Mandatory)] [int[]]$Expected,
        [Parameter(Mandatory)] [string]$Operation
    )

    if ($Expected -notcontains $Response.Status) {
        throw "$Operation falhou: HTTP $($Response.Status) - $($Response.Body)"
    }

    Write-Host "OK - $Operation (HTTP $($Response.Status))" -ForegroundColor Green
}

function Login {
    param(
        [Parameter(Mandatory)] [string]$Email,
        [Parameter(Mandatory)] [string]$Senha,
        [Parameter(Mandatory)] [string]$Perfil
    )

    $response = Invoke-Api -Method POST -Path "/auth/login" -Body @{ email = $Email; senha = $Senha }
    Assert-Status -Response $response -Expected @(200) -Operation "Login $Perfil"

    $login = Convert-JsonBody $response.Body
    if (-not $login.token) {
        throw "Login $Perfil nao retornou token JWT."
    }

    return $login.token
}

try {
    Write-Host "Iniciando Docker Compose..." -ForegroundColor Cyan
    $env:API_PORT = "$ApiPort"
    & docker compose up --build -d
    if ($LASTEXITCODE -ne 0) {
        throw "docker compose up falhou com codigo $LASTEXITCODE."
    }

    $deadline = [DateTime]::Now.AddSeconds(120)
    $ready = $false

    while ([DateTime]::Now -lt $deadline) {
        try {
            $probe = Invoke-Api -Method POST -Path "/auth/login" -Body @{ email = "ana.solicitante@ifrn.edu.br"; senha = "Senha@123" }
            if ($probe.Status -eq 200) {
                $ready = $true
                break
            }
        } catch {
        }
        [System.Threading.Thread]::Sleep(2000)
    }

    if (-not $ready) {
        throw "A API nao ficou pronta em $baseUrl dentro de 120 segundos."
    }

    $solicitanteToken = Login -Email "ana.solicitante@ifrn.edu.br" -Senha "Senha@123" -Perfil "SOLICITANTE"
    $tecnicoToken = Login -Email "carla.tecnica@ifrn.edu.br" -Senha "Senha@123" -Perfil "TECNICO"

    $acessoNegado = Invoke-Api -Method GET -Path "/chamados"
    if ($acessoNegado.Status -notin @(401, 403)) {
        throw "Caso sem autenticacao deveria retornar 401 ou 403, recebeu HTTP $($acessoNegado.Status)."
    }
    Write-Host "OK - Acesso negado sem token (HTTP $($acessoNegado.Status))" -ForegroundColor Green

    $criar = Invoke-Api -Method POST -Path "/chamados" -Token $solicitanteToken -Body @{
        titulo = "Fluxo automatizado"
        descricao = "Chamado criado pelo script de verificacao end-to-end."
        local = "Laboratorio 101"
        prioridade = "ALTA"
        categoriaId = 1
        solicitanteId = 1
    }
    Assert-Status -Response $criar -Expected @(201) -Operation "Abrir chamado"

    $chamado = Convert-JsonBody $criar.Body
    $chamadoId = $chamado.id
    if (-not $chamadoId) {
        throw "A abertura do chamado nao retornou o ID."
    }

    $assumir = Invoke-Api -Method PATCH -Path "/chamados/$chamadoId/assumir" -Token $tecnicoToken -Body @{ tecnicoId = 3 }
    Assert-Status -Response $assumir -Expected @(200) -Operation "Tecnico assumir chamado $chamadoId"

    $interacao = Invoke-Api -Method POST -Path "/chamados/$chamadoId/interacoes" -Token $tecnicoToken -Body @{
        texto = "Diagnostico iniciado pelo teste automatizado."
        autorId = 3
    }
    Assert-Status -Response $interacao -Expected @(201) -Operation "Adicionar interacao"

    $resolver = Invoke-Api -Method PATCH -Path "/chamados/$chamadoId/resolver" -Token $tecnicoToken -Body @{
        tecnicoId = 3
        solucao = "Problema encerrado pelo fluxo automatizado."
    }
    Assert-Status -Response $resolver -Expected @(200) -Operation "Encerrar chamado"

    $encerrado = Convert-JsonBody $resolver.Body
    Write-Host "" 
    Write-Host "Fluxo concluido: chamado $chamadoId - $($encerrado.status)" -ForegroundColor Cyan
    Write-Host "API disponivel em $baseUrl"
} catch {
    Write-Host "ERRO: $($_.Exception.Message)" -ForegroundColor Red
    exit 1
} finally {
    if ($DownAfter) {
        Write-Host "Encerrando Docker Compose..." -ForegroundColor Yellow
        & docker compose down
    }
}
