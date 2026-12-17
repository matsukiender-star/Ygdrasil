# Respaldos y archivos

[Inicio](Home.md)

## Dónde se guarda

Cada campaña es una **carpeta**, como una bóveda de Obsidian: una ficha por archivo, y las imágenes y archivos copiados adentro.

| Sistema | Carpeta |
| --- | --- |
| Windows | `%APPDATA%\Ygdrasil\campanas\` |
| Linux | `~/.local/share/Ygdrasil/campanas/` |
| Android | Almacenamiento interno de la app |

Al guardar solo se escribe lo que cambió, y cada archivo se escribe completo antes de reemplazar al anterior: un corte de luz no deja una ficha a medias.

Hasta la v0.2.0 la carpeta se llamaba `OdinApp`. La primera vez que abres esta versión se copia completa a `Ygdrasil` y la vieja se queda como respaldo.

## Respaldos automáticos

Cada vez que abres una campaña se guarda una copia `.ygd` en la carpeta `respaldos` (junto a `campanas`). Se quedan las 10 más nuevas de cada campaña. En **Configuración → Datos y respaldos** puedes respaldar al momento y abrir la carpeta. Para volver a uno: **Importar** en la repisa y elige el `.ygd`.

## Exportar e importar (`.ygd`)

- **Exportar:** menú → **Exportar campaña (.ygd)**. Es la carpeta entera en un solo archivo, con imágenes y archivos. Sirve para pasarla a otra computadora o como respaldo.
- **Importar:** en la repisa, **Importar** → elige un `.ygd` (o un `.json` de versiones viejas). Si ya existe una campaña con el mismo id, entra como copia.

Por seguridad, un `.ygd` no puede escribir fuera de su carpeta ni traer programas.

## Versiones anteriores

- Las campañas de la v0.0.2 (un solo `.json`) se convierten solas en carpetas al abrir la app; el archivo viejo queda como `.json.v1`.
- Las de la v0.1.0 abren en la v0.2.0 sin convertir nada. Al revés no: una campaña con PJ ya no abre bien en la v0.1.0 (los PJ salen como fichas que no se pudieron leer, sin borrarse).
