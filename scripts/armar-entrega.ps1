<#
  Arma la carpeta "entrega" con todo lo necesario para instalar el chat SIN NetBeans:

    entrega\Chat-Cliente\        -> para los companeros (se reparte en Chat-Cliente.zip)
        chat-cliente.jar
        cliente.properties       (con la IP del servidor)
        Iniciar chat.bat
        LEEME.txt
    entrega\Chat-Cliente.zip
    entrega\Chat-Servidor\       -> SOLO para la laptop del servidor (lleva la contrasena de MySQL, no se comparte)
        chat-servidor.jar
        servidor.properties
        Iniciar servidor.bat

  Uso (en PowerShell, desde la carpeta del proyecto):
      powershell -ExecutionPolicy Bypass -File scripts\armar-entrega.ps1
      powershell -ExecutionPolicy Bypass -File scripts\armar-entrega.ps1 -IpServidor 10.0.0.25

  Sin -IpServidor usa la IP de esta computadora en la red que tiene salida (la del Wi-Fi o cable).
  El dia de la entrega, si la IP cambia, basta con volver a correrlo (o editar cliente.properties).
#>
param(
    [string]$IpServidor = "",
    [int]$Puerto = 5000,
    [switch]$SinCompilar
)

$ErrorActionPreference = "Stop"
$raiz = Split-Path -Parent $PSScriptRoot
Set-Location $raiz

function Get-IpDeRed {
    # La interfaz con puerta de enlace es la que esta conectada a la red real (no VirtualBox ni Bluetooth).
    $config = Get-NetIPConfiguration | Where-Object {
        $_.IPv4DefaultGateway -ne $null -and $_.NetAdapter.Status -eq "Up"
    } | Select-Object -First 1
    if ($config) {
        return ($config.IPv4Address | Select-Object -First 1).IPAddress
    }
    return "localhost"
}

if (-not $IpServidor) {
    $IpServidor = Get-IpDeRed
}
Write-Host "IP del servidor que usaran los clientes: $IpServidor (puerto $Puerto)"

# 1) Compilar (Clean and Build) con el Maven que trae NetBeans, o el que este en el PATH
if (-not $SinCompilar) {
    $mvn = (Get-Command mvn -ErrorAction SilentlyContinue).Source
    if (-not $mvn) {
        $mvn = Get-ChildItem "C:\Program Files\*NetBeans*\java\maven\bin\mvn.cmd" -ErrorAction SilentlyContinue |
            Select-Object -First 1 -ExpandProperty FullName
    }
    if (-not $mvn) {
        throw "No encontre Maven. Haz Clean and Build en NetBeans y vuelve a correr este script con -SinCompilar."
    }
    Write-Host "Compilando con $mvn ..."
    & $mvn -q -B clean package
    if ($LASTEXITCODE -ne 0) { throw "La compilacion fallo" }
}

$jarCliente = Join-Path $raiz "cliente\target\chat-cliente.jar"
$jarServidor = Join-Path $raiz "servidor\target\chat-servidor.jar"
foreach ($j in @($jarCliente, $jarServidor)) {
    if (-not (Test-Path $j)) { throw "No existe $j. Haz Clean and Build primero." }
}

$entrega = Join-Path $raiz "entrega"
$dirCliente = Join-Path $entrega "Chat-Cliente"
$dirServidor = Join-Path $entrega "Chat-Servidor"
if (Test-Path $entrega) { Remove-Item -Recurse -Force $entrega }
New-Item -ItemType Directory -Force $dirCliente, $dirServidor | Out-Null

$utf8 = New-Object System.Text.UTF8Encoding($false)   # sin BOM
$ascii = [System.Text.Encoding]::ASCII

