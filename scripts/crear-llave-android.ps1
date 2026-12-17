# Crea la llave con la que se firma el APK de Ygdrasil y la sube a los secretos del repo.
# Córrelo tú: keytool y gh te piden las contraseñas en la consola y no quedan en ningún archivo ni en el historial.
#
# Guarda el .jks y su contraseña en tu gestor de contraseñas. Si se pierden, las siguientes versiones del APK
# no se podrán instalar encima de la anterior (hay que desinstalar y se pierden los datos de la app).

$ErrorActionPreference = "Stop"
$repo = "matsukiender-star/Ygdrasil"
$folder = Join-Path $env:USERPROFILE ".ygdrasil"
$keystore = Join-Path $folder "ygdrasil-release.jks"
$alias = "ygdrasil"

if (Test-Path $keystore) {
    Write-Host "Ya existe $keystore. No se sobrescribe; solo se vuelven a subir los secretos."
} else {
    New-Item -ItemType Directory -Force $folder | Out-Null
    $keytool = Join-Path $env:LOCALAPPDATA "Programs\jdk-21\bin\keytool.exe"
    if (-not (Test-Path $keytool)) { $keytool = "keytool" }
    Write-Host "keytool te va a pedir una contraseña (la misma para la llave y el almacén) y tus datos."
    & $keytool -genkeypair -v -keystore $keystore -alias $alias -keyalg RSA -keysize 4096 -validity 10000
    if ($LASTEXITCODE -ne 0) { throw "keytool falló" }
}

[Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore)) | gh secret set ANDROID_KEYSTORE_BASE64 --repo $repo
gh secret set ANDROID_KEY_ALIAS --repo $repo --body $alias
Write-Host "Ahora gh te pide la contraseña del almacén (pégala y Enter):"
gh secret set ANDROID_KEYSTORE_PASSWORD --repo $repo
Write-Host "Y otra vez la misma contraseña, para la llave:"
gh secret set ANDROID_KEY_PASSWORD --repo $repo
Write-Host "Listo. La siguiente versión sale firmada con tu llave. Respaldo: $keystore"
