package app.odin.core.notebook

/** Textos de las plantillas incluidas. Propios; solo siguen la idea general de cada método de preparación. */
internal object TemplateTexts {
    val LAZY_DM = """
## 1. Repaso de los personajes
Anota qué quiere cada personaje jugador y qué quedó pendiente la sesión pasada.

- Lo que quedó sin resolver:
- Quién del grupo necesita un momento de protagonismo:

## 2. Inicio fuerte
Empieza en medio de la acción: algo que obligue a decidir en el primer minuto.

> [!leer] Escena de apertura
> Describe en pocas líneas lo que ven, oyen y huelen los personajes al empezar.

## 3. Escenas posibles
No las ordenes: tenlas a la mano y úsalas cuando el grupo llegue a ellas.

- Escena 1:
- Escena 2:
- Escena 3:

## 4. Secretos y pistas
Escribe cosas que el grupo puede descubrir, sin atarlas a un lugar ni a una persona fija.

> [!pregunta] ¿Qué secretos pueden descubrir hoy?
> Anota unos diez; si no salen todos, pasan a la siguiente sesión.

> [!cd 15 Percepción] Una pista escondida
> Qué encuentran quienes logren la tirada.

## 5. Lugares, personas y amenazas
- Lugar importante: {lugar}
- Personaje que aparece: {npc}
- Facción en movimiento: {faccion}

> [!encuentro] Encuentro posible
> 2 × criaturas del bestiario (escribe @ para elegirlas)

## 6. Botín
Un objeto útil, algo curioso y algo de dinero. Fecha de la sesión: {fecha}

> [!pregunta] ¿Qué quiere el villano y qué hace si los jugadores no lo detienen?

> [!pregunta] ¿Qué pasa si los jugadores no hacen nada?

> [!pregunta] ¿Qué escena haría que esta sesión se recuerde?
""".trimStart()

    val TRES_ACTOS = """
## Idea de la sesión
Una frase: quién quiere qué y qué se lo impide. Fecha: {fecha}

> [!pregunta] ¿Qué quiere el villano y qué hace si los jugadores no lo detienen?

## Acto 1: planteamiento
Presenta el problema y a quien lo trae.

> [!leer] Apertura
> Lo que ven los personajes cuando todo empieza.

- Personaje que pide ayuda: {npc}
- Lugar donde empieza: {lugar}

> [!cd 12 Investigación] Primera pista
> Qué descubren si revisan con cuidado.

## Acto 2: complicaciones
Cada intento del grupo debería traer un obstáculo nuevo o un costo.

> [!encuentro] Obstáculo en el camino
> 3 × criaturas del bestiario (escribe @ para elegirlas)

> [!pregunta] ¿Qué se complica justo cuando parecía que iba bien?

- Facción que se interpone: {faccion}

## Acto 3: desenlace
El momento de decidir y pagar por lo que hicieron.

> [!leer] Confrontación final
> Escenario, quién está ahí y qué está en juego.

> [!cd 15 Persuasión] Una salida sin pelear
> Qué pasa si lo logran.

> [!pregunta] ¿Qué cambia en el mundo según lo que decidan?

## Después
Notas para la siguiente sesión: qué quedó abierto y a quién le importa.
""".trimStart()

    val CINCO_SALAS = """
## Premisa
Dónde están, por qué entraron y qué esperan encontrar. Fecha: {fecha}

- Lugar: {lugar}
- Quién los mandó: {npc}

## Sala 1: la entrada
Un reto que pone a prueba la decisión de entrar, algo que se pueda superar de más de una forma.

> [!leer] Entrada
> Lo primero que ven, y qué les dice del lugar.

> [!cd 12 Atletismo] Cruzar el obstáculo
> Qué pasa si fallan.

## Sala 2: un puzle o un trato
Algo que se resuelve pensando, hablando o ingeniándoselas, no peleando.

> [!pregunta] ¿Qué pista deja esta sala sobre lo que sigue?

## Sala 3: el giro
Una sorpresa que cambia lo que el grupo creía.

> [!secreto] Lo que nadie esperaba
> La verdad detrás de este lugar.

- Facción relacionada: {faccion}

## Sala 4: el combate difícil
El enfrentamiento donde gastan recursos.

> [!encuentro] Guardianes
> 4 × criaturas del bestiario (escribe @ para elegirlas)

> [!pregunta] ¿Qué pasa si los jugadores huyen o piden rendirse?

## Sala 5: el final
Resolver el conflicto y repartir el premio, con una decisión importante.

> [!leer] La sala del fondo
> Lo que encuentran y a quién.

> [!cd 15 Percepción] Lo que casi se les pasa
> Un detalle que abre la próxima aventura.

> [!pregunta] ¿Qué pasa si los jugadores no hacen nada?
""".trimStart()

    val LUGAR = """
## Resumen
Una o dos frases: qué es este lugar y por qué importa. Región cercana: {lugar}

> [!pregunta] ¿Qué se siente al llegar: qué se ve, se oye y se huele?

## Quién vive o manda aquí
- Persona importante: {npc}
- Grupo con influencia: {faccion}

> [!pregunta] ¿Qué conflicto o rumor corre entre su gente?

## Lugares dentro
Calles, salas o rincones que valga la pena detallar.

## Secretos
> [!pregunta] ¿Qué esconde este lugar que ni sus habitantes saben?

> [!pregunta] ¿Cómo cambiaría si el grupo no volviera nunca?

## Historia
Qué pasó aquí antes y qué huellas quedan.
""".trimStart()

    val FACCION = """
## Resumen
Quiénes son, en una frase. Creada el {fecha}

> [!pregunta] ¿Qué quieren y qué están dispuestos a sacrificar?

## Cómo se organizan
- Quién manda: {npc}
- Dónde se reúnen: {lugar}

## Aliados y enemigos
- Rival principal: {faccion}

> [!pregunta] ¿Quién los ayuda por conveniencia y quién los odia de verdad?

## Recursos y límites
Qué tienen de sobra y qué les falta.

## Planes en marcha
> [!pregunta] ¿Qué hacen ahora mismo y qué pasa si nadie los detiene?

## Secretos
Algo que sus propios miembros ignoran.
""".trimStart()

    val CAPITULO = """
## Escena
Dónde y cuándo ocurre. Un dato que haga sentir el lugar.

> [!pregunta] ¿Desde los ojos de quién se cuenta y qué sabe, qué cree y qué le oculta al lector?

## Quién está
Quién entra, quién sale y qué quiere cada uno al empezar.

> [!pregunta] ¿Cuál es el conflicto de la escena: qué quiere el personaje y qué se lo impide?

## Desarrollo
Escribe a rienda suelta. Si te atoras, cambia lo que pasa y no la forma de contarlo.

## Cierre
> [!pregunta] ¿Qué cambia entre el principio y el final de la escena?

> [!pregunta] ¿Qué pregunta queda abierta para que el lector quiera seguir?
""".trimStart()
}
