# Idea: el libro guía propio (idea 10)

Propuesta del 26 de diciembre de 2026. **Ya está en el mod** (versión 1.0.0) como *Manual del ingeniero de cobre*: libro en 3D con apertura animada en las manos, categorías, recetas, construcciones con holograma, buscador, marcadores, notas, chincheta y atril. Se abre con la tecla M. Antes la idea 10 era "wiki en libro con Patchouli". Miguel la ha cambiado: **el libro lo hacemos nosotros**, con todo lo que tiene Patchouli pero con la estética de Copperwright, muy visual, **en 3D** y con **animación de apertura**.

## Por qué propio y no Patchouli

- **Estética propia.** Patchouli dibuja todos los libros con la misma plantilla plana. El nuestro es un libro de cobre en 3D, con engranajes y remaches, que se abre delante de ti.
- **Sin dependencias.** No hace falta que Patchouli (o Vellumli) tenga versión de Fabric para 26.1.2. El mod funciona solo.
- **Puede mostrar las máquinas.** Patchouli no sabe enseñar las recetas del triturador ni de la prensa, porque están en el código. Nuestro libro lee las recetas del propio mod (triturador, prensa, ensambladora, compresor, estación de armadura, coste de los robots) y las dibuja con la máquina animada.
- **A cambio**, hay que programar el visor del libro. Por eso es más trabajo que la idea anterior.

## El objeto

- **Manual del ingeniero de cobre.** Un libro grueso con tapas de cobre, cantoneras y un engranaje en la portada. Los engranajes se modelan **en 3D**, con dientes de verdad, nunca como un plano.
- **En la mano** se ve el libro en 3D, cerrado. Con clic derecho se abre.
- **Receta propuesta:** un libro y un lingote de cobre. Se puede dar al entrar por primera vez al mundo (con una regla del juego para quitarlo).
- **Se oxida** como el resto del mod si se deja en un atril o en un marco: la portada pasa por las 4 fases. Se puede encerar. Es solo estético; el contenido no cambia.

## La apertura (lo más visual)

Al hacer clic derecho, la pantalla se oscurece un poco y el libro aparece **en 3D** en el centro:

1. **Llega** desde abajo, cerrado, girando un poco hasta quedarse de frente (0,3 s).
2. **Se abren los cierres**: dos broches de cobre saltan con un "clic" y un poco de vapor.
3. **Se abre la tapa**: gira sobre el lomo como un libro de verdad, mientras el engranaje de la portada da media vuelta (0,5 s).
4. **Pasan unas hojas** solas hasta la primera página y el libro se asienta abierto. A partir de ahí se lee.

Todo dura menos de un segundo y medio. **Con cualquier clic o tecla se salta** la animación. En las opciones del libro se puede quitar para siempre.

**Al cerrar** se hace al revés, más rápido: la tapa se cierra con un golpe sordo y el libro baja.

**Al pasar de página** la hoja se curva y gira en 3D (0,25 s), con el sonido de una página. Si pasas varias seguidas, se ven pasar varias hojas.

Mientras se lee, el libro está abierto **casi de frente**, con una ligera inclinación, para que el texto se lea bien. Moviendo el ratón hacia los bordes el libro se inclina un poco, como si lo tuvieras en las manos.

## Lo mismo que Patchouli, con nuestro estilo

### Cómo se organiza

- **Portada:** el nombre del mod, la versión y un índice de categorías con iconos.
- **Categorías:** Primeros pasos, Energía (fuentes, ejes, RPM y estrés), Máquinas, Logística (cintas, brazos, trenes), Agua y aire, Oxidación, Robots, Herramientas, Armadura y Jefes.
- **Entradas:** cada cosa tiene la suya, con su icono. Una entrada puede tener varias páginas.
- **Entradas bloqueadas:** algunas aparecen solo cuando cumples algo, con los **logros** de la idea 9 (al hacer tu primera rueda aparece la entrada de la rueda). Mientras, salen como un candado de cobre con una pista.
- **Lo nuevo brilla:** las entradas que no has leído tienen un punto de luz que se apaga al abrirlas.
- **Marcapáginas:** hasta 6 cintas de colores que sobresalen del libro, para volver a una entrada con un clic.
- **Buscador:** una lupa en el índice. Busca por nombre y por el texto de las entradas.
- **Historial:** botón de volver atrás, y el libro se abre por la última página que leíste.
- **Enlaces:** las palabras en otro color llevan a otra entrada. Al final de cada entrada, "Ver también".
- **Desde JEI o el inventario:** con una tecla sobre un objeto se abre el libro en su entrada.

### Tipos de página

