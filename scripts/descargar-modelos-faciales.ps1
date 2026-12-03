# Descarga los modelos YuNet y SFace de OpenCV Zoo y verifica su SHA-256.
# Uso: .\scripts\descargar-modelos-faciales.ps1 [-Destino ruta]
param(
    [string]$Destino = (Join-Path $PSScriptRoot '..\models\face')
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$base = 'https://media.githubusercontent.com/media/opencv/opencv_zoo/main/models'
$modelos = @(
    @{ Carpeta = 'face_detection_yunet'; Archivo = 'face_detection_yunet_2023mar.onnx'
       Sha = '8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4' },
    @{ Carpeta = 'face_recognition_sface'; Archivo = 'face_recognition_sface_2021dec.onnx'
       Sha = '0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79' }
)

New-Item -ItemType Directory -Force -Path $Destino | Out-Null

foreach ($m in $modelos) {
    $archivo = Join-Path $Destino $m.Archivo
    if ((Test-Path $archivo) -and (Get-FileHash $archivo -Algorithm SHA256).Hash -eq $m.Sha) {
        Write-Host "OK (ya existe): $($m.Archivo)"
        continue
    }
    Write-Host "Descargando $($m.Archivo)..."
    $parcial = "$archivo.part"
    Invoke-WebRequest -UseBasicParsing -Uri "$base/$($m.Carpeta)/$($m.Archivo)" -OutFile $parcial
    if ((Get-FileHash $parcial -Algorithm SHA256).Hash -ne $m.Sha) {
        Remove-Item $parcial -Force
        throw "SHA-256 inesperado para $($m.Archivo)"
    }
    Move-Item $parcial $archivo -Force
    Write-Host "OK: $($m.Archivo)"
}
