# Idea: el emparejador

Propuesta del 25 de diciembre de 2026. **Ya está en el mod** (objeto `copper_linker`), programado con las tres propuestas de abajo. Se ha ido ajustando sobre la marcha, así que el código manda sobre este documento.

## El problema

Hoy cada cosa del mod se empareja de una manera distinta y es confuso:

| Qué se empareja | Cómo se hace hoy |
|---|---|
| Baliza de robot con su base | Con la **llave**: Mayús + clic derecho en la baliza y después en la base, en cualquier orden. O con la **baliza en la mano**: Mayús + clic derecho en la base y luego se coloca la baliza. |
| Cofre de la cosecha (cosechador) | Con la **llave**: Mayús + clic derecho en la baliza y luego en el cofre. |
| Cofre del abono (cosechador) | Con la **llave**: Mayús + clic derecho **en el robot** y luego en el cofre. Repetido sobre el robot, quita el cofre. |
| Brazo mecánico: origen y destino | Con la **llave**: Mayús + clic derecho en el brazo, luego en el origen y luego en el destino. O con **el brazo en la mano** antes de colocarlo: Mayús + clic derecho en el origen y en el destino. |
| Mando del regulador | Con **el mando en la mano**: Mayús + clic derecho en el regulador. |
| Hitos de la cantera | Clic derecho **con la mano** en uno de los hitos. |
| Entrada de eje de una cinta | Con la **llave**, agachado, en la cinta. |
| Puntas del codo, aguja de vía, giro del cruce de cintas | Con la **llave**, clic derecho. |
| Borrar lo marcado | Mayús + clic derecho **al aire** con la llave, el brazo o el mando. |

Hay tres herramientas distintas (la llave, el propio objeto y la mano), casi todo pide Mayús, el orden importa en unos casos y en otros no, y lo único que se ve es un texto que aparece un momento encima de la barra.

## La idea en una frase

Una herramienta nueva, el **emparejador**, una varita de cobre. Con un clic en cualquier bloque o robot que se pueda emparejar sale un **menú en forma de rueda** con sus opciones de emparejamiento. Eliges una y el emparejador te guía para elegir el otro extremo, todo muy visual: rayos de luz, contornos de colores y el cursor que cambia según lo que apuntas.

## El emparejador

- Una varita de cobre con un cristal en la punta que **se ilumina del color de lo que estás emparejando**.
- Receta propuesta: 1 placa de cobre, 1 palo, 1 cristal de amatista y 1 redstone.
- Se oxida como el resto del cobre. Oxidado sigue funcionando, solo cambia de aspecto.
- Es la **única forma de emparejar**. La llave se queda para ajustar, reparar y recoger: girar cintas, poner puntas a los codos, reparar robots y arrancar tuberías.

## Cómo se usa

1. **Coges el emparejador.** Todo lo que se puede emparejar a tu alrededor brilla con un **contorno suave**, y los emparejamientos que ya existen se ven como **rayos de luz** finos entre sus extremos.
2. **Clic derecho en un bloque o robot emparejable.** Sale la **rueda de opciones** alrededor del cursor, con un icono y un nombre por opción. Cada opción dice si ya está emparejada y con qué.
3. **Eliges una opción.** Desde la punta del emparejador sale un **rayo** hasta el bloque, que te sigue mientras buscas el otro extremo. Los bloques que sirven para esa opción brillan en **verde**, los que están fuera de alcance en **rojo**, y el alcance se ve como un borde en el suelo.
4. **Clic en el otro extremo.** Suena un clic metálico, salen chispas por el rayo y queda fijo un **rayo de color** entre los dos. Encima del bloque aparece un momento el icono de lo emparejado.
5. **Para cancelar**, clic derecho al aire o Escape.

No hace falta Mayús para nada y el orden siempre es el mismo: **primero lo que quieres configurar, después a qué lo emparejas**.

## Qué opciones salen en cada cosa