| Página | Qué muestra |
|---|---|
| **Texto** | Explicaciones con negrita, colores, listas y enlaces. |
| **Receta de mesa y de horno** | La receta sacada del juego, con las casillas de cobre. Si hay varias, van cambiando cada pocos segundos. |
| **Receta de máquina** | Lo nuevo frente a Patchouli: la máquina en 3D girando despacio, lo que entra y lo que sale, el tiempo y los RPM. Sirve para el triturador, la prensa, la ensambladora (con su plano), el compresor, la estación de armadura y el coste de los robots. |
| **Objeto destacado** | Un objeto grande, girando, con su descripción. |
| **Criatura** | Un robot, un tren o un jefe en 3D, que se puede girar con el ratón. Los robots se animan. |
| **Montaje** | Una construcción de ejemplo en 3D (rueda → eje → triturador) que se puede girar, ver capa a capa y con un botón **"Ver en el mundo"** que dibuja el fantasma en el suelo para copiarlo, como Patchouli. Avisa de qué bloque falta o está mal. |
| **Imagen** | Capturas de líneas completas, con un marco de cobre. |
| **Misión** | Un objetivo ("Haz tu primera placa de cobre") que se marca con un tick al cumplirlo. |
| **Datos** | Una tabla con los números de cada cosa: RPM, SU, lo que gasta, lo que tarda. Se saca del código, así que **nunca se queda desfasada**. |
| **Relaciones** | Enlaces a entradas parecidas. |

### El Caballero de Cobre en el libro

Las ruinas del Caballero **no se construyen: se encuentran** en el mundo. Por eso no llevan una página de montaje con "Ver en el mundo". En su lugar, la categoría **Jefes** explica todo lo del Caballero dentro del libro (pedido por Miguel el 26 de diciembre de 2026):

- **Dónde se encuentra:** cómo son las ruinas con su pedestal, con imágenes, y pistas para dar con ellas.
- **El ritual:** que se activa con una **espada rota de cobre** en el pedestal, dónde se encuentra la espada y qué pasa después (la espada flota, caen rayos y se abre el reto). La espada **no se fabrica**: es botín raro. Sale sobre todo en el cofre de las ruinas (1 de cada 3) y, mucho más rara (8 %), en cofres de mazmorras, minas abandonadas, fortalezas, ciudades antiguas, templos y barcos hundidos.
- **El combate:** la sala, sus 3 fases y qué pasa si pierdes (tus cosas se quedan junto al portal de las ruinas).
- **Lo que deja:** la espada rota que pusiste en el pedestal (se recupera al ganar; si no cabe, espera junto al pedestal), su espada, sus esencias y la **armadura del Caballero**, con sus recetas y sus poderes.
- El Caballero aparece en una página de **criatura** en 3D que se puede girar.

Los jefes nuevos, el Arquero (idea 22) y el Minero de Cobre (idea 27), seguirán el mismo esquema cuando se hagan.

### Estética

- Páginas de **papel envejecido** con un marco de cobre grabado, remaches en las esquinas y engranajes pequeños en los márgenes.
- Títulos en color cobre. Cada categoría tiene un color de cinta.
- Los iconos del índice son los objetos del mod en 3D, girando un poco al pasar el ratón.
- En las páginas de energía, un engranaje dibujado en el margen gira mientras lees.
- Sonidos de cobre: broches, páginas, un "tic" al pasar el ratón por un enlace.

### Idiomas

- En **español e inglés**, con los mismos archivos de idioma que el resto del mod.

## Cómo se escribe el contenido

El contenido del libro va en **archivos JSON** dentro del mod, parecidos a los de Patchouli: uno por categoría y uno por entrada, con la lista de páginas. Así, añadir o cambiar una entrada no necesita programar, y se puede ir escribiendo a la vez que se hacen las máquinas.

Las páginas de **receta de máquina** y de **datos** solo dicen de qué máquina u objeto se trata: los números y las recetas los saca el libro del código.

## Orden recomendado

1. **El visor:** el objeto, el libro 3D, la apertura, pasar página, el índice y las páginas de texto, receta e imagen.
2. **Las páginas en 3D:** objeto destacado, criatura y receta de máquina.
3. **Los montajes** con "Ver en el mundo".
4. **Desbloqueo con logros**, marcapáginas, buscador y "lo nuevo brilla". Va junto con la idea 9 (logros).
5. **Escribir el contenido** de todas las categorías.

## Decisiones tomadas

Miguel aceptó las tres propuestas (26 de diciembre de 2026):

1. **El libro se da la primera vez que entras al mundo**, y también se puede fabricar. Una regla del juego permite quitar el regalo.
2. **Solo se bloquean las entradas de las máquinas avanzadas y los jefes** hasta cumplir su logro. Lo básico se ve desde el principio.
3. **El libro se puede poner en un atril** para leerlo entre varios, con el libro 3D abierto encima.
