# Copperwright: documentación del proyecto

Estado a 27 de diciembre de 2026, versión 1.0.0 (commit `4f06413`). El mod se llamaba **Copper Works**; desde el 23 de diciembre su nombre es **Copperwright**. El ID interno sigue siendo `copperworks` para no romper los mundos ya creados.

## 1. Contexto y objetivo

Copperwright es un mod de Minecraft Java para Fabric. La idea nació como "algo tipo Create pero más sencillo": máquinas que se ven moverse, con piezas que giran de verdad, sin los cálculos que hacen Create difícil de entender.

Los principios de diseño son:

- **Energía sencilla.** Las fuentes (rueda hidráulica y manivela) generan giro. Ejes, codos y cajas de engranajes lo llevan a las máquinas. La red gira de 0 a 200 RPM: las fuentes dan fuerza (SU) y las máquinas la gastan según su velocidad. Si piden de más, la red se para y echa vapor (estrés).
- **El cobre importa.** Todas las piezas metálicas son de cobre y se oxidan con el tiempo. Las piezas oxidadas frenan lo que hay detrás de ellas. Se protegen con cera (panal), se limpian con un hacha y hay un robot que las limpia solo.
- **Todo se ve.** Cada máquina tiene un modelo hecho en Blockbench con piezas animadas.
- **Pocas máquinas, bien hechas.**

Público: cualquiera que juegue con Fabric. El código es público en GitHub.

Las ideas nuevas se apuntan y se desarrollan primero en la página de ideas de Notion; las aprobadas pasan a la hoja de ruta.

## 2. Versiones y requisitos

| Pieza | Versión |
|---|---|
| Minecraft Java | 26.1.2 |
| Fabric Loader | 0.20.1 para compilar; el mod acepta 0.19.5 o superior |
| Fabric API | 0.155.5+26.1.2 (obligatoria también en el juego) |
| Java | 25 |
| Fabric Loom (Gradle) | 1.19.7 |
| Nombre del mod | Copperwright |
| ID del mod | `copperworks` (no cambia) |
| Licencia | MIT con Commons Clause: se puede usar, copiar y modificar, pero no vender (ver `LICENSE`) |

## 3. Arquitectura del código

```
src/
  main/java/dev/copperworks/
    CopperWorks.java            punto de entrada: registra todo
    kinetic/                    red de giro: KineticBlock, KineticNetwork, Spin
    water/                      red de agua: WaterNetwork, WaterConnectable
    block/                      bloques y sus block entities (máquinas, agua, robots, ascensor)
    entity/                     robots (limpiador, cosechador, guardián), armadura puesta, ascensor
    item/                       llave, mejoras, tanque de aire, armadura, mando, balizas
    net/                        paquetes de red (gafas, mochila, quitarse la armadura)
    registry/                   ModBlocks, ModItems, ModEntities, ModMenus, ModCommands, ModCreativeTab
  client/java/dev/copperworks/client/
    CopperWorksClient.java      punto de entrada del cliente
    SpinningRenderers.java      piezas que giran
    *Screen.java                paneles (estación, baliza, compresor, armadura, regulador)
    *Model.java, *Renderer.java robots, armadura y ascensor en 3D
    GogglesHud.java, AirHud.java  panel de las gafas e indicador de aire
  main/resources/
    assets/copperworks/         estados de bloque, modelos, texturas, idiomas (es_es, en_us)
    data/copperworks/           recetas y loot tables
dist/copper-works.jar           última compilación lista para copiar a la carpeta mods
```

El proyecto usa `splitEnvironmentSourceSets()`: el código de cliente vive en `src/client` para que el mod funcione también en servidores dedicados.

### 3.1 Red de giro

