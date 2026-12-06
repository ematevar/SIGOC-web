param(
    [Parameter(Mandatory)][ValidateSet('Crear','Restaurar')][string]$Accion,
    [Parameter(Mandatory)][string]$Archivo,
    [string]$ComposeFile = 'compose.yaml',
    [string]$Proyecto,
    [string]$NuevoVolumen
)
$ErrorActionPreference = 'Stop'
$clave = [Convert]::FromBase64String($env:SIGOC_BACKUP_KEY)
if ($clave.Length -ne 32) { throw 'SIGOC_BACKUP_KEY debe contener 32 bytes en Base64, desde configuración privada.' }
$magic = [Text.Encoding]::ASCII.GetBytes('SIGOCBK1')
$temporal = Join-Path ([IO.Path]::GetTempPath()) ('sigoc-ops-' + [guid]::NewGuid().ToString('N'))
[IO.Directory]::CreateDirectory($temporal) | Out-Null
if ($IsWindows) {
    $acl = Get-Acl -LiteralPath $temporal
    $acl.SetAccessRuleProtection($true, $false)
    $regla = [Security.AccessControl.FileSystemAccessRule]::new([Security.Principal.WindowsIdentity]::GetCurrent().User,
        'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow')
    $acl.AddAccessRule($regla)
    Set-Acl -LiteralPath $temporal -AclObject $acl
} else { [IO.File]::SetUnixFileMode($temporal, [IO.UnixFileMode]::UserRead -bor [IO.UnixFileMode]::UserWrite -bor [IO.UnixFileMode]::UserExecute) }
$reiniciar = $false
$auxiliar = $null
$volumenCreado = $false
$restaurado = $false
function Invoke-DockerSeguro {
    param([Parameter(ValueFromRemainingArguments=$true)][string[]]$Argumentos)
    $salida = & docker @Argumentos 2>&1
    if ($LASTEXITCODE -ne 0) { throw ('Falló Docker en la operación ' + $Argumentos[0]) }
    return ($salida -join "`n").Trim()
}
try {
    if ($Accion -eq 'Crear') {
        if (-not $Proyecto -or $Proyecto -notmatch '^[a-z0-9][a-z0-9_-]+$') { throw 'Indica el proyecto Compose exacto.' }
        $destino = [IO.Path]::GetFullPath($Archivo)
        if (Test-Path -LiteralPath $destino) { throw 'El respaldo ya existe; no se sobrescribe.' }
        $compose = @('compose','-f',[IO.Path]::GetFullPath($ComposeFile),'-p',$Proyecto)
        $contenedor = Invoke-DockerSeguro ($compose + @('ps','--all','--quiet','ms-notificaciones'))
        if (-not $contenedor -or $contenedor.Contains("`n")) { throw 'Se requiere exactamente una instancia de ms-notificaciones.' }
        $estado = (Invoke-DockerSeguro @('inspect',$contenedor) | ConvertFrom-Json)[0]
        $reiniciar = $estado.State.Running
        if ($reiniciar) { Invoke-DockerSeguro ($compose + @('stop','--timeout','30','ms-notificaciones')) | Out-Null }
        if ((Invoke-DockerSeguro @('inspect','--format','{{.State.Running}}',$contenedor)) -ne 'false') { throw 'No se pudo detener H2 limpiamente.' }
        if ((Invoke-DockerSeguro @('inspect','--format','{{.State.ExitCode}}',$contenedor)) -eq '137') { throw 'H2 terminó forzado; revisar y recuperar antes de respaldar.' }
        $datos = Join-Path $temporal 'data'
        [IO.Directory]::CreateDirectory($datos) | Out-Null
        Invoke-DockerSeguro @('cp',($contenedor + ':/app/data/.'),$datos) | Out-Null
        $ficheros = @(Get-ChildItem -LiteralPath $datos -Recurse -File | ForEach-Object {
            if ($_.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'No se admiten enlaces en el respaldo.' }
            @{ruta=[IO.Path]::GetRelativePath($datos,$_.FullName).Replace('\','/'); sha256=(Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash}
        })
        if (-not ($ficheros.ruta -contains 'notificaciones.mv.db')) { throw 'No se encontró la base H2 de notificaciones.' }
        @{version=1; imagen=$estado.Image; creado=[DateTime]::UtcNow.ToString('o'); archivos=$ficheros} |
            ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $temporal 'manifest.json') -Encoding utf8
        $zip = Join-Path $temporal 'respaldo.zip'
        $paquete = Join-Path $temporal 'paquete'
        [IO.Directory]::CreateDirectory($paquete) | Out-Null
        Move-Item -LiteralPath $datos -Destination $paquete
        Move-Item -LiteralPath (Join-Path $temporal 'manifest.json') -Destination $paquete
        [IO.Compression.ZipFile]::CreateFromDirectory($paquete,$zip)
        if ((Get-Item -LiteralPath $zip).Length -gt 256MB) { throw 'Respaldo mayor a 256 MiB: requiere la estrategia de streaming del runbook.' }
        $plano = [IO.File]::ReadAllBytes($zip)
        $nonce = [byte[]]::new(12); [Security.Cryptography.RandomNumberGenerator]::Fill($nonce)
        $tag = [byte[]]::new(16); $cifrado = [byte[]]::new($plano.Length)
        $aes = [Security.Cryptography.AesGcm]::new($clave,16)
        try { $aes.Encrypt($nonce,$plano,$cifrado,$tag,$magic) } finally { $aes.Dispose(); [Array]::Clear($plano,0,$plano.Length) }
        [IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($destino)) | Out-Null
        $fs = [IO.File]::Open($destino,[IO.FileMode]::CreateNew,[IO.FileAccess]::Write,[IO.FileShare]::None)
        try { foreach ($bloque in @($magic,$nonce,$tag,$cifrado)) { $fs.Write($bloque,0,$bloque.Length) } } finally { $fs.Dispose() }
        @{archivo=$destino; sha256=(Get-FileHash -LiteralPath $destino -Algorithm SHA256).Hash} | ConvertTo-Json -Compress
    } else {
        if ($NuevoVolumen -notmatch '^[a-z0-9][a-z0-9_-]{2,80}$') { throw 'Indica un nombre válido para un volumen NUEVO.' }
        $existentes = (Invoke-DockerSeguro @('volume','ls','--format','{{.Name}}')) -split "`n"
        if ($existentes -contains $NuevoVolumen) { throw 'El volumen ya existe; jamás se restaura sobre datos existentes.' }
        if ((Get-Item -LiteralPath $Archivo).Length -gt 257MB) { throw 'Respaldo demasiado grande.' }
        $sobre = [IO.File]::ReadAllBytes([IO.Path]::GetFullPath($Archivo))
        if ($sobre.Length -lt 37 -or [Text.Encoding]::ASCII.GetString($sobre,0,8) -ne 'SIGOCBK1') { throw 'Formato de respaldo no válido.' }
        $plano = [byte[]]::new($sobre.Length-36)
        $aes = [Security.Cryptography.AesGcm]::new($clave,16)
        try { $aes.Decrypt([byte[]]$sobre[8..19],[byte[]]$sobre[36..($sobre.Length-1)],[byte[]]$sobre[20..35],$plano,$magic) } finally { $aes.Dispose() }
        $zip = Join-Path $temporal 'respaldo.zip'
        [IO.File]::WriteAllBytes($zip,$plano); [Array]::Clear($plano,0,$plano.Length)
        $paquete = Join-Path $temporal 'paquete'
        [IO.Compression.ZipFile]::ExtractToDirectory($zip,$paquete)
        $manifest = Get-Content -LiteralPath (Join-Path $paquete 'manifest.json') -Raw | ConvertFrom-Json
        if ($manifest.version -ne 1 -or $manifest.imagen -notmatch '^sha256:[a-f0-9]{64}$') { throw 'Manifest inválido.' }
        $datos = [IO.Path]::GetFullPath((Join-Path $paquete 'data'))
        foreach ($f in $manifest.archivos) {
            $ruta = [IO.Path]::GetFullPath((Join-Path $datos $f.ruta))
            if (-not $ruta.StartsWith($datos+[IO.Path]::DirectorySeparatorChar,[StringComparison]::OrdinalIgnoreCase)) { throw 'Ruta de respaldo fuera de data.' }
            if ((Get-FileHash -LiteralPath $ruta -Algorithm SHA256).Hash -ne $f.sha256) { throw 'El respaldo no coincide con su manifiesto.' }
        }
        Invoke-DockerSeguro @('image','inspect',$manifest.imagen) | Out-Null
        Invoke-DockerSeguro @('volume','create','--label','com.sigoc.operacion=restauracion',$NuevoVolumen) | Out-Null
        $volumenCreado = $true
        $auxiliar = 'sigoc-restauracion-' + [guid]::NewGuid().ToString('N')
        Invoke-DockerSeguro @('create','--name',$auxiliar,'--user','0:0','--mount',("type=volume,source=$NuevoVolumen,target=/app/data"),
            '--entrypoint','sh',$manifest.imagen,'-c','chown -R 10001:10001 /app/data') | Out-Null
        Invoke-DockerSeguro @('cp',($datos + '/.'),($auxiliar + ':/app/data')) | Out-Null
        Invoke-DockerSeguro @('start','--attach',$auxiliar) | Out-Null
        $restaurado = $true
        @{volumen=$NuevoVolumen; imagen=$manifest.imagen; verificado=$true} | ConvertTo-Json -Compress
    }
} finally {
    if ($auxiliar) { & docker rm -f $auxiliar *> $null }
    if ($volumenCreado -and -not $restaurado) { & docker volume rm $NuevoVolumen *> $null }
    try { if ($reiniciar) { Invoke-DockerSeguro ($compose + @('start','ms-notificaciones')) | Out-Null } }
    finally {
        [Array]::Clear($clave,0,$clave.Length)
        $segura = [IO.Path]::GetFullPath($temporal)
        $prefijo = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\','/') + [IO.Path]::DirectorySeparatorChar + 'sigoc-ops-'
        if (-not $segura.StartsWith($prefijo,[StringComparison]::OrdinalIgnoreCase)) { throw 'Se rechazó limpiar un temporal fuera del área prevista.' }
        Remove-Item -LiteralPath $segura -Recurse -Force
    }
}
