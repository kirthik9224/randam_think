$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$rootDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Join-Path $rootDir 'backend'
$frontendDir = Join-Path $rootDir 'frontend'
$backendPort = 8080
$frontendPort = 5173

function Test-TcpPort([int]$Port) {
    $client = [System.Net.Sockets.TcpClient]::new()
    try {
        $result = $client.BeginConnect('127.0.0.1', $Port, $null, $null)
        if (-not $result.AsyncWaitHandle.WaitOne(700, $false)) { return $false }
        $client.EndConnect($result)
        return $true
    } catch { return $false }
    finally { $client.Dispose() }
}
function Wait-TcpPort([int]$Port, [int]$Seconds, [string]$Name) {
    $until = (Get-Date).AddSeconds($Seconds)
    while ((Get-Date) -lt $until) {
        if (Test-TcpPort $Port) { return $true }
        Start-Sleep -Seconds 2
    }
    Write-Host "$Name did not become ready on port $Port within $Seconds seconds." -ForegroundColor Red
    return $false
}

Write-Host 'Random Thinking Game - Local startup' -ForegroundColor Cyan
if (-not (Test-Path (Join-Path $backendDir 'mvnw.cmd'))) { throw "Missing backend Maven wrapper: $backendDir" }
if (-not (Test-Path (Join-Path $frontendDir 'package.json'))) { throw "Missing frontend package.json: $frontendDir" }
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'Java is not installed or is not on PATH.' }
if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) { throw 'Node.js/npm is not installed or is not on PATH.' }

# Require an explicit DB password; do not silently use a committed default.
if ([string]::IsNullOrWhiteSpace($env:DB_PASSWORD)) {
    throw 'DB_PASSWORD is not set. Set it in your Windows environment before launching. Do not put it in this script.'
}
if ([string]::IsNullOrWhiteSpace($env:DB_URL)) {
    $env:DB_URL = 'jdbc:mysql://localhost:3306/random_thinking_game?useSSL=false&serverTimezone=Asia/Kolkata&allowPublicKeyRetrieval=true&characterEncoding=UTF-8'
}
if ([string]::IsNullOrWhiteSpace($env:DB_USERNAME)) { $env:DB_USERNAME = 'root' }

foreach ($port in @($backendPort, $frontendPort)) {
    if (Test-TcpPort $port) {
        throw "Port $port is already in use. Nothing was stopped or killed. Identify the existing process before continuing."
    }
}

$backendLog = Join-Path $env:TEMP 'random-thinking-game-backend.log'
$frontendLog = Join-Path $env:TEMP 'random-thinking-game-frontend.log'
Write-Host 'Starting Spring Boot backend...' -ForegroundColor Yellow
$backendCmd = "cd /d `"$backendDir`" && mvnw.cmd spring-boot:run > `"$backendLog`" 2>&1"
Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', $backendCmd -WorkingDirectory $backendDir -WindowStyle Minimized
if (-not (Wait-TcpPort $backendPort 100 'Backend')) {
    Write-Host "Backend log: $backendLog" -ForegroundColor Yellow
    throw 'Backend startup was not confirmed. Frontend was not started.'
}

Write-Host 'Starting Vite frontend on localhost only...' -ForegroundColor Yellow
if (-not (Test-Path (Join-Path $frontendDir 'node_modules'))) {
    throw 'Frontend dependencies are missing. Run npm install in the frontend folder, then retry.'
}
$frontendCmd = "cd /d `"$frontendDir`" && npm.cmd run dev -- --host 127.0.0.1 --port 5173 --strictPort > `"$frontendLog`" 2>&1"
Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', $frontendCmd -WorkingDirectory $frontendDir -WindowStyle Minimized
if (-not (Wait-TcpPort $frontendPort 30 'Frontend')) {
    Write-Host "Frontend log: $frontendLog" -ForegroundColor Yellow
    throw 'Frontend startup was not confirmed.'
}

Write-Host ''
Write-Host 'Both local services are listening.' -ForegroundColor Green
Write-Host 'Game:    http://127.0.0.1:5173' -ForegroundColor Cyan
Write-Host 'Backend: http://127.0.0.1:8080' -ForegroundColor Cyan
Write-Host "Backend log: $backendLog" -ForegroundColor Gray
Write-Host "Frontend log: $frontendLog" -ForegroundColor Gray
Start-Process 'http://127.0.0.1:5173'
Write-Host 'No public tunnel was started. No Docker containers were touched.' -ForegroundColor Green
