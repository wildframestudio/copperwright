#!/usr/bin/env python3
"""El contenido del manual (libro guía): categorías y entradas en JSON y sus textos en es_es y en_us.

Uso: python3 tools/manual_content.py  (desde la raíz del repositorio)

Marcas de los textos: **negrita**, __destacado__, [enlace](entrada), "- " para listas y una línea en blanco entre
párrafos. Las recetas y los números (SU, RPM, costes) los saca el libro del código: aquí no se repiten.
"""
import glob
import json
import os

A = "src/main/resources/assets/copperworks"
RECIPES = "src/main/resources/data/copperworks"


def L(es, en):
    return (es, en)


# Tipos de página
def text(es, en, title=None):
    return {"type": "text", "text": L(es, en), "title": title}


def craft(*recipes, title=None):
    return {"type": "crafting", "recipes": list(recipes), "title": title}


def machine(kind, title=None, **extra):
    return {"type": "machine", "machine": kind, "title": title, **extra}


def data(item, title=L("Datos", "Numbers")):
    return {"type": "data", "item": item, "title": title}


def build(scene, title=L("Cómo se monta", "How to build it")):
    return {"type": "assembly", "scene": scene, "title": title}


def spot(item):
    return {"type": "spotlight", "item": item}


def creature(entity):
    return {"type": "creature", "entity": entity}


def quest(*tasks, title=L("Objetivos", "Goals")):
    return {"type": "quest", "tasks": list(tasks), "title": title}


def task(advancement, es, en):
    return {"advancement": "copperworks:guide/" + advancement, "text": L(es, en)}


def uses(item, title=L("Se usa para", "Used to make")):
    return {"type": "uses", "item": item, "title": title}


CATEGORIES = [
    ("inicio", "copper_manual", "c0392b", L("Primeros pasos", "Getting started"),
     L("Por dónde empezar y cómo funciona el giro.", "Where to start and how rotation works.")),
    ("energia", "water_wheel", "d4a62a", L("Energía", "Power"),
     L("Fuentes de giro y las piezas que lo llevan a las máquinas.", "Rotation sources and the parts that carry it to machines.")),
    ("maquinas", "crusher", "a85a2a", L("Máquinas", "Machines"),
     L("Lo que fabrica, tritura, pica y monta.", "What makes, crushes, digs and assembles.")),
    ("logistica", "copper_conveyor", "3c8a44", L("Logística", "Logistics"),
     L("Mover objetos y moverte: cintas, brazos, tubos, ascensor y trenes.",
       "Moving items and yourself: belts, arms, pipes, lifts and trains.")),
    ("agua", "water_pump", "2f6fb0", L("Agua y aire", "Water and air"),
     L("Bombear agua y llenar tanques de aire.", "Pumping water and filling air tanks.")),
    ("oxidacion", "minecraft:honeycomb", "3f8f7a", L("Oxidación", "Oxidation"),
     L("El cobre envejece. Así se cuida.", "Copper ages. Here is how to care for it.")),
    ("robots", "copper_charger", "1f9aa0", L("Robots", "Robots"),
     L("Ayudantes que trabajan solos y su base.", "Helpers that work on their own, and their base.")),
    ("herramientas", "copper_wrench", "7a7a86", L("Herramientas", "Tools"),
     L("Llave, gafas, emparejador y este libro.", "Wrench, goggles, linker and this book.")),
    ("armadura", "mech_chestplate", "7a4fb0", L("Armadura", "Armour"),
     L("El traje mecánico que vuela.", "The mechanical suit that flies.")),
    ("decoracion", "deco_gear", "b0528a", L("Decoración", "Decoration"),
     L("Bloques para construir y color para tus máquinas.", "Building blocks and colour for your machines.")),
    ("jefes", "knight_sword", "5c2a2a", L("Jefes", "Bosses"),
     L("Lo que no se construye: se encuentra y se vence.", "Not something you build: you find it and beat it.")),
]

# id, categoría, icono, objetos, título, páginas, ver también, logro que la abre y su pista
ENTRIES = []


def entry(id, category, icon, items, title, pages, related=(), unlock=None, hint=None):
    ENTRIES.append(dict(id=id, category=category, icon=icon, items=items, title=title, pages=pages, related=list(related),
                        unlock=unlock, hint=hint))


# ---------------------------------------------------------------- primeros pasos

entry("bienvenida", "inicio", "copper_manual", [], L("Bienvenido", "Welcome"), [
    text("**Copperwright** va de máquinas de cobre que se ven moverse: fuentes que dan giro, ejes que lo llevan y máquinas que lo usan.\n\n"
         "Las palabras __subrayadas en verde__ llevan a otra página. Si algo está bloqueado, el candado te dice cómo abrirlo.",
         "**Copperwright** is about copper machines you can watch move: sources that give rotation, shafts that carry it and machines that use it.\n\n"
         "Words __underlined in green__ take you to another page. If something is locked, the padlock tells you how to open it."),
    text("Para empezar, lee [cómo funciona el giro](giro) y sigue los [primeros pasos](primeros_pasos).",
         "To begin, read [how rotation works](giro) and follow the [first steps](primeros_pasos)."),
], related=["giro", "primeros_pasos"])

entry("primeros_pasos", "inicio", "copper_shaft", [], L("Primeros pasos", "First steps"), [
    text("Este es el camino más corto para tener tu primera fábrica. Las casillas se marcan solas.",
         "This is the shortest way to your first factory. The boxes tick themselves."),
    quest(task("shaft", "Fabrica un [eje de cobre](eje)", "Craft a [copper shaft](eje)"),
          task("crank", "Gira algo con la [manivela](manivela)", "Turn something with the [crank](manivela)"),
          task("water_wheel", "Pon una [rueda hidráulica](rueda)", "Set up a [water wheel](rueda)"),
          task("press", "Coloca la [prensa](prensa)", "Place the [press](prensa)"),
          task("plates", "Haz tu primera [placa](prensa)", "Make your first [plate](prensa)"),
          task("goggles", "Fabrica las [gafas](gafas)", "Craft the [goggles](gafas)"),
          task("wrench", "Consigue la [llave inglesa](llave)", "Get the [wrench](llave)")),
], related=["giro", "eje"])

entry("giro", "inicio", "copper_gearbox", [], L("Cómo funciona el giro", "How rotation works"), [
    text("Las **fuentes** dan fuerza (__SU__) y giran a una velocidad (__RPM__). Los ejes, codos y cajas la llevan a las máquinas, que gastan más SU cuanto más rápido giran.\n\n"
         "Si las máquinas piden más SU de los que hay, **toda la red se para** y echa vapor. Añade fuentes o quita máquinas.",
         "**Sources** give force (__SU__) and turn at a speed (__RPM__). Shafts, elbows and gearboxes carry it to machines, which use more SU the faster they turn.\n\n"
         "If machines ask for more SU than there is, **the whole network stops** and puffs steam. Add sources or remove machines."),
    text("- La red va de 0 a 200 RPM.\n- Cada máquina tiene su entrada de eje, casi siempre por detrás.\n- El cobre oxidado frena lo que va detrás: mira [el óxido](oxido).\n- Con las [gafas](gafas) ves los números de cada pieza.",
         "- Networks go from 0 to 200 RPM.\n- Every machine has a shaft inlet, usually at the back.\n- Oxidised copper slows whatever comes after it: see [rust](oxido).\n- With the [goggles](gafas) you see every part's numbers."),
    quest(task("fast", "Haz girar una red a 128 RPM o más", "Spin a network at 128 RPM or more"),
          task("overload", "Sobrecarga una red y arréglala con más [fuentes](rueda)", "Overload a network and fix it with more [sources](rueda)")),
], related=["eje", "rueda", "gafas"])

