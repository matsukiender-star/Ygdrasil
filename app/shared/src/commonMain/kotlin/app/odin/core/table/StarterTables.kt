package app.odin.core.table

/** Tablas de arranque, escritas para Ygdrasil (CC-BY-4.0). Mismo formato que un paquete de la comunidad. */
internal const val STARTER_TABLES = """
[
  { "id": "ini-camino", "name": "Algo en el camino", "fuente": "Ygdrasil", "licencia": "CC-BY-4.0", "autor": "Ygdrasil", "rows": [
    { "text": "Nada fuera de lo común.", "weight": 4 },
    { "text": "Una carreta atascada. El dueño ofrece {2d6} monedas de plata por ayudarlo." },
    { "text": "Huellas frescas que cruzan el camino y se meten al monte." },
    { "text": "Un puente roto. Rodear cuesta {1d4} horas." },
    { "text": "Se cruzan con [Gente de paso]" },
    { "text": "Un altar chico con ofrendas de esta mañana." },
    { "text": "Humo a {1d4} kilómetros." },
    { "text": "Alguien los viene siguiendo desde hace rato." },
    { "text": "Una señal del camino apunta al lado equivocado." }
  ] },
  { "id": "ini-gente", "name": "Gente de paso", "fuente": "Ygdrasil", "licencia": "CC-BY-4.0", "autor": "Ygdrasil", "rows": [
    { "text": "una pareja que huye de sus familias." },
    { "text": "un soldado que ya no quiere volver a su puesto." },
    { "text": "{1d4+1} peregrinos que cantan desafinado." },
    { "text": "una vendedora de remedios que solo sirven a veces." },
    { "text": "un niño que dice estar perdido y conoce muy bien la zona." },
    { "text": "un cobrador de impuestos sin escolta." },
    { "text": "una cazadora que busca a su perro." },
    { "text": "un anciano que les pregunta qué año es." }
  ] },
  { "id": "ini-noche", "name": "Durante la guardia", "fuente": "Ygdrasil", "licencia": "CC-BY-4.0", "autor": "Ygdrasil", "rows": [
    { "text": "La noche pasa tranquila.", "weight": 5 },
    { "text": "El fuego se apaga de golpe, sin viento." },
    { "text": "Un animal roba algo de comida." },
    { "text": "Luces entre los árboles que se mueven cuando nadie las mira." },
    { "text": "Alguien del grupo habla dormido y dice un nombre." },
    { "text": "Una lluvia corta borra todas las huellas." },
    { "text": "Llega [Gente de paso] Pide compartir la fogata." }
  ] },
  { "id": "ini-bolsillo", "name": "En los bolsillos", "fuente": "Ygdrasil", "licencia": "CC-BY-4.0", "autor": "Ygdrasil", "rows": [
    { "text": "{3d6} monedas de cobre y una ficha de apuesta." },
    { "text": "Una llave sin marca." },
    { "text": "Una carta a medio escribir que pide perdón." },
    { "text": "Un mapa de una casa, con un cuarto tachado." },
    { "text": "Dados cargados." },
    { "text": "Un anillo con dos iniciales." },
    { "text": "Semillas envueltas en tela." },
    { "text": "El recibo de un préstamo por {2d6} monedas de oro." },
    { "text": "Un diente que no es humano." },
    { "text": "Pan duro y un cuchillo sin filo." }
  ] },
  { "id": "ini-complica", "name": "Se complica", "fuente": "Ygdrasil", "licencia": "CC-BY-4.0", "autor": "Ygdrasil", "rows": [
    { "text": "Llega alguien que no debía estar ahí." },
    { "text": "Algo que necesitan se rompe." },
    { "text": "El tiempo se acorta a la mitad." },
    { "text": "Un aliado quiere otra cosa." },
    { "text": "Alguien los reconoce." },
    { "text": "El lugar empieza a caerse, inundarse o arder." },
    { "text": "Lo que buscaban ya no está." },
    { "text": "Había otra persona con el mismo plan." }
  ] }
]
"""
