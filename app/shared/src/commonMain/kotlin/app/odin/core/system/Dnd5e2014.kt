package app.odin.core.system

/**
 * D&D 5e (2014) como plantilla de sistema. Reglas del SRD 5.1 (Wizards of the Coast, CC-BY-4.0; ver THIRD_PARTY.md),
 * nombres en español nuestros. Va como texto JSON dentro del código para que la app y las pruebas lo lean igual;
 * es el mismo formato que un sistema hecho por la comunidad.
 * `guardar` apunta a donde 5e ya guardaba cada dato (StatBlock y PlayerProfile), así las fichas viejas no se migran.
 */
internal const val DND5E_2014_JSON = """
{
  "id": "dnd5e-2014",
  "nombre": "D&D 5e (2014)",
  "version": "1",
  "fuente": "SRD 5.1",
  "licencia": "CC-BY-4.0",
  "autor": "Wizards of the Coast (reglas); Ygdrasil (traducción y plantilla)",
  "vocabulario": {
    "hp": { "nombre": "Puntos de golpe", "corto": "PG" },
    "hp_temp": { "nombre": "Puntos de golpe temporales", "corto": "PG temp." },
    "ac": { "nombre": "Clase de armadura", "corto": "CA" },
    "cr": { "nombre": "Valor de desafío", "corto": "VD" },
    "xp": { "nombre": "Puntos de experiencia", "corto": "PX" },
    "level": { "nombre": "Nivel", "corto": "Nv." },
    "prof": { "nombre": "Bono de competencia", "corto": "BC" },
    "speed": { "nombre": "Velocidad", "corto": "Vel." },
    "initiative": { "nombre": "Iniciativa", "corto": "Inic." },
    "abilities": { "nombre": "Características", "corto": "Caract." },
    "skills": { "nombre": "Habilidades" },
    "saves": { "nombre": "Tiradas de salvación", "corto": "Salvaciones" },
    "spells": { "nombre": "Conjuros" },
    "spell_dc": { "nombre": "CD de conjuros", "corto": "CD" },
    "conditions": { "nombre": "Estados" },
    "attacks": { "nombre": "Ataques" },
    "traits": { "nombre": "Rasgos" }
  },
  "funciones": [ { "nombre": "mod", "parametros": ["x"], "formula": "floor((x-10)/2)" } ],
  "atributos": [
    { "id": "str", "nombre": "Fuerza", "corto": "FUE", "modificador": "mod(valor)", "guardar": "stats.abilities.str" },
    { "id": "dex", "nombre": "Destreza", "corto": "DES", "modificador": "mod(valor)", "guardar": "stats.abilities.dex" },
    { "id": "con", "nombre": "Constitución", "corto": "CON", "modificador": "mod(valor)", "guardar": "stats.abilities.con" },
    { "id": "int", "nombre": "Inteligencia", "corto": "INT", "modificador": "mod(valor)", "guardar": "stats.abilities.int" },
    { "id": "wis", "nombre": "Sabiduría", "corto": "SAB", "modificador": "mod(valor)", "guardar": "stats.abilities.wis" },
    { "id": "cha", "nombre": "Carisma", "corto": "CAR", "modificador": "mod(valor)", "guardar": "stats.abilities.cha" }
  ],
  "entrenamiento": [
    { "id": "none", "nombre": "Sin competencia", "suma": "0" },
    { "id": "proficient", "nombre": "Competente", "suma": "bc" },
    { "id": "expertise", "nombre": "Pericia", "suma": "2 * bc" }
  ],
  "habilidades": [
    { "id": "acrobacias", "nombre": "Acrobacias", "atributo": "dex", "guardar": "player.skills.acrobacias" },
    { "id": "arcanos", "nombre": "Arcanos", "atributo": "int", "guardar": "player.skills.arcanos" },
    { "id": "atletismo", "nombre": "Atletismo", "atributo": "str", "guardar": "player.skills.atletismo" },
    { "id": "enganar", "nombre": "Engaño", "atributo": "cha", "guardar": "player.skills.enganar" },
    { "id": "historia", "nombre": "Historia", "atributo": "int", "guardar": "player.skills.historia" },
    { "id": "interpretacion", "nombre": "Interpretación", "atributo": "cha", "guardar": "player.skills.interpretacion" },
    { "id": "intimidar", "nombre": "Intimidación", "atributo": "cha", "guardar": "player.skills.intimidar" },
    { "id": "investigacion", "nombre": "Investigación", "atributo": "int", "guardar": "player.skills.investigacion" },
    { "id": "juego_de_manos", "nombre": "Juego de manos", "atributo": "dex", "guardar": "player.skills.juego_de_manos" },
    { "id": "medicina", "nombre": "Medicina", "atributo": "wis", "guardar": "player.skills.medicina" },
    { "id": "naturaleza", "nombre": "Naturaleza", "atributo": "int", "guardar": "player.skills.naturaleza" },
    { "id": "percepcion", "nombre": "Percepción", "atributo": "wis", "guardar": "player.skills.percepcion" },
    { "id": "perspicacia", "nombre": "Perspicacia", "atributo": "wis", "guardar": "player.skills.perspicacia" },
    { "id": "persuasion", "nombre": "Persuasión", "atributo": "cha", "guardar": "player.skills.persuasion" },
    { "id": "religion", "nombre": "Religión", "atributo": "int", "guardar": "player.skills.religion" },
    { "id": "sigilo", "nombre": "Sigilo", "atributo": "dex", "guardar": "player.skills.sigilo" },
    { "id": "supervivencia", "nombre": "Supervivencia", "atributo": "wis", "guardar": "player.skills.supervivencia" },
    { "id": "trato_con_animales", "nombre": "Trato con animales", "atributo": "wis", "guardar": "player.skills.trato_con_animales" }
  ],
  "salvaciones": [
    { "id": "salv_str", "nombre": "Fuerza", "atributo": "str", "guardar": "stats.savingThrows.str" },
    { "id": "salv_dex", "nombre": "Destreza", "atributo": "dex", "guardar": "stats.savingThrows.dex" },
    { "id": "salv_con", "nombre": "Constitución", "atributo": "con", "guardar": "stats.savingThrows.con" },
    { "id": "salv_int", "nombre": "Inteligencia", "atributo": "int", "guardar": "stats.savingThrows.int" },
    { "id": "salv_wis", "nombre": "Sabiduría", "atributo": "wis", "guardar": "stats.savingThrows.wis" },
    { "id": "salv_cha", "nombre": "Carisma", "atributo": "cha", "guardar": "stats.savingThrows.cha" }
  ],
  "derivados": [
    { "id": "bc", "nombre": "Bono de competencia", "formula": "2 + floor((max(nivel, 1) - 1) / 4)" },
    { "id": "iniciativa", "nombre": "Iniciativa", "formula": "mod_dex" },
    { "id": "percepcion_pasiva", "nombre": "Percepción pasiva", "formula": "10 + percepcion" },
    { "id": "perspicacia_pasiva", "nombre": "Perspicacia pasiva", "formula": "10 + perspicacia" },
    { "id": "investigacion_pasiva", "nombre": "Investigación pasiva", "formula": "10 + investigacion" }
  ],
  "dados": { "prueba": "1d20", "ventaja": true, "critico": 20, "lectura": "superar" },
  "defensas": ["ac", "iniciativa", "speed", "percepcion_pasiva"],
  "recursos": [
    { "id": "dados_golpe", "nombre": "Dados de golpe", "maximo": "nivel", "recarga": ["largo"] },
    { "id": "inspiracion", "nombre": "Inspiración", "maximo": "1" },
    { "id": "ranura_1", "nombre": "Ranuras de nivel 1", "recarga": ["largo"] },
    { "id": "ranura_2", "nombre": "Ranuras de nivel 2", "recarga": ["largo"] },
    { "id": "ranura_3", "nombre": "Ranuras de nivel 3", "recarga": ["largo"] },
    { "id": "ranura_4", "nombre": "Ranuras de nivel 4", "recarga": ["largo"] },
    { "id": "ranura_5", "nombre": "Ranuras de nivel 5", "recarga": ["largo"] },
    { "id": "ranura_6", "nombre": "Ranuras de nivel 6", "recarga": ["largo"] },
    { "id": "ranura_7", "nombre": "Ranuras de nivel 7", "recarga": ["largo"] },
    { "id": "ranura_8", "nombre": "Ranuras de nivel 8", "recarga": ["largo"] },
    { "id": "ranura_9", "nombre": "Ranuras de nivel 9", "recarga": ["largo"] }
  ],
  "descansos": [
    { "id": "corto", "nombre": "Descanso corto", "devuelve": [] },
    { "id": "largo", "nombre": "Descanso largo", "devuelve": [
      { "que": "hp", "cuanto": "todo" },
      { "que": "dados_golpe", "cuanto": "mitad" },
      { "que": "ranura_1" }, { "que": "ranura_2" }, { "que": "ranura_3" }, { "que": "ranura_4" }, { "que": "ranura_5" },
      { "que": "ranura_6" }, { "que": "ranura_7" }, { "que": "ranura_8" }, { "que": "ranura_9" }
    ] }
  ],
  "combate": {
    "iniciativa": "1d20 + mod_dex",
    "acciones": ["Acción", "Acción adicional", "Reacción"],
    "estados": [
      { "id": "agarrado", "nombre": "Agarrado" }, { "id": "asustado", "nombre": "Asustado" },
      { "id": "aturdido", "nombre": "Aturdido" }, { "id": "cegado", "nombre": "Cegado" },
      { "id": "derribado", "nombre": "Derribado" }, { "id": "envenenado", "nombre": "Envenenado" },
      { "id": "hechizado", "nombre": "Hechizado" }, { "id": "incapacitado", "nombre": "Incapacitado" },
      { "id": "inconsciente", "nombre": "Inconsciente" }, { "id": "invisible", "nombre": "Invisible" },
      { "id": "paralizado", "nombre": "Paralizado" }, { "id": "petrificado", "nombre": "Petrificado" },
      { "id": "restringido", "nombre": "Restringido" }, { "id": "sordo", "nombre": "Sordo" },
      { "id": "agotamiento", "nombre": "Agotamiento", "niveles": 6 }
    ]
  },
  "hoja_pj": [
    { "titulo": "Características", "campos": [
      { "id": "str", "tipo": "atributo" }, { "id": "dex", "tipo": "atributo" }, { "id": "con", "tipo": "atributo" },
      { "id": "int", "tipo": "atributo" }, { "id": "wis", "tipo": "atributo" }, { "id": "cha", "tipo": "atributo" }
    ] },
    { "titulo": "Combate", "campos": [
      { "id": "ac", "tipo": "numero", "nombre": "Clase de armadura", "guardar": "stats.armorClass" },
      { "id": "hp", "tipo": "contador", "nombre": "Puntos de golpe", "guardar": "stats.hitPoints" },
      { "id": "iniciativa", "tipo": "tirada", "formula": "1d20 + mod_dex" },
      { "id": "speed", "tipo": "texto", "nombre": "Velocidad", "guardar": "stats.speed" },
      { "id": "attacks", "tipo": "lista", "nombre": "Ataques", "guardar": "stats.attacks" }
    ] },
    { "titulo": "Salvaciones", "campos": [
      { "id": "salv_str", "tipo": "habilidad" }, { "id": "salv_dex", "tipo": "habilidad" }, { "id": "salv_con", "tipo": "habilidad" },
      { "id": "salv_int", "tipo": "habilidad" }, { "id": "salv_wis", "tipo": "habilidad" }, { "id": "salv_cha", "tipo": "habilidad" }
    ] },
    { "titulo": "Habilidades", "campos": [
      { "id": "acrobacias", "tipo": "habilidad" }, { "id": "arcanos", "tipo": "habilidad" }, { "id": "atletismo", "tipo": "habilidad" },
      { "id": "enganar", "tipo": "habilidad" }, { "id": "historia", "tipo": "habilidad" }, { "id": "interpretacion", "tipo": "habilidad" },
      { "id": "intimidar", "tipo": "habilidad" }, { "id": "investigacion", "tipo": "habilidad" }, { "id": "juego_de_manos", "tipo": "habilidad" },
      { "id": "medicina", "tipo": "habilidad" }, { "id": "naturaleza", "tipo": "habilidad" }, { "id": "percepcion", "tipo": "habilidad" },
      { "id": "perspicacia", "tipo": "habilidad" }, { "id": "persuasion", "tipo": "habilidad" }, { "id": "religion", "tipo": "habilidad" },
      { "id": "sigilo", "tipo": "habilidad" }, { "id": "supervivencia", "tipo": "habilidad" }, { "id": "trato_con_animales", "tipo": "habilidad" }
    ] },
    { "titulo": "Sentidos", "campos": [
      { "id": "percepcion_pasiva", "tipo": "derivado" }, { "id": "perspicacia_pasiva", "tipo": "derivado" },
      { "id": "investigacion_pasiva", "tipo": "derivado" }
    ] }
  ],
  "bloque_criatura": [
    { "titulo": "Defensas", "campos": [
      { "id": "ac", "tipo": "numero", "nombre": "Clase de armadura", "guardar": "stats.armorClass" },
      { "id": "hp", "tipo": "contador", "nombre": "Puntos de golpe", "guardar": "stats.hitPoints" },
      { "id": "speed", "tipo": "texto", "nombre": "Velocidad", "guardar": "stats.speed" },
      { "id": "cr", "tipo": "texto", "nombre": "Valor de desafío", "guardar": "stats.level" }
    ] },
    { "titulo": "Características", "campos": [
      { "id": "str", "tipo": "atributo" }, { "id": "dex", "tipo": "atributo" }, { "id": "con", "tipo": "atributo" },
      { "id": "int", "tipo": "atributo" }, { "id": "wis", "tipo": "atributo" }, { "id": "cha", "tipo": "atributo" }
    ] },
    { "titulo": "Acciones", "campos": [
      { "id": "attacks", "tipo": "lista", "nombre": "Ataques", "guardar": "stats.attacks" },
      { "id": "traits", "tipo": "texto_largo", "nombre": "Rasgos", "guardar": "stats.traits" }
    ] }
  ]
}
"""
