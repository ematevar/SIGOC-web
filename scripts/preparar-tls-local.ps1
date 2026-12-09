param([string]$Directorio)
$ErrorActionPreference = 'Stop'
if (-not $Directorio) { $Directorio = Join-Path (Split-Path $PSScriptRoot -Parent) '.local/tls' }
$tlsDirectory = [IO.Path]::GetFullPath($Directorio)
if (Test-Path -LiteralPath $tlsDirectory) { throw 'El directorio TLS ya existe; no se sobrescriben certificados ni contraseÃ±as.' }
$keytoolCommand = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/keytool.exe' } else { (Get-Command keytool -ErrorAction Stop).Source }
if (-not (Test-Path -LiteralPath $keytoolCommand)) { throw 'Configura JAVA_HOME con Java 21.' }
[IO.Directory]::CreateDirectory($tlsDirectory) | Out-Null
$passwordBytes = [byte[]]::new(32)
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($passwordBytes)
$tlsPassword = [Convert]::ToBase64String($passwordBytes)
$previousPassword = $env:SIGOC_TLS_PASSWORD
try {
    $env:SIGOC_TLS_PASSWORD = $tlsPassword
    & $keytoolCommand -genkeypair -alias sigoc-local -keyalg RSA -keysize 3072 -validity 30 -dname 'CN=localhost' -ext 'SAN=dns:localhost,ip:127.0.0.1' -storetype PKCS12 -keystore (Join-Path $tlsDirectory 'server.p12') -storepass:env SIGOC_TLS_PASSWORD -keypass:env SIGOC_TLS_PASSWORD -noprompt
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo crear el almacÃ©n TLS.' }
    & $keytoolCommand -exportcert -alias sigoc-local -rfc -keystore (Join-Path $tlsDirectory 'server.p12') -storepass:env SIGOC_TLS_PASSWORD -file (Join-Path $tlsDirectory 'server.crt')
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo exportar el certificado pÃºblico.' }
    [IO.File]::WriteAllText((Join-Path $tlsDirectory 'server.ssl.key-store-password'), $tlsPassword)
    Write-Output "TLS local preparado en $tlsDirectory. Certificado de desarrollo: 30 dÃ­as, localhost/127.0.0.1."
    Write-Output 'En producciÃ³n, sustituye el almacÃ©n por un certificado de CA vÃ¡lido y gestiona la renovaciÃ³n.'
} finally {
    $env:SIGOC_TLS_PASSWORD = $previousPassword
    $tlsPassword = $null
    [Array]::Clear($passwordBytes, 0, $passwordBytes.Length)
}
