# Licencias — Ygdrasil

Modelo: mixto (abierto hoy y sin cerrar la puerta a cobrar algo después). Fecha: 2026-12-17.
Con "mixto" la regla es la dura: nada NC se empaqueta, solo enlace.

Código GPL-3.0 (`LICENSE`). Reglas propias que escribamos: CC-BY-4.0. Contenido de terceros: por capas, cada uno con su licencia.
La procedencia de cada librería, fuente, imagen y texto está en `THIRD_PARTY.md`.

## Verde: se empaqueta
- Código MIT, Apache-2.0, BSD, ISC, MPL-2.0, LGPL y GPL-3.0 (con su aviso, anotado en `THIRD_PARTY.md`).
- SRD 5.1 de D&D (CC-BY-4.0). Es el que usa la app hoy (`core/SrdItems.kt`).
- SRD 5.2.1 (CC-BY-4.0): el presupuesto de encuentros (`core/combat/Encounters.kt`) y las reglas, clases y especies de 5e 2024 (`core/system/Dnd5e2024*.kt`), con números y textos propios. Su crédito está en `THIRD_PARTY.md`. Si se usa la traducción al español, confirmar antes que sea oficial y con la misma licencia.
- A5ESRD de EN Publishing (CC-BY-4.0): la dificultad de encuentros para 5e 2014 (`core/combat/Encounters.kt`), con textos propios. Las tablas de PX de los libros de 2014 no están en ningún SRD y no se copian.
- Basic Roleplaying: Universal Game Engine (ORC), base del motor percentil.
- Pathfinder 2e Remaster y Starfinder 2e (ORC). El material de Pathfinder anterior al Remaster va con OGL 1.0a y no se usa.
- Fate Core (CC-BY). Fudge y OpenD6 se publicaron con OGL 1.0a: confirmar licencia y versión antes de usarlos.
- Fuentes con SIL OFL 1.1.

## Amarillo: se usa con condición
- CC-BY-NC (Donjon, DMT y similares): solo enlace, nunca dentro de la app.
- Homebrew de otras personas: solo con autor, URL y licencia en el archivo de datos.

## Rojo: no entra
- Texto de manuales fuera de los SRD (D&D, Pathfinder, etc.) y tablas o redacciones ajenas copiadas.
- Cyberpunk RED y Warhammer / WFRP: ni texto, ni tablas, ni nombres de marca. Sus mecánicas se reescriben en motores propios con nombres propios.
- Código AGPL o GPL-2.0-only.
- Contenido de Nivel 20 (sus términos prohíben bots y scripts; solo se lee el `.json` que guarda el usuario).
- Webs cerradas (Dungeon Scrawl, Inkarnate): solo enlace.

Nombres que no están en el SRD y no se usan tal cual: beholder, gauth, carrion crawler, tanar'ri, baatezu, displacer beast, githyanki, githzerai, mind flayer / illithid, umber hulk, yuan-ti, la clase Artífice y la especie Aasimar. Si se piden, se crean con nombre propio y mecánicas reescritas; no se omiten.

## Atribución que se muestra en la interfaz
> Parte del contenido de reglas se basa en el System Reference Document 5.1 de Wizards of the Coast LLC, disponible en https://dnd.wizards.com/resources/systems-reference-document, bajo la licencia Creative Commons Attribution 4.0 International (https://creativecommons.org/licenses/by/4.0/legalcode). La traducción al español es propia de Ygdrasil.

Cuando entre el SRD 5.2.1 o un sistema ORC, se agrega aquí su bloque de crédito tal como lo pide su licencia.

## Capas
código: GPL-3.0 · reglas propias: CC-BY-4.0 · datos y contenido: la licencia de cada pack (campo `licencia` del JSON)

Cada entrada de contenido lleva en su JSON los campos `fuente`, `licencia` y `autor`.