# ---------------------------------------------------------------- energía

entry("eje", "energia", "copper_shaft", ["copper_shaft"], L("Eje de cobre", "Copper shaft"), [
    craft("copper_shaft"),
    text("Lleva el giro en línea recta. En fila se conectan solos y llegan hasta la entrada de cada máquina.",
         "Carries rotation in a straight line. In a row they connect by themselves and reach into each machine's inlet."),
    build("shaft"),
    uses("copper_shaft"),
    quest(task("gearbox", "Reparte el giro con una [caja](codo)", "Split rotation with a [gearbox](codo)"),
          task("elbow", "Dobla una esquina con el [codo](codo)", "Turn a corner with an [elbow](codo)"),
          task("large_wheel", "Monta la [rueda grande](rueda_grande)", "Build the [large wheel](rueda_grande)"),
          task("windmill", "Levanta un [molino](molino)", "Raise a [windmill](molino)"),
          task("steam_engine", "Arranca el [motor de vapor](vapor)", "Start the [steam engine](vapor)"),
          task("air_turbine", "Pon una [turbina de aire](turbina)", "Set up an [air turbine](turbina)"),
          task("redstone_engine", "Enciende el [motor de redstone](motor_redstone)", "Run the [redstone engine](motor_redstone)"),
          task("flywheel", "Guarda fuerza en el [volante](volante)", "Store power in the [flywheel](volante)")),
], related=["codo", "manivela"])

entry("manivela", "energia", "copper_crank", ["copper_crank"], L("Manivela", "Crank"), [
    craft("copper_crank"),
    text("La primera fuente. Se monta con un clic en la entrada de eje de una máquina; **mantén el clic derecho** para girarla.",
         "The first source. Click it onto a machine's shaft inlet; **hold right click** to turn it."),
    data("copper_crank"),
], related=["eje", "rueda"])

entry("rueda", "energia", "water_wheel", ["water_wheel"], L("Rueda hidráulica", "Water wheel"), [
    craft("water_wheel"),
    text("Gira sola con **agua que corre** pegada a ella, por debajo o por un lado. El agua quieta no vale.",
         "Turns by itself with **flowing water** touching it, below or at a side. Still water does nothing."),
    data("water_wheel"),
    build("water_wheel"),
], related=["rueda_grande", "eje"])

entry("rueda_grande", "energia", "large_water_wheel", ["large_water_wheel"], L("Rueda grande", "Large wheel"), [
    craft("large_water_wheel"),
    text("Ocupa 5×5 y necesita corriente en 3 bloques de debajo. Lenta y muy fuerte.",
         "Takes 5×5 and needs a current under 3 blocks. Slow and very strong."),
    data("large_water_wheel"),
    build("large_wheel"),
], related=["rueda"])

entry("molino", "energia", "windmill", ["windmill", "windmill_sail"], L("Molino de viento", "Windmill"), [
    craft("windmill", "windmill_sail"),
    text("Ponlo en alto, con aire libre delante, y haz clic derecho con **4 velas o más**. Con altura, lluvia o tormenta gira más. En el Nether no gira.",
         "Place it high up with open air in front and right click with **4 sails or more**. Height, rain and storms make it faster. It does not turn in the Nether."),
    data("windmill"),
    build("windmill"),
], related=["rueda"])

entry("vapor", "energia", "steam_engine", ["steam_engine", "boiler"], L("Motor de vapor", "Steam engine"), [
    craft("boiler", "steam_engine"),
    text("Pega hasta 4 **calderas** a un motor de vapor. Dales agua por detrás y echa carbón con clic derecho.",
         "Attach up to 4 **boilers** to a steam engine. Feed them water from behind and add coal with right click."),
    data("steam_engine"),
    build("steam_engine"),
], related=["tuberias"])

entry("turbina", "energia", "air_turbine", ["air_turbine"], L("Turbina de aire", "Air turbine"), [
    craft("air_turbine"),
    text("Gira con el aire de un [tanque](aire) (clic derecho) o de un compresor pegado. Muy rápida.",
         "Turns on air from a [tank](aire) (right click) or an attached compressor. Very fast."),
    data("air_turbine"),
    build("air_turbine"),
], related=["aire", "compresor"])

entry("motor_redstone", "energia", "redstone_engine", ["redstone_engine"], L("Motor de redstone", "Redstone engine"), [
    craft("redstone_engine"),
    text("Gasta polvo de redstone y gira deprisa. Una **señal de redstone** lo para.",
         "Burns redstone dust and turns fast. A **redstone signal** stops it."),
    data("redstone_engine"),
    build("redstone_engine"),
], related=["regulador"])

entry("volante", "energia", "flywheel", ["flywheel"], L("Volante de inercia", "Flywheel"), [
    craft("flywheel"),
    text("Guarda la fuerza que sobra y la devuelve en los picos; si se paran las fuentes, mueve la red un rato. Necesita un hueco de 3×3.",
         "Stores spare force and gives it back at peaks; if the sources stop, it keeps the network going for a while. Needs a 3×3 space."),
    data("flywheel"),
    build("flywheel"),
], related=["giro"])

entry("codo", "energia", "copper_elbow", ["copper_elbow", "copper_gearbox"], L("Codos y cajas", "Elbows and gearboxes"), [
    craft("copper_elbow", "copper_gearbox"),
    text("El **codo** une hasta 6 ejes y se orienta solo; con la llave activas o desactivas cada salida. La **caja de engranajes** reparte el giro por sus 6 caras.",
         "The **elbow** joins up to 6 shafts and turns itself; with the wrench you switch each outlet. The **gearbox** shares rotation through all 6 faces."),
    build("gearbox"),
], related=["eje", "llave"])

entry("regulador", "energia", "copper_regulator", ["copper_regulator", "regulator_remote", "copper_multiplier"],
      L("Velocidad", "Speed control"), [
    craft("copper_regulator", "copper_multiplier", "regulator_remote"),
    text("El **regulador** deja pasar de 0 a 200 RPM. El **mando** se enlaza con el [emparejador](emparejador) y lo cambia a distancia. El **multiplicador** dobla los RPM de lo que va detrás, y eso gasta el doble.",
         "The **regulator** lets 0 to 200 RPM through. The **remote** is linked with the [linker](emparejador) and changes it from afar. The **multiplier** doubles the RPM after it, at double the cost."),
    build("regulator"),
    quest(task("regulator", "Fabrica un regulador", "Craft a regulator"),
          task("multiplier", "Fabrica un multiplicador", "Craft a multiplier")),
], related=["giro", "emparejador"])

# ---------------------------------------------------------------- máquinas

