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
      { "id": "agarrado", "nombre": "Agarrado", "texto": "Su velocidad es 0 y nada se la aumenta. Termina si quien lo agarra queda incapacitado o si algo los separa." },
      { "id": "asustado", "nombre": "Asustado", "texto": "Desventaja en pruebas de característica y ataques mientras vea lo que lo asusta. No puede acercarse a eso por voluntad propia." },
      { "id": "aturdido", "nombre": "Aturdido", "texto": "Está incapacitado, no se mueve y apenas balbucea. Falla las salvaciones de Fuerza y Destreza. Los ataques contra él tienen ventaja." },
      { "id": "cegado", "nombre": "Cegado", "texto": "No ve y falla toda prueba que dependa de la vista. Sus ataques tienen desventaja y los que van contra él, ventaja." },
      { "id": "derribado", "nombre": "Derribado", "texto": "Solo puede arrastrarse, o gastar la mitad de su velocidad en levantarse. Ataca con desventaja. Los ataques contra él tienen ventaja a 5 pies o menos, y desventaja desde más lejos." },
      { "id": "envenenado", "nombre": "Envenenado", "texto": "Desventaja en ataques y pruebas de característica." },
      { "id": "hechizado", "nombre": "Hechizado", "texto": "No puede atacar ni dañar a quien lo hechizó, y este tiene ventaja en las pruebas sociales con él." },
      { "id": "incapacitado", "nombre": "Incapacitado", "texto": "No puede usar acciones ni reacciones." },
      { "id": "inconsciente", "nombre": "Inconsciente", "texto": "Está incapacitado, no se mueve ni habla y no se entera de nada. Suelta lo que trae y cae derribado. Falla las salvaciones de Fuerza y Destreza. Los ataques contra él tienen ventaja, y si le dan a 5 pies o menos es crítico." },
      { "id": "invisible", "nombre": "Invisible", "texto": "No se le ve sin magia o un sentido especial, aunque el ruido y las huellas lo delatan. Sus ataques tienen ventaja y los que van contra él, desventaja." },
      { "id": "paralizado", "nombre": "Paralizado", "texto": "Está incapacitado y no se mueve ni habla. Falla las salvaciones de Fuerza y Destreza. Los ataques contra él tienen ventaja, y si le dan a 5 pies o menos es crítico." },
      { "id": "petrificado", "nombre": "Petrificado", "texto": "Es de piedra u otra materia: pesa diez veces más y no envejece. Está incapacitado y no se entera de nada. Falla las salvaciones de Fuerza y Destreza, y los ataques contra él tienen ventaja. Resiste todo el daño y es inmune a venenos y enfermedades." },
      { "id": "restringido", "nombre": "Restringido", "texto": "Su velocidad es 0. Sus ataques tienen desventaja y los que van contra él, ventaja. Desventaja en salvaciones de Destreza." },
      { "id": "sordo", "nombre": "Sordo", "texto": "No oye y falla toda prueba que dependa del oído." },
      { "id": "agotamiento", "nombre": "Agotamiento", "niveles": 6, "texto": "Se acumula por niveles. 1: desventaja en pruebas de característica. 2: velocidad a la mitad. 3: desventaja en ataques y salvaciones. 4: PG máximos a la mitad. 5: velocidad 0. 6: muere. Un descanso largo con comida y bebida quita un nivel." }
    ]
  },
  "referencia": [
    { "titulo": "Clases de dificultad", "renglones": [
      { "nombre": "Muy fácil", "texto": "5" },
      { "nombre": "Fácil", "texto": "10" },
      { "nombre": "Media", "texto": "15" },
      { "nombre": "Difícil", "texto": "20" },
      { "nombre": "Muy difícil", "texto": "25" },
      { "nombre": "Casi imposible", "texto": "30" }
    ] },
    { "titulo": "Acciones en combate", "renglones": [
      { "nombre": "Atacar", "texto": "Un ataque cuerpo a cuerpo o a distancia, o más si un rasgo lo permite. También sirve para agarrar o empujar." },
      { "nombre": "Lanzar un conjuro", "texto": "Según el tiempo de lanzamiento. Si fue con acción adicional, ese turno solo queda lanzar trucos de una acción." },
      { "nombre": "Correr", "texto": "Suma otra vez su velocidad al movimiento de este turno." },
      { "nombre": "Desengancharse", "texto": "Su movimiento no provoca ataques de oportunidad este turno." },
      { "nombre": "Esquivar", "texto": "Hasta su siguiente turno, los ataques de quien vea tienen desventaja y sus salvaciones de Destreza, ventaja. Se pierde si queda incapacitado o con velocidad 0." },
      { "nombre": "Ayudar", "texto": "Le da ventaja a un aliado en su siguiente prueba, o en su siguiente ataque contra alguien a 5 pies de quien ayuda." },
      { "nombre": "Esconderse", "texto": "Prueba de Destreza (Sigilo) contra la Percepción de los demás." },
      { "nombre": "Preparar", "texto": "Elige un detonante y qué hará. Cuando pase, lo hace con su reacción." },
      { "nombre": "Buscar", "texto": "Prueba de Sabiduría (Percepción) o de Inteligencia (Investigación)." },
      { "nombre": "Usar un objeto", "texto": "El primero del turno es gratis; el segundo gasta la acción." }
    ] },
    { "titulo": "Cobertura", "renglones": [
      { "nombre": "Media", "texto": "+2 a la CA y a las salvaciones de Destreza." },
      { "nombre": "Tres cuartos", "texto": "+5 a la CA y a las salvaciones de Destreza." },
      { "nombre": "Total", "texto": "No se le puede elegir como objetivo directo." }
    ] },
    { "titulo": "Concentración y muerte", "renglones": [
      { "nombre": "Mantener la concentración", "texto": "Al recibir daño, salvación de Constitución con CD 10 o la mitad del daño, lo que sea mayor. Una tirada por cada golpe." },
      { "nombre": "Salvación de muerte", "texto": "A 0 PG, al empezar su turno tira 1d20: con 10 o más es éxito. Tres éxitos lo estabilizan y tres fallos lo matan. Un 1 cuenta como dos fallos y un 20 lo levanta con 1 PG." },
      { "nombre": "Daño a 0 PG", "texto": "Cuenta como un fallo; si fue crítico, como dos." },
      { "nombre": "Daño masivo", "texto": "Si lo que sobra al llegar a 0 PG iguala o pasa sus PG máximos, muere." },
      { "nombre": "Estabilizar a alguien", "texto": "Acción y prueba de Sabiduría (Medicina) con CD 10." }
    ] },
    { "titulo": "Luz y visión", "renglones": [
      { "nombre": "Poco oscurecido", "texto": "Luz tenue, niebla ligera: desventaja en Percepción con la vista." },
      { "nombre": "Muy oscurecido", "texto": "Oscuridad, niebla densa: quien mira ahí está como cegado." },
      { "nombre": "Visión en la oscuridad", "texto": "Ve la oscuridad como luz tenue, sin colores, hasta su alcance." }
    ] },
    { "titulo": "Entorno", "renglones": [
      { "nombre": "Caída", "texto": "1d6 contundente por cada 10 pies, hasta 20d6. Cae derribado si recibe daño." },
      { "nombre": "Aguantar la respiración", "texto": "1 + su modificador de Constitución en minutos (mínimo 30 segundos). Después aguanta rondas iguales a ese modificador (mínimo 1) y cae a 0 PG." },
      { "nombre": "Terreno difícil", "texto": "Cada pie cuesta un pie más." },
      { "nombre": "Salto largo", "texto": "Con carrera de 10 pies, tantos pies como su Fuerza; sin carrera, la mitad." },
      { "nombre": "Salto de altura", "texto": "Con carrera de 10 pies, 3 pies más su modificador de Fuerza; sin carrera, la mitad." }
    ] },
    { "titulo": "Trampas y peligros", "renglones": [
      { "nombre": "Molesto", "texto": "CD 10-11 · ataque +3 a +5. Daño por nivel: 1-4, 1d10; 5-10, 2d10; 11-16, 4d10; 17-20, 10d10." },
      { "nombre": "Peligroso", "texto": "CD 12-15 · ataque +6 a +8. Daño por nivel: 1-4, 2d10; 5-10, 4d10; 11-16, 10d10; 17-20, 18d10." },
      { "nombre": "Mortal", "texto": "CD 16-20 · ataque +9 a +12. Daño por nivel: 1-4, 4d10; 5-10, 10d10; 11-16, 18d10; 17-20, 24d10." }
    ] },
    { "titulo": "CA de objetos", "renglones": [
      { "nombre": "Tela, papel, cuerda", "texto": "11" },
      { "nombre": "Cristal, vidrio, hielo", "texto": "13" },
      { "nombre": "Madera, hueso", "texto": "15" },
      { "nombre": "Piedra", "texto": "17" },
      { "nombre": "Hierro, acero", "texto": "19" },
      { "nombre": "Mithril", "texto": "21" },
      { "nombre": "Adamantina", "texto": "23" }
    ] },
    { "titulo": "Viaje", "renglones": [
      { "nombre": "Ritmo rápido", "texto": "30 millas al día. −5 a la Percepción pasiva." },
      { "nombre": "Ritmo normal", "texto": "24 millas al día." },
      { "nombre": "Ritmo lento", "texto": "18 millas al día. Pueden ir con sigilo." }
    ] },
    { "titulo": "Descansos", "renglones": [
      { "nombre": "Corto", "texto": "Al menos 1 hora. Pueden gastar dados de golpe para curarse." },
      { "nombre": "Largo", "texto": "Al menos 8 horas, uno cada 24. Recupera todos los PG y la mitad de sus dados de golpe. Hay que empezarlo con 1 PG o más." }
    ] }
  ],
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
