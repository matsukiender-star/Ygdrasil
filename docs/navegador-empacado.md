# Navegador empacado (Chromium / JBR+JCEF)

Para que el modo Libre del editor funcione desde el primer arranque sin descargar nada de internet, los instaladores de escritorio de Ygdrasil (Linux y Windows) incluyen el bundle de Chromium (`JBR+JCEF`) en los recursos de la aplicación.

## Versión fija y verificación

- **Versión:** `21.0.6-b631.42` (definida en `gradle/libs.versions.toml` bajo `jbrJcef`).
- **Origen:** `https://cache-redirector.jetbrains.com/intellij-jbr/`
- **Verificación de integridad:** la tarea de Gradle calcula la suma `SHA-512` del archivo descargado y la compara contra los hashes oficiales fijados en `app/desktop/build.gradle.kts`. Si no coincide, borra el archivo temporal y detiene la compilación.

| Plataforma | Archivo | Carpeta en recursos |
| --- | --- | --- |
| `linux-x64` | `jbr_jcef-21.0.6-linux-x64-b631.42.tar.gz` | `linux-x64/navegador/` |
| `windows-x64` | `jbr_jcef-21.0.6-windows-x64-b631.42.tar.gz` | `windows-x64/navegador/` |

## Cómo funciona la tarea `prepareJcefBundle`

1. Revisa si el `.tar.gz` ya existe en `app/desktop/build/jcef-cache/` y su `SHA-512` coincide. Si es válido, no vuelve a descargar.
2. Extrae el archivo con `tar -xzf` en `app/desktop/build/jcef-work/` y acomoda el contenido igual que `TarGzExtractor.move` de KCEF `2025.03.23`:
   - En **Linux**, copia el contenido de `lib/` con `cp -a` (preservando enlaces simbólicos y permisos ejecutables) hacia `app/desktop/build/jcef-resources/linux-x64/navegador/` y asegura `+x` en `jcef_helper` y `chrome-sandbox`.
   - En **Windows**, copia `lib/` y luego `bin/` hacia `app/desktop/build/jcef-resources/windows-x64/navegador/`.
3. Crea el archivo marcador `install.lock` con la versión de JBR. Así KCEF detecta el bundle como instalado y no intenta borrar, escribir ni descargar nada.
4. `compose.desktop` incluye `app/desktop/build/jcef-resources/` mediante `appResourcesRootDir`, y `prepareAppResources` depende de `prepareJcefBundle`. En Linux, un `doLast` vuelve a asegurar `+x` en `jcef_helper` (y `chrome-sandbox` si existe) después del `Sync` de Gradle.

### Compilar sin conexión

Si ya tienes una carpeta `navegador/` extraída, puedes evitar la descarga pasando:

```bash
./gradlew :app:desktop:packageDistributionForCurrentOS -Pjcef.localDir=/ruta/a/navegador
```

También funciona con la variable de entorno `YGDRASIL_JCEF_LOCAL_DIR`.

## Orden de búsqueda en `KcefEditorHost`

Al abrir el modo Libre, `KcefEditorHost` nunca descarga Chromium de internet. Busca un bundle listo (`install.lock` + `jcef_helper` / `jcef_helper.exe`) en este orden:

1. **Carpeta empacada** (solo lectura): `<compose.application.resources.dir>/navegador`.
2. **Carpeta de datos del usuario** (útil con `./gradlew :app:desktop:run`): `<datos>/navegador`.
3. Si ninguna existe o está completa, no llama a `KCEF.init(...)`, registra el error en `editor.log` y avisa en pantalla para seguir con el editor de Bloques.

La caché de navegación (`cachePath`) siempre vive en `<datos>/navegador-cache`, por lo que la carpeta empacada puede estar en un directorio de solo lectura (por ejemplo `/opt/ygdrasil/` en `.deb` o un AppImage montado).

## Tamaño resultante (Linux)

Medido tras ejecutar `:app:desktop:packageAppImage` en Linux x64 (`jbr_jcef-21.0.6-linux-x64-b631.42`):

- Bundle descargado (`app/desktop/build/jcef-cache/jbr_jcef-21.0.6-linux-x64-b631.42.tar.gz`): **208 MB**
- Carpeta `navegador/` extraída (`app/desktop/build/jcef-resources/linux-x64/navegador`): **429 MB**
- App empaquetada (`app/desktop/build/compose/binaries/main/app/Ygdrasil`): **627 MB**

### Notas de empaquetado en Linux

- Algunos archivos del bundle de JetBrains (como `server/classes.jsa`) vienen sin permiso de escritura para el dueño; `prepareJcefBundle` ejecuta `chmod -R u+w` para que `prepareAppResources` pueda volver a sincronizarlos sin fallar.
- `jpackage` en Linux copia `jcef_helper` sin conservar el bit `+x`; el `doLast` de `packageAppImage` restaura el permiso ejecutable en `jcef_helper` (y `chrome-sandbox` si existe).