entry("prensa", "maquinas", "copper_press", ["copper_press", "copper_plate", "iron_plate", "gold_plate"], L("Prensa", "Press"), [
    craft("copper_press"),
    text("Ocupa dos bloques de alto. Dale giro y echa un lingote: en 3 golpes sale una **placa**.",
         "Two blocks tall. Give it rotation and drop in an ingot: 3 hits make a **plate**."),
    machine("press", title=L("Qué hace", "What it does")),
    data("copper_press"),
    build("press"),
    uses("copper_plate", title=L("La placa se usa en", "Plates go into")),
    quest(task("crusher", "Coloca el [triturador](triturador)", "Place the [crusher](triturador)"),
          task("crushed", "Funde un [triturado](triturador)", "Smelt a [crushed ore](triturador)"),
          task("drill", "Pon un [taladro](taladro)", "Place a [drill](taladro)"),
          task("quarry", "Monta la [cantera](cantera)", "Build the [quarry](cantera)"),
          task("compressor", "Coloca el [compresor](compresor)", "Place the [compressor](compresor)"),
          task("blueprint_table", "Dibuja en la [mesa de planos](mesa_planos)", "Draw at the [blueprint table](mesa_planos)"),
          task("assembler", "Monta la [ensambladora](ensambladora)", "Build the [assembler](ensambladora)"),
          task("motor", "Haz un [motor](componentes)", "Make a [motor](componentes)")),
], related=["triturador"])

entry("triturador", "maquinas", "crusher", ["crusher", "crushed_copper", "crushed_iron", "crushed_gold"], L("Triturador", "Crusher"), [
    craft("crusher"),
    text("Echa por arriba mineral en bruto, menas, roca, grava o huesos. Las menas dan de más; al fundir lo triturado, a veces también.",
         "Drop raw ore, ores, cobblestone, gravel or bones in from the top. Ores give extra, and smelting crushed metal sometimes does too."),
    machine("crusher", title=L("Qué tritura", "What it crushes")),
    data("crusher"),
    build("crusher"),
], related=["prensa"])

entry("taladro", "maquinas", "copper_drill", ["copper_drill"], L("Taladro", "Drill"), [
    craft("copper_drill"),
    text("Pica el bloque que tiene justo delante.", "Digs the block right in front of it."),
    data("copper_drill"),
    build("drill"),
], related=["cantera"])

entry("cantera", "maquinas", "copper_quarry", ["copper_quarry", "quarry_marker", "quarry_beam", "upgrade_diamond_bit",
                                             "upgrade_silk_touch", "upgrade_crusher"], L("Cantera", "Quarry"), [
    craft("copper_quarry", "quarry_marker", "quarry_beam"),
    text("Pon 3 **hitos** y únelos con el [emparejador](emparejador); la cantera va pegada por fuera. Mete **vigas** en su panel para el marco y dale giro por un lado. Las mejoras (diamante, toque de seda, triturador) van en el panel.",
         "Place 3 **markers** and join them with the [linker](emparejador); the quarry goes just outside. Put **beams** in its panel for the frame and give it rotation from a side. Upgrades (diamond, silk touch, crusher) go in the panel."),
    data("copper_quarry"),
    craft("upgrade_diamond_bit", "upgrade_silk_touch", "upgrade_crusher", title=L("Mejoras", "Upgrades")),
    build("quarry"),
    quest(task("quarry_upgrade", "Fabrica una mejora de cantera", "Craft a quarry upgrade")),
], related=["tubos", "emparejador"], unlock="guide/drill",
    hint=L("Se abre al colocar un taladro de cobre.", "Opens when you place a copper drill."))

entry("compresor", "maquinas", "compressor", ["compressor"], L("Compresor de aire", "Air compressor"), [
    craft("compressor"),
    text("Dale **agua por arriba** y giro por detrás, y abre su panel para meter un [tanque de aire](aire). Sin agua se calienta.",
         "Give it **water from above** and rotation from behind, then open its panel and put in an [air tank](aire). Without water it overheats."),
    data("compressor"),
    build("compressor"),
], related=["aire", "tuberias"])

entry("mesa_planos", "maquinas", "blueprint_table", ["blueprint_table", "blueprint_blank", "blueprint"],
      L("Mesa de planos", "Blueprint table"), [
    craft("blueprint_table", "blueprint_blank"),
    text("Dibuja aquí los **planos en blanco**. Cada plano se desbloquea al tener la pieza o la máquina que pide.",
         "Draw **blank blueprints** here. Each design unlocks once you have the part or machine it needs."),
    build("blueprint_table"),
], related=["ensambladora"])

entry("ensambladora", "maquinas", "assembler_panel", ["assembler_panel", "assembler_arm"], L("Ensambladora", "Assembler"), [
    craft("assembler_panel", "assembler_arm"),
    text("Pon la **terminal** junto a 3 cintas planas en línea, con un brazo a cada lado de la del medio. Mete un plano en la terminal y los materiales en la cinta: los brazos lo montan.",
         "Put the **terminal** next to 3 flat belts in a row, with an arm on each side of the middle one. Put a blueprint in the terminal and materials on the belt: the arms build it."),
    build("assembler"),
], related=["componentes", "mesa_planos"], unlock="guide/blueprint_table",
    hint=L("Se abre al colocar la mesa de planos.", "Opens when you place the blueprint table."))

entry("componentes", "maquinas", "motor", ["motor", "circuit", "robot_core"], L("Piezas avanzadas", "Advanced parts"), [
    text("Se montan en la [ensambladora](ensambladora) con su plano. Sirven para los [robots](base) y la [armadura](estacion_armadura).",
         "Built in the [assembler](ensambladora) with their blueprint. Needed for [robots](base) and [armour](estacion_armadura)."),
    machine("design", result="circuit", title=L("Plano del circuito", "Circuit blueprint")),
    machine("assembler", result="circuit", item="circuit", title=L("Circuito", "Circuit")),
    machine("design", result="motor", title=L("Plano del motor", "Motor blueprint")),
    machine("assembler", result="motor", item="motor", title=L("Motor", "Motor")),
    machine("design", result="robot_core", title=L("Plano del núcleo", "Core blueprint")),
    machine("assembler", result="robot_core", item="robot_core", title=L("Núcleo de robot", "Robot core")),
    quest(task("circuit", "Monta un circuito en la [ensambladora](ensambladora)", "Assemble a circuit in the [assembler](ensambladora)"),
          task("robot_core", "Monta un núcleo de robot para la [estación de armadura](estacion_armadura)", "Assemble a robot core for the [armour station](estacion_armadura)")),
], related=["ensambladora"])

# ---------------------------------------------------------------- logística

entry("cinta", "logistica", "copper_conveyor", ["copper_conveyor", "conveyor_legs"], L("Cintas", "Conveyor belts"), [
    craft("copper_conveyor", "conveyor_legs"),
    text("Llevan objetos tumbados sobre la banda, suben y bajan cuestas y, con más giro, los lanzan más lejos al final. Las patas las sujetan en alto.",
         "Carry items flat on the band, go up and down slopes and, with more speed, throw them further at the end. Legs hold them up high."),
    data("copper_conveyor"),
    build("conveyor"),
    quest(task("conveyor", "Pon una [cinta](cinta)", "Lay a [conveyor](cinta)"),
          task("arm", "Configura un [brazo](brazo)", "Set up an [arm](brazo)"),
          task("splitter", "Reparte con un [divisor](divisores)", "Split items with a [splitter](divisores)"),
          task("item_pipe", "Usa los [tubos de cristal](tubos)", "Use [glass pipes](tubos)"),
          task("elevator", "Sube en [ascensor](ascensor)", "Ride the [lift](ascensor)"),
          task("rail", "Tiende [vías](trenes)", "Lay [rails](trenes)"),
          task("locomotive", "Pon una [locomotora](trenes)", "Place a [locomotive](trenes)"),
          task("station", "Construye una [estación](estacion)", "Build a [station](estacion)")),
], related=["brazo", "divisores"])