# 2) Cliente (para repartir)
Copy-Item $jarCliente $dirCliente
[System.IO.File]::WriteAllText((Join-Path $dirCliente "cliente.properties"), @"
# Direccion del servidor del chat (la laptop del servidor).
# Si el servidor cambia de IP, cambia servidor.host aqui y vuelve a abrir el chat.
servidor.host=$IpServidor
servidor.puerto=$Puerto
"@, $utf8)

[System.IO.File]::WriteAllText((Join-Path $dirCliente "Iniciar chat.bat"), @"
@echo off
rem Abre el cliente del chat. Debe estar en la misma carpeta que chat-cliente.jar y cliente.properties.
cd /d "%~dp0"
where java >nul 2>nul
if errorlevel 1 (
    echo No se encontro Java en esta computadora.
    echo Instala Java 17 o mas nuevo desde https://adoptium.net y vuelve a intentar.
    pause
    exit /b 1
)
start "" javaw -jar chat-cliente.jar
"@.Replace("`n", "`r`n"), $ascii)

[System.IO.File]::WriteAllText((Join-Path $dirCliente "LEEME.txt"), @"
CHAT CLIENTE-SERVIDOR  -  Cómo instalar el cliente
====================================================

Requisitos
----------
- Windows con Java 17 o más nuevo.
  Si no lo tienes: entra a https://adoptium.net, descarga "Temurin 21 (LTS)"
  para Windows e instálalo (siguiente, siguiente, terminar).
- Estar conectado a la MISMA red Wi-Fi que la laptop del servidor.

Instalación
-----------
1. Descomprime Chat-Cliente.zip en cualquier carpeta (por ejemplo en el Escritorio).
   Importante: descomprímelo, no lo abras directo desde el .zip.
2. Abre la carpeta y da doble clic en  "Iniciar chat.bat".
3. La primera vez da clic en "Crear cuenta nueva", llena tus datos y elige una
   pregunta de seguridad (sirve para recuperar tu cuenta).
4. Inicia sesión. Se abren tres ventanas: Usuarios, Amigos y Grupos.

Si dice "No se pudo conectar al servidor"
-----------------------------------------
- Revisa que el servidor esté encendido y que estés en la misma red Wi-Fi.
- Pídele la IP al que tiene el servidor (en su laptop: comando ipconfig ->
  "Dirección IPv4", o arriba en la ventana del servidor).
- Abre cliente.properties con el Bloc de notas, cambia la línea
      servidor.host=$IpServidor
  por la IP nueva, guarda y vuelve a abrir el chat.

Cómo se usa
-----------
- Ventana Usuarios: todos los registrados, conectados y desconectados.
  "Enviar mensaje" abre un chat temporal (solo con conectados; se borra al
  cerrar sesión). "Agregar amigo" le manda una invitación de amistad.
- Ventana Amigos: tus amigos e invitaciones. "Chatear" abre un chat que se
  guarda siempre, aunque tu amigo esté desconectado.
- Ventana Grupos: crea grupos con al menos 2 amigos (3 contándote). Las
  invitaciones llegan por el chat de amigos.
- Notificaciones: todo lo nuevo que te llega.
- 3 contraseñas incorrectas bloquean la cuenta: usa "Olvidé mi contraseña".
"@, (New-Object System.Text.UTF8Encoding($true)))   # con BOM para que el Bloc de notas muestre bien los acentos

Compress-Archive -Path $dirCliente -DestinationPath (Join-Path $entrega "Chat-Cliente.zip") -Force

# 3) Servidor (solo para esta laptop: lleva la contrasena de MySQL)
Copy-Item $jarServidor $dirServidor
$propsLocal = Join-Path $raiz "servidor\servidor.properties"
if (Test-Path $propsLocal) {
    Copy-Item $propsLocal $dirServidor
} else {
    Copy-Item (Join-Path $raiz "servidor\src\main\resources\servidor.properties") $dirServidor
    Write-Warning "No existe servidor\servidor.properties: pon la contrasena de MySQL en entrega\Chat-Servidor\servidor.properties"
}
[System.IO.File]::WriteAllText((Join-Path $dirServidor "Iniciar servidor.bat"), @"
@echo off
rem Abre el servidor del chat (con su ventana). MySQL debe estar encendido.
cd /d "%~dp0"
start "" javaw -jar chat-servidor.jar
"@.Replace("`n", "`r`n"), $ascii)

Write-Host ""
Write-Host "Listo:"
Write-Host "  Para los companeros:  $entrega\Chat-Cliente.zip"
Write-Host "  Para esta laptop:     $dirServidor   (NO lo compartas: tiene la contrasena de MySQL)"
