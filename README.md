<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/readme/banner-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset=".github/readme/banner-light.svg">
    <img alt="Ygdrasil, organizador de campañas de rol para el DM" src=".github/readme/banner-dark.svg" width="100%">
  </picture>
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4.20-7f52ff?logo=kotlin&logoColor=white">
  <img alt="Compose Multiplatform" src="https://img.shields.io/badge/Compose_Multiplatform-1.12.1-4285f4?logo=jetpackcompose&logoColor=white">
  <a href="https://github.com/matsukiender-star/Ygdrasil/actions/workflows/compilar.yml"><img alt="Compilar" src="https://github.com/matsukiender-star/Ygdrasil/actions/workflows/compilar.yml/badge.svg"></a>
  <a href="https://github.com/matsukiender-star/Ygdrasil/releases"><img alt="versión" src="https://img.shields.io/badge/versi%C3%B3n-v0.3.5-c33838"></a>
</p>

<p align="center">
  <a href="https://github.com/matsukiender-star/Ygdrasil/releases"><b>Descargar</b></a> &nbsp;·&nbsp;
  <a href="docs/wiki/Home.md"><b>Guía de uso</b></a> &nbsp;·&nbsp;
  <a href="docs/desarrollo.md"><b>Desarrollo</b></a> &nbsp;·&nbsp;
  <a href="docs/superpowers/specs/2026-11-26-ygdrasil-produccion-design.md"><b>Plan por etapas</b></a> &nbsp;·&nbsp;
  <a href="THIRD_PARTY.md"><b>Licencias</b></a>
</p>

---

Ygdrasil es una sola app para llevar tus campañas de rol sin depender de internet ni de cuentas. Organiza tus personajes, lugares, facciones, tramas, sesiones y archivos en un tablero visual con varias vistas, fichas con mini hoja, relaciones y respaldos portables. Hecha en español con Kotlin y Compose Multiplatform para Windows, Linux y Android.

> [!NOTE]
> Ygdrasil está en desarrollo activo por etapas (pre-releases `v0.x`). Tus campañas se guardan en carpetas locales con respaldo `.ygd` y se migran solas entre versiones.

<p align="center">
  <img src=".github/readme/screenshot-copo.jpg" alt="Tablero Copo en tema oscuro" width="49%">
  <img src=".github/readme/screenshot-ficha.jpg" alt="Ficha de NPC con mini hoja" width="49%">
</p>
<p align="center">
  <img src=".github/readme/screenshot-corcho.jpg" alt="Tablero Corcho" width="49%">
  <img src=".github/readme/screenshot-claro.jpg" alt="Tablero Copo en tema claro" width="49%">
</p>
<p align="center">
  <img src=".github/readme/screenshot-hoja.jpg" alt="Hoja completa del personaje" width="98%">
</p>

## Funciones

- **Libreta como la de Obsidian:** páginas en Markdown que se quedan como archivos `.md` en tu carpeta, con editor por bloques, tablas, plantillas, menciones con `@` y vista de libro.
- **Modo Mesa:** la sesión escena por escena, con notas rápidas, dados e imágenes a la mano mientras diriges.
- **Personajes (PJ) con hoja completa:** clases y multiclase, trasfondo, salvaciones y las 18 habilidades, rasgos, conjuros con espacios que se gastan tocándolos, historia con formato y relaciones. Se llena sola [desde un `.json`](docs/wiki/Importar-desde-json.md).
- **Archivo del jugador (`.ygpj`):** el DM le pasa su personaje al jugador, el jugador lo lleva en su app y lo regresa; antes de guardar se enseña [qué cambió](docs/wiki/Archivo-del-jugador.md).
- **Relaciones como en StoryCamp:** entre dos fichas, una mutua (línea sólida) y una flecha por cada lado (lo que cada quien siente), con subtipo, intensidad en rombos y ranking por personaje.
- **Tablero con tres vistas:** **Copo** (árbol de la campaña), **Cartas** (se acomodan solas) y **Manual** (tú colocas y unes), con fichas tipo 2D, filtro estilo Obsidian y modo **Editar relaciones** (clic en una ficha, clic en otra).
- **Bestiario:** criaturas del SRD 5.1, pegar el bloque de una criatura y mini hoja con VD.
- **Tiradas que se tocan y dados 3D:** clic en un modificador o un daño y los dados ruedan en pantalla.
- **Generadores:** NPC, tabernas y tiendas, lugares, botín, encuentros, rumores y ganchos, con candado, chincheta y dado por campo.
- **Inventario para PJ, NPC y criaturas:** objetos con detalle, objetos base del SRD 5.1, pegar listas y pasar objetos arrastrando o con "Dar a…". **Monedas por campaña** con calculadora y registro de gastos.
- **Fichas de todo:** NPC, lugares, facciones, familias, tramas, criaturas, objetos, misiones y notas, con retrato, etiquetas, secretos (lo que los jugadores aún no saben) y enlaces entre fichas escribiendo `@`.
- **Vista para la mesa:** proyecta la app a los jugadores y lo secreto sale como "???".
- **Calendario propio, línea de tiempo, diario de sesiones y biblioteca** con tus PDF y archivos dentro de la campaña.
- **A tu gusto:** fondo negro o blanco, tres tamaños, acentos y tonos de fondo, colores por categoría, temas por campaña (Medieval, Steampunk…) y atajos configurables. Contraste mínimo 4.5:1 en todo el texto.
- **Tus datos son tuyos:** sin internet ni cuentas; cada campaña es una carpeta legible, con respaldo automático al abrirla y exportable en un solo `.ygd`.