entry("brazo", "logistica", "copper_arm", ["copper_arm"], L("Brazo mecánico", "Mechanical arm"), [
    craft("copper_arm"),
    text("Marca con el [emparejador](emparejador) de dónde coge y dónde deja: cofres, cintas o máquinas.",
         "With the [linker](emparejador) mark where it takes from and where it drops: chests, belts or machines."),
    data("copper_arm"),
], related=["cinta", "emparejador"])

entry("divisores", "logistica", "belt_splitter", ["belt_splitter", "belt_merger", "smart_splitter", "belt_filter"],
      L("Divisores", "Splitters"), [
    craft("belt_splitter", "belt_merger", "smart_splitter", "belt_filter"),
    text("El **divisor** reparte una cinta en varias y el **unificador** las junta. El **divisor inteligente** separa según un **filtro** con hasta 9 objetos.",
         "The **splitter** shares one belt into several and the **merger** joins them. The **smart splitter** sorts using a **filter** with up to 9 items."),
    build("splitter"),
    quest(task("smart_splitter", "Fabrica un divisor inteligente", "Craft a smart splitter")),
], related=["cinta"])

entry("tubos", "logistica", "item_pipe", ["item_pipe"], L("Tubos de objetos", "Item pipes"), [
    craft("item_pipe"),
    text("Tubos de cristal que llevan objetos, por ejemplo de la [cantera](cantera) a un cofre. Mirando hacia abajo, el objeto sale y cae en una cinta.",
         "Glass pipes that carry items, for instance from the [quarry](cantera) to a chest. Facing down, the item drops out onto a belt."),
    build("item_pipe"),
], related=["cantera", "cinta"])

entry("ascensor", "logistica", "elevator_motor", ["elevator_motor", "elevator_rail", "elevator_call"], L("Ascensor", "Lift"), [
    craft("elevator_motor", "elevator_rail", "elevator_call"),
    text("Pon una columna de **raíles**, el **motor** arriba con giro y deja un hueco de 3×3 delante. Se usa con el panel ▲▼ o con los botones de piso.",
         "Build a column of **rails**, put the **motor** on top with rotation and leave a 3×3 shaft in front. Use the ▲▼ panel or the floor buttons."),
    data("elevator_motor"),
    build("elevator"),
])

entry("trenes", "logistica", "copper_locomotive", ["copper_rail", "copper_switch_rail", "copper_detector_rail", "copper_brake_rail",
                                                   "copper_locomotive"], L("Trenes", "Trains"), [
    craft("copper_rail", "copper_locomotive"),
    text("La locomotora va con **aire** y sigue las vías del mod. Con la tecla coma (,) eliges entre pilotar tú o automático.",
         "The locomotive runs on **air** and follows the mod's rails. With the comma key you switch between driving and automatic."),
    data("copper_locomotive"),
    craft("copper_switch_rail", "copper_detector_rail", "copper_brake_rail", title=L("Vías especiales", "Special rails")),
    build("train"),
    quest(task("train_ride", "Súbete a un tren", "Ride a train")),
], related=["vagones", "estacion", "aire"])

entry("vagones", "logistica", "cargo_wagon", ["cargo_wagon", "passenger_wagon", "tank_wagon", "route_sheet"],
      L("Vagones y rutas", "Wagons and routes"), [
    craft("cargo_wagon", "passenger_wagon", "tank_wagon"),
    text("Engancha vagones de **carga**, **pasajeros** o **tanque** detrás de la locomotora. Cada vagón gasta un 25 % más de aire.",
         "Couple **cargo**, **passenger** or **tank** wagons behind the locomotive. Each wagon uses 25% more air."),
    craft("route_sheet"),
    text("En la **hoja de ruta** apuntas las estaciones y sus órdenes para que el tren vaya solo.",
         "On the **route sheet** you write stations and orders so the train runs on its own."),
    quest(task("wagons", "Consigue un vagón", "Get a wagon"),
          task("route", "Haz una hoja de ruta", "Make a route sheet")),
], related=["trenes", "estacion"])

entry("estacion", "logistica", "station_core", ["station_core", "station_floor", "station_column", "station_roof", "station_sign",
                                                "station_signal", "track_signal", "station_bench", "station_lamp", "station_clock", "station_planter",
                                                "station_luggage"], L("Estaciones", "Stations"), [
    craft("station_core", "station_floor"),
    text("Pon el núcleo junto a la vía y dale nombre. Todo el **suelo de estación** pegado al primero cuenta como estación, y carga y descarga con los cofres que tenga.",
         "Put the core by the track and name it. All **station floor** connected to the first one counts as the station, and it loads and unloads with its chests."),
    craft("station_column", "station_roof", "station_sign", title=L("Para decorar", "To decorate")),
    craft("station_signal", "track_signal", title=L("Señales", "Signals")),
    craft("station_bench", "station_lamp", "station_clock", "station_planter", "station_luggage",
          title=L("Muebles", "Furniture")),
], related=["trenes"])

# ---------------------------------------------------------------- agua y aire

entry("bomba", "agua", "water_pump", ["water_pump"], L("Bomba de agua", "Water pump"), [
    craft("water_pump"),
    text("Flota sobre el agua como un nenúfar. Dale giro por un lado: saca el agua que tiene debajo y la echa **por arriba**.",
         "Floats on water like a lily pad. Give it rotation from a side: it draws the water below and sends it **out the top**."),
    data("water_pump"),
    build("water"),
    quest(task("pump", "Saca agua con la [bomba](bomba)", "Draw water with the [pump](bomba)"),
          task("water_pipe", "Tiende [tuberías](tuberias)", "Lay [water pipes](tuberias)"),
          task("water_tank", "Guarda agua en un [tanque](tuberias)", "Store water in a [tank](tuberias)"),
          task("water_tap", "Abre un [grifo](tuberias)", "Open a [tap](tuberias)"),
          task("air_tank", "Llena un [tanque de aire](aire)", "Fill an [air tank](aire)")),
], related=["tuberias"])

entry("tuberias", "agua", "water_pipe", ["water_pipe", "water_tank", "water_tap"], L("Tuberías y tanques", "Pipes and tanks"), [
    craft("water_pipe", "water_tank", "water_tap"),
    text("Las **tuberías** se conectan solas y llevan el agua a las máquinas. El **tanque** la guarda y enseña el nivel; el **grifo** la suelta.",
         "**Pipes** connect by themselves and carry water to machines. The **tank** stores it and shows the level; the **tap** pours it."),
], related=["bomba", "vapor", "compresor"])

entry("aire", "agua", "air_tank", ["air_tank"], L("Tanque de aire", "Air tank"), [
    craft("air_tank"),
    spot("air_tank"),
    text("Llénalo en el [compresor](compresor). Mueve la [turbina](turbina), la mochila de la [armadura](armadura) y los [trenes](trenes).",
         "Fill it in the [compressor](compresor). It powers the [turbine](turbina), the [armour](armadura)'s jetpack and [trains](trenes)."),
    data("air_tank"),
], related=["compresor", "turbina"])

# ---------------------------------------------------------------- oxidación