Todo bloque que participa en la red implementa `KineticBlock`: dice por qué caras conecta, cuánto genera, cuánto frena por óxido y si limita la potencia (el regulador). `KineticNetwork` recorre la red (hasta 128 bloques), suma lo que generan las fuentes y, desde ellas, acumula el óxido de cada pieza por el camino que menos pierde. Así el óxido solo frena lo que hay detrás de cada pieza, no toda la red. La red gira a la velocidad de su fuente más rápida (hasta 200 RPM); los reguladores la bajan y los multiplicadores la doblan en el tramo que queda detrás. Cada fuente aporta fuerza (SU) y cada máquina gasta "SU por RPM" según lo rápido que gire; el óxido de ejes y codos añade rozamiento. Si se pide más de lo que hay, toda la red se para (sobrecargada). Para los modelos, los RPM se reducen a 4 marchas (0 parada, 1 por debajo de 48, 2 por debajo de 128, 3 a partir de ahí). Toda la red cambia de sentido de giro a la vez para que las piezas se vean sincronizadas.

Cada máquina recibe el eje por un lado fijo (su "entrada de eje"). En la cinta se elige con Mayús + clic derecho con la llave.

### 3.2 Red de agua

La bomba saca agua de la fuente o del agua que corre que tiene debajo y la empuja por las tuberías. El tanque guarda agua, el grifo la suelta y el compresor tiene su propio depósito, que llena desde la tubería. Las tuberías y grifos se conectan solos.

### 3.3 Oxidación

Las piezas de cobre tienen `oxidation` (0 a 3) y `waxed`. Con cada tick aleatorio, si no están enceradas, pueden avanzar una etapa.

- **Panal:** encera la pieza (sale un brillo de partículas y deja de oxidarse). La cera se ve con las gafas.
- **Hacha:** sobre pieza encerada quita la cera; sobre pieza sin cera quita una etapa de óxido.
- **Comandos:** `/copperworks limpiar`, `/copperworks encerar` y `/copperworks desencerar`.
- En las cintas el óxido no quita potencia. La rueda hidráulica solo cambia de aspecto.

## 4. Contenido actual

### 4.1 Energía y transmisión

| Bloque | Qué hace |
|---|---|
| Rueda hidráulica | Genera giro con agua. El agua la atraviesa. Su receta pide placas de cobre. |
| Manivela de cobre | Fuente del principio: se monta con un clic en la entrada de eje de una máquina. Con clic mantenido da potencia baja y gasta hambre. |
| Eje de cobre | Lleva el giro en línea recta. Es fino, con anillas lejos de las puntas, y llega hasta la carcasa de cada máquina. |
| Codo de cobre | Une hasta 6 puntas y se orienta solo hacia las piezas vecinas. Cada salida se activa o desactiva con la llave. |
| Caja de engranajes | Reparte el giro por sus 6 caras. Está animada. |
| Regulador de velocidad | Panel con riel de 0 a 200 RPM y aguja en el modelo. Nunca da más de lo que recibe. |
| Molino de viento y velas | 128 SU por vela (de 4 a 16), de 8 a 32 RPM según la altura y el tiempo. Necesita aire libre delante; no gira en el Nether. |
| Caldera de cobre y motor de vapor | 64 RPM y 1024 SU por caldera pegada al motor (hasta 4). Quema combustible y 1 cubo de agua cada 10 s. |
| Rueda hidráulica grande | 5×5. 8 RPM y 3072 SU, con corriente en al menos 3 bloques. |
| Turbina de aire | 96 RPM y 768 SU con el aire de un tanque o de un compresor pegado. |
| Motor de redstone | 128 RPM y 1024 SU. Gasta 1 polvo de redstone cada 20 s y se para con señal. |
| Volante de inercia | Rueda de 3×3 que guarda la fuerza que sobra (hasta 20.000 SU·s) y la devuelve: hasta 1024 SU de golpe en los picos, y mueve la red sola si se paran las fuentes. |
| Multiplicador de velocidad | Dobla los RPM del tramo que queda detrás, a cambio de más estrés. |
| Mando del regulador | Se enlaza a un regulador con Mayús + clic derecho y cambia su ajuste a distancia. |

### 4.2 Máquinas

