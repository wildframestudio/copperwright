# Ideas: cantera de cobre y trenes de cobre

Propuesta del 23 de diciembre de 2026. Son dos ideas de Miguel desarrolladas para que encajen con lo que ya tiene Copperwright: la red de giro, el taladro, la llave inglesa, las gafas, las cintas, el brazo mecánico, el aire comprimido y la oxidación. La cantera todavía no está programada. Los trenes ya tienen su primera fase en el mod, aunque se ha ido cambiando sobre la marcha (por ejemplo, la vía es ahora de 3 de ancho), así que el código manda sobre este documento. Las decisiones que tiene que tomar Miguel están al final de cada idea.

---

## 1. Cantera de cobre (idea 15)

Revisada el 24 de diciembre de 2026. Miguel ha cambiado el robot minero por una **cantera**, una máquina que excava sola una zona entera. Se inspira en la Quarry del mod BuildCraft: unos hitos marcan la zona, la máquina monta un marco alrededor y un cabezal con broca va vaciando la zona capa a capa. Copperwright la hace a su manera, con modelos propios de cobre, giro en lugar de energía eléctrica, oxidación y las piezas que ya tiene el mod.

### La idea en una frase

Marcas una zona con hitos, pones la cantera al lado y le das giro. La cantera levanta un marco de vigas de cobre alrededor y su cabezal baja la broca y vacía la zona capa a capa hasta la profundidad que elijas. Todo lo que saca lo deja en un cofre, en una cinta o en una estación de tren.

### Las piezas

| Pieza | Qué es |
|---|---|
| **Cantera de cobre** | La máquina principal, un bloque con carcasa de cobre, engranajes a la vista y un manómetro. Recibe el giro por su entrada de eje, guarda las vigas y tiene el panel. Se coloca **fuera** de la zona, pegada a uno de sus lados. |
| **Hito de cobre** | Un poste pequeño con una luz en la punta. Pones 3 en tres esquinas de la zona y, al darle clic derecho a uno, salen unos rayos de luz naranja entre ellos que marcan el rectángulo. |
| **Viga de cobre** | El material del marco. Se fabrica aparte y se mete en la cantera. Hace falta una viga por cada bloque de marco. |

### Cómo se monta

1. **Marca la zona.** Pon 3 hitos en tres esquinas y dale clic derecho a uno. La zona puede medir **de 3×3 hasta 32×32**. Sin hitos, la cantera excava por defecto una zona de **9×9** delante de ella.
2. **Coloca la cantera** pegada al borde de la zona, por fuera. Los hitos desaparecen dentro de ella y la zona se ve con un contorno.
3. **Llénala de vigas.** El panel dice cuántas hacen falta. Por ejemplo, una zona de 9×9 necesita unas 60.
4. **Dale giro** por su entrada de eje, con una rueda hidráulica, la manivela o cualquier fuente de la red.
5. **El marco se levanta solo.** Viga a viga, con chispas y vapor, se monta un marco de 3 bloques de alto alrededor de la zona y un puente que la cruza. En el puente va el **cabezal**.
6. **Empieza a excavar.** El cabezal corre por el puente, el puente corre por el marco y la broca baja con un **tubo telescópico** de secciones de cobre que se alarga a medida que la cantera baja.

### Cómo excava

- Vacía la zona **capa a capa, de arriba abajo**, recorriendo cada capa en zigzag.
- La **profundidad** se elige en el panel, **de 8 en 8 bloques**, desde 8 hasta la roca madre.
- Tiene dos **modos**, que se eligen en el panel:

| Modo | Qué hace |
|---|---|
| **Cantera** | Saca todos los bloques de la zona. Es lo normal. |
| **Vetas** | Solo saca los minerales y deja la piedra de alrededor. Es más lento porque tiene que buscarlos, pero deja el terreno casi intacto. |

- El modo túnel del robot minero desaparece, porque una cantera trabaja dentro de un marco cerrado.
- **Velocidad:** a más potencia, más rápido. A potencia baja tarda unos 2 s por bloque, a media 1 s y a alta 0,5 s. Con el sistema de velocidad y estrés (idea 13, ya hecho), la cantera es una de las máquinas que más estrés consume.
- **No pone antorchas.**

