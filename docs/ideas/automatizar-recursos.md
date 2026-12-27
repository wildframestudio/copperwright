# Idea 26: automatizar todos los objetos útiles

Propuesta del 26 de diciembre de 2026. Es la idea más grande hasta ahora y es para la **siguiente versión**, como los dos jefes nuevos (ideas 22 y 27). Todavía no se programa. Miguel quiere que Copperwright, como Create, permita conseguir hierro, otros minerales y los objetos útiles de Minecraft de forma automática, y no solo automatizar granjas.

## Qué automatiza hoy el mod

| Qué | Cómo | Límite |
|---|---|---|
| Cultivos | Robot cosechador | Solo cultivos. |
| Minerales | Taladro (rompe el bloque de delante) y cantera (vacía una zona) | Hay que ir sacando la mena del mundo: no es renovable. |
| Triturar | Triturador: mena → 2 triturados de hierro, cobre u oro; mineral en bruto → 1 triturado y 50 % de otro; adoquín → grava; grava → arena; hueso → 4 de polvo de hueso | Solo 3 metales y unas pocas recetas. |
| Placas | Prensa: lingotes de cobre, hierro y oro → placas | Solo placas. |
| Piezas | Ensambladora: núcleo de robot, motor, circuito, armaduras... | Piezas del mod, no objetos de Minecraft. |
| Agua y aire | Bomba, tuberías, tanque y compresor | Solo agua y aire. |

O sea: hoy se pueden **mover y procesar** cosas, pero casi nada se **produce** solo. Faltan las fuentes renovables (hierro, oro, cuarzo, redstone...), la madera, la piedra, los mobs y muchos objetos sueltos (cuerda, pedernal, arcilla, tintes...).

## Cómo lo hacen otros mods

| Mod | Idea principal | Lo que nos sirve |
|---|---|---|
| **Create** | Procesar en masa con giro. Las ruedas trituradoras sacan de cada mena 1 triturado y dos más con un 30 %, y también trituran diamante, esmeralda, lapislázuli, redstone, carbón y cuarzo. El ventilador procesa lo que pasa por delante según lo que tenga detrás: con agua **lava** (triturado de hierro → 10 pepitas y otras 5 con un 50 %, grava → pedernal y a veces una pepita de hierro, arena roja → pepitas de oro, arena de almas → cuarzo), con lava **funde** y con fuego **ahúma**. | El ventilador que lava y funde, triturar todas las menas y sacar metal de la grava y la arena. Se basa en el giro, como nosotros. |
| **Mekanism** | Multiplicar la mena por etapas: x2 (triturar y fundir), x3, x4 y x5, cada una con máquinas y gases nuevos. | La escalera de etapas, pero más corta: con x3 basta. |
| **Ex Nihilo** | Hacerlo todo de cero con un **tamiz** que saca minerales, semillas y objetos de la grava, la arena y el polvo, con mallas mejores para sacar más. | La **criba**: hace renovables los minerales. |
| **Thermal Series** | Máquinas para cada cosa: pulverizador, horno de inducción, invernadero, generador de roca. | El **generador de roca** y el invernadero. |

