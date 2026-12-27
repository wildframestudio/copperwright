# Copperwright: hoja de ruta

Estado a 27 de diciembre de 2026, versión 1.0.0 (commit `4f06413`). El mod se llamaba Copper Works; desde el 23 de diciembre se llama **Copperwright** (el ID interno sigue siendo `copperworks`). Lo hecho está comprobado en el código del repositorio. Lo pendiente es una propuesta: el orden y los detalles se pueden cambiar. Las ideas nuevas se apuntan y se desarrollan primero en la página de ideas de Notion.

## Hecho

### Fase 1: base del proyecto
- Proyecto Fabric para Minecraft 26.1.2 con Java 25, en el repositorio `wildframestudio/copperwright`.
- Logo como icono del mod y banner en el README.

### Fase 2: red de giro
- Red de giro (al principio con 4 niveles de potencia; ahora en RPM, ver abajo).
- Rueda hidráulica (el agua la atraviesa, gira a la velocidad de la red), eje de cobre fino con anillas, caja de engranajes animada y codo de cobre (une hasta 6 puntas y se orienta solo).
- Toda la red gira sincronizada y cambia de sentido a la vez. Ejes, codos y grifos se conectan solos; cada máquina recibe el eje por un lado fijo.
- **Velocidad de 0 a 200 RPM y estrés** (idea 13): la red gira a RPM, las fuentes dan fuerza (SU) y las máquinas la gastan según su velocidad. Si piden de más, la red se para y echa vapor. El regulador tiene un riel de 0 a 200, hay un bloque **multiplicador de velocidad** y las gafas muestran una barra de estrés.
- **Nuevas fuentes de giro** (idea 25, ver [la idea](ideas/nuevas-fuentes-de-giro.md)):
  - **Molino de viento**: buje y de 4 a 16 velas, 128 SU por vela. Gira a 8, 16 o 24 RPM según la altura (hasta y = 70, hasta y = 100 y por encima), +4 con lluvia y +8 con tormenta. A la mitad si algo tapa las velas; no gira en el Nether.
  - **Caldera de cobre y motor de vapor**: 64 RPM y 1024 SU por caldera, hasta 4. Quema combustible y 1 cubo de agua cada 10 s.
  - **Rueda hidráulica grande** (5×5): 8 RPM y 3072 SU, con corriente en al menos 3 bloques.
  - **Turbina de aire**: 96 RPM y 768 SU con el aire de un tanque (dura 60 s) o de un compresor pegado.
  - **Motor de redstone**: 128 RPM y 1024 SU. Gasta 1 polvo de redstone cada 20 s y se para con señal.
- **Volante de inercia** (idea 4): rueda de 3×3 y un bloque de grosor. Guarda la fuerza que sobra (hasta 20.000 SU·segundo, algo más de un minuto con 256 SU de gasto), da hasta 1024 SU de golpe en los picos y, sin fuentes, mueve la red él solo hasta que se vacía. Pierde un poco por rozamiento, más con óxido. Receta: 4 bloques de cobre, 4 placas de hierro y un eje.
- **Regulador de velocidad** con panel y riel de 0 a 200 RPM, aguja en el modelo, y **mando del regulador** que se enlaza con Mayús + clic derecho.

### Fase 3: máquinas
- **Triturador** con rodillos animados. Recetas de minerales, roca, grava y hueso. Los triturados se funden.
- **Prensa de cobre** de 2 bloques: 3 golpes, fases del lingote y placas de cobre, hierro y oro. Las placas ya se usan en recetas. Las fases a medio prensar tienen nombre propio (por ejemplo "Lingote de cobre aplastado" y "Lingote de cobre casi en placa") y no salen en JEI.
- **Ensambladora**: terminal junto a 3 cintas planas en línea, con un brazo ensamblador a cada lado de la del medio. Se mete un plano en la terminal y los materiales llegan por la cinta. Los planos se hacen en la **mesa de planos**.
- **Taladro mecánico** con engranajes animados.
- **Compresor de aire**: llena tanques de aire, necesita agua y se sobrecalienta sin ella. Tiene panel y animación.

