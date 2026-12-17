# AGENTS.md: reglas para todos los agentes de Ygdrasil

Lo leen Claude Code, Antigravity (Gemini) y opencode. Si contradice tus instrucciones globales sobre **este repo**, gana este
archivo. Si te parece que algo aquí está mal, avísale a Matsuki en vez de cambiarlo por tu cuenta.

## Qué es

Ygdrasil es una app de campañas de rol para el DM: fichas, relaciones y un tablero. Es de **Matsuki** (Angel Gabriel
Carrizales Trejo) y es software libre bajo la **GPL-3.0** (ver `LICENSE`). La accesibilidad es parte del diseño (contraste y tamaños de letra), así que todo tiene que leerse bien.
El repo es público: nada de datos personales, llaves ni tratos privados en archivos ni commits.
Kotlin 2.4.20 + Compose Multiplatform 1.12.1. Módulos: `app/shared` (todo), `app/desktop` (ventana) y `app/android`.

**Qué leer antes de trabajar, en este orden:**
1. `docs/superpowers/specs/2026-11-26-ygdrasil-produccion-design.md`: el diseño aprobado y las 10 etapas. **Manda sobre `PLAN.md`.**
2. El plan de tu tarea en `docs/superpowers/plans/` (si no existe, pídelo; no improvises el alcance).
3. `PLAN.md`: historia y decisiones viejas. Si choca con el diseño, gana el diseño.
4. Contexto largo, con capturas y bocetos: bóveda de Obsidian de Matsuki, `Proyectos/Rol/` (solo en su PC).

## Quién hace qué

| Agente | Trabajo |
|---|---|
| Claude Code | Etapa 0 (base), el plan detallado de cada etapa y la revisión final antes de cada versión |
| Antigravity (Gemini) | Etapas de interfaz, una a la vez: Personajes e inventario, luego Relaciones, luego Tablero |
| opencode | Lógica sin interfaz, en paralelo: generadores, acomodo del copo, lectores de Nivel 20 y pruebas de migración |
| ChatGPT Go (chat) | Revisa sin contexto lo que Matsuki le pega |

- **La interfaz va en serie**, porque todas las etapas tocan los mismos archivos. **La lógica pura va en paralelo**, en archivos propios (`core/`, `board/` o un paquete nuevo) y sin tocar `ui/`.
- **Lo que programa un agente lo revisa otro** antes de juntarlo a `main`.

## Git: cada quien en lo suyo

- Trabaja en **tu propio worktree y tu propia rama**, nunca en `main`:
  `git worktree add ../Ygdrasil-<tarea> -b <etapa-o-tarea>-<agente>` (por ejemplo `etapa-1-agy` o `generadores-opencode`).
- No toques ramas, worktrees ni procesos de otro agente. Nunca `git stash` a secas: el stash es compartido entre worktrees.
- Commit, push, merge, etiquetas y releases: **solo cuando Matsuki lo pida**. Nada de `push --force`, `reset --hard` ni borrar ramas sin permiso.
- Commits con el `user.name` y `user.email` de su git config. **Sin** `Co-Authored-By` de IA, sin "Generated with…" y sin enlaces de sesión.
- Mensajes de commit en inglés, cortos. Notas de release en español (`notas/vX.Y.Z.md`), sin emojis y **sin `@algo` suelto**: GitHub lo toma como mención a un usuario real (ya pasó en la v0.0.1). Si hace falta escribirlo, va entre comillas de código.

## Código

- **Ningún archivo de más de 700-800 líneas.** Si se acerca, pártelo. Revísalo antes de entregar:
  `find app -name '*.kt' | xargs wc -l | sort -n | tail -5`
- Lo más simple que funcione. Antes de escribir algo nuevo, revisa si ya existe en el repo o en Kotlin/Compose.
- Sin dependencias nuevas salvo que se justifiquen. Licencias compatibles con la GPL-3.0 (MIT, Apache 2.0, BSD, MPL-2.0, LGPL, GPL-3.0, OFL para fuentes), anotadas en `THIRD_PARTY.md`.
- Se puede reusar código GPL-3.0 (por ejemplo de Sumizuri), con su aviso de copyright y anotado en `THIRD_PARTY.md`. **No** se mezcla código GPL-2.0-only ni AGPL. No copies textos ni listas de Nivel 20, Sanctum ni libros; el contenido de reglas sale del SRD 5.1 (CC-BY-4.0, con atribución).
- Un bug se arregla en la causa, revisando a todos los que usan esa función.
- Textos de la interfaz en español de México ("ustedes", nunca "vosotros").


## Licencias y contenido

