package app.odin.core.system

/**
 * Pathfinder 2e Remaster (ORC): las cuentas y los estados, con textos propios. No trae clases, dotes ni conjuros; el aviso
 * que pide la licencia está en THIRD_PARTY.md. Los atributos son el modificador directo, como en el Remaster.
 */
internal const val PF2E_JSON = """
{
  "id": "pf2e",
  "nombre": "Pathfinder 2e (Remaster)",
  "fuente": "Reglas de Pathfinder Segunda edición Remaster, resumidas con nuestras palabras",
  "licencia": "ORC",
  "autor": "Mecánicas de Paizo Inc.; textos de Ygdrasil",
  "vocabulario": {"hp": {"nombre": "Puntos de golpe", "corto": "PG"}, "ac": {"nombre": "Clase de armadura", "corto": "CA"}, "abilities": {"nombre": "Atributos"}, "skills": {"nombre": "Habilidades"}, "initiative": {"nombre": "Iniciativa"}, "speed": {"nombre": "Velocidad"}, "level": {"nombre": "Nivel"}, "saves": {"nombre": "Salvaciones"}, "conditions": {"nombre": "Estados"}, "traits": {"nombre": "Rasgos"}, "cr": {"nombre": "Nivel de criatura", "corto": "Nivel"}, "xp": {"nombre": "Puntos de experiencia", "corto": "PX"}, "hp_temp": {"nombre": "PG temporales", "corto": "Temp."}},
  "atributos": [
    {"id": "fuerza", "nombre": "Fuerza", "corto": "FUE", "inicial": 0},
    {"id": "destreza", "nombre": "Destreza", "corto": "DES", "inicial": 0},
    {"id": "constitucion", "nombre": "Constitución", "corto": "CON", "inicial": 0},
    {"id": "inteligencia", "nombre": "Inteligencia", "corto": "INT", "inicial": 0},
    {"id": "sabiduria", "nombre": "Sabiduría", "corto": "SAB", "inicial": 0},
    {"id": "carisma", "nombre": "Carisma", "corto": "CAR", "inicial": 0}
  ],
  "entrenamiento": [
    {"id": "sin", "nombre": "Sin entrenar", "suma": "0"},
    {"id": "entrenado", "nombre": "Entrenado", "suma": "nivel + 2"},
    {"id": "experto", "nombre": "Experto", "suma": "nivel + 4"},
    {"id": "maestro", "nombre": "Maestro", "suma": "nivel + 6"},
    {"id": "legendario", "nombre": "Legendario", "suma": "nivel + 8"}
  ],
  "habilidades": [
    {"id": "percepcion", "nombre": "Percepción", "atributo": "sabiduria"},
    {"id": "acrobacias", "nombre": "Acrobacias", "atributo": "destreza"},
    {"id": "arcanos", "nombre": "Arcanos", "atributo": "inteligencia"},
    {"id": "artesania", "nombre": "Artesanía", "atributo": "inteligencia"},
    {"id": "atletismo", "nombre": "Atletismo", "atributo": "fuerza"},
    {"id": "diplomacia", "nombre": "Diplomacia", "atributo": "carisma"},
    {"id": "engano", "nombre": "Engaño", "atributo": "carisma"},
    {"id": "interpretacion", "nombre": "Interpretación", "atributo": "carisma"},
    {"id": "intimidacion", "nombre": "Intimidación", "atributo": "carisma"},
    {"id": "latrocinio", "nombre": "Latrocinio", "atributo": "destreza"},
    {"id": "medicina", "nombre": "Medicina", "atributo": "sabiduria"},
    {"id": "naturaleza", "nombre": "Naturaleza", "atributo": "sabiduria"},
    {"id": "ocultismo", "nombre": "Ocultismo", "atributo": "inteligencia"},
    {"id": "religion", "nombre": "Religión", "atributo": "sabiduria"},
    {"id": "sigilo", "nombre": "Sigilo", "atributo": "destreza"},
    {"id": "sociedad", "nombre": "Sociedad", "atributo": "inteligencia"},
    {"id": "supervivencia", "nombre": "Supervivencia", "atributo": "sabiduria"}
  ],
  "salvaciones": [
    {"id": "fortaleza", "nombre": "Fortaleza", "atributo": "constitucion"},
    {"id": "reflejos", "nombre": "Reflejos", "atributo": "destreza"},
    {"id": "voluntad", "nombre": "Voluntad", "atributo": "sabiduria"}
  ],
  "derivados": [
    {"id": "cd_de_percepcion", "nombre": "CD de Percepción", "formula": "10 + percepcion"},
    {"id": "cd_de_sigilo", "nombre": "CD de Sigilo", "formula": "10 + sigilo"},
    {"id": "carga_sin_estorbo", "nombre": "Carga sin estorbo", "formula": "5 + fuerza"}
  ],
  "recursos": [{"id": "heroe", "nombre": "Puntos de héroe", "maximo": "3"}, {"id": "enfoque", "nombre": "Puntos de enfoque", "maximo": "3", "recarga": ["noche"]}],
  "descansos": [
    {"id": "noche", "nombre": "Noche de descanso", "devuelve": [{"que": "hp", "cuanto": "max(1, constitucion) * max(1, nivel)"}]},
    {"id": "curar", "nombre": "Diez minutos de cuidados"}
  ],
  "dados": {"prueba": "1d20", "critico": 20},
  "combate": {"iniciativa": "1d20 + percepcion", "acciones": ["3 acciones", "Reacción"], "estados": [{"id": "agarrado", "nombre": "Agarrado", "texto": "No se mueve de su casilla y queda desprevenido."}, {"id": "asustado", "nombre": "Asustado", "texto": "Resta su valor a todas sus pruebas y CD. Baja 1 al final de cada turno.", "niveles": 4}, {"id": "aturdido", "nombre": "Aturdido", "texto": "Pierde tantas acciones como su valor.", "niveles": 4}, {"id": "cegado", "nombre": "Cegado", "texto": "No ve: todo es terreno difícil y falla lo que dependa de la vista."}, {"id": "condenado", "nombre": "Condenado", "texto": "Muere antes: su límite de moribundo baja tanto como su valor.", "niveles": 3}, {"id": "confundido", "nombre": "Confundido", "texto": "Ataca a quien tenga cerca y no distingue amigos."}, {"id": "debilitado", "nombre": "Debilitado", "texto": "Resta su valor a pruebas y daño de Fuerza.", "niveles": 4}, {"id": "deslumbrado", "nombre": "Deslumbrado", "texto": "Lo que ve queda oculto para esa criatura."}, {"id": "desprevenido", "nombre": "Desprevenido", "texto": "CA −2."}, {"id": "drenado", "nombre": "Drenado", "texto": "Resta su valor a las pruebas de Constitución y pierde PG máximos.", "niveles": 4}, {"id": "enfermo", "nombre": "Enfermo", "texto": "Resta su valor a pruebas y CD. Puede gastar una acción para intentar quitárselo.", "niveles": 4}, {"id": "entorpecido", "nombre": "Entorpecido", "texto": "Resta su valor a pruebas y CD de Destreza, CA incluida.", "niveles": 4}, {"id": "fascinado", "nombre": "Fascinado", "texto": "−2 a Percepción y habilidades; solo atiende a lo que le fascina."}, {"id": "fatigado", "nombre": "Fatigado", "texto": "−1 a CA y salvaciones."}, {"id": "herido", "nombre": "Herido", "texto": "Si vuelve a caer, empieza más cerca de morir: suma este valor a moribundo.", "niveles": 3}, {"id": "huyendo", "nombre": "Huyendo", "texto": "Gasta sus acciones en alejarse."}, {"id": "inconsciente", "nombre": "Inconsciente", "texto": "No actúa. −4 a CA, Percepción y Reflejos."}, {"id": "inmovilizado", "nombre": "Inmovilizado", "texto": "No puede moverse."}, {"id": "lento", "nombre": "Lento", "texto": "Tiene tantas acciones menos como su valor.", "niveles": 3}, {"id": "moribundo", "nombre": "Moribundo", "texto": "Con 4 muere. Al empezar su turno tira para recuperarse contra CD 10 más este valor.", "niveles": 4}, {"id": "paralizado", "nombre": "Paralizado", "texto": "No actúa y queda desprevenido."}, {"id": "rapido", "nombre": "Rápido", "texto": "Tiene una acción más por turno."}, {"id": "sujeto", "nombre": "Sujeto", "texto": "Queda inmovilizado, desprevenido y casi no puede actuar."}, {"id": "torpe_de_mente", "nombre": "Torpe de mente", "texto": "Resta su valor a pruebas y CD de Inteligencia, Sabiduría y Carisma.", "niveles": 4}, {"id": "tumbado", "nombre": "Tumbado", "texto": "−2 a atacar y desprevenido. Levantarse cuesta una acción."}]},
  "referencia": [
    {"titulo": "Grados de éxito", "renglones": [{"nombre": "Éxito crítico", "texto": "Pasar la CD por 10 o más."}, {"nombre": "Éxito", "texto": "Igualar o pasar la CD."}, {"nombre": "Fallo", "texto": "Quedar debajo de la CD."}, {"nombre": "Fallo crítico", "texto": "Quedar 10 o más por debajo."}, {"nombre": "Dado en 20 o en 1", "texto": "Sube o baja un grado el resultado."}]},
    {"titulo": "CD según quién puede lograrlo", "renglones": [{"nombre": "Sin entrenar", "texto": "CD 10"}, {"nombre": "Entrenado", "texto": "CD 15"}, {"nombre": "Experto", "texto": "CD 20"}, {"nombre": "Maestro", "texto": "CD 30"}, {"nombre": "Legendario", "texto": "CD 40"}]},
    {"titulo": "CD por nivel", "renglones": [{"nombre": "Niveles 0 a 4", "texto": "0: 14, 1: 15, 2: 16, 3: 18, 4: 19"}, {"nombre": "Niveles 5 a 9", "texto": "5: 20, 6: 22, 7: 23, 8: 24, 9: 26"}, {"nombre": "Niveles 10 a 14", "texto": "10: 27, 11: 28, 12: 30, 13: 31, 14: 32"}, {"nombre": "Niveles 15 a 20", "texto": "15: 34, 16: 35, 17: 36, 18: 38, 19: 39, 20: 40"}]},
    {"titulo": "Ajustar una CD", "renglones": [{"nombre": "Facilísimo", "texto": "−10"}, {"nombre": "Muy fácil", "texto": "−5"}, {"nombre": "Fácil", "texto": "−2"}, {"nombre": "Difícil", "texto": "+2"}, {"nombre": "Muy difícil", "texto": "+5"}, {"nombre": "Dificilísimo", "texto": "+10"}]},
    {"titulo": "Ataques seguidos en un turno", "renglones": [{"nombre": "Segundo", "texto": "−5, o −4 con arma ágil."}, {"nombre": "Tercero y siguientes", "texto": "−10, o −8 con arma ágil."}]},
    {"titulo": "PX de un encuentro para 4 personajes", "renglones": [{"nombre": "Trivial", "texto": "40 o menos PX; por cada personaje de más o de menos, 10"}, {"nombre": "Bajo", "texto": "60 PX; por cada personaje de más o de menos, 20"}, {"nombre": "Moderado", "texto": "80 PX; por cada personaje de más o de menos, 20"}, {"nombre": "Severo", "texto": "120 PX; por cada personaje de más o de menos, 30"}, {"nombre": "Extremo", "texto": "160 PX; por cada personaje de más o de menos, 40"}]},
    {"titulo": "PX por criatura según su nivel contra el del grupo", "renglones": [{"nombre": "−4", "texto": "10 PX"}, {"nombre": "−3", "texto": "15 PX"}, {"nombre": "−2", "texto": "20 PX"}, {"nombre": "−1", "texto": "30 PX"}, {"nombre": "Igual", "texto": "40 PX"}, {"nombre": "+1", "texto": "60 PX"}, {"nombre": "+2", "texto": "80 PX"}, {"nombre": "+3", "texto": "120 PX"}, {"nombre": "+4", "texto": "160 PX"}]},
    {"titulo": "Moverse y cubrirse", "renglones": [{"nombre": "Terreno difícil", "texto": "Cada casilla cuesta 5 pies más."}, {"nombre": "Cobertura", "texto": "+2 a CA, Reflejos contra áreas y Sigilo; +4 si se toma cobertura."}, {"nombre": "Flanquear", "texto": "Con un aliado del lado contrario, el objetivo queda desprevenido."}]}
  ],
  "hoja_pj": [
    {"titulo": "Personaje", "campos": [{"id": "ascendencia", "tipo": "texto", "nombre": "Ascendencia"}, {"id": "herencia", "tipo": "texto", "nombre": "Herencia"}, {"id": "bagaje", "tipo": "texto", "nombre": "Bagaje"}, {"id": "clase_pf", "tipo": "texto", "nombre": "Clase"}, {"id": "dotes", "tipo": "texto_largo", "nombre": "Dotes"}, {"id": "conjuros_pf", "tipo": "texto_largo", "nombre": "Conjuros"}]}
  ]
}
"""