### Reglas para que no rompa nada

- Solo excava **dentro de la zona**.
- Nunca rompe la roca madre ni bloques con contenido: cofres, máquinas, hornos o generadores de monstruos. Los rodea y sigue.
- Si encuentra **lava o agua**, la tapa con roca de la que acaba de sacar y continúa. A diferencia de BuildCraft, la lava no la detiene.
- Con la broca normal pica lo mismo que un pico de hierro. La obsidiana y lo que necesite diamante lo salta, salvo con la mejora de broca de diamante.
- Si un jugador o un robot se pone debajo de la broca, el cabezal espera a que se aparte.

### Adónde va lo que saca

- A un **cofre o una tolva** pegados a la cantera.
- A una **cinta transportadora** que salga de ella, por ejemplo hasta el triturador.
- Al cofre de una **estación de tren** pegada a la cantera, para que un tren lo lleve a la base (ver la idea 16).
- Si no hay sitio, la cantera se para y el manómetro se pone en rojo hasta que haya hueco.
- Opción **"Tirar escombros"** en el panel: si está activada, la roca, la tierra, la grava y la pizarra profunda no se guardan. Así no se llenan los cofres de piedra.

### Mejoras

La cantera tiene 3 huecos de mejora en su panel:

| Mejora | Efecto |
|---|---|
| **Broca de diamante** | Pica como un pico de diamante (incluida la obsidiana) y un 50 % más rápido. |
| **Triturador integrado** | Los minerales salen ya triturados, con la misma probabilidad de uno extra que el triturador. |
| **Toque de seda** | Saca los bloques tal cual, por ejemplo las menas enteras en lugar del mineral en bruto. No se puede llevar a la vez que el triturador integrado. |

### Oxidación

El marco y el cabezal son de cobre y **se oxidan**. Un marco oxidado hace que el cabezal vaya más lento. Se enceran y se limpian como el resto del cobre, y el **robot limpiador** también puede limpiar el marco.

### Aspecto (modelos propios en Blockbench)

La idea es que no se parezca al marco amarillo y negro de BuildCraft, sino a una máquina de cobre de verdad:

- **Vigas** de cobre remachadas, con **engranajes en las esquinas** del marco que giran cuando el puente se mueve.
- El **puente** corre por el marco sobre unas ruedas dentadas y una **cadena**, y el cabezal cuelga de él con dos poleas.
- La **broca** es la del taladro mecánico, más grande, y gira y suelta polvo y chispas al picar. El **tubo telescópico** está hecho de secciones de cobre que encajan unas en otras.
- La **cantera** tiene un **manómetro** con la aguja según la potencia y una **luz** que indica el estado: verde trabajando, amarilla montando el marco y roja parada.
- Los **hitos** son postes con una luz de cobre en la punta y rayos de luz naranja entre ellos.
- Sonidos de cadenas, el golpeteo del cabezal y la broca, bajitos como los del resto del mod.

### Panel y gafas

- **Panel de la cantera:** el modo, la profundidad, las vigas que faltan, la capa actual, cuántos bloques quedan, la potencia, los huecos de mejora y el botón para tirar escombros.
- **Gafas:** el modo, el progreso en porcentaje, la capa actual y por qué está parada si lo está (sin giro, sin sitio o sin vigas).

### Cómo se resuelven sus límites

**1. Que el mundo deje de cargarse cuando te vas lejos.** La cantera **mantiene cargados los chunks de su zona** mientras tiene trabajo y giro, como la Quarry de BuildCraft. La zona ocupa como máximo **9 chunks**, y además mantiene siempre el chunk de la propia cantera. Al acabar, o si se queda sin giro, los suelta. Hay una opción del servidor para desactivarlo.

Ojo: si la fuente de giro está en otro chunk que no se carga, la cantera se quedaría sin giro. Por eso también mantiene cargados los chunks de la red de giro que la alimenta, hasta 4 más, mientras trabaja.