### En prueba: la 0.4, dirigir y jugar

La [`v0.4.0-pre2`](https://github.com/matsukiender-star/Ygdrasil/releases/tag/v0.4.0-pre2) ya se puede probar, pero todavía puede fallar:

- **Combate dentro de la Libreta:** iniciativa, turnos, PG, estados, concentración y daño a varios a la vez.
- **Constructor de encuentros** con su dificultad según el grupo.
- **Pantalla de jugadores** en una segunda ventana: a quién le toca y cómo se ve cada quien, sin enseñar los PG.
- **Panel del grupo** con descansos y salvaciones de muerte.

## Descarga

Disponible para **Windows**, **Linux** y **Android**. La recomendada es la [**v0.3.5**](https://github.com/matsukiender-star/Ygdrasil/releases/tag/v0.3.5). Las que terminan en `-pre` son de prueba: respalda tus campañas antes de usarlas.

| Sistema | Archivo |
| --- | --- |
| Windows | `Ygdrasil-*-windows.exe` |
| Linux (cualquier distro) | `Ygdrasil-*-x86_64.AppImage` o `Ygdrasil-*-linux-x64.tar.gz` |
| Linux (Debian / Ubuntu) | `ygdrasil_*_amd64.deb` |
| Android | `Ygdrasil-*-android.apk` |

## Instalación

### Windows

1. Baja el `.exe` desde los [releases](https://github.com/matsukiender-star/Ygdrasil/releases) y ábrelo.
2. Si aparece **Windows protegió su PC**, presiona **Más información** y luego **Ejecutar de todas formas** (el instalador todavía no está firmado).
3. Sigue el asistente de instalación.

### Linux

- **AppImage:** dale permiso de ejecución (`chmod +x Ygdrasil-*.AppImage`) y ábrelo directo.
- **Debian / Ubuntu:** instala el `.deb` con `sudo apt install ./ygdrasil_*_amd64.deb`.
- **Tarball:** descomprime el `.tar.gz` y ejecuta `Ygdrasil/bin/Ygdrasil`.

### Android

1. Baja el `.apk` en tu teléfono.
2. Ábrelo y concede permiso para instalar desde tu navegador o gestor de archivos.
3. Presiona **Instalar**.

## Dónde guarda

Desde la `v0.1.0`, cada campaña es una carpeta (una ficha por archivo, con sus imágenes y archivos adentro):

- **Windows:** `%APPDATA%\Ygdrasil\campanas\`
- **Linux:** `~/.local/share/Ygdrasil/campanas/`
- **Android:** almacenamiento interno de la app (exportable como `.ygd`).

Las campañas de versiones anteriores (`v0.0.2`) se convierten solas al abrir la app y el archivo original se conserva como `<id>.json.v1`.

## Importar desde .json

1. Guarda la ficha de tu personaje como archivo `.json` desde la página donde la tengas.
2. En Ygdrasil: **Personajes** → abre o crea el PJ → **Importar desde .json**.
3. Si quieres, pega el enlace a la ficha original en **Enlace a la ficha externa** para abrirla desde la app.

La app no entra a ninguna página por su cuenta: solo lee el archivo que tú guardaste. Detalle de qué se importa en la [wiki](docs/wiki/Importar-desde-json.md).

## Atajos

| Atajo | Qué hace |
| --- | --- |
| `Ctrl+K` | Buscar cualquier ficha |
| `Ctrl+Z` / `Ctrl+Y` | Deshacer / Rehacer |
| `Ctrl+S` | Guardar ya (también guarda solo) |
| `Esc` | Cerrar el menú, la ventana, la hoja o la ficha abierta |
| `@` en notas | Enlazar otra ficha |

Más en la [wiki](docs/wiki/Atajos-de-teclado.md).

## Compilar

Necesitas **JDK 21** (y el SDK de Android si quieres compilar el APK en local).

```bash
./gradlew :app:desktop:run            # abrir la app en escritorio
./gradlew :app:shared:jvmTest         # correr pruebas unitarias
./gradlew :app:desktop:snapshots      # generar capturas en negro/blanco y normal/Muy grande
./gradlew :app:android:assembleDebug  # compilar APK de prueba
./gradlew :app:desktop:packageDeb     # generar .deb local
```

En Windows:

```powershell
$env:JAVA_HOME="$env:LOCALAPPDATA\Programs\jdk-21"
.\gradlew.bat :app:desktop:run
```

## Documentación

- [Guía de uso (wiki)](docs/wiki/Home.md): primeros pasos, fichas, personajes, inventario, tablero, importar desde .json, respaldos y preguntas frecuentes.
- [Desarrollo](docs/desarrollo.md): estructura del código, guardado, pruebas, capturas y cómo publicar.
- [AGENTS.md](AGENTS.md): reglas para los agentes que trabajan en el repo.
- [Licencias](docs/LICENCIAS.md): qué contenido y código puede entrar y con qué crédito.
- [Diseño por etapas](docs/superpowers/specs/2026-11-26-ygdrasil-produccion-design.md) y [planes](docs/superpowers/plans/).

## Licencia

Ygdrasil es software libre: puedes usarlo, estudiarlo, compartirlo y modificarlo bajo los términos de la [GNU General Public License v3.0](LICENSE). Las librerías, fuentes y contenido de reglas de terceros conservan sus propias licencias; la lista está en [THIRD_PARTY.md](THIRD_PARTY.md).