| Bloque | Qué hace |
|---|---|
| Triturador | Rodillos animados. Tritura minerales (los triturados se funden), roca, grava y hueso. |
| Prensa de cobre | 2 bloques. En 3 golpes convierte un lingote en placa de cobre, hierro u oro. Deja la placa en el yunque. |
| Taladro de cobre | Pica el bloque que tiene delante. Engranajes animados. |
| Compresor de aire | Llena tanques de aire con giro y agua (depósito propio, agua solo por arriba). Sin agua se sobrecalienta. Tiene panel. |
| Motor de ascensor, raíles y botón de piso | Ascensor de cobre: el motor arriba de una columna de raíles mueve una plataforma de 3×3 con panel ▲▼. Los botones de piso la llaman. |

### 4.3 Logística

| Bloque | Qué hace |
|---|---|
| Cinta transportadora | Lleva objetos tumbados sobre la banda, sube y baja cuestas con inclinación gradual, pasa los objetos sin pausa a la siguiente cinta y los dispara al final según la potencia. No arrastra a los robots. |
| Brazo mecánico | Origen y destino con Mayús + clic derecho, alcance 3, telescópico. Coge de contenedores y cintas y entra en la prensa por el lado. |

### 4.4 Agua

| Bloque | Qué hace |
|---|---|
| Bomba de agua | Flota sobre el agua, saca agua de una fuente o de agua que corre y suelta burbujas. Necesita giro. |
| Tubería de agua | Lleva el agua. Se conecta sola. |
| Tanque de agua | Guarda agua y muestra el nivel. |
| Grifo de cobre | Suelta el agua con una llave y un chorro animados. |

### 4.5 Robots

Cada robot se crea desde su **baliza de robot** (2 bloques, con radar que gira y luces), que se empareja con una **estación de carga** (la base, 2×2 con hangar y terminal) a 32 bloques como máximo. La baliza marca dónde trabaja el robot y su panel tiene pestañas, el robot en 3D, el coste para crearlo y un botón para eliminarlo.

La estación tiene una pestaña por robot (con su icono), carga a los robots por turnos, tiene un botón de restablecer posición y 4 mejoras globales: **rango** (14 bloques en vez de 8), **velocidad**, **batería** (el doble) y **autonomía** (cada tarea gasta la mitad). Cada robot tiene además 2 mejoras propias.

| Robot | Qué hace | Mejoras propias | Coste |
|---|---|---|---|
| Limpiador | Busca piezas oxidadas y les quita el óxido. | Cadena (limpia todas las piezas iguales conectadas), encerado | 4 lingotes de cobre, 2 placas de cobre, 1 redstone |
| Cosechador | Vuela sobre los cultivos, cosecha y replanta, y vacía la bolsa encima del cofre que elijas con la llave. Tiene un cofre de abono. | Abono (polvo de hueso a los cultivos jóvenes), hoz ancha (3×3) | 1 bloque de cobre, 2 placas, 1 redstone, 1 azada de hierro |
| Guardián | Patrulla y defiende a los otros robots de los monstruos. | Descarga (onda eléctrica que aparta a los monstruos, con rayo; gasta mucha batería) | 1 bloque de cobre, 4 placas, 1 redstone, 1 espada de hierro |

Los robots se oxidan y se desoxidan poco a poco en la base. Los atacan los monstruos y pueden romperse a golpes; se reparan con la llave inglesa. Sin batería vuelven despacio a la base. Si se atascan, reaparecen delante de la puerta o en su baliza. Sus ojos y pilotos brillan de noche, y el limpiador se aplasta si lo tocas y se enfada si insistes.

### 4.6 Armadura mecánica

- **Estación de armadura:** fabrica la armadura con giro (eje por detrás) y la guarda en un maniquí 3D.
- **Armadura mecánica:** casco, peto con mochila propulsora, grebas y botas, como un conjunto que no se separa. La mochila gasta aire del **tanque de aire**, que se pone y se quita con Mayús + clic derecho en la armadura vacía. Un indicador en forma de tanque muestra el aire que queda.
- Te la quitas con la tecla H (en el suelo). Al quitártela o al morir se queda de pie y, vacía, se arrodilla.