entry("oxido", "oxidacion", "minecraft:copper_ingot", [], L("El óxido y la cera", "Rust and wax"), [
    text("Las piezas de cobre se van oxidando en 4 fases. **Cuanto más oxidadas, más frenan** lo que va detrás.",
         "Copper parts oxidise in 4 stages. **The rustier they are, the more they slow** what comes after."),
    text("- **Panal:** encera la pieza y deja de oxidarse.\n- **Hacha:** quita la cera o una fase de óxido.\n- El robot [limpiador](limpiador) lo hace solo.\n- En creativo: /copperworks limpiar, encerar o desencerar.",
         "- **Honeycomb:** waxes a part so it stops rusting.\n- **Axe:** removes the wax or one stage of rust.\n- The [cleaner](limpiador) robot does it by itself.\n- In creative: /copperworks limpiar, encerar or desencerar."),
    quest(task("wax", "Encera una pieza con un panal", "Wax a part with honeycomb"),
          task("scrape", "Quita óxido con un hacha", "Scrape rust with an axe")),
], related=["limpiador", "giro"])

# ---------------------------------------------------------------- robots

entry("base", "robots", "copper_charger", ["copper_charger"], L("Estación de carga", "Charging station"), [
    craft("copper_charger"),
    text("La casa de los robots. Necesita giro, los carga por turnos y tiene una pestaña por robot. Admite **4 mejoras para todos**.",
         "The robots' home. It needs rotation, charges them in turns and has a tab per robot. It takes **4 upgrades for all**."),
    data("copper_charger"),
    build("robots"),
    quest(task("charger", "Pon la [base](base) con giro", "Power the [base](base)"),
          task("beacon", "Crea un robot en una [baliza](baliza)", "Create a robot at a [beacon](baliza)"),
          task("upgrade", "Ponle [mejoras](mejoras)", "Fit [upgrades](mejoras)"),
          task("harvester", "Crea un [cosechador](cosechador)", "Make a [harvester](cosechador)"),
          task("cleaner", "Crea un [limpiador](limpiador)", "Make a [cleaner](limpiador)"),
          task("guardian", "Crea un [guardián](guardian)", "Make a [guardian](guardian)"),
          task("mechanic", "Crea un [mecánico](mecanico)", "Make a [mechanic](mecanico)")),
], related=["baliza", "mejoras"])

entry("baliza", "robots", "robot_beacon", ["robot_beacon"], L("Baliza de robot", "Robot beacon"), [
    craft("robot_beacon"),
    text("Ponla donde quieras que trabaje, únela a la base con el [emparejador](emparejador) (hasta 32 bloques), ábrela y elige qué robot crear. Su luz: **verde** trabaja, **amarillo** espera, **rojo** roto.",
         "Put it where you want work done, link it to the base with the [linker](emparejador) (up to 32 blocks), open it and pick a robot. Its light: **green** working, **yellow** idle, **red** broken."),
], related=["base", "limpiador"])

ROBOTS = [
    ("limpiador", "cleaner_robot", "cleaner", L("Limpiador", "Cleaner"),
     L("Busca piezas oxidadas y las deja como nuevas. Mejoras propias: **cadena** (todas las iguales conectadas) y **encerado**.",
       "Finds rusty parts and makes them new. Own upgrades: **chain** (all connected ones) and **waxing**."),
     ("upgrade_chain", "upgrade_wax"), "upgrade_chain"),
    ("cosechador", "harvester_robot", "harvester", L("Cosechador", "Harvester"),
     L("Cosecha y replanta, y vacía la bolsa en el cofre que elijas con el [emparejador](emparejador). Mejoras propias: **abono** y **hoz ancha**.",
       "Harvests and replants, and empties its bag into the chest you choose with the [linker](emparejador). Own upgrades: **fertiliser** and **wide sickle**."),
     ("upgrade_fertilize", "upgrade_sickle"), "minecraft:iron_hoe"),
    ("guardian", "guardian_robot", "guardian", L("Guardián", "Guardian"),
     L("Patrulla y defiende a los demás robots. Mejora propia: **descarga**, una onda eléctrica que gasta mucha batería.",
       "Patrols and defends the other robots. Own upgrade: **discharge**, an electric wave that drains a lot of battery."),
     ("upgrade_discharge", "upgrade_savings"), "minecraft:iron_sword"),
    ("mecanico", "mechanic_robot", "mechanic", L("Mecánico", "Mechanic"),
     L("Levanta a los robots rotos; cada reparación gasta placas de cobre.",
       "Raises broken robots; each repair costs copper plates."),
     ("upgrade_fast_repair",), "copper_wrench"),
]
for id, entity, kind, title, body, upgrades, icon in ROBOTS:
    entry(id, "robots", icon, [], title, [
        creature(entity),
        text(body[0], body[1]),
        machine("robot", robot=kind, title=L("Coste", "Cost")),
        craft(*upgrades, title=L("Sus mejoras", "Its upgrades")),
    ], related=["baliza", "mejoras"])

entry("mejoras", "robots", "upgrade_range", ["upgrade_range", "upgrade_speed", "upgrade_battery", "upgrade_autonomy",
                                             "upgrade_chain", "upgrade_wax", "upgrade_fertilize", "upgrade_sickle",
                                             "upgrade_discharge", "upgrade_savings", "upgrade_fast_repair"],
      L("Mejoras de la base", "Base upgrades"), [
    text("Para **todos** los robots: **rango** (14 bloques en vez de 8), **velocidad**, **batería** (el doble) y **autonomía** (cada tarea gasta la mitad).",
         "For **all** robots: **range** (14 blocks instead of 8), **speed**, **battery** (twice) and **autonomy** (tasks cost half)."),
    craft("upgrade_range", "upgrade_speed", "upgrade_battery", "upgrade_autonomy"),
], related=["base"])

# ---------------------------------------------------------------- herramientas

entry("llave", "herramientas", "copper_wrench", ["copper_wrench"], L("Llave inglesa", "Wrench"), [
    craft("copper_wrench"),
    spot("copper_wrench"),
    text("Marca contornos, ajusta codos y la entrada de las cintas, enseña el rango de las bases, repara robots y recoge tubos y ejes de un golpe.",
         "Shows outlines, sets elbows and belt inlets, shows base range, repairs robots and picks up pipes and shafts in one hit."),
    quest(task("wrench", "Consigue la [llave inglesa](llave)", "Get the [wrench](llave)"),
          task("goggles", "Fabrica las [gafas](gafas)", "Craft the [goggles](gafas)"),
          task("linker", "Une dos cosas con el [emparejador](emparejador)", "Link two things with the [linker](emparejador)"),
          task("remote", "Controla un [regulador](regulador) a distancia", "Control a [regulator](regulador) remotely")),
], related=["emparejador", "gafas"])

entry("gafas", "herramientas", "copper_goggles", ["copper_goggles"], L("Gafas de cobre", "Copper goggles"), [
    craft("copper_goggles"),
    spot("copper_goggles"),
    text("Un panel en la esquina con la potencia, el óxido, la cera y lo que hay dentro de cada cosa. La tecla G las enciende y apaga.",
         "A corner panel with power, rust, wax and what is inside each thing. Toggle with G."),
], related=["giro"])

entry("emparejador", "herramientas", "copper_linker", ["copper_linker"], L("Emparejador", "Linker"), [
    craft("copper_linker"),
    spot("copper_linker"),
    text("Haz clic en un bloque o robot, elige en la rueda y haz clic en el otro extremo. Las uniones se ven como rayos de colores.",
         "Click a block or robot, pick from the wheel and click the other end. Links show as coloured beams."),
], related=["cantera", "baliza", "brazo"])