**2. Que la zona sea grande.** Hasta 32×32 con hitos. Para excavar más, al acabar una zona el panel ofrece **"Siguiente zona"**: desmonta el marco, recupera las vigas, se mueve a la zona de al lado del mismo tamaño y vuelve a empezar. La cantera tiene que estar en el borde que da a esa zona.

### Recetas (propuesta)

| Objeto | Receta |
|---|---|
| Cantera de cobre | 1 taladro mecánico, 1 caja de engranajes, 4 placas de cobre, 2 placas de hierro, 1 bloque de cobre y 1 redstone |
| Hito de cobre | 1 placa de cobre, 1 palo y 1 polvo de redstone, salen 2 |
| Viga de cobre | 3 placas de cobre y 1 lingote de hierro, salen 8 |

### Qué cambia respecto al robot minero

- Ya no es un robot: no usa baliza, base ni batería, sino giro de la red.
- La zona se marca con hitos y no con la llave.
- Los modos cantera y vetas se quedan, el modo túnel desaparece.
- Las mejoras de broca de diamante y triturador integrado se quedan, y se añade toque de seda.
- La profundidad de 8 en 8, que no ponga antorchas y la carga de chunks se mantienen como se decidieron.

### Decidido

1. **Las vigas se meten a mano** en la cantera. El panel dice cuántas faltan.
2. **Hay mejora de toque de seda**, que no se puede llevar a la vez que el triturador integrado.
3. **El tamaño máximo es 32×32**, que cabe en los 9 chunks. Para zonas más grandes está el botón "Siguiente zona".

### Fuentes

