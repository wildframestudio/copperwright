#!/usr/bin/env python3
"""Textos (es/en) de las escenas de la guía. Las escenas se definen en client/guide/Scenes.java.

Cada paso debe caber en tres líneas de la ventana. Uso: python3 tools/scene_texts.py  (desde la raíz del repositorio)
"""
import json
import re

LANGS = "src/main/resources/assets/copperworks/lang"
SCENES = "src/client/java/dev/copperworks/client/guide/Scenes.java"

# id: ((título es, título en), [(paso es, paso en), ...])
TEXTS = {
    "shaft": (("Ejes y manivela", "Shafts and crank"), [
        ("Los ejes de cobre llevan el giro de un sitio a otro. En línea se conectan solos.",
         "Copper shafts carry rotation from place to place. In a line they connect by themselves."),
        ("Pon la manivela en la punta y mantén el clic derecho: gira toda la línea. Da hambre.",
         "Put the crank on one end and hold right click to turn the line. It makes you hungry."),
        ("Cada máquina tiene una entrada de eje, casi siempre por detrás. El eje entra por ahí.",
         "Every machine has a shaft inlet, usually at the back. The shaft goes in there."),
    ]),
    "water_wheel": (("Rueda hidráulica", "Water wheel"), [
        ("Necesita agua que corra pegada a ella: echa un solo cubo al principio del canal. El agua quieta no vale.",
         "It needs water flowing against it: pour a single bucket at the start of the channel. Still water does not count."),
        ("Pon la rueda encima de la corriente y empieza a girar sola.",
         "Place the wheel over the current and it starts turning by itself."),
        ("Une un eje a su centro: da 256 SU a 16 RPM.",
         "Connect a shaft to its centre: it gives 256 SU at 16 RPM."),
    ]),
    "large_wheel": (("Rueda hidráulica grande", "Large water wheel"), [
        ("La rueda grande ocupa 5×5: déjale sitio alrededor.",
         "The large wheel takes 5×5: leave room around it."),
        ("Necesita corriente en los tres bloques de debajo.",
         "It needs a current in the three blocks under it."),
        ("El eje va en el centro: da 3072 SU a 8 RPM.",
         "The shaft goes in the centre: it gives 3072 SU at 8 RPM."),
    ]),
    "windmill": (("Molino de viento", "Windmill"), [
        ("Ponlo en alto y con aire libre delante. En el Nether no gira.",
         "Place it high up with open air in front. It will not turn in the Nether."),
        ("Haz clic derecho en él con velas: con cuatro ya empieza a girar.",
         "Right click it with sails: four are enough to start turning."),
        ("Hasta 16 velas, 128 SU cada una. Con altura, lluvia o tormenta gira más rápido.",
         "Up to 16 sails, 128 SU each. Height, rain and storms make it turn faster."),
        ("El giro sale por detrás: une ahí el eje.",
         "Rotation comes out at the back: connect the shaft there."),
    ]),
    "steam_engine": (("Motor de vapor", "Steam engine"), [
        ("El motor de vapor no gira solo: necesita calderas pegadas a él.",
         "The steam engine cannot run alone: it needs boilers attached to it."),
        ("Cada caldera pegada suma 1024 SU. Puedes poner hasta cuatro.",
         "Each attached boiler adds 1024 SU. You can use up to four."),
        ("Dale agua a la caldera por detrás, con una tubería.",
         "Feed water into the back of the boiler with a pipe."),
        ("Clic derecho con carbón u otro combustible para encenderla.",
         "Right click it with coal or other fuel to light it."),
        ("El giro sale por los lados del motor, a 32 RPM.",
         "Rotation comes out of the sides of the engine, at 32 RPM."),
    ]),
    "air_turbine": (("Turbina de aire", "Air turbine"), [
        ("La turbina gira con aire comprimido. No necesita agua ni viento.",
         "The turbine runs on compressed air. It needs no water or wind."),
        ("Clic derecho con un tanque de aire lleno, o pégale un compresor.",
         "Right click it with a full air tank, or attach a compressor."),
        ("El eje sale por detrás.",
         "The shaft comes out at the back."),
    ]),
    "redstone_engine": (("Motor de redstone", "Redstone engine"), [
        ("Un motor pequeño que quema polvo de redstone. Va bien en cualquier sitio.",
         "A small engine that burns redstone dust. It works anywhere."),
        ("Haz clic derecho con polvo de redstone y saca el giro por detrás.",
         "Right click it with redstone dust and take the rotation from the back."),
        ("Con una señal de redstone, como una palanca, se para.",
         "A redstone signal, such as a lever, stops it."),
    ]),
    "flywheel": (("Volante de inercia", "Flywheel"), [
        ("El volante necesita un hueco de 3×3.",
         "The flywheel needs a 3×3 space."),
        ("Conéctalo por el centro a tu red: guarda la fuerza que sobra.",
         "Connect its centre to your network: it stores spare power."),
        ("Las luces marcan la carga. Cuando las máquinas piden más, la devuelve.",
         "The lights show the charge. When machines ask for more, it gives it back."),
    ]),
    "gearbox": (("Codo y caja de engranajes", "Elbow and gearbox"), [
        ("El codo dobla el giro y une ejes de hasta seis lados.",
         "The elbow turns corners and joins shafts from up to six sides."),
        ("Con la llave inglesa activas o desactivas cada salida.",
         "Use the wrench to open or close each outlet."),
        ("La caja de engranajes reparte el giro por sus seis caras. La piden muchas máquinas.",
         "The gearbox shares rotation through all six faces. Many machines need it."),
    ]),
    "regulator": (("Regulador y multiplicador", "Regulator and multiplier"), [
        ("El regulador deja pasar como mucho la velocidad que le pongas, de 0 a 200 RPM.",
         "The regulator lets through at most the speed you set, from 0 to 200 RPM."),
        ("Enlaza un mando con el emparejador y cambia la velocidad a distancia.",
         "Link a remote with the linker and change the speed from afar."),
        ("El multiplicador dobla los RPM de lo que va detrás, y eso gasta el doble.",
         "The multiplier doubles the RPM of what follows, and that costs twice the power."),
    ]),
    "press": (("Prensa", "Press"), [
        ("La prensa ocupa dos bloques de alto. El eje entra por detrás, en el de abajo.",
         "The press is two blocks tall. The shaft goes in the back of the lower one."),
        ("Echa un lingote de cobre, hierro u oro sobre el yunque.",
         "Drop a copper, iron or gold ingot onto the anvil."),
        ("El cabezal golpea tres veces.",
         "The head strikes three times."),
        ("Sale una placa. Las placas se usan en casi todo lo que viene después.",
         "Out comes a plate. Plates are used in almost everything that follows."),
    ]),
    "crusher": (("Trituradora", "Crusher"), [
        ("Dale giro a la trituradora por detrás.",
         "Give the crusher rotation from the back."),
        ("Echa por arriba mineral en bruto, roca, grava o huesos.",
         "Drop raw ore, stone, gravel or bones in from the top."),
        ("Funde el mineral triturado: a veces sale un lingote de más.",
         "Smelt the crushed ore: sometimes you get an extra ingot."),
    ]),
    "drill": (("Taladro", "Drill"), [
        ("El taladro mira al bloque que quieres picar.",
         "Point the drill at the block you want to mine."),
        ("Dale giro por detrás y pica lo que tenga justo delante.",
         "Give it rotation from the back and it mines what is right in front."),
    ]),
    "quarry": (("Cantera", "Quarry"), [
        ("Pon tres hitos formando una L: marcan la zona que se va a excavar.",
         "Place three markers in an L shape: they mark the area to dig."),
        ("Únelos con el emparejador y pon la cantera pegada por fuera.",
         "Join them with the linker and place the quarry against the outside."),
        ("Mete vigas de cantera y dale giro por un lado: monta el marco y empieza a excavar.",
         "Add quarry beams and rotation from a side: it builds the frame and starts digging."),
        ("Pon al lado un cofre o una tubería de objetos para recoger lo que saca.",
         "Put a chest or an item pipe next to it to collect what it digs."),
    ]),
    "compressor": (("Compresor y tanque de aire", "Compressor and air tank"), [
        ("El compresor necesita giro por detrás y agua por arriba.",
         "The compressor needs rotation from the back and water from the top."),
        ("Abre su panel y mete un tanque de aire: se va llenando.",
         "Open its panel and insert an air tank: it fills up."),
        ("El tanque lleno sirve para turbinas, la mochila propulsora y los trenes.",
         "A full tank powers turbines, the jetpack and trains."),
    ]),
    "blueprint_table": (("Mesa de planos", "Blueprint table"), [
        ("La mesa de planos ocupa tres bloques de ancho.",
         "The blueprint table is three blocks wide."),
        ("Con planos en blanco dibujas en ella los planos de las máquinas.",
         "Use blank blueprints on it to draw machine blueprints."),
        ("Cada plano se desbloquea al tener la pieza o la máquina que pide.",
         "Each blueprint unlocks once you own the part or machine it asks for."),
    ]),
    "assembler": (("Ensambladora", "Assembler"), [
        ("Empieza con tres cintas planas en línea.",
         "Start with three flat belts in a line."),
        ("Pon la terminal pegada a la primera o a la última. El cofre guarda lo que sobra.",
         "Put the terminal beside the first or last belt. The chest keeps the leftovers."),
        ("Un brazo ensamblador a cada lado de la cinta de en medio. Dale giro por detrás de uno.",
         "Add an assembler arm on each side of the middle belt. Turn one of them from behind."),
        ("Mete un plano en la terminal y los materiales en la cinta: los brazos montan la pieza.",
         "Put a blueprint in the terminal and materials on the belt: the arms build the part."),
    ]),
    "conveyor": (("Cintas y brazo mecánico", "Belts and mechanical arm"), [
        ("Llevan las cosas hacia donde miran. Un eje por el lado de una da giro a toda la fila.",
         "They carry things the way they face. A shaft on the side of one turns the whole row."),
        ("Suben y bajan cuestas. Cuanta más velocidad, más lejos lanzan al final.",
         "They go up and down slopes. The faster they run, the further they throw."),
        ("Dale su eje al brazo y márcale con el emparejador de dónde coge y dónde deja.",
         "Give the arm its own shaft and use the linker to set where it takes from and drops."),
    ]),
    "splitter": (("Divisores y filtro", "Splitters and filter"), [
        ("El divisor reparte una cinta en varias.",
         "The splitter shares one belt between several."),
        ("El unificador junta varias cintas en una.",
         "The merger joins several belts into one."),
        ("Mete hasta 9 objetos en un filtro y ponlo en el divisor inteligente para elegir qué va dónde.",
         "Put up to 9 items in a filter and use it in the smart splitter to choose what goes where."),
    ]),
    "item_pipe": (("Tuberías de objetos", "Item pipes"), [
        ("Las tuberías de cristal se conectan solas entre cofres y máquinas.",
         "Glass item pipes connect by themselves to chests and machines."),
        ("Los objetos viajan por dentro y los ves pasar.",
         "Items travel inside and you can watch them go by."),
        ("La salida también puede dejarlos sobre una cinta.",
         "The outlet can also drop them onto a belt."),
    ]),
    "elevator": (("Ascensor", "Elevator"), [
        ("Haz una columna de raíles de ascensor.",
         "Build a column of elevator rails."),
        ("Pon el motor arriba del todo y dale giro.",
         "Put the motor on top and give it rotation."),
        ("Deja un hueco de 3×3 delante: ahí aparece la plataforma. Muévela con su panel ▲▼.",
         "Leave a 3×3 gap in front: the platform appears there. Move it with its ▲▼ panel."),
        ("Cambia un raíl por un botón de piso: la plataforma para ahí y desde él puedes llamarla.",
         "Swap a rail for a floor button: the platform stops there and you can call it from it."),
    ]),
    "water": (("Agua", "Water"), [
        ("La bomba flota sobre el agua como un nenúfar. Dale giro por un lado.",
         "The pump floats on water like a lily pad. Give it rotation from a side."),
        ("El agua sale por arriba de la bomba: pon ahí la tubería. Las tuberías se conectan solas.",
         "Water leaves the top of the pump: put a pipe there. Pipes connect by themselves."),
        ("El tanque enseña su nivel, y con un grifo sacas el agua cuando quieras.",
         "The tank shows its level, and a tap lets you draw water whenever you like."),
    ]),
    "robots": (("Robots", "Robots"), [
        ("La estación de carga es la base de tus robots. Necesita giro.",
         "The charging station is home to your robots. It needs rotation."),
        ("Pon una baliza donde quieras que trabajen y emparéjala con la base.",
         "Place a beacon where you want them to work and link it to the base."),
        ("Abre la baliza y elige qué robot crear. Cada uno cuesta sus materiales.",
         "Open the beacon and choose which robot to build. Each one costs materials."),
        ("Cuando se le acaba la batería vuelve él solo a cargar.",
         "When its battery runs out it goes back to charge by itself."),
    ]),
    "armor": (("Armadura mecánica", "Mech armor"), [
        ("La estación de armadura fabrica el traje. Dale giro por detrás.",
         "The armor station builds the suit. Give it rotation from the back."),
        ("Clic derecho en el maniquí para ponértela entera. Con la tecla H te la quitas.",
         "Right click the mannequin to wear the whole suit. Press H to take it off."),
        ("Pon un tanque lleno (Mayús + clic derecho en la armadura vacía) y mantén el salto para volar.",
         "Insert a full tank (sneak + right click the empty suit) and hold jump to fly."),
        ("Si te la quitas (o si mueres), se queda de rodillas esperando a que vuelvas.",
         "Take it off (or die) and it kneels there, waiting for you to come back."),
    ]),
    "train": (("Trenes", "Trains"), [
        ("Coloca vías de cobre. La locomotora necesita al menos 6 seguidas.",
         "Lay copper rails. The locomotive needs at least 6 in a row."),
        ("Pon una estación junto a la vía. Carga y descarga con los cofres que tenga pegados.",
         "Put a station beside the track. It loads and unloads with the chests next to it."),
        ("La locomotora va con aire comprimido. En la cabina, W acelera y S frena.",
         "The locomotive runs on compressed air. In the cab, W speeds up and S brakes."),
        ("Engancha hasta 4 vagones. Con una hoja de ruta el tren va solo.",
         "Couple up to 4 wagons. With a route sheet the train drives itself."),
    ]),
}

