package app.odin.core.system

/**
 * Lo que cambia en D&D 5e (2024) respecto a [DND5E_2014_JSON]. Reglas del SRD 5.2.1 (Wizards of the Coast, CC-BY-4.0; ver
 * THIRD_PARTY.md), resumidas con textos nuestros.
 */
internal const val DND5E_2024_JSON = """
{
  "id": "dnd5e-2024",
  "nombre": "D&D 5e (2024)",
  "version": "1",
  "fuente": "SRD 5.2.1",
  "licencia": "CC-BY-4.0",
  "autor": "Wizards of the Coast (reglas); Ygdrasil (traducción y plantilla)",
  "descansos": [
    { "id": "corto", "nombre": "Descanso corto", "devuelve": [
      { "que": "clase_barbaro_furias", "cuanto": "1" }, { "que": "clase_clerigo_canalizar", "cuanto": "1" }, { "que": "clase_paladin_canalizar", "cuanto": "1" },
      { "que": "clase_druida_forma_salvaje", "cuanto": "1" }, { "que": "clase_guerrero_segundo_aliento", "cuanto": "1" }
    ] },
    { "id": "largo", "nombre": "Descanso largo", "devuelve": [
      { "que": "hp", "cuanto": "todo" }, { "que": "dados_golpe", "cuanto": "todo" },
      { "que": "ranura_1" }, { "que": "ranura_2" }, { "que": "ranura_3" }, { "que": "ranura_4" }, { "que": "ranura_5" },
      { "que": "ranura_6" }, { "que": "ranura_7" }, { "que": "ranura_8" }, { "que": "ranura_9" }
    ] }
  ],
  "combate": { "estados": [
    { "id": "agarrado", "nombre": "Agarrado", "texto": "Su velocidad es 0 y nada se la aumenta. Ataca con desventaja a quien no sea el que lo agarra. Quien lo agarra puede llevárselo, pero cada pie le cuesta uno más si no es mucho más chico." },
    { "id": "asustado", "nombre": "Asustado", "texto": "Desventaja en pruebas de característica y ataques mientras vea lo que lo asusta. No puede acercarse a eso por voluntad propia." },
    { "id": "aturdido", "nombre": "Aturdido", "texto": "Está incapacitado. Falla las salvaciones de Fuerza y Destreza. Los ataques contra él tienen ventaja." },
    { "id": "cegado", "nombre": "Cegado", "texto": "No ve y falla toda prueba que dependa de la vista. Sus ataques tienen desventaja y los que van contra él, ventaja." },
    { "id": "derribado", "nombre": "Derribado", "texto": "Solo puede arrastrarse, o gastar la mitad de su velocidad en levantarse (no puede si es 0). Ataca con desventaja. Los ataques contra él tienen ventaja a 5 pies o menos, y desventaja desde más lejos." },
    { "id": "envenenado", "nombre": "Envenenado", "texto": "Desventaja en ataques y pruebas de característica." },
    { "id": "hechizado", "nombre": "Hechizado", "texto": "No puede atacar ni dañar a quien lo hechizó, y este tiene ventaja en las pruebas sociales con él." },
    { "id": "incapacitado", "nombre": "Incapacitado", "texto": "No puede usar acciones, acciones adicionales ni reacciones. Pierde la concentración y no puede hablar. Si empieza así la pelea, tira iniciativa con desventaja." },
    { "id": "inconsciente", "nombre": "Inconsciente", "texto": "Está incapacitado y derribado, con velocidad 0, y suelta lo que trae. No se entera de nada. Falla las salvaciones de Fuerza y Destreza. Los ataques contra él tienen ventaja, y si le dan a 5 pies o menos es crítico." },
    { "id": "invisible", "nombre": "Invisible", "texto": "Tira iniciativa con ventaja. No le afecta lo que necesite verlo. Sus ataques tienen ventaja y los que van contra él, desventaja, salvo contra quien sí pueda verlo." },
    { "id": "paralizado", "nombre": "Paralizado", "texto": "Está incapacitado y su velocidad es 0. Falla las salvaciones de Fuerza y Destreza. Los ataques contra él tienen ventaja, y si le dan a 5 pies o menos es crítico." },
    { "id": "petrificado", "nombre": "Petrificado", "texto": "Es de piedra u otra materia: pesa diez veces más y no envejece. Está incapacitado con velocidad 0. Falla las salvaciones de Fuerza y Destreza, y los ataques contra él tienen ventaja. Resiste todo el daño y no se puede envenenar." },
    { "id": "restringido", "nombre": "Restringido", "texto": "Su velocidad es 0. Sus ataques tienen desventaja y los que van contra él, ventaja. Desventaja en salvaciones de Destreza." },
    { "id": "sordo", "nombre": "Sordo", "texto": "No oye y falla toda prueba que dependa del oído." },
    { "id": "agotamiento", "nombre": "Agotamiento", "niveles": 6, "texto": "Se acumula por niveles. Por cada nivel resta 2 a toda prueba con d20 y 5 pies a la velocidad. Con 6, muere. Un descanso largo quita un nivel." }
  ] },
  "referencia": [
    { "titulo": "Acciones en combate", "renglones": [
      { "nombre": "Atacar", "texto": "Un ataque con arma o sin ella, o más si un rasgo lo permite. Con cada ataque se puede sacar o guardar un arma." },
      { "nombre": "Magia", "texto": "Lanzar un conjuro, usar un objeto mágico o un rasgo mágico que pida acción. Solo se gasta un espacio de conjuro por turno." },
      { "nombre": "Correr", "texto": "Suma otra vez su velocidad al movimiento de este turno." },
      { "nombre": "Desengancharse", "texto": "Su movimiento no provoca ataques de oportunidad este turno." },
      { "nombre": "Esquivar", "texto": "Hasta su siguiente turno, los ataques de quien vea tienen desventaja y sus salvaciones de Destreza, ventaja. Se pierde si queda incapacitado o con velocidad 0." },
      { "nombre": "Ayudar", "texto": "Da ventaja a un aliado en una prueba en la que sea competente, o en su siguiente ataque contra alguien a 5 pies de quien ayuda." },
      { "nombre": "Esconderse", "texto": "Destreza (Sigilo) con CD 15, muy oscurecido o con buena cobertura y sin que lo vean. Si pasa, queda invisible hasta que lo encuentren, ataque o haga ruido." },
      { "nombre": "Preparar", "texto": "Elige un detonante y qué hará. Cuando pase, lo hace con su reacción." },
      { "nombre": "Buscar", "texto": "Prueba de Sabiduría: Percepción, Perspicacia, Medicina o Supervivencia." },
      { "nombre": "Estudiar", "texto": "Prueba de Inteligencia: Arcanos, Historia, Investigación, Naturaleza o Religión." },
      { "nombre": "Influir", "texto": "Prueba de Carisma, o de Sabiduría (Trato con animales), para que alguien haga algo. Si no le convence ni le repugna, CD 15 o su Inteligencia, lo que sea mayor." },
      { "nombre": "Utilizar", "texto": "Usar un objeto que pida acción. Tomarse o dar una poción es acción adicional." }
    ] },
    { "titulo": "Concentración y muerte", "renglones": [
      { "nombre": "Mantener la concentración", "texto": "Al recibir daño, salvación de Constitución con CD 10 o la mitad del daño, lo que sea mayor, hasta 30." },
      { "nombre": "Salvación de muerte", "texto": "A 0 PG, al empezar su turno tira 1d20: con 10 o más es éxito. Tres éxitos lo estabilizan y tres fallos lo matan. Un 1 cuenta como dos fallos y un 20 lo levanta con 1 PG." },
      { "nombre": "Daño a 0 PG", "texto": "Cuenta como un fallo; si fue crítico, como dos." },
      { "nombre": "Daño masivo", "texto": "Si lo que sobra al llegar a 0 PG iguala o pasa sus PG máximos, muere." },
      { "nombre": "Estabilizar a alguien", "texto": "Acción de Ayudar y prueba de Sabiduría (Medicina) con CD 10." }
    ] },
    { "titulo": "Iniciativa y golpes", "renglones": [
      { "nombre": "Sorpresa", "texto": "Quien no se la esperaba tira iniciativa con desventaja." },
      { "nombre": "Agarrar o empujar", "texto": "Parte de un ataque sin armas: el otro salva con Fuerza o Destreza contra 8 + Fuerza + competencia de quien ataca." },
      { "nombre": "Inspiración heroica", "texto": "Se gasta para repetir un dado recién tirado. Solo se tiene una." }
    ] },
    { "titulo": "Entorno", "renglones": [
      { "nombre": "Caída", "texto": "1d6 contundente por cada 10 pies, hasta 20d6. Cae derribado si recibe daño." },
      { "nombre": "Aguantar la respiración", "texto": "1 + su modificador de Constitución en minutos (mínimo 30 segundos). Después gana un nivel de agotamiento al final de cada turno." },
      { "nombre": "Terreno difícil", "texto": "Cada pie cuesta un pie más." },
      { "nombre": "Salto largo", "texto": "Con carrera de 10 pies, tantos pies como su Fuerza; sin carrera, la mitad." },
      { "nombre": "Salto de altura", "texto": "Con carrera de 10 pies, 3 pies más su modificador de Fuerza; sin carrera, la mitad." }
    ] },
    { "titulo": "Viaje", "renglones": [
      { "nombre": "Ritmo rápido", "texto": "30 millas al día. Desventaja en Percepción, Supervivencia y Sigilo." },
      { "nombre": "Ritmo normal", "texto": "24 millas al día. Desventaja en Sigilo." },
      { "nombre": "Ritmo lento", "texto": "18 millas al día. Ventaja en Percepción y Supervivencia." }
    ] },
    { "titulo": "Descansos", "renglones": [
      { "nombre": "Corto", "texto": "Al menos 1 hora. Pueden gastar dados de golpe para curarse." },
      { "nombre": "Largo", "texto": "Al menos 8 horas, y 16 antes de empezar otro. Recupera todos los PG, todos los dados de golpe y quita un nivel de agotamiento. Hay que empezarlo con 1 PG o más." }
    ] }
  ]
}
"""