### 4.7 Herramientas

- **Gafas de cobre:** panel en la esquina con potencia, óxido, cera, contenido de máquinas y cintas, agua, balizas, bases y brazos. Se activan con una tecla.
- **Emparejador:** varita de cobre con la que se empareja todo. Con un clic en un bloque o robot sale una rueda con sus opciones; eliges una y luego el otro extremo. Los emparejamientos se ven como rayos de colores. Ver [Idea: el emparejador](ideas/emparejador.md).
- **Llave inglesa:** marca contornos, ajusta codos y la entrada de las cintas, muestra el rango de las bases, repara robots y recoge tuberías, ejes y codos de un golpe.

Todo sale en la pestaña creativa propia del mod.

### 4.8 Guía, JEI y jefe

- **Manual del ingeniero de cobre**: el libro guía propio, en 3D, con apertura animada, categorías, recetas, construcciones con holograma, buscador, marcadores, notas y atril. Se abre con la tecla M. Ver [Idea: el libro guía propio](ideas/libro-guia.md).
- **Logros de la guía**: 72 logros en 4 pestañas que desbloquean entradas del libro.
- **JEI** (opcional): el plugin `client/jei/CopperJeiPlugin` añade categorías para el triturador, la prensa, la ensambladora, la mesa de planos, el compresor, la estación de armadura y el coste de los robots, y páginas de información. Las fases a medio prensar de la prensa tienen nombre propio y están ocultas en JEI con la etiqueta `c:hidden_from_recipe_viewers`.
- **Caballero de Cobre**: la espada rota de cobre es botín raro (1 de cada 3 cofres de las ruinas, 8 % en otros cofres). Se gasta al aceptar el reto y se recupera al ganar; con el inventario lleno espera junto al pedestal.

## 5. Modelos de Blockbench

