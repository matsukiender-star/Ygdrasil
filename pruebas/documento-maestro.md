# Crónica de la Torre del Alba

Este es un párrafo largo de prueba para el editor nativo de Ygdrasil. Contiene acentos como á, é, í, ó, ú, ñ y ü, además de formato **en negrita**, *en cursiva*, ~~texto tachado~~ y `código en línea`. También incluye formato anidado como **negrita con *cursiva* y ~~tachado~~ adentro** y una mención directa a @[Lord Varn](e_1) junto al portón norte.

## Lista de preparativos

- Revisar el mapa de la fortaleza
  - Contar los guardias de la torre este
  - Anotar el turno de medianoche
- Hablar con @[Lord Varn](e_1) antes del anochecer

1. Entrar por la galería inundada
2. Desactivar el sello rúnico
   1. Usar la llave de bronce
   2. Girar tres veces a la izquierda

- [x] Conseguir el salvoconducto del consejo
- [ ] Descifrar la carta sellada
  - [ ] Comparar la tinta con el diario del abad

> La lluvia golpea los vitrales de la capilla. Nadie recuerda cuándo se apagó la última vela.

> [!leer] La entrada al salón
> El aire huele a ceniza húmeda y cera vieja. Al fondo, un estandarte roto se mece sin viento. ^b-leer01

> [!cd] 15 Percepción
> Si superan la prueba, notan una ranura detrás del escudo de piedra y escuchan pasos en el piso superior. ^b-cd01

> [!secreto] La traición del canciller
> @[Lord Varn](e_1) ordenó sellar el pozo hace tres lunas. ^b-sec01

## Inventario de la sala

| Objeto | Cantidad | Notas |
| --- | :---: | ---: |
| Antorchas | 4 | Secas y listas |
| Llave de cobre | 1 | Abre el sótano |
| Pergamino | 2 | Escrito con tinta pálida |

## Contactos en la ciudad

| Personaje | Lugar | Estado |
| --- | --- | --- |
| @[Lord Varn](e_1) | Torre del Alba | Desconfiado |
| Doña Inés | Posada del Río | Sabe del túnel y habla con acentos: café, pingüino, ñandú |

![Mapa de la torre](imagenes/torre-alba.png)

```kotlin
fun tirada(mod: Int): Int = (1..20).random() + mod
```

Párrafo final después del bloque de código para comprobar la navegación y la selección entre todas las piezas.