Cómo funciona la Quarry de BuildCraft: [Feed The Beast Wiki](https://feed-the-beast.fandom.com/wiki/Quarry), [BuildCraft Wiki](https://minecraftbuildcraft.fandom.com/wiki/Landmarks?oldid=8137).

---

## 2. Trenes de cobre con estaciones (idea 16)

Revisada el 23 de diciembre con lo que decidió Miguel: funciona con aire comprimido, tiene vías de cobre propias, mantiene el mundo cargado a su paso y lleva hasta 4 vagones. Sus límites tienen solución. Los trenes son grandes, para que el jugador pueda subirse y andar por ellos, y se pueden pilotar a mano desde la cabina.

### La idea en una frase

Locomotoras y vagones de cobre que recorren vías de cobre de estación en estación siguiendo una ruta: en cada parada cargan o descargan lo que tú digas.

### Las piezas

| Pieza | Qué es |
|---|---|
| **Locomotora de cobre** | Tira de los vagones. Funciona con **aire comprimido**: lleva un depósito que se llena en las estaciones. Más aire guardado, más lejos llega. |
| **Vagón de carga** | Un vagón con 27 huecos, como un cofre. Se enganchan hasta 4 detrás de la locomotora. |
| **Vagón de pasajeros** | Un vagón con asientos y ventanas para viajar sentado. Cuenta dentro de los 4 vagones. |
| **Vagón cisterna** (más adelante) | Lleva agua o aire en lugar de objetos. |
| **Vías de cobre** | Las vías propias del mod, por donde van los trenes (ver abajo). |
| **Estación de tren** | Un bloque que se pone pegado a la vía. Tiene nombre, panel y luces. Es donde el tren para. |
| **Hoja de ruta** | Un objeto que se mete en la locomotora. En ella eliges la lista de estaciones y qué hacer en cada una. |

### Trenes grandes, con cabina

Los trenes no son vagonetas: son **grandes** para que el jugador se pueda subir, andar por dentro y pasar de un vagón a otro mientras el tren se mueve.

| Pieza | Tamaño (ancho × alto × largo) | Por dentro |
|---|---|---|
| Locomotora | 3 × 3 × 6 bloques | Cabina delante con el asiento del maquinista, los mandos y un indicador de aire. Detrás, el depósito de aire y la chimenea. |
| Vagón de carga | 3 × 3 × 5 bloques | Pasillo con las cajas a los lados. Se abre su inventario con clic derecho en las cajas. |
| Vagón de pasajeros | 3 × 3 × 5 bloques | 6 asientos y ventanas. Clic derecho en un asiento para sentarte. |

- Entre vagón y vagón hay una **pasarela** para pasar de uno a otro.
- Se entra por las **puertas laterales** o subiendo por la escalerilla. Si estás de pie dentro, te mueves con el tren y no te caes.
- La vía sigue siendo de un bloque de ancho: el tren es más ancho que la vía, como un tren de verdad. Por eso las curvas deben ser **abiertas**, de 3 bloques de radio como mínimo, y la vía de cobre avisa con un contorno rojo si una curva es demasiado cerrada.

### Pilotar desde la cabina

- **Clic derecho en el asiento del maquinista** para sentarte. En ese momento el tren pasa a **modo manual** y deja de seguir su ruta.
- **W** acelera, **S** frena y da marcha atrás, y **A** o **D** eligen hacia dónde ir en la próxima aguja. En pantalla se ve la velocidad, el aire que queda y la próxima estación.
- **Al levantarte del asiento** (Mayús), el tren **vuelve a lo programado**: busca la siguiente parada de su hoja de ruta desde donde está y sigue. Si lo has llevado fuera de su línea, primero vuelve por la vía hasta encontrarla.
- Si te levantas en mitad de una estación, termina lo que tocara en esa parada (cargar, descargar o esperar) antes de seguir.
- Sin hoja de ruta, al levantarte el tren frena y se queda parado.
- Puedes ir sentado en la cabina sin pilotar: con la tecla R alternas entre **manual** y **automático** sin levantarte, y en automático solo miras el paisaje.

### Las vías de cobre

El mod tiene **vías propias**, de cobre, que se comportan casi igual que los raíles de Minecraft para que cualquiera sepa usarlas:

| Vía | Qué hace |
|---|---|
| **Vía de cobre** | Se coloca como un raíl normal y se orienta sola: recta, curva y cuesta de un bloque. |
| **Aguja de cobre** | Un cruce en T. Cada tren la cambia solo según su hoja de ruta, para ir a la estación que le toca. También se puede fijar con redstone o con la llave. |
| **Vía detectora** | Da una señal de redstone cuando pasa un tren, como el raíl detector. |
| **Vía de freno** | Frena el tren poco a poco y lo para con redstone. Va delante de cada estación para que pare suave. |

- **Receta:** 6 placas de cobre y 1 palo dan 16 vías.
- Se **oxidan** como el resto del cobre: una vía oxidada frena un poco a los trenes. Se enceran y se limpian con hacha, y el robot limpiador también las limpia.
- Las vagonetas normales de Minecraft también pueden ir por ellas, así que se pueden mezclar con el resto de cosas del juego.
- Por dentro, cada vía se programa a partir del raíl de Minecraft, así que hereda cómo se orientan las curvas y las cuestas. Eso ahorra mucho trabajo.

### Cómo funciona una estación

- Se conecta a los **cofres, tolvas y cintas** que tenga pegados, igual que la estación de carga de los robots.
- **Cargar:** el tren coge de esos cofres lo que diga la ruta.
- **Descargar:** el tren deja su carga en esos cofres, o en una cinta para que siga hasta una máquina.
- **Repostar:** si la estación tiene un compresor de aire pegado, rellena el depósito de la locomotora mientras está parada.
- El **brazo mecánico** también puede coger y dejar cosas en los vagones parados.
- El panel de la estación muestra su nombre, el próximo tren y cuánto falta para que llegue.

### La hoja de ruta

Se abre con clic derecho y tiene una línea por parada. Para cada parada se elige:

| Opción | Valores |
|---|---|
| Estación | Por su nombre |
| Acción | Cargar, descargar o solo pasar |
| Qué objetos | Todo, o un filtro de hasta 9 objetos |
| Cuándo seguir | Al estar lleno, al estar vacío, tras unos segundos, o con una señal de redstone en la estación |

Ejemplo: **Mina** (cargar todo, seguir al estar lleno) → **Base** (descargar todo, seguir al estar vacío) → vuelta a **Mina**.

### Aspecto y detalles

- Locomotora de cobre con chimenea que suelta vapor, **ruedas con bielas animadas** que giran a la velocidad del tren y faro delantero.
- Se oxida: oxidada va más lenta y gasta más aire. Se encera y se limpia como el resto del cobre (y el robot limpiador también la puede limpiar).
- En las **gafas**: aire que le queda, próxima parada y lo que lleva cada vagón.

### Cómo encaja con la cantera

Las dos ideas se completan: la **cantera** deja lo que excava en el cofre de la estación **Mina**, el tren lo lleva hasta la estación **Base**, y allí una cinta lo manda al **triturador** y de ahí al horno. Así se puede montar una línea de minería automática de punta a punta.

### Por fases

1. **Primera versión:** vía de cobre, vía de freno, locomotora de aire, vagón de carga, estación y hoja de ruta con cargar y descargar todo. Trenes grandes en los que se puede subir y pilotar desde la cabina, volviendo a la ruta al soltar los mandos. Un solo tren por línea.
2. **Segunda versión:** vagón de pasajeros, filtros, las condiciones de cuándo seguir y repostar aire en las estaciones.
3. **Tercera versión:** agujas de cobre automáticas, vía detectora, varios trenes en la misma vía con **señales** para que no choquen, y el vagón cisterna.

### Cómo se resuelven sus límites

**1. Que el tren se pare al salir de la zona cargada del mundo.** La **locomotora mantiene cargados los chunks que tiene alrededor** (un cuadrado de 3×3 chunks que va con ella) mientras está en ruta. Para no gastar servidor de más:
- Solo mientras va de una estación a otra. Parada en una estación esperando, no carga nada, salvo el chunk de la propia estación.
- Si se queda **sin aire** en mitad de la vía, deja de cargar el mundo y se para. En las gafas y en el panel de la estación sale dónde se ha quedado.
- Las estaciones guardan la posición de cada tren, así que el panel sabe cuánto le falta aunque esté lejos.
- Una opción del servidor permite desactivarlo, por si se juega en un servidor con poca máquina.

**2. Que sea la idea más grande del mod.** Se reparte en las tres fases de arriba, y cada una ya se puede usar sola. Además aprovecha piezas que ya existen:
- El aire y el repostaje salen del **compresor** y los **tanques de aire**.
- La carga y descarga usan lo mismo que los robots para leer cofres, tolvas y cintas pegados.
- Las vías parten del raíl de Minecraft, y el panel de la hoja de ruta se parece al de la baliza.
- Se hace después del sistema de velocidad y estrés, para no tener que rehacerla cuando cambie cómo funcionan las máquinas.

**3. Que el jugador se pueda mover dentro de un tren en marcha.** En Minecraft no hay bloques que se muevan, así que cada vagón es una **entidad con suelo y paredes propios** que arrastra a quien está de pie dentro, como hace el ascensor del mod con su plataforma. Se reutiliza ese código y se prueba primero con la locomotora sola.

**4. Que choquen dos trenes en la misma vía.** En la primera y la segunda versión hay un solo tren por línea. En la tercera llegan las **señales**: una señal deja pasar a un solo tren por tramo y el siguiente espera.

### Decidido
1. **Funciona con aire comprimido**, que llena el compresor.
2. **Tiene vías de cobre propias**, parecidas a los raíles normales.
3. **Mantiene el mundo cargado a su paso**, solo mientras está en ruta.
4. **Lleva hasta 4 vagones.**
5. **Es grande**: el jugador se sube, anda por dentro y pasa de un vagón a otro.
6. **Se pilota desde la cabina** cuando quieras, y al soltar los mandos vuelve a su ruta.

---

## Orden recomendado

1. Primero el **sistema de velocidad y estrés**, que ya está hecho.
2. Después la **cantera**: aprovecha el taladro, la red de giro y las cintas que ya existen.
3. Por último los **trenes**, en sus tres fases.