EXTRA = {
    "key.copperworks.scene": ("Ver cómo se monta", "See how it is built"),
    "tooltip.copperworks.scene": ("Pulsa %s para ver cómo se monta", "Press %s to see how it is built"),
    "message.copperworks.no_scene": ("Mira un bloque del mod y pulsa %s, o pon el ratón encima en el inventario",
                                     "Look at a mod block and press %s, or hover it in your inventory"),
}


def check():
    """Cada escena de Scenes.java tiene texto para todos sus pasos, y no sobra ninguno."""
    source = open(SCENES, encoding="utf-8").read()
    table = source[source.index("List<Scene> ALL"):source.index("BY_ITEM = new")]
    blocks = re.split(r'\bscene\("', table)[1:]
    steps = {b.split('"')[0]: len(re.findall(r"Scenes::\w+", b)) for b in blocks}
    assert set(steps) == set(TEXTS), set(steps) ^ set(TEXTS)
    for name, count in steps.items():
        assert len(TEXTS[name][1]) == count, f"{name}: {count} pasos y {len(TEXTS[name][1])} textos"


def main():
    check()
    for pick, code in enumerate(("es_es", "en_us")):
        path = f"{LANGS}/{code}.json"
        raw = open(path, encoding="utf-8").read()
        lang = json.loads(raw)
        for name, (title, steps) in TEXTS.items():
            lang[f"guide.copperworks.scene.{name}"] = title[pick]
            for n, step in enumerate(steps, 1):
                lang[f"guide.copperworks.scene.{name}.{n}"] = step[pick]
        for key, value in EXTRA.items():
            lang[key] = value[pick]
        second = raw.split("\n")[1]
        indent = second[:len(second) - len(second.lstrip())]
        with open(path, "w", encoding="utf-8") as f:
            f.write(json.dumps(lang, indent=indent, ensure_ascii=False) + ("\n" if raw.endswith("\n") else ""))
    print(len(TEXTS), "escenas")


if __name__ == "__main__":
    main()