entry("manual", "herramientas", "copper_manual", ["copper_manual"], L("Este libro", "This book"), [
    craft("copper_manual"),
    text("- **Tecla M** sobre un objeto (inventario o mundo): abre su página.\n- **Lupa:** busca por nombre o por texto.\n- **Cintas:** guarda hasta 6 páginas; Mayús + clic quita una.\n- **Chincheta:** deja el libro en una esquina por esa página; con ← y → pasas hoja y con M vuelve.\n- **Mis notas:** en la portada, para apuntar lo que quieras.\n- En un **atril** lo leen todos; Mayús + clic con la mano vacía lo recoge.\n- En un atril o marco se oxida; se puede encerar.",
         "- **M key** over an item (inventory or world): opens its page.\n- **Magnifier:** search by name or text.\n- **Ribbons:** keep up to 6 pages; Shift + click removes one.\n- **Pin:** leaves the book in a corner on that page; turn with ← and →, M brings it back.\n- **My notes:** on the cover, to write anything down.\n- On a **lectern** everyone can read it; Shift + click with an empty hand takes it.\n- On a lectern or frame it rusts; wax it to stop."),
    text("Con la **tecla I** ves montarse cada máquina paso a paso.", "With the **I key** you watch each machine being built step by step."),
])

# ---------------------------------------------------------------- armadura

entry("estacion_armadura", "armadura", "armor_station", ["armor_station"], L("Estación de armadura", "Armour station"), [
    craft("armor_station"),
    text("Dale giro por detrás. Fabrica el traje mecánico y lo guarda en un maniquí. Pide la mochila de la ensambladora.",
         "Give it rotation from behind. It builds the mechanical suit and keeps it on a stand. It needs the jetpack from the assembler."),
    machine("armor_station", title=L("Coste del traje", "Suit cost")),
    build("armor"),
    quest(task("armor_station", "Pon la [estación de armadura](estacion_armadura)", "Place the [armour station](estacion_armadura)"),
          task("mech", "Ponte el [traje mecánico](armadura)", "Wear the [mechanical suit](armadura)"),
          task("jetpack", "Vuela con un tanque lleno", "Fly with a full tank")),
], related=["armadura"], unlock="guide/assembler",
    hint=L("Se abre al colocar la ensambladora.", "Opens when you place the assembler."))

entry("armadura", "armadura", "mech_chestplate", ["mech_helmet", "mech_chestplate", "mech_leggings", "mech_boots", "jetpack"],
      L("Armadura mecánica", "Mechanical armour"), [
    creature("mech_suit"),
    text("Clic derecho en el maniquí para ponértela. Con **H** te la quitas. Con un [tanque](aire) lleno (Mayús + clic derecho en la armadura vacía) **mantén el salto** para volar.",
         "Right click the stand to wear it. **H** takes it off. With a full [tank](aire) (Shift + right click on the empty suit) **hold jump** to fly."),
    data("mech_chestplate"),
    machine("assembler", result="jetpack", item="jetpack", title=L("Mochila", "Jetpack")),
], related=["estacion_armadura", "aire"], unlock="guide/assembler",
    hint=L("Se abre al colocar la ensambladora.", "Opens when you place the assembler."))

# ---------------------------------------------------------------- decoración y pintura

entry("bloques", "decoracion", "industrial_bricks", ["industrial_bricks", "riveted_plates", "plated_concrete", "corrugated_sheet",
                                                     "riveted_pillar", "copper_beam", "heavy_chain", "metal_grate", "catwalk",
                                                     "copper_ladder", "copper_railing", "industrial_window",
                                                     "sooty_industrial_bricks", "cracked_industrial_bricks", "safety_floor",
                                                     "sign_exit", "sign_danger", "sign_voltage",
                                                     "industrial_bricks_slab", "industrial_bricks_stairs", "industrial_bricks_wall",
                                                     "riveted_plates_slab", "riveted_plates_stairs", "riveted_plates_wall",
                                                     "plated_concrete_slab", "plated_concrete_stairs", "plated_concrete_wall",
                                                     "corrugated_sheet_slab", "corrugated_sheet_stairs"],
      L("Bloques industriales", "Industrial blocks"), [
    text("Se hacen en el **cortapiedras** a partir de cobre y piedra. Las texturas se unen entre sí.",
         "Made at the **stonecutter** from copper and stone. Their textures connect."),
    craft("industrial_bricks_stonecutting", "riveted_plates_stonecutting", "plated_concrete_stonecutting",
          "corrugated_sheet_stonecutting", "metal_grate_stonecutting"),
    craft("catwalk_stonecutting", "copper_beam_stonecutting", "copper_railing_stonecutting", "heavy_chain_stonecutting"),
    craft("sooty_industrial_bricks_stonecutting", "cracked_industrial_bricks_stonecutting", "safety_floor_stonecutting",
          title=L("Variantes", "Variants")),
    craft("sign_exit_stonecutting", "sign_danger_stonecutting", "sign_voltage_stonecutting", title=L("Carteles", "Signs")),
    quest(task("paint", "Pinta una pieza con la [brocha](pintura)", "Paint a part with the [brush](pintura)"),
          task("station_deco", "Decora una [estación](estacion)", "Decorate a [station](estacion)")),
], related=["funcionales"])

entry("funcionales", "decoracion", "industrial_lamp", ["industrial_lamp", "factory_crate", "factory_barrel", "sliding_door",
                                                        "deco_gear", "deco_pipe", "deco_valve_pipe", "pressure_gauge", "wall_dial",
                                                        "chimney", "roller_shutter", "ceiling_hook"],
      L("Bloques con función", "Blocks with a use"), [
    craft("factory_crate", "factory_barrel", "industrial_lamp", "sliding_door"),
    text("Las **cajas** y **barriles** guardan cosas. Las **puertas** juntas se abren a la vez. Las **luces** se encienden con clic derecho, sin redstone. El **engranaje** se puede girar.",
         "**Crates** and **barrels** store things. Paired **doors** open together. **Lamps** toggle with right click, no redstone. The **gear** can be spun."),
], related=["bloques"])

entry("pintura", "decoracion", "paint_brush", ["paint_brush", "paint_can_red", "paint_can_blue", "paint_can_green",
                                               "paint_can_yellow", "paint_can_white", "paint_can_black",
                                               "paint_can_orange", "paint_can_magenta", "paint_can_light_blue", "paint_can_lime",
                                               "paint_can_pink", "paint_can_gray", "paint_can_light_gray", "paint_can_cyan",
                                               "paint_can_purple", "paint_can_brown"],
      L("Pintura", "Paint"), [
    craft("paint_brush", "paint_can_red", "paint_can_blue"),
    spot("paint_brush"),
    text("Brocha en una mano y bote en la otra: solo se pintan las piezas **enceradas**. Todo su cobre coge el color, también lo que gira.",
         "Brush in one hand and can in the other: only **waxed** parts can be painted. All their copper takes the colour, moving parts too."),
    data("paint_can_red"),
], related=["oxido"])

# ---------------------------------------------------------------- jefes