### Fase 4: logística
- **Cinta transportadora**: objetos tumbados sobre la banda, cuestas con inclinación gradual, paso suave entre cintas, una sola entrada y disparo al final según la potencia.
- **Brazo mecánico**: origen y destino con Mayús + clic derecho, alcance 3, telescópico, contornos de origen y destino, entra en la prensa por el lado.

### Fase 5: agua
- **Bomba de agua**, **tuberías**, **tanque de agua** y **grifo de cobre**, con modelos, animaciones y variantes oxidadas.

### Fase 6: oxidación
- 4 etapas en todas las piezas de cobre. El óxido solo frena lo que hay detrás de cada pieza.
- Cera con panal (partículas al aplicarla, se ve con las gafas) y limpieza con hacha.
- Comandos `/copperworks limpiar`, `encerar` y `desencerar`.

### Fase 7: robots
- **Robot limpiador**: busca piezas oxidadas y las limpia, salta bloques, animaciones de Blockbench (salto, aplastarse, enfadarse) y textura según su óxido.
- **Estación de carga** 2×2 con hangar y terminal: pestañas por robot, carga por turnos, botón de restablecer posición y 6 **mejoras globales** (rango, velocidad, batería, autonomía, cadena y encerado).
- **Baliza de robot**: se empareja con la base, marca dónde trabaja el robot, crea el robot desde su panel pagando materiales y se ilumina según el estado.
- Los robots se desoxidan poco a poco en la base, los atacan los mobs hostiles, se rompen a golpes y se reparan con la llave inglesa. Sin batería no se apagan: vuelven despacio a la base.

### Fase 7b: más robots
- **Robot cosechador**: vuela sobre los cultivos, cosecha, replanta y vacía la bolsa encima del cofre elegido con la llave. Tiene cofre de abono y mejoras propias de abono y hoz ancha (3×3).
- **Robot guardián**: patrulla, defiende a los otros robots de los monstruos y tiene la mejora Descarga (onda eléctrica con rayo).
- Mejoras: 4 globales para todos los robots (rango, velocidad, batería, autonomía) y 2 propias por robot.
- Baliza nueva de 2 bloques con pestañas, robot en 3D, radar y luces; botón para eliminar el robot.
- Los robots vuelven despacio sin batería, reaparecen si se atascan y sus ojos brillan de noche.

### Fase 8: armadura mecánica
- **Armadura mecánica** de 4 piezas en 3D con **mochila propulsora** que gasta aire, animaciones e indicador de aire en pantalla.
- **Tanque de aire** y **estación de armadura** para fabricarla, con panel y traje interior.

### Fase 9: progresión y ascensor
- **Manivela de cobre**: fuente de giro del principio que gasta hambre; se monta en la entrada de eje de las máquinas. La rueda hidráulica ya pide placas.
- **Ascensor de cobre**: motor, raíles, botones de piso y plataforma de 3×3 con panel ▲▼.
- Entradas de eje fijas en todas las máquinas, tomas de agua en bomba, compresor y tanque, y bomba flotante.

### Fase 10: cantera, trenes y pintura
- **Cantera de cobre** (sustituye al robot minero): hitos para marcar la zona, marco de vigas, cabezal con broca y cañón que lanza lo que saca al embudo, con salida por abajo. Ver [Ideas: cantera de cobre y trenes de cobre](ideas/cantera-y-trenes.md).
- **Trenes de cobre**: locomotora, vagones, vías de cobre (vía, aguja, vía detectora y vía de freno), señales, estaciones y hoja de ruta.
- **Pintura** (idea 14): brocha y botes de pintura para pintar las máquinas, incluidos engranajes, piezas que giran y el ascensor entero.

