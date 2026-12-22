# Bitácora — Servidor MCP local (v0.4.0)

Rama `v040-mcp-claude`, sobre `editor-bloques-claude` (`6971768`). Lo hizo Claude el 21-12-2026 (agy no se pudo lanzar sin supervisión).

## Qué quedó
- `core/mcp/McpTools.kt`: 16 herramientas puras sobre `CampaignApi` (7 de lectura, 9 de escritura). Merge por campos en `upsert_entry`, errores en español, vista MESA sin secretos y escrituras rechazadas en «Solo leer».
- `ui/McpBridge.kt`: `applyMcp` (historial de deshacer, `Source.MCP` en `ApiLog`, aviso «La IA …», reabre la página si la IA cambió la abierta), `setPortraitFromFile` y `McpUi`.
- `desktop/DesktopMcpServer.kt`: Ktor CIO en `127.0.0.1`, Streamable HTTP en `/mcp`, token Bearer comparado en tiempo constante. El SDK ya rechaza `Host` y `Origin` que no sean locales. Herramientas de escritorio: `list_campaigns`, `open_campaign`, `recent_changes`, `capture_window`, `set_portrait_from_file`.
- Ajustes → «Conexión con IA»: prender, permiso, ver como la mesa, puerto, token nuevo, copiar comando para Claude Code y JSON.
- `AppSettings.mcp` (`McpSettings`), apagado de fábrica. El token vive en `ajustes.json` de la app, no en la campaña.
- Dependencias: `kotlin-sdk-server` 0.16.0 (MIT), Ktor 3.5.2 (Apache-2.0) con BOM, para que el Ktor que trae KCEF (3.0.0) quede en la misma versión. Anotadas en `THIRD_PARTY.md`.

## Cambios contra el plan
- **Captura:** `java.awt.Robot` en Wayland abre el selector de Hyprland «Select what to share» y deja la app esperando un permiso (pasó en la prueba; se cerró sin aprobar). Se cambió a `SkiaLayer.screenshot()`, que da lo que la app ya dibujó, sin permisos.
- **`set_portrait_crop` no existe:** la app solo guarda el retrato ya recortado, así que volver a recortarlo pierde calidad. Queda `set_portrait_from_file` (imagen original + centro y zoom).
- Escena nueva de capturas: `22b-conexion-ia`. `SNAP_ONLY=<texto>` filtra las escenas de `:app:desktop:snapshots`.

## Pruebas
```
systemd-run --user --scope -p MemoryMax=7G ./gradlew :app:shared:jvmTest :app:desktop:test :app:android:assembleDebug
tests=489 failures=0 errors=0 (8 de McpToolsTest, 4 de DesktopMcpServerTest por HTTP real)
```
**A mano** (copia aislada `~/tmp/claude/ygd-home`, escritorio 9, cliente Python por HTTP): `tools/list` con las 21 herramientas, `list_campaigns`, `open_campaign` (la app abrió la campaña), `campaign_overview`, `list_entries`, `get_entry`, `upsert_entry` (salió el aviso «La IA cambió Elara Lunaverde»), `recent_changes` con fuente MCP y `capture_window` con PNG correcto. Ajustes revisados en capturas, en negro y blanco, normal y muy grande.

## Sin probar
- Conectar Claude Code de verdad con `claude mcp add` (habría cambiado la configuración de Claude de Matsuki).
- Ctrl+Z después de un cambio de la IA, en la ventana (está cubierto por `update`, el mismo camino que la app).
- `update_page` con la página abierta en el editor (la reabre; falta verlo a mano).
- `set_portrait_from_file` a mano, y Windows.

## Pendiente
- `AppState.kt` quedó en 700 líneas: partirlo la próxima vez que se toque.