| Pulsas en | Opciones de la rueda |
|---|---|
| **Baliza de robot** | Base · Cofre de entrega (cosechador) · Cofre del abono (cosechador) · Zona de trabajo · Ver emparejamientos · Borrar |
| **Robot** | Las mismas que su baliza, para no tener que buscarla |
| **Estación de carga** | Añadir baliza · Ver sus balizas y su rango · Quitar una baliza |
| **Brazo mecánico** | Origen · Destino · Intercambiar origen y destino · Borrar |
| **Regulador** | Enlazar un mando · Desenlazar mandos |
| **Hito de la cantera** | Unir la zona · Ver la zona |
| **Cantera** | Cofre o cinta de salida · Zona |
| **Estación de tren** | Cofres de carga y descarga · Compresor para repostar |
| **Ascensor (motor)** | Ver pisos · Añadir botón de piso |
| **Cualquier bloque con emparejamientos** | Ver emparejamientos · Borrar todos |

Lo que no tiene sentido en ese momento sale en **gris** con el motivo, por ejemplo "Cofre del abono: falta la mejora de abono en la base".

Al pulsar un cofre, una cinta o una máquina, que solo son el otro extremo, la rueda dice **qué tiene emparejado**: por ejemplo "Este cofre recibe la cosecha de la baliza de la granja".

## Todo muy visual

- **Colores por tipo**, iguales en los rayos, los contornos, el cristal del emparejador y los iconos de la rueda:

| Color | Para qué |
|---|---|
| Azul | Robots y bases |
| Naranja | Brazos (con flecha del origen al destino) |
| Verde | Cofres de entrega, de abono y salidas |
| Morado | Mandos y reguladores |
| Amarillo | Zonas (cantera, zona de trabajo de los robots) |
| Blanco | Trenes y estaciones |

- **Rayos con dirección:** una partícula recorre el rayo en el sentido en que van las cosas, del origen al destino o de la baliza a su cofre.
- **Zonas en 3D:** las zonas se ven como una caja de líneas con el color de su tipo.
- **Cursor:** con el emparejador en la mano, el punto de mira cambia según lo que apuntas: un enchufe si se puede emparejar, una cruz si no y un candado si está fuera de alcance.
- **Errores visibles:** si algo está demasiado lejos, el rayo se pone rojo y parpadea en lugar de salir solo un texto.
- **Las gafas** siguen mostrando la información, y con el emparejador en la mano también dibujan los rayos.
- **Sonidos:** un zumbido suave al abrir la rueda, un clic al elegir y un chasquido eléctrico al emparejar.

## Reglas comunes para todo

- **Un único flujo**: clic en lo que se configura, opción de la rueda, clic en el otro extremo.
- **Alcances que se ven**: cada opción enseña su alcance (32 bloques de la baliza a la base, 3 del brazo, etc.).
- **Rehacer es fácil**: elegir otra vez una opción ya emparejada la sustituye, sin tener que borrarla antes.
- **Si un extremo desaparece**, por ejemplo porque se rompe un cofre, el rayo se pone gris y discontinuo, y la máquina lo avisa en las gafas.
- **En multijugador**, solo puede cambiar los emparejamientos quien puede romper ese bloque.

## Qué cambia en el mod

- Los emparejamientos de la llave, la baliza en la mano, el brazo en la mano y el mando pasan al emparejador.
- El mando del regulador sigue siendo un objeto para abrir el panel desde lejos, pero se enlaza con el emparejador.
- Los mundos que ya existen no pierden nada: los emparejamientos que ya están hechos siguen igual.

## Orden recomendado

1. El emparejador, la rueda y los rayos con robots, bases y cofres, que es lo más confuso hoy.
2. El brazo mecánico y el mando del regulador.
3. La cantera, las estaciones de tren y el ascensor.
4. Quitar las formas antiguas de emparejar.

## Decisiones tomadas

1. **La llave deja de emparejar del todo.** Solo hay una forma de emparejar: el emparejador.
2. **Rueda alrededor del cursor**, no un panel normal.
3. **Con el emparejador en la mano se ven todos los rayos de cerca**, en tenue, y el del bloque que apuntas, más fuerte.