### Fase 11: guía, logros, JEI y jefe
- **Logros de la guía** (idea 9): 72 logros en 4 pestañas que también desbloquean entradas del libro, y 26 escenas animadas en 3D de las máquinas (tecla I).
- **Manual del ingeniero de cobre** (idea 10): libro guía propio en 3D con apertura animada en las manos, índice por categorías, entradas en español e inglés, recetas, construcciones en 3D con holograma para montar en el mundo, buscador, marcadores, notas, chincheta para dejar una página en la esquina y atril. Se abre con la tecla M. Ver [Idea: el libro guía propio](ideas/libro-guia.md).
- **Compatibilidad con JEI** (idea 23): plugin con una categoría para el triturador, la prensa, la ensambladora, la mesa de planos, el compresor, la estación de armadura y el coste de los robots, más páginas de información (cantera, mejoras, baliza, Caballero y óxido). JEI no es obligatorio. Ver [Idea: que JEI muestre todo lo que hacen las máquinas](ideas/compatibilidad-jei.md).
- **Caballero de Cobre**: ruinas que se encuentran en el mundo con su pedestal. La **espada rota de cobre** no se fabrica: es botín raro (1 de cada 3 cofres de las ruinas y un 8 % en otros cofres). Al ponerla en el pedestal y aceptar el reto se gasta, y **al ganar se recupera**; si no cabe en el inventario, espera junto al pedestal. El Caballero deja su espada y una esencia para su armadura.

### Herramientas
- **Gafas de cobre** con panel en la esquina: potencia, óxido, cera, contenido de máquinas, cintas y agua. Se activan con una tecla.
- **Emparejador**: varita de cobre que hace todos los emparejamientos (robots, bases, cofres, brazos, mando, cantera, estaciones y ascensor). Con un clic sale una rueda de opciones y los emparejamientos se ven como rayos de colores. Ver [Idea: el emparejador](ideas/emparejador.md).
- **Llave inglesa** en 3D: marca contornos, ajusta codos y la entrada de las cintas, repara robots y recoge tuberías, ejes y codos de un golpe. La información de balizas, bases y brazos pasa a las gafas.

## En curso
- Cambio de nombre visible a Copperwright dentro del juego (textos y archivo del mod).
- Ajustes de los robots, la armadura y el ascensor.
- Probar todo dentro del juego con la [lista de pruebas](documentacion.md#7-lista-de-pruebas) y actualizar esa lista con las máquinas nuevas.

## Pendiente

### Preparar la publicación
- Pasar las recetas del triturador y de la prensa a JSON (tipo de receta propio), para que funcionen con datapacks.
- Mover los archivos `.bbmodel` al repositorio, en una carpeta `blockbench/`.
- Compilación automática en GitHub Actions (hecha; falta dejar de actualizar `dist/` a mano y usar Releases).
- Capturas y página en Modrinth con el nombre Copperwright.

### Ideas para más adelante
- Portar a una versión más nueva de Minecraft cuando haya más documentación de Fabric.
- Más máquinas: mezclador, sierra mecánica, ventilador que lava o funde objetos (ahora dentro de la idea 26, en Futuras actualizaciones).
- Configuración de la velocidad de oxidación.

## Futuras actualizaciones
Ideas para después de la primera versión, desarrolladas en [Ideas para futuras actualizaciones](ideas/futuras-actualizaciones.md):
- **22 · Arquero de Cobre.** Jefe nuevo con arco. Funciona como el Caballero: ruinas (una torre) con pedestal, ritual con un arco roto, sala propia, 3 fases, y al morir deja su arco y una esencia para fabricar su armadura, que da velocidad.
- **27 · Minero de Cobre.** Jefe nuevo con pico, separado del Arquero para trabajarlos por separado. Ruinas en una mina abandonada, ritual con un pico roto, caverna con vías y vagonetas, 3 fases, y deja su pico y una esencia para su armadura, que da resistencia.
- **26 · Automatizar todos los objetos útiles.** La idea más grande: como en Create, que el hierro, el oro, el cuarzo, la madera, la roca, los mobs y el resto de objetos útiles se consigan solos. Amplía el triturador y la prensa, añade 10 máquinas nuevas (ventilador de cobre, criba, generador de roca, mezclador, sierra mecánica, robot leñador, corral mecánico, rodillo de pinchos, concentrador de vapor y horno de cobre) y multiplica los minerales hasta x3. Desarrollada en [Idea 26: automatizar todos los objetos útiles](ideas/automatizar-recursos.md).