entry("ruinas", "jefes", "knight_portal", ["knight_portal", "ruins_compass"], L("Las ruinas", "The ruins"), [
    text("En llanuras, bosques, taigas, sabanas, desiertos y praderas, también nevadas, hay **ruinas** con un pedestal. Allí duerme el Caballero de Cobre.",
         "In plains, forests, taigas, savannas, deserts, meadows and snowy plains there are **ruins** with a pedestal at their heart. The Copper Knight sleeps there."),
    spot("knight_portal"),
    text("Las ruinas **no se construyen**: hay que explorar para encontrarlas. Mira su cofre: a veces guarda la **espada rota**.",
         "You **cannot build** the ruins: explore to find them. Check their chest: it sometimes holds the **broken sword**."),
    craft("ruins_compass"),
    text("La **brújula de las ruinas** te lleva: clic derecho y señala las más cercanas.",
         "The **ruins compass** takes you there: right click and it points to the nearest ones."),
    quest(task("broken_sword", "Encuentra la [espada rota](ritual)", "Find the [broken sword](ritual)"),
          task("challenge", "Acepta el [reto](ritual)", "Accept the [challenge](ritual)"),
          task("knight", "Vence al [Caballero](combate)", "Defeat the [Knight](combate)"),
          task("essence", "Recoge su [esencia](botin)", "Pick up his [essence](botin)"),
          task("knight_armor", "Completa su [armadura](botin)", "Complete his [armour](botin)")),
], related=["ritual"])

entry("ritual", "jefes", "broken_sword", ["broken_sword"], L("El ritual", "The ritual"), [
    spot("broken_sword"),
    text("La **espada rota** no se fabrica: es un **botín raro**. Sale a veces en el cofre de las ruinas y, mucho menos, en mazmorras, minas, fortalezas, ciudades antiguas, templos y barcos hundidos.",
         "The **broken sword** cannot be crafted: it is **rare loot**. It sometimes turns up in the ruins chest and, far less often, in dungeons, mineshafts, strongholds, ancient cities, temples and shipwrecks."),
    text("Pon la **espada rota** en el pedestal con clic derecho. Cuando se clave, haz clic otra vez y **acepta el reto**. Si ganas, la **recuperas**.",
         "Right click the pedestal with the **broken sword**. Once it stabs down, click again and **accept the challenge**. If you win, you **get it back**."),
    text("Solo puede entrar **una persona**. Con Mayús y la mano vacía recuperas la espada.",
         "Only **one player** may enter. Shift with an empty hand takes the sword back."),
], related=["combate"], unlock="guide/broken_sword",
    hint=L("Encuentra la espada rota en un cofre.", "Find the broken sword in a chest."))

entry("combate", "jefes", "knight_helmet", [], L("El combate", "The fight"), [
    creature("copper_knight"),
    text("**Cuidado:** si mueres dentro, pierdes la **espada rota** y tus **gotas**. El inventario lo conservas. Allí no se pueden poner ni romper bloques.",
         "**Beware:** if you die inside, you lose the **broken sword** and your **drops**. You keep your inventory. No blocks can be placed or broken there."),
    text("- **Fase 1:** embestidas, rayos y espadazos.\n- **Fase 2:** se oxida; con un hacha le quitas parte de su armadura un rato.\n- **Fase 3:** clava la rodilla (cúrate), se levanta con toda la vida y fuego morado.\n\nCada victoria lo hace más fuerte.",
         "- **Phase 1:** charges, lightning and sword blows.\n- **Phase 2:** he rusts; an axe strips part of his armour for a while.\n- **Phase 3:** he drops to one knee (heal), rises with full health and purple fire.\n\nEach victory makes him stronger."),
], related=["botin"], unlock="guide/challenge",
    hint=L("Acepta el reto del pedestal.", "Accept the challenge at the pedestal."))

entry("botin", "jefes", "knight_sword", ["knight_sword", "knight_essence", "knight_essence_2", "knight_essence_3", "knight_essence_4", "knight_helmet", "knight_chestplate",
                                         "knight_leggings", "knight_boots"], L("Lo que deja", "What he leaves"), [
    spot("knight_sword"),
    text("Su **espada**: clic derecho para embestir y mantenlo para cargar un rayo (3 niveles). Se oxida; se encera con un panal.",
         "His **sword**: right click to dash, hold to charge a lightning bolt (3 levels). It rusts; wax it with honeycomb."),
    text("Cada victoria da una **esencia** (I a IV según tus gotas). Con armadura y espada, 7 poderes:\n- Z tajo, V estocada\n- B golpe al suelo\n- N electricidad\n- J remolino, Y bloqueo\n- U espadas fantasma",
         "Each victory gives one **essence**, I to IV depending on your drops. With the armour and the sword you get 7 powers:\n- Z slash, V lunge, B slam\n- N electricity, J whirl\n- U phantom swords, Y guard"),
    spot("knight_essence"),
    machine("assembler", result="knight_helmet", item="knight_helmet", title=L("Casco", "Helmet")),
    machine("assembler", result="knight_chestplate", item="knight_chestplate", title=L("Peto", "Chestplate")),
    machine("assembler", result="knight_leggings", item="knight_leggings", title=L("Grebas", "Leggings")),
    machine("assembler", result="knight_boots", item="knight_boots", title=L("Botas", "Boots")),
], related=["combate", "ensambladora"], unlock="guide/knight",
    hint=L("Vence al Caballero de Cobre.", "Defeat the Copper Knight."))

# ---------------------------------------------------------------- textos sueltos de la pantalla