Los modelos se hicieron en Blockbench, en el PC de Miguel, a través del plugin MCP ([blockbench-mcp-plugin](https://github.com/jasonjgardner/blockbench-mcp-plugin)), que expone Blockbench en `http://localhost:3000/bb-mcp`. El plugin se carga en Blockbench desde **File > Plugins > Load Plugin from URL** con `https://jasonjgardner.github.io/blockbench-mcp-plugin/mcp.js`.

Todas las piezas, robots, paneles y la armadura se diseñaron así. Algunos de los primeros archivos fuente `.bbmodel` (todavía no están en el repositorio):

| Archivo | Uso en el juego |
|---|---|
| `copper_shaft.bbmodel` | `copper_shaft.json` y `rotor_shaft*.json` (eje que gira) |
| `copper_gearbox.bbmodel` | `copper_gearbox.json` |
| `water_wheel.bbmodel` | `water_wheel.json` y `rotor_wheel.json` |
| `crusher.bbmodel` | `crusher.json` (carcasa) |
| `crusher_powered.bbmodel` | `crusher_powered.json` (carcasa encendida) |
| `crusher_rollers_preview.bbmodel` | `rotor_roller_a/b(_lit).json`, rodillos con núcleo octogonal y pinchos |

Convenciones:

- Formato "Java Block/Item", rejilla de 16×16 píxeles, todo dentro de los límites del bloque (0 a 16).
- Rutas de textura `copperworks:block/<nombre>` y padre `minecraft:block/block`.
- **Los engranajes siempre se modelan en 3D**, con sus dientes como cubos de verdad, nunca como un plano con la textura de un engranaje (regla de Miguel).
- Las piezas que giran se modelan alrededor del centro del bloque: la rueda con su eje en Z, el eje en vertical (Y), los rodillos paralelos a X. El renderizador las orienta.
- Cada pieza de cobre tiene 4 texturas por etapa de óxido: `<nombre>.png`, `<nombre>_ox1.png`, `_ox2.png` y `_ox3.png`, con sus modelos `_ox1..3.json`.

Los modelos exportados están en `src/main/resources/assets/copperworks/models/block/` y las texturas en `textures/block/` y `textures/item/`.

## 6. Compilar e instalar

### Compilar

Hace falta Java 25. Desde la raíz del repositorio:

```
./gradlew build        (Linux/macOS)
gradlew.bat build      (Windows)
```

El resultado queda en `build/libs/copper-works-1.0.0.jar`. La primera compilación descarga Minecraft, Fabric y Gradle, así que necesita acceso a `maven.fabricmc.net`, a los servidores de Mojang y a los de Gradle.

Para probar en desarrollo, `./gradlew runClient` abre el juego con el mod cargado y `./gradlew runServer` arranca un servidor.

La última versión compilada también se guarda en `dist/copper-works.jar` dentro del repo.

### Instalar en el juego

1. Instala [Fabric Loader](https://fabricmc.net/use/installer/) para Minecraft 26.1.2 y abre una vez el perfil de Fabric.
2. Descarga Fabric API para 26.1.2 desde [Modrinth](https://modrinth.com/mod/fabric-api) y ponla en la carpeta `mods`.
3. Con Minecraft cerrado, copia el `.jar` del mod a `%APPDATA%\.minecraft\mods` (en Windows, `C:\Users\<usuario>\AppData\Roaming\.minecraft\mods`). Deja un solo `copper-works*.jar`: borra el anterior.
4. Abre el launcher con el perfil de Fabric. Los bloques salen en la pestaña creativa del mod.

Para actualizar desde el repo: `git pull` y copiar `dist/copper-works.jar` a la carpeta `mods`, con el juego cerrado.

## 7. Lista de pruebas

Pruebas manuales para cada versión. Hay que comprobarlas dentro del juego.

### Red de giro
- [ ] Rueda hidráulica con agua → eje → codo → triturador: el triturador recibe potencia baja. Con 2 ruedas media, con 3 alta.
- [ ] La manivela se monta en la entrada de eje de una máquina y da potencia baja mientras mantienes el clic; gasta hambre.
- [ ] El regulador baja la potencia según su slider y nunca la sube. El mando cambia el regulador a distancia.
- [ ] Toda la red gira sincronizada y cambia de sentido a la vez.
- [ ] Una pieza oxidada solo frena lo que hay detrás de ella.

### Máquinas, logística y agua
- [ ] Triturador, prensa y taladro trabajan más rápido a más potencia.
- [ ] La cinta lleva objetos por cuestas y los pasa sin pausa a la siguiente. El brazo coge y deja entre origen y destino.
- [ ] La bomba saca agua, las tuberías la llevan al tanque y el grifo la suelta.
- [ ] El compresor llena el tanque de aire con agua y giro, y se sobrecalienta sin agua.
- [ ] El ascensor sube y baja con el panel y con los botones de piso, y no deja colarse al frenar.

### Robots
- [ ] La baliza se empareja con la estación y crea el robot pagando su coste.
- [ ] El limpiador limpia piezas oxidadas; el cosechador cosecha, replanta y vacía la bolsa; el guardián ataca a los monstruos.
- [ ] Las mejoras globales afectan a todos los robots y las propias solo al suyo.
- [ ] Un robot roto se repara con la llave. Sin batería vuelve a la base.

### Armadura
- [ ] La estación fabrica la armadura con giro. La mochila vuela gastando aire y el indicador baja.
- [ ] La tecla H quita la armadura y se queda de pie.

### General
- [ ] Las recetas aparecen en el libro de recetas.
- [ ] Textos correctos en español y en inglés, con el nombre Copperwright.
- [ ] El mod carga en un servidor dedicado sin errores.
- [ ] Al guardar y volver a cargar, las máquinas, robots y armaduras conservan su estado.

## 8. Limitaciones conocidas

- Las recetas del triturador y la prensa están en código, no en JSON, así que no se pueden cambiar con un datapack.
- Los archivos `.bbmodel` solo están en el PC de Miguel, no en el repositorio.
- No hay pruebas automáticas. GitHub Actions compila cada cambio en `main` y una etiqueta `v*` publica el jar en Releases; el `.jar` de `dist/` todavía se actualiza a mano.