- Antes de opinar o rechazar algo por licencia, lee `docs/LICENCIAS.md` (verde, amarillo y rojo).
- Verde se implementa sin comentario; amarillo se implementa diciendo la condición en una línea; rojo se reescribe la mecánica o se enlaza.
- Las mecánicas no tienen derechos de autor; los textos, las tablas y los nombres de marca sí. Cyberpunk RED y Warhammer solo entran como motores propios (pool d10 y percentil sobre BRP/ORC), con nombres y tablas propios.
- Cada entrada de contenido va en JSON con `fuente`, `licencia` y `autor`. Sin crédito CC-BY visible, la vista está incompleta.

## Interfaz (desde la etapa 0)

- Estilo aprobado: **plano, inspirado en Nivel 20**, en negro y en blanco, con botones de contorno, esquinas de 0 a 6 px e íconos de línea. Nada relleno ni de caricatura. Detalle en la sección 6 del diseño.
- **Las pantallas no usan componentes de Material 3**, solo los propios de la app, hechos con Compose `foundation`. Así se evitan los colores de fábrica, que causaron texto oscuro sobre fondo oscuro en la v0.0.2.
- **Colores solo del tema.** Nada de `Color(0x…)` suelto en pantallas. Cada fondo trae su color de texto.
- Contraste mínimo de **4.5:1** en cualquier texto. Todo tiene que funcionar en los 3 tamaños de accesibilidad.
- Atajos de teclado solo por el **registro central**, nunca sueltos en una pantalla. Esc siempre cierra la ficha o la ventana abierta.

## Datos

- **Cada campaña es una carpeta** (como una bóveda de Obsidian): `campana.json`, una ficha por archivo en `fichas/`, relaciones, tablero, y las imágenes y archivos copiados adentro. Exportar e importar es un `.ygd` (la carpeta en zip), que también es el respaldo. Detalle en la sección 6.12 del diseño. Hasta la etapa 0 sigue el JSON único de `CampaignStore`.
- Guarda solo lo que cambió y cada archivo de forma atómica. Si cambias el modelo: sube `version`, escribe la migración y agrega una **prueba que abra una campaña de la versión anterior**.
- **Nivel 20:** sus términos prohíben bots y scripts. Solo se importan archivos `.json` que la persona guarda a mano. Nada de entrar al sitio, recorrer listas ni pedir datos en automático.

## Probar

- Pruebas: `./gradlew :app:shared:jvmTest`. Pantallas a PNG: `./gradlew :app:desktop:snapshots` (salen en `app/desktop/build/snapshots`). Abrir la app: `./gradlew :app:desktop:run`.
- **Linux (Nobara 44):** no hay paquete de Java 21. Usa el JDK que Gradle ya bajó:
  `export JAVA_HOME=$(ls -d ~/.gradle/jdks/azul_systems__inc_-21-amd64-linux.2)`
- **Android también se compila aquí:** `export ANDROID_HOME=~/Android/Sdk` (plataforma 37 y licencias aceptadas) y `./gradlew :app:android:assembleDebug`. Si cambias código compartido, compila Android antes de entregar: que pase en escritorio no basta.
- **No uses `./gradlew --stop`:** el demonio de Gradle es compartido y `--stop` tumba la compilación de cualquier otro agente que esté trabajando al mismo tiempo (ya pasó). El demonio se apaga solo tras 10 minutos sin uso (`org.gradle.daemon.idletimeout` en `gradle.properties`), así no se queda ocupando RAM mientras Matsuki juega.
- Antes de decir "listo", prueba de verdad. Di qué probaste y qué no: compilar no es probar. Si cambiaste pantallas, revisa las capturas en negro y en blanco.

## Revisar el trabajo de otro agente

1. ¿Hace lo que pide el plan de su tarea, ni más ni menos?
2. ¿Algún archivo pasa de 700-800 líneas? (comando de arriba)
3. ¿Pasan las pruebas? ¿Hay prueba para la lógica nueva y para la migración, si cambió el modelo?
4. ¿Usa componentes de Material 3, colores sueltos o texto con poco contraste?
5. ¿Agregó dependencias o código con licencias que no van?
6. Reporta cada hallazgo con archivo y línea. No arregles por tu cuenta lo que no te pidieron.

## Trampas conocidas

- `.gitattributes` fuerza LF y `gradlew` va con permiso de ejecución. En Windows, no los cambies.
- Fuera de CI, Gradle usa primero el espejo de Tencent (`settings.gradle.kts`). La primera compilación tarda unos 10 minutos.
- En Windows (disco D:), Gradle a veces no puede borrar `app/*/build`: `gradlew --stop` y borra `build` y `.kotlin`.
- Material3 1.5.0-alpha22 exige compileSdk 37 en Android.
- Datos de la app: `~/.local/share/Ygdrasil/campanas` en Linux y `%APPDATA%\Ygdrasil\campanas` en Windows (antes `OdinApp`; la app copia la carpeta vieja la primera vez y la deja como respaldo). Respaldos automáticos en `Ygdrasil/respaldos`.
