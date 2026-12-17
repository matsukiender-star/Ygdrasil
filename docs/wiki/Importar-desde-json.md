# Importar desde .json

[Inicio](Home.md)

Ygdrasil llena la hoja de un personaje desde un archivo `.json` de D&D 5e que **tú guardas a mano**. La app no entra a ninguna página por su cuenta: solo lee el archivo que le das.

## Sacar el `.json`

1. Abre la ficha del personaje en la página donde la tengas, con tu sesión.
2. Si esa página deja ver o descargar la ficha como `.json`, guárdala con **Ctrl+S** (o con su botón de descarga).
3. Si el jugador es otra persona, que haga estos pasos y te mande el archivo.

## Importarlo

1. En **Personajes**, crea un PJ (o abre uno) y abre su hoja completa.
2. **Importar desde .json** → elige el archivo.
3. Un aviso dice qué se importó y qué no encontró.

## Qué se importa

| Del `.json` | A Ygdrasil |
| --- | --- |
| Nombre, raza, jugador | Encabezado de la hoja |
| Clases, nivel y subclase | Clases ("Explorador 2 / Druida 5") |
| Atributos, PG, CA, velocidad | Combate |
| Salvaciones y habilidades (con su total y competencia) | Combate |
| Competencias de armas, armaduras y objetos | Otras competencias |
| Trasfondo, alineamiento, XP, edad, idiomas, apariencia, historia | Encabezado e Historia |
| Rasgos de raza, de clase y dotes | Rasgos |
| Conjuros (escuela, tiempo, alcance, duración, componentes, ritual, preparado), CD, ataque y espacios | Conjuros |
| Objetos (con detalle y si van equipados), oro y "Otras posesiones" | Inventario y monedas |

## Volver a importar

Sirve para actualizar un PJ que subió de nivel:

- Se reemplazan clases, habilidades, rasgos y conjuros.
- Se **conservan** los espacios de conjuro gastados.
- El inventario y el dinero **no se tocan** si ya tenían algo. El aviso lo dice.

## Notas

- Las criaturas se agregan en el bestiario con **Pegar bloque** (copiando su texto).
- Un druida o un clérigo trae su lista entera de conjuros. La hoja enseña de entrada solo los preparados y los trucos.
- Puedes guardar el enlace a la ficha original en **Enlace a la ficha externa** para abrirla desde la app.