UI = {
    "item.copperworks.copper_manual": L("Manual del ingeniero de cobre", "Copper engineer's manual"),
    "item.copperworks.copper_manual.desc": L("Clic derecho para leerlo", "Right click to read"),
    "item.copperworks.copper_manual.waxed": L("Encerado", "Waxed"),
    "gamerule.copperworks.give_manual": L("Dar el manual de cobre al entrar", "Give the copper manual on join"),
    "key.copperworks.manual_book": L("Abrir el manual en lo que señalas", "Open the manual at what you point at"),
    "tooltip.copperworks.manual": L("Pulsa %s para verlo en el manual", "Press %s to see it in the manual"),
    "manual.copperworks.home.version": L("Copperwright %s", "Copperwright %s"),
    "manual.copperworks.home.intro": L("Todo sobre las máquinas de cobre, sus recetas y sus secretos. Elige un capítulo a la derecha.",
                                       "Everything about copper machines, their recipes and secrets. Pick a chapter on the right."),
    "manual.copperworks.search": L("Buscar...", "Search..."),
    "manual.copperworks.search.title": L("Buscar", "Search"),
    "manual.copperworks.search.help": L("Escribe el nombre de una cosa o una palabra. Los resultados salen a la derecha.",
                                        "Type the name of a thing or a word. Results appear on the right."),
    "manual.copperworks.search.nothing": L("No hay nada con eso", "Nothing found"),
    "manual.copperworks.animation.on": L("Apertura animada: sí", "Opening animation: on"),
    "manual.copperworks.animation.off": L("Apertura animada: no", "Opening animation: off"),
    "manual.copperworks.read": L("Leídas %s de %s", "Read %s of %s"),
    "manual.copperworks.locked": L("Bloqueado", "Locked"),
    "manual.copperworks.see_also": L("Ver también", "See also"),
    "manual.copperworks.drag": L("Arrastra para girarlo", "Drag to turn it"),
    "manual.copperworks.work": L("Tarda %s s a 16 RPM", "Takes %s s at 16 RPM"),
    "manual.copperworks.ink": L("Tinta: %s", "Ink: %s"),
    "manual.copperworks.layer": L("Capa %s/%s", "Layer %s/%s"),
    "manual.copperworks.layer.up": L("Poner una capa", "Add a layer"),
    "manual.copperworks.layer.down": L("Quitar una capa", "Remove a layer"),
    "manual.copperworks.watch": L("Ver la animación", "Watch the animation"),
    "manual.copperworks.in_world": L("Ver en el mundo", "See in the world"),
    "manual.copperworks.ghost.start": L("Holograma puesto donde mirabas. Lo mal puesto sale en rojo. Pulsa %s para moverlo, girarlo o quitarlo.",
                                        "Hologram placed where you looked. Wrong blocks show red. Press %s to move, turn or remove it."),
    "manual.copperworks.ghost.hint": L("%s: mover, girar o quitar el holograma", "%s: move, turn or remove the hologram"),
    "manual.copperworks.ghost.title": L("Holograma", "Hologram"),
    "manual.copperworks.ghost.forward": L("↑", "↑"),
    "manual.copperworks.ghost.backward": L("↓", "↓"),
    "manual.copperworks.ghost.left": L("←", "←"),
    "manual.copperworks.ghost.right": L("→", "→"),
    "manual.copperworks.ghost.up": L("Subir", "Up"),
    "manual.copperworks.ghost.down": L("Bajar", "Down"),
    "manual.copperworks.ghost.turn": L("Girar", "Turn"),
    "manual.copperworks.ghost.bring": L("Traer", "Bring"),
    "manual.copperworks.ghost.remove": L("Quitar", "Remove"),
    "manual.copperworks.ghost.close": L("Listo", "Done"),
    "manual.copperworks.notes": L("Mis notas", "My notes"),
    "manual.copperworks.notes.hint": L("Escribe aquí...", "Write here..."),
    "manual.copperworks.notes.page": L("%s de %s", "%s of %s"),
    "manual.copperworks.pin.add": L("Dejar en una esquina", "Leave in a corner"),
    "key.copperworks.manual_previous": L("Libro en la esquina: página anterior", "Corner book: previous page"),
    "key.copperworks.manual_next": L("Libro en la esquina: página siguiente", "Corner book: next page"),
    "manual.copperworks.ghost.removed": L("Holograma quitado", "Hologram removed"),
    "manual.copperworks.ghost.done": L("¡Construcción terminada!", "Build complete!"),
    "manual.copperworks.no_entry": L("Mira o coge algo del mod y pulsa %s", "Look at or hold something from the mod and press %s"),
    "manual.copperworks.ribbon": L("%s (Mayús + clic para quitar)", "%s (Shift + click to remove)"),
    "manual.copperworks.back": L("Volver", "Back"),
    "manual.copperworks.previous": L("Página anterior", "Previous page"),
    "manual.copperworks.next": L("Página siguiente", "Next page"),
    "manual.copperworks.bookmark.add": L("Poner marcapáginas", "Add bookmark"),
    "manual.copperworks.bookmark.remove": L("Quitar marcapáginas", "Remove bookmark"),
    "manual.copperworks.bookmark.full": L("Ya hay 6 marcapáginas", "There are already 6 bookmarks"),
}


def check():
    ids = [e["id"] for e in ENTRIES]
    assert len(ids) == len(set(ids)), "ids repetidos"
    categories = {c[0] for c in CATEGORIES}
    recipes = {os.path.basename(p)[:-5] for p in glob.glob(f"{RECIPES}/recipe/*.json")}
    assembler = {os.path.basename(p)[:-5] for p in glob.glob(f"{RECIPES}/assembler_recipe/*.json")}
    designs = {os.path.basename(p)[:-5] for p in glob.glob(f"{RECIPES}/blueprint_design/*.json")}
    guide = {os.path.basename(p)[:-5] for p in glob.glob(f"{RECIPES}/advancement/guide/*.json")}
    missing = []
    for e in ENTRIES:
        assert e["category"] in categories, e["id"]
        for other in e["related"]:
            assert other in ids, (e["id"], other)
        if e["unlock"]:
            assert e["unlock"].split("/")[1] in guide, e["id"]
            assert e["hint"], e["id"]
        for page in e["pages"]:
            if page["type"] == "crafting":
                missing += [(e["id"], r) for r in page["recipes"] if r not in recipes]
            if page["type"] == "machine" and page["machine"] == "assembler":
                missing += [(e["id"], page["result"])] if page["result"] not in assembler else []
            if page["type"] == "machine" and page["machine"] == "design":
                missing += [(e["id"], page["result"])] if page["result"] not in designs else []
            if page["type"] == "quest":
                for t in page["tasks"]:
                    assert t["advancement"].split("/")[1] in guide, t
            for value in ([page.get("text")] if page.get("text") else []) + [t["text"] for t in page.get("tasks", [])]:
                for one in value:
                    start = 0
                    while (start := one.find("](", start)) >= 0:
                        target = one[start + 2:one.index(")", start)]
                        assert target in ids, (e["id"], target)
                        start += 2
    if missing:
        raise SystemExit(f"Recetas que no existen: {missing}")


def qualify(item):
    return item if ":" in item else "copperworks:" + item


def write(path, value):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(json.dumps(value, indent=1, ensure_ascii=False) + "\n")


def main():
    check()
    texts = dict(UI)
    for old in glob.glob(f"{A}/manual/*/*.json"):
        os.remove(old)
    for order, (id, icon, ribbon, title, description) in enumerate(CATEGORIES):
        write(f"{A}/manual/categories/{id}.json", {"icon": qualify(icon), "ribbon": ribbon, "order": order})
        texts[f"manual.copperworks.category.{id}"] = title
        texts[f"manual.copperworks.category.{id}.desc"] = description
    for order, e in enumerate(ENTRIES):
        key = f"manual.copperworks.entry.{e['id']}"
        texts[key] = e["title"]
        pages = []
        count = 0
        for page in e["pages"]:
            out = {k: v for k, v in page.items() if k not in ("title", "text", "tasks") and v is not None}
            if page.get("title"):
                count += 1
                texts[f"{key}.{count}"] = page["title"]
                out["title"] = f"{key}.{count}"
            if page.get("text"):
                count += 1
                texts[f"{key}.{count}"] = page["text"]
                out["text"] = f"{key}.{count}"
            if page.get("tasks"):
                out["tasks"] = []
                for t in page["tasks"]:
                    count += 1
                    texts[f"{key}.{count}"] = t["text"]
                    out["tasks"].append({"advancement": t["advancement"], "text": f"{key}.{count}"})
            pages.append(out)
        value = {"category": e["category"], "icon": qualify(e["icon"]), "order": order, "items": e["items"],
                 "pages": pages, "related": e["related"]}
        if e["unlock"]:
            value["unlock"] = "copperworks:" + e["unlock"]
            texts[key + ".hint"] = e["hint"]
        write(f"{A}/manual/entries/{e['id']}.json", value)

    for pick, code in enumerate(("es_es", "en_us")):
        path = f"{A}/lang/{code}.json"
        raw = open(path, encoding="utf-8").read()
        lang = {k: v for k, v in json.loads(raw).items() if not k.startswith("manual.copperworks.")}
        for name, value in texts.items():
            lang[name] = value[pick]
        second = raw.split("\n")[1]
        indent = second[:len(second) - len(second.lstrip())]
        with open(path, "w", encoding="utf-8") as f:
            f.write(json.dumps(lang, indent=indent, ensure_ascii=False) + ("\n" if raw.endswith("\n") else ""))
    print(len(CATEGORIES), "categorías,", len(ENTRIES), "entradas,", len(texts), "textos")


if __name__ == "__main__":
    main()