Fuentes: [ruedas trituradoras de Create](https://github.com/Creators-of-Create/Create/wiki/Crushing-Wheels), [ventilador de Create](https://github.com/Creators-of-Create/Create/wiki/Encased-Fan), [procesado de Mekanism](https://wiki.aidancbrady.com/wiki/Ore_Processing).

Copperwright no copia ninguno: toma las ideas que encajan con el cobre, el giro, el agua, el vapor y el aire comprimido que ya tiene, con modelos propios.

---

## La idea

Que **cada objeto útil de Minecraft tenga al menos una forma automática** de conseguirse con las máquinas del mod. Para eso se hacen tres cosas:
1. **Ampliar lo que ya hay:** más recetas en el triturador y la prensa.
2. **Máquinas nuevas** que producen cosas que hoy no salen de ninguna parte.
3. **Una escalera para multiplicar los minerales**, de x2 a x3.

### Máquinas nuevas

| Máquina | Qué hace | Funciona con |
|---|---|---|
| **Ventilador de cobre** | Sopla sobre lo que pasa por delante (cinta o suelo) y lo procesa según lo que tenga detrás: **agua** → lava, **lava o caldera** → funde, **fuego** → ahúma, **fuego de almas** → "embruja" (cambia algunos objetos por otros del Nether). | Giro |
| **Criba de cobre** | Tamiza grava, arena, arena roja, arena de almas, tierra y polvo, y saca pepitas, pedernal, cuarzo, semillas y minerales. Lleva una **malla** cambiable (cuerda, cobre, hierro, diamante): cuanto mejor la malla, más y mejor sale. | Giro y una cinta o un brazo que la llene |
| **Generador de roca** | Junta agua y lava por dentro, como hace el jugador, y saca roca sin parar: adoquín, piedra, basalto, toba, pizarra profunda u obsidiana (despacio). Un **molde** elige cuál. | Giro, agua por tubería y un cubo de lava dentro |
| **Mezclador** | Mezcla objetos y líquidos en una cubeta: hormigón, arcilla, barro, tintes mezclados y las aleaciones que hagan falta. Ya estaba en la hoja de ruta como "más máquinas". | Giro, agua y calor de la caldera para algunas recetas |
| **Sierra mecánica** | Corta troncos en tablones, palos y tablones cortados, y la piedra como el cortapiedras. También estaba en la hoja de ruta. | Giro |
| **Robot leñador** | Un robot nuevo, como el cosechador: tala árboles enteros en su zona y planta los brotes otra vez. | Su baliza y su base, como los demás robots |
| **Corral mecánico** | Esquila ovejas, ordeña vacas, recoge huevos y plumas y alimenta a los animales para que críen hasta un límite. | Giro |
| **Rodillo de pinchos** | Un rodillo de cobre con pinchos que hace daño a los mobs que pasan por encima. Con una plataforma oscura o un spawner, deja el botín (huesos, flechas, pólvora, hilo, carne, slime...) y **gotas de experiencia** que se guardan en un tanque. | Giro. Gasta más a más RPM |
| **Concentrador de vapor** | El tercer paso para multiplicar minerales: usa el vapor de la caldera para convertir el triturado lavado en **concentrado**. | Giro y vapor de la caldera |
| **Horno de cobre** | Un horno grande que funde varias cosas a la vez con el calor de la caldera, más rápido cuanto más RPM. | Giro y calor de la caldera |

Todas siguen las reglas del mod: se oxidan, se enceran, se pintan, se ven en las gafas, gastan "SU por RPM" según lo rápido que giren y sus engranajes se modelan **en 3D**.

### Multiplicar los minerales

Una escalera de tres pasos. Cada paso pide una máquina más y saca más metal de la misma mena:

| Paso | Máquinas | Qué pasa | Rendimiento |
|---|---|---|---|
| 1 | Triturador → horno | Mena → 2 triturados (como ahora) → lingotes | **x2** |
| 2 | + ventilador con agua | Cada triturado lavado da además unas pepitas | unos **x2,5** |
| 3 | + concentrador de vapor | El triturado lavado se concentra y da 3 lingotes por mena | **x3** |

- Vale para hierro, cobre y oro. El **mineral en bruto** (el que sale de la mena sin toque de seda) da menos: hasta x2.
- Los **restos antiguos** (netherita) **no se multiplican**: se pueden triturar para sacar restos, pero 1 a 1, para que la netherita siga costando.

### Ampliar el triturador y la prensa

**Triturador**, recetas nuevas:
- Todas las menas: carbón, diamante, esmeralda, lapislázuli, redstone y cuarzo dan más que picando a mano (como Create).
- Piedras: granito → arena roja, diorita → arena, andesita → grava, arenisca → arena, netherrack → polvo de netherrack.
- Otros: vara de blaze → 3 de polvo de blaze y más con suerte, lana → 4 de hilo, flores → 2 de tinte, caña de azúcar → azúcar, huesos de mob → polvo de hueso (ya está).

**Prensa**, recetas nuevas:
- Bloques compactos: 9 pepitas → lingote, 9 lingotes → bloque, 4 bolas de nieve → bloque, 4 de arcilla → bloque.
- Caña de azúcar → papel, 4 pieles de conejo → cuero, y las placas que necesiten las máquinas nuevas.

### De dónde sale cada objeto útil

| Objeto | Forma automática |
|---|---|
| Hierro | Criba de grava (pepitas), lavar grava, multiplicar la mena, y los gólems de hierro de una granja de aldeanos. |
| Oro | Lavar arena roja, criba de arena de almas, multiplicar la mena, y el botín del rodillo de pinchos en el Nether. |
| Cobre | Multiplicar la mena, y la criba de arena con malla de cobre. |
| Carbón | Sierra → troncos al horno → carbón vegetal, y triturar la mena. |
| Redstone y lapislázuli | Criba de polvo con malla de hierro (muy poco), triturar la mena (mucho más). |
| Diamante y esmeralda | Criba de polvo con malla de diamante, rarísimo (ver decisiones), y triturar la mena. |
| Cuarzo | Lavar arena de almas y la criba de arena de almas. |
| Roca, grava, arena, polvo | Generador de roca → triturador. |
| Arcilla y barro | Mezclador (arena o tierra con agua) y lavar arena. |
| Pedernal | Lavar grava y la criba de grava. |
| Obsidiana | Generador de roca con su molde, y lavar un bloque de magma. |
| Madera, palos y tablones | Robot leñador → sierra. |
| Lana, cuerda, cuero, huevos, plumas, leche | Corral mecánico, rodillo de pinchos y triturador (lana → hilo). |
| Huesos, flechas, pólvora, slime, perlas de ender | Rodillo de pinchos en una granja de mobs. |
| Experiencia | Gotas del rodillo y del triturador, guardadas en un tanque y embotelladas. |
| Comida y cultivos | Robot cosechador (ya está), corral mecánico y horno de cobre. |
| Tintes | Triturador (flores) y mezclador. |

---

## Lo que tiene que estar antes

- **Recetas en JSON.** Hoy las recetas del triturador y la prensa están en el código. Con tantas recetas nuevas hay que pasarlas a JSON primero (ya está en la hoja de ruta, en "Preparar la publicación"). Así también funcionan con datapacks.
- **JEI** (idea 23) tiene que mostrar las recetas de todas estas máquinas, y el **libro guía** (idea 10) tendrá una categoría "Recursos" con la escalera de multiplicar y la tabla de arriba.
- La **caldera** (idea 25, ya hecha) da el calor y el vapor que piden el horno de cobre y el concentrador.

## Orden recomendado

1. Pasar las recetas a JSON y **ampliar el triturador y la prensa**. Es lo más barato y ya da mucho.
2. **Ventilador de cobre** (lavar, fundir, ahumar) y **criba**: hacen renovables el hierro, el oro, el cuarzo, el pedernal y la arcilla.
3. **Generador de roca** y **sierra mecánica**.
4. **Robot leñador**, **corral mecánico** y **rodillo de pinchos**.
5. **Mezclador**, **horno de cobre** y **concentrador de vapor** (el paso x3).

## Decisiones tomadas

Miguel aceptó las tres propuestas (26 de diciembre de 2026):

1. **Diamantes y esmeraldas renovables con la criba**, pero rarísimos y solo con malla de diamante.
2. **Los minerales se multiplican hasta x3**, no más.
3. **El rodillo de pinchos solo daña a los mobs hostiles y a los animales adultos.** Nunca a los aldeanos, a los jugadores ni a las mascotas.
