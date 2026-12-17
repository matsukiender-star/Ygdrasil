#!/usr/bin/env bash
# Igual que crear-llave-android.ps1, para Linux. Crea la llave con la que se firma el APK de Ygdrasil y la sube
# a los secretos del repo. keytool y gh piden las contraseñas en la terminal; no quedan en archivos ni en el historial.
#
# Guarda el .jks y su contraseña en tu gestor de contraseñas. Si se pierden, las siguientes versiones del APK
# no se podrán instalar encima de la anterior.
set -euo pipefail

repo="matsukiender-star/Ygdrasil"
folder="$HOME/.ygdrasil"
keystore="$folder/ygdrasil-release.jks"
alias_name="ygdrasil"

if [ -f "$keystore" ]; then
    echo "Ya existe $keystore. No se sobrescribe; solo se vuelven a subir los secretos."
else
    mkdir -p "$folder"
    echo "keytool te va a pedir una contraseña (la misma para la llave y el almacén) y tus datos."
    keytool -genkeypair -v -keystore "$keystore" -alias "$alias_name" -keyalg RSA -keysize 4096 -validity 10000
fi

base64 -w0 "$keystore" | gh secret set ANDROID_KEYSTORE_BASE64 --repo "$repo"
gh secret set ANDROID_KEY_ALIAS --repo "$repo" --body "$alias_name"
echo "Ahora gh te pide la contraseña del almacén (pégala y Enter):"
gh secret set ANDROID_KEYSTORE_PASSWORD --repo "$repo"
echo "Y otra vez la misma contraseña, para la llave:"
gh secret set ANDROID_KEY_PASSWORD --repo "$repo"
echo "Listo. La siguiente versión sale firmada con tu llave. Respaldo: $keystore"
